package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.minecraft.world.level.entity.EntityTypeTest;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.UUID;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosRitualRules;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.Map;

public final class WeaponTraitHandler {
    private WeaponTraitHandler(){}
    private static boolean enabled(){return WeaponTraitConfig.get(WeaponTraitConfig.ENABLED)
        &&SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get();}
    static boolean majorEnabled(){return enabled()&&WeaponTraitConfig.get(WeaponTraitConfig.MAJOR_POWERS);}
    private record CriticalProof(UUID attacker, UUID victim, UUID legendId, long tick) {}
    private static final ThreadLocal<CriticalProof> LAST_CRIT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> CHAINING = ThreadLocal.withInitial(() -> false);
    // Server-thread-only, drained at the end of each tick, after every LivingDeathEvent subscriber has run.
    private record PendingGenocide(ServerLevel level, LivingEntity holder, LivingDeathEvent death,UUID id,UUID generation) {}
    private static final ArrayDeque<PendingGenocide> PENDING_GENOCIDE = new ArrayDeque<>();
    private record EdgeDebit(LivingEntity holder,ItemStack weapon,UUID legendId,double cost,boolean stored) {}
    // The synchronous damage call owns these references; no static cross-tick entity/stack cache.
    private static final ThreadLocal<ElementalEdgeSettlement.Ledger<DamageContainer,LivingEntity,DamageSource,EdgeDebit>>
        EDGE_LEDGER = new ThreadLocal<>();
    private static final ClassValue<Boolean> BOSS_BAR=new ClassValue<>(){
        @Override protected Boolean computeValue(Class<?> cls){
            for(Class<?> c=cls;c!=null;c=c.getSuperclass()) for(var field:c.getDeclaredFields())
                if(BossEvent.class.isAssignableFrom(field.getType())&&!java.lang.reflect.Modifier.isStatic(field.getModifiers()))return true;
            return false;
        }
    };
    static boolean boss(LivingEntity victim){
        return victim!=null&&ChaosRitualRules.isBoss(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString(),
            victim instanceof Player,BOSS_BAR.get(victim.getClass()));
    }
    static boolean dragon(LivingEntity victim){
        return victim instanceof TrueDragonEntity||victim instanceof SecondaryDragonEntity||victim instanceof EnderDragon
            ||IafWyvernAscension.isIafWyvern(victim);
    }
    private static boolean directMelee(DamageSource source,LivingEntity attacker){
        return source.getDirectEntity()==attacker&&(source.is(DamageTypes.PLAYER_ATTACK)||source.is(DamageTypes.MOB_ATTACK)||source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
            ||dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBladeDamage.isDirect(source,attacker));
    }
    // Server-thread launch identity, not a guessed weapon at impact. Bounded references are
    // cleared after deferred strike effects, on timeout or shutdown; no physical items are copied
    // into inventories or registries by this proof system.
    private static final int MAX_RANGED_USES=2048, MAX_LAUNCH_PROOFS=8192;
    private static final long LAUNCH_TTL=12000L;
    private record RangedUse(ServerLevel level,LivingEntity owner,ItemStack origin,UUID legendId,long expires){}
    private record LaunchProof(ServerLevel level,net.minecraft.world.entity.projectile.Projectile projectile,
                              LivingEntity owner,ItemStack origin,UUID legendId,boolean carried,long tick){}
    private static final java.util.LinkedHashMap<UUID,RangedUse> RANGED_USES=new java.util.LinkedHashMap<>(128,.75f,true);
    private static final java.util.LinkedHashMap<UUID,LaunchProof> LAUNCH_PROOFS=new java.util.LinkedHashMap<>(256,.75f,true);

