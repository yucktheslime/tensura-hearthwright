package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.EventPriority;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module L: Named Weapon Legends & Unlosable Relics.
 * Tracks kills on custom-named weapons without stripping Apotheosis or vanilla enchants,
 * awakens them into Unbreakable Legends at threshold, preserves them ONLY on genuine item
 * destruction/despawn (never on chunk unload, dimension change, or pickup),
 * resurfaces strictly LOST relics on Tier-2 NPCs / returning Nemeses, and lets MCA villagers react.
 */
public final class WeaponLegendHandler {
    private static final Map<UUID, Long> RECENT_PICKUPS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> RECENT_EXPLODED_ITEMS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> VILLAGER_REACTION_COOLDOWN = new ConcurrentHashMap<>();
    private static int tickCounter = 0;
    // Item expiration can be extended by other subscribers. Do not expose a live/extended item as a LOST legend.
    private record PendingExpiry(ServerLevel level, ItemExpireEvent event, UUID legendId) {}
    private static final java.util.ArrayDeque<PendingExpiry> PENDING_EXPIRY=new java.util.ArrayDeque<>();

    private WeaponLegendHandler() {}
    private static boolean ordinary(ItemStack stack){
        var c=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        return c==null||!c.awakened()||dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(stack);
    }
    static boolean current(LivingEntity holder,ItemStack stack){
        if(ordinary(stack))return true;
        if(stack.getCount()!=1)return false;
        if(!(holder.level() instanceof ServerLevel level))return false;
        var reg=WeaponLegendRegistry.get(level);
        var id=stack.get(ModDataComponents.WEAPON_LEGEND.get()).legendId();
        return reg.current(stack)&&!priorPlayerHasCopy(level,reg,id,holder.getUUID());
    }
    static boolean stale(ServerLevel level,ItemStack stack){return !ordinary(stack)&&!WeaponLegendRegistry.get(level).current(stack);}
    private static boolean priorPlayerHasCopy(ServerLevel level,WeaponLegendRegistry reg,UUID id,UUID claimant){
        UUID previous=reg.custodian(id);
        if(previous==null||previous.equals(claimant))return false;
        ServerPlayer p=level.getServer().getPlayerList().getPlayer(previous);
        if(p==null)return false;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(sameCurrent(reg,inv.getItem(i),id))return true;
        return sameCurrent(reg,p.containerMenu.getCarried(),id);
    }
    /** Establish new custody only from an actual current item. Revoke inaccessible earlier copies,
     * but reject a newcomer if the previous online player still holds the live generation. */
    private static boolean bindCustody(ServerLevel level,WeaponLegendRegistry reg,LivingEntity holder,ItemStack stack,UUID id){
        var previous=reg.custodian(id);
        if(holder.getUUID().equals(previous))return true;
        var rec=reg.get(id).orElse(null);
        if(rec==null||ordinary(stack))return true;
        if(priorPlayerHasCopy(level,reg,id,holder.getUUID()))return false;
        var prior=stack.get(DataComponents.CUSTOM_DATA);
        UUID next=UUID.randomUUID();
        WeaponLegendRegistry.stamp(stack,next);
        var snapshot=NemesisHandler.TagHelper.saveStack(level,stack);
        if(snapshot.isPresent()&&reg.reissue(rec,snapshot.get(),next,holder.getUUID()))return true;
        if(prior==null)stack.remove(DataComponents.CUSTOM_DATA);else stack.set(DataComponents.CUSTOM_DATA,prior);
        return false;
    }
    /** Confirmed recall is explicit, never inferred from empty hand, ordinary storage or logout. */
    private static int commandRecall(CommandSourceStack src,String prefix,boolean confirm,boolean migration){
        if(!(src.getEntity() instanceof ServerPlayer p)||p.isSpectator()||!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get())return 0;
        if(migration&&!src.hasPermission(2))return 0;
        String key=prefix.replace("-","").toLowerCase(java.util.Locale.ROOT);
        if(key.length()<8||!key.matches("[0-9a-f]{8,32}")){src.sendFailure(Component.literal("Use at least eight hexadecimal characters of the legend UUID."));return 0;}
        var level=p.serverLevel();var reg=WeaponLegendRegistry.get(level);
        var matches=reg.getAll().stream().filter(r->r.legendId().toString().replace("-","").startsWith(key)).limit(2).toList();
        if(matches.size()!=1){src.sendFailure(Component.literal("No unique legend ID found."));return 0;}
        var r=matches.getFirst();var id=r.legendId();
        ItemStack restored=ItemStack.parseOptional(level.registryAccess(),r.itemSnapshot());
        var legend=restored.get(ModDataComponents.WEAPON_LEGEND.get());
        if(restored.getCount()!=1||legend==null||!legend.awakened()||!id.equals(legend.legendId())
            ||!reg.generation(id).equals(WeaponLegendRegistry.token(restored))){
            src.sendFailure(Component.literal("Recovery snapshot is not valid; nothing changed."));return 0;
        }
        UUID custody=reg.custodian(id);
        boolean legacy=LegendRecoveryPolicy.nameMatch(p.getGameProfile().getName(),r.ownerName(),legend.lastHolderName());
        if(migration&&custody!=null || !LegendRecoveryPolicy.mayRecall(custody,p.getUUID(),legacy,migration,r.state()==LegendState.HELD,
            WeaponLegendRegistry.ownerBoundBlade(r.itemSnapshot()))){
            src.sendFailure(Component.literal("Not authorized to recall this legend. LOST/NEMESIS and owner-bound blades follow their normal progression."));return 0;
        }
        var bag=p.getInventory();
        // Do not revoke an item the claimant is already carrying. Only inspect the actual local inventory and cursor.
        for(int i=0;i<bag.getContainerSize();i++)if(sameCurrent(reg,bag.getItem(i),id)){
            src.sendFailure(Component.literal("The current legend is already in your inventory."));return 0;
        }
        if(sameCurrent(reg,p.containerMenu.getCarried(),id)){src.sendFailure(Component.literal("The current legend is already on your cursor."));return 0;}
        // Only exact ID, only current online player carry slots, never their storage/contents on disk.
        // This refuses a recall if a real trade was observed before the recipient's first normal tick.
        for(ServerPlayer other:level.getServer().getPlayerList().getPlayers()){
            if(other==p)continue;
            var inv=other.getInventory();
            for(int i=0;i<inv.getContainerSize();i++)if(sameCurrent(reg,inv.getItem(i),id)){
                src.sendFailure(Component.literal("This generation is already carried by another online player; recall refused."));return 0;
            }
            if(sameCurrent(reg,other.containerMenu.getCarried(),id)){
                src.sendFailure(Component.literal("This generation is already carried by another online player; recall refused."));return 0;
            }
        }
        if(!confirm){src.sendSuccess(()->Component.literal("Recall "+restored.getHoverName().getString()+" ("+id+"). This will revoke every older copy, even in offline storage; it does not prove deletion. Run /hearthwright legend "+(migration?"recover_legacy ":"recover ")+id+" confirm"),false);return 1;}
        int slot=bag.getFreeSlot();
        if(slot<0){src.sendFailure(Component.literal("Make one empty inventory slot before recall."));return 0;}
        UUID next=UUID.randomUUID();
        WeaponLegendRegistry.stamp(restored,next);
        var snapshot=NemesisHandler.TagHelper.saveStack(level,restored);
        if(snapshot.isEmpty()||!reg.reissue(r,snapshot.get(),next,p.getUUID())){
            src.sendFailure(Component.literal("Recall could not be committed; original recovery record unchanged."));return 0;
        }
        bag.setItem(slot,restored);
        TensuraHearthwrightMod.LOGGER.info("[WeaponLegends] Confirmed recall {} by {} legacy migration={}",id,p.getUUID(),migration);
        src.sendSuccess(()->Component.literal("Recovered "+restored.getHoverName().getString()+" with its original legend ID, kills, components and traits. Older copies are revoked."),false);return 1;
    }
    private static boolean sameCurrent(WeaponLegendRegistry reg,ItemStack stack,UUID id){
        var c=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        return c!=null&&c.awakened()&&c.legendId().equals(id)&&reg.current(stack);
    }