    /** The actual right-click/arrow-loose event provides the physical stack before vanilla snapshots it. */
    static void noteRangedUse(ServerPlayer owner,ItemStack origin,boolean release){
        if(!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||origin!=owner.getMainHandItem())return;
        var legend=origin.get(ModDataComponents.WEAPON_LEGEND.get());
        if(legend==null||legend.legendId().equals(WeaponLegendComponent.ZERO_UUID))return;
        long now=level.getServer().overworld().getGameTime();
        RANGED_USES.put(owner.getUUID(),new RangedUse(level,owner,origin,legend.legendId(),now+(release?2L:LAUNCH_TTL)));
        while(RANGED_USES.size()>MAX_RANGED_USES){var it=RANGED_USES.entrySet().iterator();it.next();it.remove();}
    }
    private static boolean matchesSnapshot(ItemStack fired,ItemStack origin){
        if(fired==null||fired.getCount()!=1||origin==null||origin.getCount()!=1||!ItemStack.isSameItem(fired,origin)
                ||!WeaponLegendComponent.isEligibleNamedWeapon(fired)||!WeaponLegendComponent.isEligibleNamedWeapon(origin))return false;
        var shot=fired.get(ModDataComponents.WEAPON_LEGEND.get());var live=origin.get(ModDataComponents.WEAPON_LEGEND.get());
        if(shot==null||live==null||shot.legendId().equals(WeaponLegendComponent.ZERO_UUID)
                ||!shot.legendId().equals(live.legendId())||shot.awakened()!=live.awakened())return false;
        if(!shot.awakened())return true;
        // A power newly earned during flight is not granted retroactively; the live magicule
        // balance can legitimately change between burst projectiles, so compare trait map only.
        var oldTraits=fired.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        var liveTraits=origin.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        return oldTraits.traits().equals(liveTraits.traits());
    }
    /** Native projectiles expose the actual firing snapshot (arrow) or pickup origin (trident).
     * Player shots must also agree with the real use/release hand reference, not a later clone. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onProjectileLaunch(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(event.isCanceled()||event.loadedFromDisk()||!(event.getLevel() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()
                ||!(event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile)
                ||!(projectile.getOwner() instanceof LivingEntity owner)||!owner.isAlive()||owner.level()!=level)return;
        ItemStack fired=projectile.getWeaponItem();
        if(fired==null||fired.getCount()!=1||!WeaponLegendComponent.isEligibleNamedWeapon(fired))return;
        boolean carried=projectile instanceof net.minecraft.world.entity.projectile.ThrownTrident trident
            &&trident.pickup==net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED
            &&fired.getItem() instanceof net.minecraft.world.item.TridentItem;
        // Recoverable survival trident is the actual item that left inventory. A direct native
        // NPC/test throw without a use event can initialize only that real contained item.
        var shot=fired.get(ModDataComponents.WEAPON_LEGEND.get());
        if(carried && (shot==null||!shot.awakened()&&shot.legendId().equals(WeaponLegendComponent.ZERO_UUID))){
            if(shot==null)shot=WeaponLegendComponent.fresh(dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler.stripTitlePrefix(owner.getDisplayName().getString()));
            else shot=new WeaponLegendComponent(UUID.randomUUID(),shot.kills(),shot.bossKills(),false,shot.legendTitle(),shot.alignment(),shot.originalOwnerName(),shot.lastHolderName());
            fired.set(ModDataComponents.WEAPON_LEGEND.get(),shot);
        }
        if(shot==null||shot.legendId().equals(WeaponLegendComponent.ZERO_UUID))return;
        long now=level.getServer().overworld().getGameTime();
        ItemStack origin=carried?fired:owner.getMainHandItem();
        if(!carried){
            if(!matchesSnapshot(fired,origin))return;
            if(owner instanceof Player){
                var use=RANGED_USES.get(owner.getUUID());
                if(use==null||use.owner()!=owner||use.level()!=level||use.origin()!=origin
                        ||!use.legendId().equals(shot.legendId())||now>use.expires())return;
            }
        }
        var prior=LAUNCH_PROOFS.get(projectile.getUUID());
        if(prior!=null&&prior.projectile()!=projectile){LAUNCH_PROOFS.remove(projectile.getUUID());return;}
        LAUNCH_PROOFS.put(projectile.getUUID(),new LaunchProof(level,projectile,owner,origin,shot.legendId(),carried,now));
        while(LAUNCH_PROOFS.size()>MAX_LAUNCH_PROOFS){var it=LAUNCH_PROOFS.entrySet().iterator();it.next();it.remove();}
    }

    /**
     * Fail closed: vanilla melee has an actual direct actor. A ranged hit needs a real owned
     * projectile plus actual launch identity, originating snapshot UUID and same physical item.
     * No guessing from arbitrary damage namespace, physical tag, current held shooter or item name.
     */
    static ItemStack weaponOf(DamageSource source,LivingEntity attacker){
        ItemStack held=attacker.getMainHandItem();
        if(source.getEntity()!=attacker)return ItemStack.EMPTY;
        if(directMelee(source,attacker)){
            // Native/direct ability damage can arrive without a vanilla AttackEntityEvent.
            // A stale owner-blade lease must fail at the central weapon provenance boundary,
            // not only when the subsequent kill or inventory tick is processed.
            if(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(held)
                &&(!(attacker instanceof ServerPlayer owner)||!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.activeOwnerBlade(held,owner)))return ItemStack.EMPTY;
            return held.getCount()==1&&LegendWeapons.isWeapon(held)&&WeaponLegendHandler.current(attacker,held)?held:ItemStack.EMPTY;
        }
        if(!(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile)
                ||projectile.getOwner()!=attacker||!attacker.isAlive()||!(attacker.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return ItemStack.EMPTY;
        var proof=LAUNCH_PROOFS.get(projectile.getUUID());long now=level.getServer().overworld().getGameTime();
        if(proof==null||proof.projectile()!=projectile||proof.owner()!=attacker||proof.level()!=level
                ||projectile.level()!=level||now<proof.tick()||now-proof.tick()>LAUNCH_TTL)return ItemStack.EMPTY;
        ItemStack fired=source.getWeaponItem(),origin=proof.origin();
        if(fired==null||fired.getCount()!=1||!WeaponLegendHandler.current(attacker,fired)||!WeaponLegendHandler.current(attacker,origin))return ItemStack.EMPTY;
        var shot=fired.get(ModDataComponents.WEAPON_LEGEND.get());
        if(shot==null||!proof.legendId().equals(shot.legendId()))return ItemStack.EMPTY;
        if(proof.carried())return fired==origin&&WeaponLegendComponent.isEligibleNamedWeapon(fired)?fired:ItemStack.EMPTY;
        return held==origin&&matchesSnapshot(fired,origin)?origin:ItemStack.EMPTY;
    }
    static boolean isWeaponHit(DamageSource source,LivingEntity attacker){return !weaponOf(source,attacker).isEmpty();}
    /** Native bow/crossbow arrows honor the real flag (partial draws are not critical). Proven
     * nonbow projectiles use one stable custom quarter-critical result per actual projectile UUID. */
    static boolean criticalShot(DamageSource source,LivingEntity attacker){
        if(directMelee(source,attacker)||!isWeaponHit(source,attacker))return false;
        var direct=source.getDirectEntity();
        if(direct instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                &&!(arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident))return arrow.isCritArrow();
        return direct instanceof net.minecraft.world.entity.projectile.Projectile p&&quarterCritical(p.getUUID());
    }
    static boolean quarterCritical(UUID projectileId){
        long bits=projectileId.getMostSignificantBits()^Long.rotateLeft(projectileId.getLeastSignificantBits(),17);
        bits^=bits>>>33;bits*=0xff51afd7ed558ccdL;bits^=bits>>>33;
        return (bits&3L)==0;
    }
    private static void pruneRangedProofs(net.minecraft.server.MinecraftServer server){
        long now=server.overworld().getGameTime();
        RANGED_USES.entrySet().removeIf(e->{var u=e.getValue();return u.level().getServer()!=server||u.owner().isRemoved()
            ||!u.owner().isAlive()||u.owner().level()!=u.level()||now>u.expires();});
        LAUNCH_PROOFS.entrySet().removeIf(e->{var p=e.getValue();return p.level().getServer()!=server||p.projectile().isRemoved()
            ||p.projectile().level()!=p.level()||!p.owner().isAlive()||now<p.tick()||now-p.tick()>LAUNCH_TTL;});
    }
    @SubscribeEvent
    public static void onClearRangedProofs(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        RANGED_USES.clear(); LAUNCH_PROOFS.clear();
    }
    static WeaponTraitsComponent active(ItemStack stack,LivingEntity holder){
        WeaponLegendComponent l=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        return l!=null&&l.awakened()&&stack.getCount()==1&&WeaponLegendHandler.current(holder,stack)?stack.get(ModDataComponents.WEAPON_TRAITS.get()):null;
    }
    static boolean chaining() { return CHAINING.get(); }
    static void withChain(Runnable task) {
        boolean prior=CHAINING.get(); CHAINING.set(true);
        try { task.run(); } finally { if(prior) CHAINING.set(true); else CHAINING.remove(); }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onDeathWard(LivingDeathEvent event){ LegendarySignaturePowers.deathWard(event); }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onSignatureHit(LivingDamageEvent.Post event){ LegendarySignaturePowers.confirmedHit(event); LegendVfx.edge(event); }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onSignatureMitigation(LivingDamageEvent.Pre event){ LegendarySignaturePowers.capture(event); LegendarySignaturePowers.mitigate(event); }

    static String exactType(LivingEntity victim) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
    }
    static String exactVariant(LivingEntity victim) {
        if (victim instanceof TrueDragonEntity trueDragon) return trueDragon.getSpecies();
        if (victim instanceof SecondaryDragonEntity secondary) return secondary.getSpecies();
        // A Stage Five wyvern and a permanently ascended True Dragon retain the same IAF type.
        if (IafWyvernAscension.isIafWyvern(victim))
            return IafWyvernAscension.permanentlyAscended(victim) ? "ascended" : "wyvern";
        return "";
    }
    static String legacyVictimName(LivingEntity victim) {
        if (victim == null) return "";
        if (victim instanceof TrueDragonEntity || victim instanceof SecondaryDragonEntity) {
            String[] words = exactVariant(victim).replace("elemental_", "").split("_");
            StringBuilder name = new StringBuilder();
            for (String word : words) if (!word.isBlank()) {
                if (!name.isEmpty()) name.append(' ');
                name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            if (victim instanceof TrueDragonEntity) name.append(" True Dragon");
            return name.toString();
        }
        return victim.getType().getDescription().getString();
    }
    public static boolean eligibleEnemy(LivingEntity holder, LivingEntity enemy) {
        if (enemy == holder || enemy instanceof Player || McaBridge.isMcaVillager(enemy)
                || holder.isAlliedTo(enemy) || enemy.isAlliedTo(holder)
                || TensuraBridge.isNamedBy(enemy, holder.getUUID())) return false;
        if (enemy instanceof TamableAnimal tame && tame.isTame()) return false;
        if (dragon(enemy) && DragonHumanizationService.owner(enemy) != null) return false;
        return enemy instanceof Enemy || dragon(enemy)
            || enemy instanceof Mob mob && mob.getTarget() == holder;
    }
    static boolean grantMajor(LivingEntity holder, ItemStack weapon, WeaponLegendComponent legend, String power) {
        if (!majorEnabled() || weapon.getCount()!=1 || !LegacyWeaponRules.isMajor(power)) return false;
        WeaponTraitsComponent before = weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(), WeaponTraitsComponent.EMPTY);
        Map<String,Integer> traits = LegacyWeaponRules.grant(before.traits(),power);
        if (traits.equals(before.traits())) return false;
        int levels=traits.values().stream().mapToInt(Integer::intValue).sum();
        weapon.set(ModDataComponents.WEAPON_TRAITS.get(),
            new WeaponTraitsComponent(traits,before.magicules(),Math.max(before.capacity(),WeaponTraitRules.capacity(levels))));
        return true;
    }

    static boolean grantAdditionalMajor(ItemStack weapon,String power){
        if(!majorEnabled()||weapon.getCount()!=1)return false;
        var legend=weapon.get(ModDataComponents.WEAPON_LEGEND.get());if(legend==null||!legend.awakened())return false;
        var before=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        var updated=LegacyWeaponRules.grantAdditional(before.traits(),power);
        if(updated.equals(before.traits()))return false;
        int levels=updated.values().stream().mapToInt(Integer::intValue).sum();
        weapon.set(ModDataComponents.WEAPON_TRAITS.get(),new WeaponTraitsComponent(updated,before.magicules(),
            Math.max(before.capacity(),WeaponTraitRules.capacity(levels))));
        return true;
    }
    private static WeaponTraitsComponent progressTier(LivingEntity holder,ItemStack weapon,WeaponLegendComponent legend,WeaponTraitsComponent current){
        if(!majorEnabled()||!WeaponTraitConfig.get(WeaponTraitConfig.TIERED_POWERS)||!WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION))return current;
        int desired=LegacyWeaponRules.earnedMajorSlots(legend.kills(),legend.bossKills(),WeaponTraitConfig.MYTHIC_KILLS.get(),
            WeaponTraitConfig.MYTHIC_BOSSES.get(),WeaponTraitConfig.GOD_KILLS.get(),WeaponTraitConfig.GOD_BOSSES.get());
        var next=current;
        while(LegacyWeaponRules.majorCount(next.traits())<desired){
            String power=LegacyWeaponRules.selectNext(legend.legendId(),LegacyWeaponRules.majorCount(next.traits())+1,next.traits(),
                WeaponTraitConfig.get(WeaponTraitConfig.EXPANDED_POWERS));
            if(!grantAdditionalMajor(weapon,power))break; // legacy full: do not delete anything
            next=active(weapon,holder);
            if(holder instanceof ServerPlayer player)player.sendSystemMessage(Component.literal(
                weapon.getHoverName().getString()+" has reached "+LegacyWeaponRules.tier(next.traits())+
                ": "+LegacyWeaponRules.displayName(power)).withStyle(ChatFormatting.GOLD));
        }
        return next;
    }

    /** Vanilla 1.21.1 excludes non-LivingEntity hitbox proxies from crits. Native dragon parts
     * forward the hit to a living parent. For Genocide weapons only, use the identical vanilla
     * full-charge/falling restrictions on that parent, then let other NeoForge crit listeners decide.
     */
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onDragonPartCritical(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isCriticalHit()
                || !majorEnabled() || !(event.getTarget() instanceof PartEntity<?> part)
                || !(part.getParent() instanceof LivingEntity parent) || !dragon(parent)) return;
        var traits=active(player.getMainHandItem(),player);
        if (traits==null || traits.level("genocide")==0&&traits.level("law_of_collapse")==0 || !eligibleEnemy(player,parent)) return;
        if (player.getAttackStrengthScale(.5f)>.9f && player.fallDistance>0f && !player.onGround()
                && !player.onClimbable() && !player.isInWater() && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isPassenger() && !player.isSprinting()) {
            event.setCriticalHit(true);
            if (event.getDamageMultiplier()==event.getVanillaMultiplier()) event.setDamageMultiplier(1.5f);
        }
    }

    /** Mark only the actual NeoForge critical attack, not a fall-distance guess nor a swept secondary target. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onCritical(CriticalHitEvent event) {
        LegendarySignaturePowers.critical(event);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        LAST_CRIT.remove();
        if (!majorEnabled() || chaining() || !event.isCriticalHit()) return;
        var stack = player.getMainHandItem();
        var legend = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        var traits = active(stack,player);
        if (legend == null || traits == null || traits.level("genocide")==0) return;
        Entity target = event.getTarget();
        if (target instanceof PartEntity<?> part) target = part.getParent();
        if (!(target instanceof LivingEntity living) || !eligibleEnemy(player,living)) return;
        LAST_CRIT.set(new CriticalProof(player.getUUID(),living.getUUID(),legend.legendId(),player.level().getGameTime()));
    }
    static boolean consumeCriticalKill(LivingEntity holder, LivingEntity victim, ItemStack weapon, DamageSource source) {
        if (!majorEnabled() || chaining()) return false;
        if (!directMelee(source,holder)) {
            var shotTraits=active(weapon,holder);
            return weaponOf(source,holder)==weapon&&shotTraits!=null&&shotTraits.level("genocide")>0
                &&eligibleEnemy(holder,victim)&&criticalShot(source,holder);
        }
        CriticalProof proof=LAST_CRIT.get();
        if (proof == null || !holder.getUUID().equals(proof.attacker()) || !victim.getUUID().equals(proof.victim())) return false;
        LAST_CRIT.remove();
        var legend=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=active(weapon,holder);
        return legend!=null&&traits!=null&&traits.level("genocide")>0
            &&legend.legendId().equals(proof.legendId())&&proof.tick()==holder.level().getGameTime()&&eligibleEnemy(holder,victim);
    }

    static void queueGenocide(ServerLevel level, LivingEntity holder, LivingDeathEvent death) {
        ItemStack weapon=weaponOf(death.getSource(),holder);
        var c=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if(c!=null&&c.awakened())PENDING_GENOCIDE.addLast(new PendingGenocide(level,holder,death,c.legendId(),WeaponLegendRegistry.token(weapon)));
    }
    @SubscribeEvent
    public static void onConfirmedKills(ServerTickEvent.Post event) {
        abortUnconfirmedEdgeTransactions();
        LegendarySignaturePowers.flush(event.getServer());
        LegendVfx.tick(event.getServer());
        while (!PENDING_GENOCIDE.isEmpty()) {
            PendingGenocide pending=PENDING_GENOCIDE.removeFirst();
            LivingEntity victim=pending.death().getEntity();
            // A subsequent death event listener can cancel or resurrect the primary target.
            if (!majorEnabled() || pending.level().getServer()!=event.getServer() || pending.death().isCanceled()
                    || victim.isAlive() || pending.holder().level()!=pending.level() || !WeaponLegendRegistry.get(pending.level()).current(pending.id(),pending.generation())) continue;
            executeGenocide(pending.level(),pending.holder(),victim);
        }
        pruneRangedProofs(event.getServer());
    }

    /** Generic kill follows normal entity death instead of damage scaling and carries no player attack source.
     * Chain descendants never recurse or inflate weapon kill milestones. No cooldown or partial-damage budget. */
    static void executeGenocide(ServerLevel level, LivingEntity holder, LivingEntity victim) {
        double radius=WeaponTraitConfig.GENOCIDE_RADIUS.get();
        String type=exactType(victim), variant=exactVariant(victim);
        var targets=level.getEntitiesOfClass(LivingEntity.class,victim.getBoundingBox().inflate(radius),
            e -> e.isAlive() && e!=victim
                 && LegacyWeaponRules.exactMatch(type,variant,exactType(e),exactVariant(e))
                 && LegacyWeaponRules.inRange(e.distanceToSqr(victim),radius) && eligibleEnemy(holder,e));
        int slain=0;
        var fallen=new ArrayList<net.minecraft.world.phys.Vec3>();
        CHAINING.set(true);
        try {
            for (LivingEntity target: targets) {
                if (!target.isAlive()) continue;
                var where=LegendVfx.middle(target);
                target.kill();
                if (!target.isAlive()) {
                    slain++;fallen.add(where);
                    level.sendParticles(ParticleTypes.SMOKE,target.getX(),target.getY()+target.getBbHeight()/2,target.getZ(),14,.4,.5,.4,.03);
                }
            }
        } finally { CHAINING.remove(); }
        LegendVfx.play(holder,victim,"genocide",LegendVfxCue.HIT,fallen);
        if (slain>0 && holder instanceof ServerPlayer player)
            player.displayClientMessage(Component.literal("Genocide: "+slain+" matching enemies slain").withStyle(ChatFormatting.DARK_RED),true);
    }