    /**
     * Give eligible named ranged weapons a stable zero-kill identity BEFORE the game copies
     * them into an actual projectile. Failed use is harmless; no history, advancement or registry
     * record is fabricated. Native projectile provenance is still required at impact.
     */
    private static void prepareRangedOrigin(ServerPlayer player,ItemStack stack,boolean release){
        if(!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()||stack!=player.getMainHandItem()||stack.getCount()!=1
                ||!WeaponLegendComponent.isEligibleNamedWeapon(stack)
                ||!(LegendWeapons.shoots(stack)||stack.getItem() instanceof net.minecraft.world.item.TridentItem))return;
        var old=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if(old==null)stack.set(ModDataComponents.WEAPON_LEGEND.get(),WeaponLegendComponent.fresh(
            ReawakeningHandler.stripTitlePrefix(player.getDisplayName().getString())));
        else if(!old.awakened()&&old.legendId().equals(WeaponLegendComponent.ZERO_UUID))
            stack.set(ModDataComponents.WEAPON_LEGEND.get(),new WeaponLegendComponent(UUID.randomUUID(),old.kills(),old.bossKills(),
                false,old.legendTitle(),old.alignment(),old.originalOwnerName(),old.lastHolderName()));
        WeaponTraitHandler.noteRangedUse(player,stack,release);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onPrepareRanged(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event){
        if(!event.isCanceled()&&event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                &&event.getEntity() instanceof ServerPlayer player)prepareRangedOrigin(player,event.getItemStack(),false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onPrepareBowRelease(net.neoforged.neoforge.event.entity.player.ArrowLooseEvent event){
        if(!event.isCanceled()&&event.getEntity() instanceof ServerPlayer player)prepareRangedOrigin(player,event.getBow(),true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.isCanceled() || WeaponTraitHandler.chaining() || !SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;

        // Only the actual proven weapon gets the kill. Unknown damage (including spells and snowballs) never falls back to held equipment.
        ItemStack weapon = WeaponTraitHandler.weaponOf(event.getSource(),attacker);
        if(weapon.isEmpty())return;
        if(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(weapon)
                && (!(attacker instanceof ServerPlayer owner)||!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.activeOwnerBlade(weapon,owner)))return;
        if (weapon.getCount()!=1 || !WeaponLegendComponent.isEligibleNamedWeapon(weapon)) return;

        LivingEntity victim = event.getEntity();
        boolean isBoss = WeaponTraitHandler.boss(victim) || victim.getMaxHealth() >= 100.0f;
        boolean killedInnocent = McaBridge.isMcaVillager(victim);
        boolean crit=WeaponTraitHandler.consumeCriticalKill(attacker, victim, weapon, event.getSource());
        LegendarySignaturePowers.queueKill(level,attacker,weapon,event);
        recordWeaponKill(level, attacker, weapon, isBoss, killedInnocent, victim, true);
        if (crit) WeaponTraitHandler.queueGenocide(level,attacker,event);
    }

    public static WeaponLegendComponent recordWeaponKill(
        ServerLevel level,
        LivingEntity holder,
        ItemStack weapon,
        boolean isBoss,
        boolean killedInnocent
    ) {
        return recordWeaponKill(level,holder,weapon,isBoss,killedInnocent,null,false);
    }

    private static WeaponLegendComponent recordWeaponKill(ServerLevel level,LivingEntity holder,ItemStack weapon,
        boolean isBoss,boolean killedInnocent,LivingEntity victim,boolean directMelee) {
        String holderName = ReawakeningHandler.stripTitlePrefix(holder.getDisplayName().getString());
        WeaponLegendComponent current = weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if(!WeaponLegendRegistry.get(level).current(weapon))return current;
        if (current == null) {
            current = WeaponLegendComponent.fresh(holderName);
        }

        WeaponLegendComponent updated = current.recordKill(isBoss, holderName, killedInnocent);
        int threshold = SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get();
        boolean justAwakened = false;

        boolean rareBossAwakening = !updated.awakened() && victim != null && directMelee
            && WeaponTraitHandler.boss(victim) && WeaponTraitHandler.eligibleEnemy(holder,victim)
            && level.random.nextDouble() < WeaponTraitConfig.BOSS_AWAKEN_CHANCE.get();
        if (!updated.awakened() && (updated.kills() >= threshold || rareBossAwakening)) {
            // Authentically preserve the identity of the threshold-crossing victim in the permanent title.
            updated=awakenWeapon(level,holder,weapon,updated,victim,false,"");
            justAwakened=true;
        } else {
            weapon.set(ModDataComponents.WEAPON_LEGEND.get(),updated);
        }
        WeaponTraitHandler.onLegendKill(holder,weapon,updated,victim,justAwakened,directMelee);
        if(updated.awakened()) persistLegend(level,holder,weapon,updated);
        if(holder instanceof ServerPlayer owner&&dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(weapon))
            dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.checkpoint(owner,weapon);
        if(justAwakened) announceAwakening(level,holder,weapon,updated);
        return updated;
    }

    private static WeaponLegendComponent awakenWeapon(ServerLevel level, LivingEntity holder, ItemStack weapon,
            WeaponLegendComponent current, LivingEntity victim, boolean admin, String requestedPower) {
        if(current.legendId().equals(WeaponLegendComponent.ZERO_UUID))
            current=new WeaponLegendComponent(UUID.randomUUID(),current.kills(),current.bossKills(),current.awakened(),
                current.legendTitle(),current.alignment(),current.originalOwnerName(),current.lastHolderName());
        var existing=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        String power=LegacyWeaponRules.existingMajor(existing.traits());
        // Automatic powers obey the ordinary trait-progression toggle; explicit OP selection is a test override.
        if (power.isEmpty() && WeaponTraitHandler.majorEnabled()
            && (WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION) || admin && !requestedPower.isEmpty())) {
            String selected=requestedPower.isEmpty()?LegacyWeaponRules.select(current.legendId(),WeaponTraitConfig.get(WeaponTraitConfig.EXPANDED_POWERS)):requestedPower;
            if (WeaponTraitHandler.grantMajor(holder,weapon,current,selected)) power=selected;
        }
        // Exact Claude lore vocabulary; the victim contributes only the inscription, never the weighted roll.
        String type=victim==null?"":WeaponTraitHandler.exactType(victim);
        String variant=victim==null?"":WeaponTraitHandler.exactVariant(victim);
        String personal=victim!=null&&(victim instanceof net.minecraft.world.entity.player.Player||WeaponTraitHandler.dragon(victim))
            &&victim.hasCustomName()?victim.getCustomName().getString():"";
        if(personal.length()>64)personal=personal.substring(0,64);
        String title=LegendTitles.of(current.legendId(),type,variant,WeaponTraitHandler.legacyVictimName(victim),personal,power,current.alignment(),admin);
        WeaponLegendComponent awakened=current.awaken(title);
        // Modify only Hearthwright's own legend/traits and the vanilla unbreakable marker.
        if (!weapon.has(DataComponents.UNBREAKABLE)) weapon.set(DataComponents.UNBREAKABLE,new Unbreakable(true));
        weapon.set(ModDataComponents.WEAPON_LEGEND.get(),awakened);
        return awakened;
    }

    private static void announceAwakening(ServerLevel level,LivingEntity holder,ItemStack weapon,WeaponLegendComponent awakened) {
        level.sendParticles(ParticleTypes.END_ROD, holder.getX(), holder.getY() + 1.2, holder.getZ(), 32, 0.6, 0.8, 0.6, 0.08);
        level.playSound(null, holder.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
        if (holder instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.literal(weapon.getHoverName().getString()+" has awakened as an Unbreakable Legend ("+awakened.legendTitle()+")!")
                .withStyle(ChatFormatting.GOLD,ChatFormatting.BOLD));
        }
        TensuraHearthwrightMod.LOGGER.debug("[WeaponLegends] Awakened {} ({}) at {} real kills",weapon.getHoverName().getString(),awakened.legendId(),awakened.kills());
    }

    static boolean persistLegend(ServerLevel level, LivingEntity holder, ItemStack weapon, WeaponLegendComponent legend) {
        var registry=WeaponLegendRegistry.get(level);
        if(weapon.getCount()!=1||!registry.current(weapon)||!bindCustody(level,registry,holder,weapon,legend.legendId()))return false;
        boolean heldByNemesis = !(holder instanceof ServerPlayer) && holder.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed();
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, weapon);
        if (snap.isEmpty()) {
            // Never replace a prior intact recovery record with an empty, failed serialization.
            TensuraHearthwrightMod.LOGGER.warn("[WeaponLegends] Could not serialize active legend {}; kept existing registry record",legend.legendId());
            return false;
        }
        registry.upsert(new WeaponLegendRegistry.LegendRecord(
            legend.legendId(),snap.get(),legend.kills(),legend.legendTitle(),legend.alignment(),legend.originalOwnerName(),
            heldByNemesis?LegendState.NEMESIS:LegendState.HELD,0L));
        if(!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(weapon))
            registry.observeCustody(legend.legendId(),holder.getUUID());
        return true;
    }

    /** Keep a dismissed/summoned owner-bound relic in its original registry identity. */
    public static void reserveOwnerBlade(ServerPlayer owner,ItemStack blade) {
        if (!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(blade)) return;
        var legend=blade.get(ModDataComponents.WEAPON_LEGEND.get());
        if(legend!=null&&legend.awakened())persistLegend(owner.serverLevel(),owner,blade,legend);
    }

    private static boolean eligibleHeldWeapon(ServerPlayer player,ItemStack weapon) {
        if (weapon == null || weapon.getCount()!=1 || !WeaponLegendComponent.isEligibleNamedWeapon(weapon) || !current(player,weapon)) return false;
        if (dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(weapon))
            return dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.activeOwnerBlade(weapon,player);
        return true;
    }
    private static void checkpointSummon(ServerPlayer player,ItemStack weapon) {
        if (dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(weapon))
            dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.checkpoint(player,weapon);
    }

    /** Registered by the already registered WeaponLegendHandler, so no shared dragon/MCA command file edits are needed. */
    @SubscribeEvent
    public static void registerLegendAwaken(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hearthwright")
            .then(Commands.literal("legend")
                .then(Commands.literal("awaken").requires(src->src.hasPermission(2))
                    .executes(ctx->commandAwaken(ctx.getSource(),""))
                    .then(Commands.argument("power",StringArgumentType.word())
                        .suggests((ctx,builder)->SharedSuggestionProvider.suggest(LegacyWeaponRules.MAJOR_IDS,builder))
                        .executes(ctx->commandAwaken(ctx.getSource(),StringArgumentType.getString(ctx,"power")))))
                .then(Commands.literal("ascend").requires(src->src.hasPermission(2))
                    .executes(ctx->commandAscend(ctx.getSource(),""))
                    .then(Commands.argument("power",StringArgumentType.word())
                        .suggests((ctx,builder)->SharedSuggestionProvider.suggest(LegacyWeaponRules.MAJOR_IDS,builder))
                        .executes(ctx->commandAscend(ctx.getSource(),StringArgumentType.getString(ctx,"power")))))
                .then(Commands.literal("vfx").requires(src->src.hasPermission(2))
                    .then(Commands.argument("power",StringArgumentType.word())
                        .suggests((ctx,builder)->SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                            java.util.stream.Stream.of("all","stop"),LegacyWeaponRules.MAJOR_IDS.stream()),builder))
                        .executes(ctx->commandVfx(ctx.getSource(),StringArgumentType.getString(ctx,"power")))))
                .then(Commands.literal("recover").then(Commands.argument("id",StringArgumentType.word())
                    .executes(ctx->commandRecall(ctx.getSource(),StringArgumentType.getString(ctx,"id"),false,false))
                    .then(Commands.literal("confirm").executes(ctx->commandRecall(ctx.getSource(),StringArgumentType.getString(ctx,"id"),true,false)))))
                .then(Commands.literal("recover_legacy").requires(src->src.hasPermission(2)).then(Commands.argument("id",StringArgumentType.word())
                    .executes(ctx->commandRecall(ctx.getSource(),StringArgumentType.getString(ctx,"id"),false,true))
                    .then(Commands.literal("confirm").executes(ctx->commandRecall(ctx.getSource(),StringArgumentType.getString(ctx,"id"),true,true)))))
                .then(Commands.literal("forge")
                    .executes(ctx->commandForge(ctx.getSource(),false))
                    .then(Commands.literal("confirm").executes(ctx->commandForge(ctx.getSource(),true))))));
    }

    /** Only draws the effect in front of the player. No weapon, target or damage involved. */
    private static int commandVfx(CommandSourceStack source,String power){
        if(!(source.getEntity() instanceof ServerPlayer player)){source.sendFailure(Component.literal("Use this as a player."));return 0;}
        if(!LegendVfx.enabled()){source.sendFailure(Component.literal("legendaryPowerEffects is turned off in the config."));return 0;}
        int shown=LegendVfx.show(player,power);
        if(shown==0)source.sendFailure(Component.literal(power.equals("stop")?"No effect show is running.":"Unknown power: "+power));
        else if(!power.equals("stop"))source.sendSuccess(()->Component.literal(shown==1?"Showing "+LegacyWeaponRules.displayName(power)
            :"Showing all "+shown+" powers. Stop with /hearthwright legend vfx stop"),false);
        return shown;
    }

    /** Player-initiated gamble. Preview is free, every valid confirmed attempt spends only native magicules. */
    private static int commandForge(CommandSourceStack source, boolean confirm) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            source.sendFailure(Component.literal("Forge as a player holding a single named weapon.")); return 0;
        }
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get() || !WeaponTraitConfig.get(WeaponTraitConfig.FORGE_ENABLED)
                || !WeaponTraitHandler.majorEnabled() || !WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION)) {
            source.sendFailure(Component.literal("Legendary magicule forging or trait progression is disabled.")); return 0;
        }
        double cost=WeaponTraitConfig.FORGE_COST.get(), chance=WeaponTraitConfig.FORGE_CHANCE.get();
        double available=TensuraBridge.getMagicules(player).orElse(-1d);
        if (!confirm) {
            source.sendSuccess(()->Component.literal("Forge gamble: costs "+(long)cost+" native magicules per attempt; "
                +(chance*100d)+"% awakening chance. Current magicules: "+(available<0?"unavailable":Long.toString((long)available))
                +". Hold one named unawakened weapon and run /hearthwright legend forge confirm. Failures consume the cost."),false);
            return 1;
        }
        ItemStack weapon=player.getMainHandItem();
        if (!eligibleHeldWeapon(player,weapon)) {
            source.sendFailure(Component.literal("Hold one eligible custom-named weapon.")); return 0;
        }
        WeaponLegendComponent current=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if(current!=null && current.awakened()) {
            source.sendFailure(Component.literal("This legend is already awakened; forging cannot reroll it.")); return 0;
        }
        var existing=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        if(existing.traits().size()>=WeaponTraitsComponent.MAX_TRAITS
                &&LegacyWeaponRules.existingMajor(existing.traits()).isEmpty()) {
            source.sendFailure(Component.literal("This weapon has no available major-power slot; no magicules consumed."));return 0;
        }
        // Validate exact original serialization before the irreversible in-game cost.
        ServerLevel level=player.serverLevel();
        if(NemesisHandler.TagHelper.saveStack(level,weapon).isEmpty()) {
            source.sendFailure(Component.literal("Weapon cannot be serialized; no magicules consumed.")); return 0;
        }
        if (!Double.isFinite(available) || available<cost || !TensuraBridge.spendMagicules(player,cost)) {
            source.sendFailure(Component.literal("Not enough native Tensura magicules (requires "+(long)cost+"), or native API unavailable.")); return 0;
        }
        double after=TensuraBridge.getMagicules(player).orElse(Double.NaN);
        double debited=available-after;
        // A reflective setter reporting success is not proof of a real native sacrifice.
        // Confirm it synchronously before any random reward; refund only observed partial debit.
        double tolerance=Math.min(cost*.001d,Math.max(1e-6,Math.ulp(available)*4d));
        if(!Double.isFinite(debited)||debited<=0||Math.abs(debited-cost)>tolerance){
            if(Double.isFinite(debited)&&debited>0)TensuraBridge.restoreMagicules(player,debited);
            source.sendFailure(Component.literal("Native magicule debit could not be verified; no weapon awakened."));
            return 0;
        }
        if (level.random.nextDouble()>=chance) {
            source.sendFailure(Component.literal("The forge failed. "+(long)cost+" native magicules sacrificed; your weapon and kill history remain intact."));
            return 0;
        }
        if(current==null)current=WeaponLegendComponent.fresh(ReawakeningHandler.stripTitlePrefix(player.getDisplayName().getString()));
        ItemStack candidate=weapon.copy();
        // Forge has no imaginary final victim or administrative decree.
        var result=awakenWeapon(level,player,candidate,current,null,false,"");
        if(!persistLegend(level,player,candidate,result)) {
            TensuraBridge.restoreMagicules(player,cost);
            source.sendFailure(Component.literal("Recovery snapshot failed; no weapon changed; native cost refunded within capacity."));
            return 0;
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,candidate);
        checkpointSummon(player,candidate);
        announceAwakening(level,player,candidate,result);
        source.sendSuccess(()->Component.literal("Forge succeeded; "+(long)cost+" native magicules sacrificed. Real kills: "+result.kills()),false);
        return 1;
    }

    /** Operator fixture for a real additional major slot. Never fabricates history, deletes an old trait, or changes title/UUID. */
    private static int commandAscend(CommandSourceStack source,String requested){
        if(!source.hasPermission(2)||!(source.getEntity() instanceof ServerPlayer player)||!WeaponTraitHandler.majorEnabled()
                ||!WeaponTraitConfig.get(WeaponTraitConfig.TIERED_POWERS)){
            source.sendFailure(Component.literal("Use this OP-only tier test with legendary tiers enabled."));return 0;
        }
        ItemStack held=player.getMainHandItem();
        var legend=held.get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=WeaponTraitHandler.active(held,player);
        if(!eligibleHeldWeapon(player,held)||legend==null||traits==null){
            source.sendFailure(Component.literal("Hold a single awakened legendary weapon."));return 0;
        }
        String power=requested.isEmpty()?LegacyWeaponRules.selectNext(legend.legendId(),LegacyWeaponRules.majorCount(traits.traits())+1,
            traits.traits(),WeaponTraitConfig.get(WeaponTraitConfig.EXPANDED_POWERS)):requested;
        if(!LegacyWeaponRules.canGrant(traits.traits(),power)){
            source.sendFailure(Component.literal("No free compatible major slot; existing traits and identity remain intact."));return 0;
        }
        ItemStack candidate=held.copy();
        if(!WeaponTraitHandler.grantAdditionalMajor(candidate,power)||!persistLegend(player.serverLevel(),player,candidate,legend)){
            source.sendFailure(Component.literal("Could not save the new tier. Existing weapon unchanged."));return 0;
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,candidate);
        checkpointSummon(player,candidate);
        var updated=candidate.get(ModDataComponents.WEAPON_TRAITS.get());
        source.sendSuccess(()->Component.literal("Added "+LegacyWeaponRules.displayName(power)+". "+LegacyWeaponRules.tier(updated.traits())
            +" tier; real kills/bosses "+legend.kills()+"/"+legend.bossKills()+". Original title and UUID preserved."),true);
        return 1;
    }

    private static int commandAwaken(CommandSourceStack source,String power) {
        if(!source.hasPermission(2) || !(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Use this OP-only command as a player holding your named weapon."));
            return 0;
        }
        if(!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) {
            source.sendFailure(Component.literal("Weapon Legends is disabled in the server config."));
            return 0;
        }
        ItemStack weapon=player.getMainHandItem();
        if(!eligibleHeldWeapon(player,weapon)) {
            source.sendFailure(Component.literal("Hold one eligible custom-named weapon in your main hand."));
            return 0;
        }
        if(!power.isEmpty() && (!LegacyWeaponRules.isMajor(power)||!WeaponTraitHandler.majorEnabled())) {
            source.sendFailure(Component.literal("Unknown major power, or the major-power module is disabled."));
            return 0;
        }
        WeaponLegendComponent current=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if(current!=null&&current.awakened()) {
            source.sendFailure(Component.literal("This weapon is already awakened; its original legacy remains intact."));
            return 0;
        }
        var existing=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        if(!power.isEmpty() && (!LegacyWeaponRules.existingMajor(existing.traits()).isEmpty()
            || existing.traits().size()>=WeaponTraitsComponent.MAX_TRAITS)) {
            source.sendFailure(Component.literal("This weapon already contains a major power or all trait slots are occupied."));
            return 0;
        }
        if(current==null) current=WeaponLegendComponent.fresh(ReawakeningHandler.stripTitlePrefix(player.getDisplayName().getString()));
        // Ensure the exact original stack, including other mods' components, is serializable before mutating it.
        if(NemesisHandler.TagHelper.saveStack(player.serverLevel(),weapon).isEmpty()) {
            source.sendFailure(Component.literal("This item could not be serialized; no awakening was performed."));
            return 0;
        }
        // Explicit test awakening never modifies any real kill counters or invents a threshold-crossing victim.
        ItemStack candidate=weapon.copy();
        var result=awakenWeapon(player.serverLevel(),player,candidate,current,null,true,power);
        if(!persistLegend(player.serverLevel(),player,candidate,result)) {
            source.sendFailure(Component.literal("The recovery snapshot could not be saved; your original weapon was not changed."));
            return 0;
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,candidate);
        checkpointSummon(player,candidate);
        announceAwakening(player.serverLevel(),player,candidate,result);
        source.sendSuccess(()->Component.literal("Awakened held weapon. Real kill count: "+result.kills()+". Legacy: "+result.legendTitle()),true);
        return 1;
    }

    @SubscribeEvent
    public static void onItemPickupPost(ItemEntityPickupEvent.Post event) {
        if (!(event.getItemEntity().level() instanceof ServerLevel level)) return;
        ItemStack stack = event.getOriginalStack();
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp != null && comp.awakened() && WeaponLegendRegistry.get(level).current(stack)) {
            long now = level.getServer().overworld().getGameTime();
            RECENT_PICKUPS.put(comp.legendId(), now);
            WeaponLegendRegistry.get(level).markHeld(comp.legendId());
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        long now = level.getServer().overworld().getGameTime();
        for (Entity e : event.getAffectedEntities()) {
            if (e instanceof ItemEntity ie) {
                WeaponLegendComponent comp = ie.getItem().get(ModDataComponents.WEAPON_LEGEND.get());
                if (comp != null && comp.awakened()) {
                    RECENT_EXPLODED_ITEMS.put(ie.getUUID(), now);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemExpire(ItemExpireEvent event) {
        ItemEntity ie = event.getEntity();
        if (!(ie.level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        var comp=ie.getItem().get(ModDataComponents.WEAPON_LEGEND.get());
        if(comp!=null&&comp.awakened())PENDING_EXPIRY.addLast(new PendingExpiry(level,event,comp.legendId()));
    }

    private static void settleExpirations(MinecraftServer server){
        while(!PENDING_EXPIRY.isEmpty()){
            var pending=PENDING_EXPIRY.removeFirst();
            var entity=pending.event().getEntity();
            if(pending.level().getServer()!=server || (pending.event().getExtraLife()>0 && entity.getAge()<entity.lifespan) || !entity.isRemoved()
                    || entity.getRemovalReason()!=Entity.RemovalReason.DISCARDED)continue;
            var stack=entity.getItem();
            var comp=stack.get(ModDataComponents.WEAPON_LEGEND.get());
            if(stack.isEmpty()||comp==null||!comp.awakened()||!pending.legendId().equals(comp.legendId()))continue;
            long now=server.overworld().getGameTime();
            Long picked=RECENT_PICKUPS.get(comp.legendId());
            if(picked!=null&&now-picked<=5L)continue;
            markLostIfAwakened(pending.level(),stack);
        }
    }

    /**
     * Pure classifier deciding whether an ItemEntity leaving a level represents genuine destruction
     * (lava/fire/cactus/void/explosion/KILLED) rather than chunk unload, dimension change, pickup, or merge.
     */
    public static boolean isGenuineItemDestruction(
        Entity.RemovalReason reason,
        boolean inLavaOrFire,
        boolean belowWorld,
        boolean inCactus,
        boolean inExplosion,
        boolean recentlyPickedUp,
        boolean stackEmpty
    ) {
        if (reason == null) return false;
        if (reason == Entity.RemovalReason.UNLOADED_TO_CHUNK
            || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER
            || reason == Entity.RemovalReason.CHANGED_DIMENSION) {
            return false;
        }
        if (recentlyPickedUp || stackEmpty) return false;
        if (reason == Entity.RemovalReason.KILLED) return true;
        if (reason == Entity.RemovalReason.DISCARDED) {
            return inLavaOrFire || belowWorld || inCactus || inExplosion;
        }
        return false;
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ItemEntity ie)) return;

        Entity.RemovalReason reason = ie.getRemovalReason();
        ItemStack stack = ie.getItem();
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return;

        long now = level.getServer().overworld().getGameTime();
        Long pickedTick = RECENT_PICKUPS.get(comp.legendId());
        boolean recentlyPickedUp = pickedTick != null && (now - pickedTick) <= 5L;

        Long explodedTick = RECENT_EXPLODED_ITEMS.remove(ie.getUUID());
        boolean inExplosion = explodedTick != null && (now - explodedTick) <= 5L;

        boolean inLavaOrFire = ie.isOnFire() || ie.isInLava();
        boolean belowWorld = ie.getY() < level.getMinBuildHeight() - 16;
        boolean inCactus = isTouchingCactus(level, ie);

        if (!isGenuineItemDestruction(reason, inLavaOrFire, belowWorld, inCactus, inExplosion, recentlyPickedUp, stack.isEmpty())) {
            return;
        }

        markLostIfAwakened(level, stack);
    }

    private static boolean isTouchingCactus(ServerLevel level, ItemEntity ie) {
        BlockPos pos = ie.blockPosition();
        if (level.getBlockState(pos).is(Blocks.CACTUS)) return true;
        for (BlockPos adj : new BlockPos[]{pos.north(), pos.south(), pos.east(), pos.west(), pos.below()}) {
            if (level.getBlockState(adj).is(Blocks.CACTUS)) return true;
        }
        return false;
    }

    public static boolean markLostIfAwakened(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty() || dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(stack)) return false;
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return false;

        long now = level.getServer().overworld().getGameTime();
        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        if(!reg.current(stack)||priorPlayerHasCopy(level,reg,comp.legendId(),LegendRecoveryPolicy.LEGACY))return false;
        // Resurface the actual final stack, including spent/stored magicules and any latest native affixes.
        // Never revive an older snapshot when serialization fails.
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, stack);
        if (snap.isEmpty()) return false;
        reg.upsert(new WeaponLegendRegistry.LegendRecord(
            comp.legendId(), snap.get(), comp.kills(), comp.legendTitle(), comp.alignment(), comp.originalOwnerName(), LegendState.LOST, now
        ));
        return true;
    }

    public static boolean markNemesisIfAwakened(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty() || dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(stack)) return false;
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return false;

        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        if(!reg.current(stack))return false;
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, stack);
        if (snap.isEmpty()) return false;
        reg.upsert(new WeaponLegendRegistry.LegendRecord(
            comp.legendId(), snap.get(), comp.kills(), comp.legendTitle(), comp.alignment(), comp.originalOwnerName(), LegendState.NEMESIS, 0L
        ));
        return true;
    }

    /**
     * Attempts to resurface a strictly LOST Legendary Weapon onto a Tier-2 Reawakened NPC or returning Nemesis.
     * Refuses to resurface any legend whose state is HELD or NEMESIS.
     */
    public static Optional<WeaponLegendRegistry.LegendRecord> tryResurfaceOnNpc(ServerLevel level, LivingEntity npc, boolean force) {
        if (level == null || npc == null || !SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return Optional.empty();
        if (!force && npc.getRandom().nextDouble() > SuperPatchConfig.WEAPON_LEGENDS_RESURFACE_CHANCE.get()) {
            return Optional.empty();
        }
        boolean isNemesis = npc.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed();
        LegendState targetState = isNemesis ? LegendState.NEMESIS : LegendState.HELD;

        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        Optional<WeaponLegendRegistry.LegendRecord> claimed = reg.claimNextLost(targetState);
        if (claimed.isEmpty()) return Optional.empty();

        WeaponLegendRegistry.LegendRecord rec = claimed.get();
        ItemStack stack = ItemStack.parseOptional(level.registryAccess(), rec.itemSnapshot());
        var storedLegend=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (stack.isEmpty() || storedLegend==null || !storedLegend.awakened() || !storedLegend.legendId().equals(rec.legendId())) {
            reg.markLost(rec.legendId(), level.getServer().overworld().getGameTime());
            return Optional.empty();
        }

        // Rotate the canonical lease at every actual resurfacing; old physical copies may have survived in inaccessible storage.
        if(!reg.generation(rec.legendId()).equals(WeaponLegendRegistry.token(stack))){
            reg.markLost(rec.legendId(),level.getServer().overworld().getGameTime());return Optional.empty();
        }
        WeaponLegendRegistry.stamp(stack,UUID.randomUUID());
        var snapshot=NemesisHandler.TagHelper.saveStack(level,stack);
        if(snapshot.isEmpty()||!reg.reissue(rec,snapshot.get(),WeaponLegendRegistry.token(stack),npc.getUUID())){
            reg.markLost(rec.legendId(),level.getServer().overworld().getGameTime());return Optional.empty();
        }
        npc.setItemSlot(EquipmentSlot.MAINHAND, stack);
        String npcName = ReawakeningHandler.stripTitlePrefix(npc.getDisplayName().getString());
        String wName = stack.getHoverName().getString();

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(npc) <= 48.0 * 48.0) {
                player.sendSystemMessage(Component.literal("The lost Legend " + wName + " has resurfaced in the hands of " + npcName + "!")
                    .withStyle(ChatFormatting.GOLD));
            }
        }
        return claimed;
    }

    @SubscribeEvent
    public static void onRareLegendCarrier(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.Mob mob)
                || !(mob instanceof net.minecraft.world.entity.monster.Enemy)
                || !(mob.level() instanceof ServerLevel level) || !mob.isAlive() || mob.tickCount>2
                || !SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()
                || !WeaponTraitConfig.get(WeaponTraitConfig.LOST_ENEMY_ENABLED)
                || !mob.getMainHandItem().isEmpty() || McaBridge.isMcaVillager(mob)
                || mob instanceof net.minecraft.world.entity.TamableAnimal
                || WeaponTraitHandler.dragon(mob)) return;
        var data=mob.getPersistentData();
        if(data.getBoolean("hearthwright_lost_carrier_checked"))return;
        data.putBoolean("hearthwright_lost_carrier_checked",true);
        if(mob.getRandom().nextDouble()>=WeaponTraitConfig.LOST_ENEMY_CHANCE.get())return;
        // Already spawned on the authoritative server, and no occupied hand to overwrite.
        tryResurfaceOnNpc(level,mob,true).ifPresent(rec->mob.setDropChance(EquipmentSlot.MAINHAND,2f));
    }

    /** Guard actual player use before vanilla applies ordinary weapon attributes. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onStaleAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&(!current(p,p.getMainHandItem())||!current(p,p.getOffhandItem())))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onStaleUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event){
        if(event.getEntity() instanceof ServerPlayer p&&!current(p,event.getItemStack()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onStaleDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel level)||!(event.getSource().getEntity() instanceof LivingEntity a))return;
        ItemStack actual=event.getSource().getWeaponItem();
        if(WeaponTraitHandler.isDirectMelee(event.getSource(),a)){
            actual=a.getMainHandItem();
            if(!current(a,a.getOffhandItem())){event.setCanceled(true);return;}
        }
        if(actual!=null&&!current(a,actual))event.setCanceled(true);
    }
    /** Bounded observation of real, present stacks. No container/chunk/world scans; revoke only a proven old generation. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onObservedLegend(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event){
        if(!(event.getEntity().level() instanceof ServerLevel level))return;
        if(event.getEntity() instanceof ItemEntity item){
            if(stale(level,item.getItem()))item.discard();
            return;
        }
        if(!(event.getEntity() instanceof LivingEntity holder)||!holder.isAlive())return;
        if(holder instanceof ServerPlayer p){
            var bag=p.getInventory();java.util.Set<UUID> seen=null;
            for(int n=0;n<bag.getContainerSize();n++){
                int i=(n+bag.selected)%bag.getContainerSize();
                ItemStack stack=bag.getItem(i);if(ordinary(stack))continue;
                if(seen==null)seen=new java.util.HashSet<>();
                var id=stack.get(ModDataComponents.WEAPON_LEGEND.get()).legendId();
                if(!current(p,stack)||!seen.add(id))bag.setItem(i,ItemStack.EMPTY);
                else observeIfDue(level,p,stack);
            }
            ItemStack cursor=p.containerMenu.getCarried();
            if(!ordinary(cursor)){
                var id=cursor.get(ModDataComponents.WEAPON_LEGEND.get()).legendId();
                if(!current(p,cursor)||seen!=null&&seen.contains(id))p.containerMenu.setCarried(ItemStack.EMPTY);
                else observeIfDue(level,p,cursor);
            }
        }else{
            ItemStack main=holder.getMainHandItem();
            if(!ordinary(main)){
                if(!current(holder,main))holder.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                else observeIfDue(level,holder,main);
            }
            ItemStack off=holder.getOffhandItem();
            if(!ordinary(off)){
                var id=off.get(ModDataComponents.WEAPON_LEGEND.get()).legendId();
                if(!current(holder,off)||!ordinary(main)&&sameCurrent(WeaponLegendRegistry.get(level),main,id))
                    holder.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
                else observeIfDue(level,holder,off);
            }
        }
    }
    private static void observeIfDue(ServerLevel level,LivingEntity holder,ItemStack stack){
        var c=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        var reg=WeaponLegendRegistry.get(level);
        if(c!=null&&(holder.tickCount%20==0||!holder.getUUID().equals(reg.custodian(c.legendId()))))observe(level,holder,stack);
    }
    private static void observe(ServerLevel level,LivingEntity holder,ItemStack stack){
        var c=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if(c!=null&&c.awakened()&&!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(stack))
            persistLegend(level,holder,stack,c);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        settleExpirations(event.getServer());
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get() || !ModCompat.isMcaLoaded()) return;
        tickCounter++;
        if (tickCounter % 40 != 0) return;

        MinecraftServer server = event.getServer();
        long gameTime = server.overworld().getGameTime();
        long cooldown = SuperPatchConfig.WEAPON_LEGENDS_VILLAGER_REACTION_COOLDOWN_TICKS.get();

        // Periodically prune stale pickup/explosion caches
        if (tickCounter % 400 == 0) {
            RECENT_PICKUPS.entrySet().removeIf(e -> (gameTime - e.getValue()) > 100L);
            RECENT_EXPLODED_ITEMS.entrySet().removeIf(e -> (gameTime - e.getValue()) > 100L);
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            checkVillagerRecognition(player, gameTime, cooldown);
        }
    }

    /**
     * Checks nearby MCA villagers for recognition of an awakened Legendary Weapon in the player's main hand.
     * Returns the number of villagers that reacted.
     */
    public static int checkVillagerRecognition(ServerPlayer player, long gameTime, long cooldownTicks) {
        ItemStack held = player.getMainHandItem();
        WeaponLegendComponent comp = held.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened() || !current(player,held)) return 0;

        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(10.0);
        int reacted = 0;

        for (LivingEntity villager : level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && McaBridge.isMcaVillager(e))) {
            Long last = VILLAGER_REACTION_COOLDOWN.get(villager.getUUID());
            if (last != null && (gameTime - last) < cooldownTicks) continue;

            VILLAGER_REACTION_COOLDOWN.put(villager.getUUID(), gameTime);
            String vName = ReawakeningHandler.stripTitlePrefix(villager.getDisplayName().getString());
            String wName = held.getHoverName().getString();
            String line = switch (comp.alignment()) {
                case VALOR -> vName + ": \"Is that truly " + wName + "? Legends speak of its " + comp.kills() + " victories!\"";
                case MALICE -> vName + ": \"Keep " + wName + " away from us... everyone has heard of the blood on that blade!\"";
                case NEUTRAL -> vName + ": \"I recognize " + wName + "—a fabled relic with " + comp.kills() + " foes felled.\"";
            };
            ChatFormatting color = comp.alignment() == WeaponAlignment.MALICE ? ChatFormatting.RED : ChatFormatting.GOLD;
            player.sendSystemMessage(Component.literal(line).withStyle(color));
            reacted++;
            break;
        }
        return reacted;
    }
}