    private static void majorKillEffects(LivingEntity holder, LivingEntity victim, WeaponTraitsComponent before) {
        if (!majorEnabled() || !eligibleEnemy(holder,victim)) return;
        if (before.level("life_reaver")>0) {holder.heal(holder.getMaxHealth()*.4f);LegendVfx.play(holder,victim,"life_reaver",LegendVfxCue.HIT);}
        if (before.level("abyssal_feast")>0) {
            LegendVfx.play(holder,victim,"abyssal_feast",LegendVfxCue.HIT);
            double energy=TensuraBridge.getMagicules(victim).orElse(0);
            if (Double.isFinite(energy)&&energy>0) TensuraBridge.restoreMagicules(holder,Math.min(2500d,energy*.25));
        }
    }
    /** Refresh only short effects, never erase existing effects from potions/other mods. */
    private static void pulseEffect(LivingEntity holder, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance prior=holder.getEffect(effect);
        if (prior==null || prior.getAmplifier()<amplifier
            || prior.getAmplifier()==amplifier && prior.getDuration()<=5)
            holder.addEffect(new MobEffectInstance(effect,9,amplifier,false,false,true));
    }
    @SubscribeEvent
    public static void onHeldPower(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity holder)
                || holder.level().isClientSide || !holder.isAlive() || holder.tickCount%4!=0 || !majorEnabled()) return;
        var traits=active(holder.getMainHandItem(),holder);
        if (traits==null) return;
        if (traits.level("sovereign_vitality")>0) {
            pulseEffect(holder,MobEffects.DAMAGE_BOOST,9);
            pulseEffect(holder,MobEffects.REGENERATION,5);
        }
        LegendarySignaturePowers.held(holder,traits);
        LegendVfx.held(holder,traits);
        if (traits.level("skyfall")>0) {
            pulseEffect(holder,MobEffects.MOVEMENT_SPEED,3);
            pulseEffect(holder,MobEffects.DIG_SPEED,3);
            pulseEffect(holder,MobEffects.JUMP,1);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onTrueEdge(LivingIncomingDamageEvent event) {
        LivingEntity victim=event.getEntity();
        if (!majorEnabled() || victim.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity holder)) return;
        var traits=active(weaponOf(event.getSource(),holder),holder);
        if(traits==null)return;
        boolean sever=traits.level("absolute_severance")>0,shatter=traits.level("aegis_shatter")>0,
            edge=traits.level("true_edge")>0,spirit=traits.level("spirit_bane")>0&&LegendarySignaturePowers.spirit(victim);
        if(!(sever||shatter||edge||spirit)||!eligibleEnemy(holder,victim)||chaining())return;
        // Single real hit; no parallel damage or recursive event listener.
        if(edge||sever||spirit){
            event.addReductionModifier(DamageContainer.Reduction.ARMOR,(container,value)->0f);
            event.addReductionModifier(DamageContainer.Reduction.ENCHANTMENTS,(container,value)->0f);
            event.addReductionModifier(DamageContainer.Reduction.MOB_EFFECTS,(container,value)->0f);
        }
        if(sever||shatter)event.addReductionModifier(DamageContainer.Reduction.ABSORPTION,(container,value)->0f);
    }
    private static boolean namedAlly(LivingEntity attacker,LivingEntity target){
        // No scans when the native ownership API is unavailable; never cache an ally's actual
        // owner, target, position or alive state. Stop the spatial query after its first match.
        if (!(attacker.level() instanceof ServerLevel level) || !TensuraBridge.canCheckNativeNameOwner()) return false;
        UUID owner=attacker.getUUID();
        var match=new ArrayList<Mob>(1);
        level.getEntities(EntityTypeTest.forClass(Mob.class),attacker.getBoundingBox().inflate(10),
            m->m.isAlive()&&m!=attacker&&m!=target&&m.getTarget()==target
                &&m.distanceToSqr(attacker)<=100&&TensuraBridge.isNamedBy(m,owner),match,1);
        return !match.isEmpty();
    }
    /** Called before the legendary snapshot is persisted, so lost/recovered items retain exact new traits. */
    static void onLegendKill(LivingEntity holder,ItemStack weapon,WeaponLegendComponent legend,
                             LivingEntity victim,boolean awakening,boolean wasDirectMelee){
        if(!enabled()||holder.level().isClientSide||victim==null||victim instanceof Player||!legend.awakened()
            ||weapon.getCount()!=1||!wasDirectMelee)return;
        WeaponTraitsComponent before=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        var progress=awakening?before:progressTier(holder,weapon,legend,before);
        int reserve=majorEnabled()&&WeaponTraitConfig.get(WeaponTraitConfig.TIERED_POWERS)?3:0;
        Map<String,Integer> traits=WeaponTraitRules.advanceReserved(progress.traits(),legend.legendId(),legend.kills(),
            SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get(),awakening||progress.traits().isEmpty(),
            dragon(victim),boss(victim),WeaponTraitCompat.hostility(victim),WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION),reserve);
        int levels=traits.values().stream().mapToInt(Integer::intValue).sum();
        if(!traits.isEmpty())weapon.set(ModDataComponents.WEAPON_TRAITS.get(),
            new WeaponTraitsComponent(traits,progress.magicules(),Math.max(progress.capacity(),WeaponTraitRules.capacity(levels))));
        if (!awakening) majorKillEffects(holder,victim,before);
        int soul=before.level("soul_drinker");
        if(soul>0){
            double victimEnergy=TensuraBridge.getMagicules(victim).orElse(0);
            if(Double.isFinite(victimEnergy)&&victimEnergy>0)
                TensuraBridge.restoreMagicules(holder,Math.min(25d*soul,victimEnergy*.02*soul));
        }
        int speed=before.level("bloodrush");
        if(speed>0)holder.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60+20*speed,Math.min(2,(speed-1)/2)));
    }
    /**
     * At Pre all normal armor/effect reduction is done, but later Pre subscribers can
     * still cap damage and NeoForge applies absorption afterwards. Propose the same
     * charged multiplier here without spending. At the final absorption reduction
     * boundary escrow payment from the live balance, or remove the unpaid bonus.
     * Post finalizes only positive health damage; otherwise return the same escrow.
     */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event){
        LivingEntity victim=event.getEntity();
        if(!(victim.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var ledger=EDGE_LEDGER.get();
        ElementalEdgeSettlement.Frame<DamageContainer,LivingEntity,DamageSource,EdgeDebit> frame=null;
        if(ledger!=null){
            // A nested uncharged hit must also be paired with its own Post, even if a
            // foreign mod reused the exact same DamageSource object and victim.
            if(ledger.find(event.getContainer())!=null)return;
            frame=ledger.begin(event.getContainer(),victim,event.getSource(),event.getOriginalDamage());
        }
        if(!enabled()||!(event.getSource().getEntity() instanceof LivingEntity holder)
            ||weaponOf(event.getSource(),holder)!=holder.getMainHandItem()||holder==victim||holder.isAlliedTo(victim)
            ||!ElementalEdgeSettlement.finitePositive(event.getNewDamage()))return;
        ItemStack weapon=holder.getMainHandItem();WeaponTraitsComponent c=active(weapon,holder);if(c==null)return;
        boolean ally=c.level("oathbound")>0&&namedAlly(holder,victim);
        int elemental=c.level("elemental_edge");
        double cost=25d*elemental;
        double cap=WeaponTraitCompat.affixed(weapon)?Math.min(WeaponTraitConfig.AFFIX_CAP.get(),WeaponTraitConfig.DAMAGE_CAP.get()):WeaponTraitConfig.DAMAGE_CAP.get();
        boolean dragon=dragon(victim), boss=boss(victim);
        double hp=holder.getHealth()/Math.max(1f,holder.getMaxHealth());
        double freeBonus=WeaponTraitRules.damageBonus(c.traits(),dragon,boss,ally,hp,false,cap);
        double chargedBonus=WeaponTraitRules.damageBonus(c.traits(),dragon,boss,ally,hp,true,cap);
        float freeDamage=(float)Math.min(Float.MAX_VALUE,event.getNewDamage()*(1+freeBonus));
        float chargedDamage=(float)Math.min(Float.MAX_VALUE,event.getNewDamage()*(1+chargedBonus));
        if(elemental<=0||chargedDamage<=freeDamage||(!ElementalEdgeSettlement.canAfford(c.magicules(),cost)
                &&!ElementalEdgeSettlement.canAfford(TensuraBridge.getMagicules(holder).orElse(0),cost))){
            event.setNewDamage(freeDamage);return;
        }
        if(ledger==null){
            ledger=new ElementalEdgeSettlement.Ledger<>();
            EDGE_LEDGER.set(ledger);
            frame=ledger.begin(event.getContainer(),victim,event.getSource(),event.getOriginalDamage());
        }
        final var transaction=frame;
        final UUID legendId=weapon.get(ModDataComponents.WEAPON_LEGEND.get()).legendId();
        event.setNewDamage(chargedDamage);
        // Documented Pre is too late for armor/effect callbacks, but the exact
        // 21.1.211 actuallyHurt patch explicitly invokes ABSORPTION *after* Pre.
        event.getContainer().addModifier(DamageContainer.Reduction.ABSORPTION,(container,reduction)->{
            if(transaction.trySettle()){
                if(ElementalEdgeSettlement.mayReserve(container.getNewDamage(),reduction,freeDamage)){
                    EdgeDebit escrow=reserveEdge(holder,weapon,legendId,elemental,cost);
                    if(escrow!=null)transaction.reserve(escrow);
                }
            }
            if(transaction.hasPayment())return reduction;
            float unpaid=ElementalEdgeSettlement.unpaidDamage(container.getNewDamage(),freeDamage);
            container.setNewDamage(unpaid);
            return ElementalEdgeSettlement.unpaidAbsorption(reduction,unpaid);
        });
    }

    /** Escrow the exact currently usable pool at the last pre-health boundary, never stale Pre balance. */
    private static EdgeDebit reserveEdge(LivingEntity holder,ItemStack weapon,UUID legendId,int level,double cost){
        if(holder.getMainHandItem()!=weapon)return null;
        var l=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        var current=active(weapon,holder);
        if(l==null||!legendId.equals(l.legendId())||current==null||current.level("elemental_edge")!=level)return null;
        if(ElementalEdgeSettlement.canAfford(current.magicules(),cost)){
            weapon.set(ModDataComponents.WEAPON_TRAITS.get(),current.store(current.magicules()-cost));
            return new EdgeDebit(holder,weapon,legendId,cost,true);
        }
        if(TensuraBridge.spendMagicules(holder,cost))return new EdgeDebit(holder,weapon,legendId,cost,false);
        return null;
    }
    private static void refundEdge(EdgeDebit escrow){
        if(escrow.stored()){
            // The original item may have moved into an inventory/offhand; only its exact
            // still-valid legendary stack may receive the escrow, never a replacement item.
            ItemStack weapon=escrow.weapon();
            var l=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
            var current=active(weapon,escrow.holder());
            if(l!=null&&escrow.legendId().equals(l.legendId())&&current!=null){
                double amount=Math.min(escrow.cost(),Math.max(0,current.capacity()-current.magicules()));
                weapon.set(ModDataComponents.WEAPON_TRAITS.get(),current.store(current.magicules()+amount));
                if(amount<escrow.cost())TensuraHearthwrightMod.LOGGER.debug("[WeaponTraits] Edge refund bounded by live weapon capacity");
            }else TensuraHearthwrightMod.LOGGER.warn("[WeaponTraits] An external change removed the reserved weapon during its damage call; no refund to a different item");
        }else{
            double restored=TensuraBridge.restoreMagicules(escrow.holder(),escrow.cost());
            if(restored<escrow.cost())TensuraHearthwrightMod.LOGGER.debug("[WeaponTraits] Edge refund bounded by live native capacity");
        }
    }

    /** Post is immutable and reports actual health damage after all mitigation, even on a zero-damage hit. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onDamageSettled(LivingDamageEvent.Post event){
        if(!(event.getEntity().level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var ledger=EDGE_LEDGER.get();if(ledger==null)return;
        var frame=ledger.finish(event.getEntity(),event.getSource(),event.getOriginalDamage());
        if(frame==null)return; // Never settle an unrelated/reused damage event.
        var escrow=frame.takePayment();
        if(ledger.isEmpty())EDGE_LEDGER.remove();
        if(escrow!=null&&!ElementalEdgeSettlement.finitePositive(event.getNewDamage()))refundEdge(escrow);
        // Positive final damage commits the existing escrow once. A duplicate Post has no frame.
    }
    private static void abortUnconfirmedEdgeTransactions(){
        var ledger=EDGE_LEDGER.get();if(ledger==null)return;
        EDGE_LEDGER.remove();
        // Vanilla actual hurt always posts; an interrupted/foreign incomplete sequence
        // must not retain a reservation or an entity/stack reference across ticks.
        for(var escrow:ledger.abort())refundEdge(escrow);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onShield(LivingShieldBlockEvent event){
        LivingEntity defender=event.getEntity();
        if(!enabled()||defender.level().isClientSide||!event.getBlocked()
            ||!(event.getDamageSource().getEntity() instanceof LivingEntity holder)||!directMelee(event.getDamageSource(),holder)
            ||holder.isAlliedTo(defender)||event.getBlockedDamage()<=0)return;
        WeaponTraitsComponent c=active(holder.getMainHandItem(),holder);if(c==null)return;
        if(majorEnabled()&&c.level("aegis_shatter")>0&&!chaining()&&eligibleEnemy(holder,defender)){
            event.setBlocked(false);defender.stopUsingItem();return;
        }
        int guard=c.level("guard_breaker");
        if(guard>0&&event.getOriginalBlockedDamage()>=Math.max(4,12-guard*1.5)){
            if(defender instanceof Player player)player.disableShield();else defender.stopUsingItem();
        }
    }
    /** Explicit, reversible one-way infusion from the native magicule pool; no client claim of charge. */
    @SubscribeEvent
    public static void onInfuse(PlayerInteractEvent.RightClickItem event){
        if(!enabled()||!WeaponTraitConfig.get(WeaponTraitConfig.INFUSION)||event.getHand()!=InteractionHand.MAIN_HAND
            ||!(event.getEntity() instanceof ServerPlayer player)||!player.isShiftKeyDown()
            ||!player.getOffhandItem().isEmpty())return;
        ItemStack weapon=event.getItemStack();WeaponTraitsComponent c=active(weapon,player);
        if(c==null||c.level("elemental_edge")==0||player.getCooldowns().isOnCooldown(weapon.getItem()))return;
        double amount=WeaponTraitRules.chargeAmount(c.magicules(),c.capacity(),
            TensuraBridge.getMagicules(player).orElse(0),WeaponTraitConfig.TRANSFER.get());
        if(amount<=0||!TensuraBridge.spendMagicules(player,amount))return;
        weapon.set(ModDataComponents.WEAPON_TRAITS.get(),c.store(c.magicules()+amount));
        player.getCooldowns().addCooldown(weapon.getItem(),20);
        player.displayClientMessage(Component.literal("Infused "+(long)amount+" magicules into "+weapon.getHoverName().getString()),true);
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
    }
    static boolean isDirectMelee(DamageSource source,LivingEntity attacker){return directMelee(source,attacker);}
}
