package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload;
import dev.yucktheslime.tensurahearthwright.network.ShadowScreenPayload;
import dev.yucktheslime.tensurahearthwright.network.ShadowStatePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The hidden life of the black slime. Black is one of the usual slime colors, and nobody is told that there is more to it. When something stronger
 * has beaten a black slime to the edge of death, the dark inside may answer: a cocoon closes around the player, nothing can touch them, and they
 * choose once and forever. They stay the black slime they are; the awakening lies on them as an effect ({@link ShadowGift}). Full Release gives the
 * strength and nearly every move at once, but never All-Range. The Long Shadow makes them a background character who grows with every fight that
 * nearly killed them, and in the end gets all of it, both kinds of All-Range Atomic, and more strength than Full Release ever has.
 */
public final class ShadowSlime {
    private ShadowSlime() {}

    private static final ResourceLocation LATENT = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "latent_power");
    private static final int REMEMBERS = 6000, LATENT_LASTS = 200, LATENT_RESTS = 3600;
    private static final String EMERGENCE_SAFE = "hearthwright_shadow_emergence_until";

    /** Where the cocoon hangs, and the energy the player had when it closed. */
    private record Cocoon(ServerLevel level, Vec3 at, double[] energy,int started, java.util.Set<UUID> attackers) {}
    private static final Map<ServerPlayer, Cocoon> COCOONS = new WeakHashMap<>();
    /** The last enemy that brought them to the edge. */
    private record Brink(UUID foe, long tick) {}
    private static final Map<ServerPlayer, Brink> BRINKS = new WeakHashMap<>();
    /** Game time until which nothing hurts them, enemies look past them, the hidden strength shows, and it rests. */
    private static final Map<UUID, Long> SAFE = new HashMap<>(), UNSEEN = new HashMap<>(), AWAKE = new HashMap<>(), RESTS = new HashMap<>();
    /** Ticks in a row without a slime race, and who was asked for a color since they came in. */
    private static final Map<ServerPlayer, Integer> NOT_SLIME = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> ASKED = new WeakHashMap<>();

    // ---- state ----

    private static ShadowState raw(Entity e) { return e.hasData(ModAttachments.SHADOW_SLIME.get()) ? e.getData(ModAttachments.SHADOW_SLIME.get()) : ShadowState.NEW; }
    public static boolean owner(ServerPlayer p) { return ShadowOwnership.get(p).owns(p.getUUID()); }
    /** Reserved owner only; explicit operator claim gives cover without skipping awakening. */
    public static boolean claimCover(ServerPlayer p) {
        if(!SuperPatchConfig.SHADOW_SLIME.get() || !TensuraBridge.isSlimeRace(p)
                || of(p).color()!=ShadowRules.BLACK || quarantined(p) || !ShadowOwnership.get(p).claim(p.getUUID())) return false;
        ShadowLink.now.teach(p);return true;
    }
    public static ShadowState of(Entity e) {
        ShadowState s=raw(e);
        // Server authorization; client receives only this filtered view.
        if(e instanceof ServerPlayer p && s.path()!=ShadowState.Path.NONE && !owner(p))
            return ShadowState.NEW.withColor(s.color()).withSlime(s.slime()).withBodyKnowledge(s.bodyKnowledge());
        return s;
    }
    static boolean quarantined(ServerPlayer p) { return raw(p).path()!=ShadowState.Path.NONE && !owner(p); }
    /** Legacy migration: first persisted claimant wins; other old state remains intact. */
    private static void reconcile(ServerPlayer p) {
        ShadowState old=raw(p);
        if(old.path()!=ShadowState.Path.NONE && old.color()==ShadowRules.BLACK)
            ShadowOwnership.get(p).claim(p.getUUID());
        if(quarantined(p)) {
            ShadowArms.dismiss(p,false); ShadowMoves.stop(p); ShadowGift.refresh(p);
            if(ShadowOwnership.get(p).warnOnce(p.getUUID()))
                p.sendSystemMessage(text("owner.legacy_conflict"));
        }
    }

    public static void set(ServerPlayer p, ShadowState s) {
        if (s.path()!=ShadowState.Path.NONE && !owner(p) || quarantined(p)) return;
        p.setData(ModAttachments.SHADOW_SLIME.get(), s);
        ShadowStatePayload.tell(p);
    }

    public static MutableComponent text(String key, Object... with) { return Component.translatable("shadow.tensura_hearthwright." + key, with); }

    static double power(LivingEntity e) { return TensuraBridge.getMaxMagicules(e).orElse(0); }

    private static boolean until(Map<UUID, Long> times, Entity e) {
        Long t = times.get(e.getUUID());
        return t != null && e.level().getGameTime() < t;
    }

    static void sound(Entity at, SoundEvent what, float loud, float pitch) { at.level().playSound(null, at.getX(), at.getY(), at.getZ(), what, SoundSource.PLAYERS, loud, pitch); }

    /** One of the mod's own sounds for the shadow, see tools/shadow/make_sounds.py. A loudness over 1 carries further. */
    static void sound(ServerLevel level, Vec3 at, String name, float loud, float pitch) {
        level.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow." + name)), SoundSource.PLAYERS, loud, pitch);
    }
    static void sound(ServerPlayer at, String name, float loud, float pitch) { sound(at.serverLevel(), at.position(), name, loud, pitch); }

    /** Shows one of the shadow effects to everyone near. follow: it stays with the player. */
    static void show(ServerPlayer p, String effect, boolean follow, Vec3 at, double radius) { show(p, effect, follow, at, radius, p.getBbHeight(), List.of()); }

    /** places: whatever else it touches. */
    static void show(ServerPlayer p, String effect, Vec3 at, double radius, List<Vec3> places) { show(p, effect, false, at, radius, p.getBbHeight(), places); }

    /** One of the Atomics, from the moment the key was let go. wait: ticks until it opens; words, sounds and light all count from here. */
    static void open(ServerPlayer p, String effect, Vec3 at, double radius, int wait) { open(p, effect, at, radius, wait, List.of()); }
    /** places: everybody whose energy is taken. */
    static void open(ServerPlayer p, String effect, Vec3 at, double radius, int wait, List<Vec3> places) { show(p, effect, false, at, radius, wait, places); }

    private static void show(ServerPlayer p, String effect, boolean follow, Vec3 at, double radius, float height, List<Vec3> places) {
        Vec3 look = p.getLookAngle();
        double[] points = new double[Math.min(LegendVfxCue.MAX_POINTS, places.size()) * 3];
        for (int i = 0; i < points.length; i += 3) {
            Vec3 v = places.get(i / 3);
            points[i] = v.x;
            points[i + 1] = v.y;
            points[i + 2] = v.z;
        }
        LegendVfxPayload.sendNear(p.serverLevel(), new LegendVfxCue(effect, LegendVfxCue.HIT, p.getId(), follow ? p.getId() : -1, p.getX(), p.getY(), p.getZ(), p.getBbHeight(),
            at.x, at.y, at.z, height, p.getBbWidth(), (float) radius, (float) Math.toDegrees(Math.atan2(look.z, look.x)), p.getRandom().nextInt(), points),
            effect.equals("shadow_biome") || effect.equals("shadow_world") || effect.equals("shadow_galaxy") || effect.equals("shadow_charge") && radius >= 3 ? 640 : 80 + radius);
    }

    /** Someone the shadow may strike: a real enemy, never a player, a villager, or anybody who belongs to a player. */
    static boolean enemy(LivingEntity me, LivingEntity e) { return e.isAlive() && !e.isInvulnerable() && WeaponTraitHandler.eligibleEnemy(me, e) && LuminousTalk.master(e) == null; }

    private static LivingEntity stronger(ServerPlayer p, DamageSource source) {
        return source.getEntity() instanceof LivingEntity foe && foe != p && !(foe instanceof Player) && LuminousTalk.master(foe) == null && power(foe) > ShadowGift.bare(p) ? foe : null;
    }

    // ---- the color ----

    /** Once, by the player. */
    public static boolean pick(ServerPlayer p, int color) {
        ShadowState s = of(p);
        if (McaSlimeEntry.blocksColor(p) || s.color() >= 0 || color < 0 || color >= RaceColorLock.tensuraSlimes() || !TensuraBridge.isSlimeRace(p)) return false;
        set(p, s.withBodyKnowledge(s.knowsHumanBody()?ShadowState.BodyKnowledge.ACQUIRED:ShadowState.BodyKnowledge.LOCKED).withColor(color).withSlime(true));
        if(color==ShadowRules.BLACK && SuperPatchConfig.SHADOW_SLIME.get() && ShadowOwnership.get(p).roll(p.getUUID(), SuperPatchConfig.SHADOW_OWNER_CHANCE.get(),p.getRandom().nextDouble())) ShadowLink.now.teach(p);
        SlimeForm.refresh(p);
        sound(p, SoundEvents.SLIME_SQUISH, 1, 1);
        p.sendSystemMessage(text("color.picked", text("color." + color)));
        return true;
    }

    public static void askColor(ServerPlayer p) {
        if (of(p).color() < 0 && TensuraBridge.isSlimeRace(p) && !McaSlimeEntry.blocksColor(p)) {
            ASKED.put(p,true); ShadowScreenPayload.open(p, ShadowScreenPayload.COLOR);
        }
    }

    // ---- the edge of death ----

    /** True when the dark answers and takes the blow back. left: the health that would remain. */
    public static boolean nearDeath(ServerPlayer p, DamageSource source, double left) {
        ShadowState s = of(p);
        if (!SuperPatchConfig.SHADOW_SLIME.get() || !owner(p) || !s.knowsHumanBody() || s.choosing() || s.color() != ShadowRules.BLACK || p.isCreative() || p.isSpectator() || BossYield.absolute(source)) return false;
        LivingEntity foe = stronger(p, source);
        if (foe == null || !TensuraBridge.isSlimeRace(p)) return false;
        if (s.path() == ShadowState.Path.SLOW) {
            if (ShadowRules.brink(left, p.getMaxHealth())) BRINKS.put(p, new Brink(foe.getUUID(), p.level().getGameTime()));
            if (left > 0 && left <= p.getMaxHealth() * ShadowRules.LATENT) stir(p);
            return false;
        }
        if (s.path() != ShadowState.Path.NONE || !ShadowRules.brink(left, p.getMaxHealth())) return false;
        long today = p.level().getDayTime() / 24000L;
        if (today == s.day()) return false;
        double chance = SuperPatchConfig.SHADOW_CHANCE.get();
        if (chance < 1 && p.getRandom().nextDouble() >= ShadowRules.chance(chance, s.silent())) {
            set(p, s.unanswered(today));
            return false;
        }
        begin(p);
        return true;
    }

    /** The cocoon closes. */
    public static void begin(ServerPlayer p) {
        ShadowState s = of(p);
        if (!owner(p) || !s.knowsHumanBody() || s.color()!=ShadowRules.BLACK || !TensuraBridge.isSlimeRace(p) || s.awake() || s.choosing()) return;
        p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.3f));
        p.stopRiding();
        p.stopUsingItem();
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        ShadowMoves.stop(p);
        COCOONS.remove(p);
        set(p, s.withPath(ShadowState.Path.CHOOSING));
        SlimeForm.refresh(p);
        sound(p, "blade", 1.2f, 0.7f);
        hold(p);
        show(p, "shadow_cocoon", true, p.position(), 2.2);
    }

    /** Every tick while the choice is open, also after coming back to the game. */
    private static void hold(ServerPlayer p) {
        Cocoon c = COCOONS.get(p);
        if (c == null || c.level() != p.level()) COCOONS.put(p, c = new Cocoon(p.serverLevel(), p.position(), ShadowLink.now.energy(p),p.tickCount,new java.util.HashSet<>()));
        if (p.position().distanceToSqr(c.at()) > 0.01) p.connection.teleport(c.at().x, c.at().y, c.at().z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.clearFire();
        p.setTicksFrozen(0);
        p.setAirSupply(p.getMaxAirSupply());
        int t = p.tickCount;
        if (t % 5 == 0) {
            // Hold clears targets, so remember nearby attackers before the disarm.
            rememberAttackers(p,c);
            forgetMe(p, 48);
            ShadowLink.now.hold(p, c.energy());
        }
        if (t % 20 == 0) show(p, "shadow_cocoon", true, p.position(), 2.2);
        if (t % 60 == 0) sound(p, "cocoon", 1, 1);
        int age=t-c.started();
        if (age>=24 && (age-24)%60==0) ShadowScreenPayload.open(p, ShadowScreenPayload.CHOICE);
    }

    private static void forgetMe(ServerPlayer p, double far) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(far), m -> m.getTarget() == p)) m.setTarget(null);
    }

    private static void rememberAttackers(ServerPlayer p,Cocoon c) {
        for (Mob m:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(AwakeningSafety.PULSE_RADIUS),
                m->m.getTarget()==p && m.distanceToSqr(p)<=AwakeningSafety.PULSE_RADIUS*AwakeningSafety.PULSE_RADIUS)) {
            if(c.attackers().size()>=AwakeningSafety.MAX_REMEMBERED) break;
            c.attackers().add(m.getUUID());
        }
    }

    /** Persist the brief post-choice lease across logout, world save and dimension change. */
    private static long emergenceTime(ServerPlayer p) { return p.serverLevel().getServer().overworld().getGameTime(); }
    private static boolean emerging(ServerPlayer p) {
        return AwakeningSafety.active(emergenceTime(p),p.getPersistentData().getLong(EMERGENCE_SAFE));
    }
    private static void shieldEmergence(ServerPlayer p) {
        long now=emergenceTime(p);
        p.getPersistentData().putLong(EMERGENCE_SAFE,AwakeningSafety.deadline(now));
        shelter(p,AwakeningSafety.GRACE_TICKS);
        unseen(p,AwakeningSafety.GRACE_TICKS);
    }

    /** One modest, strictly enemy-only pulse. No block edits, forced chunk loads, or player damage. */
    private static void emergencePulse(ServerPlayer p,Cocoon c) {
        int hit=0;
        for (Mob m:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(AwakeningSafety.PULSE_RADIUS),
                m->m.distanceToSqr(p)<=AwakeningSafety.PULSE_RADIUS*AwakeningSafety.PULSE_RADIUS)) {
            if(hit>=AwakeningSafety.MAX_PULSE_TARGETS)break;
            // Only a hostile mob; a passive/neutral NPC never counts based on proximity.
            boolean activelyHostile=m.getTarget()==p || c!=null&&c.attackers().contains(m.getUUID())
                || p.getLastHurtByMob()==m && p.tickCount-p.getLastHurtByMobTimestamp()<=100;
            boolean threat=m instanceof net.minecraft.world.entity.monster.Enemy
                && (activelyHostile || !(m instanceof net.minecraft.world.entity.NeutralMob));
            if(!threat||!enemy(p,m)||TensuraBridge.protectedGuardTarget(m)
                || dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge.areAllied(p,m)
                || dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge.isColonyCitizen(m)
                || dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService.sameFaction(p,m))continue;
            // Environmental magic cannot be misattributed to a held legendary weapon.
            float damage=AwakeningSafety.pulseDamage(m.getHealth());
            if(damage>0)m.hurt(p.damageSources().magic(),damage);
            if(m.isAlive())m.knockback(AwakeningSafety.KNOCKBACK,p.getX()-m.getX(),p.getZ()-m.getZ());
            hit++;
        }
    }

    /** Once and forever. */
    public static boolean choose(ServerPlayer p, boolean full) {
        ShadowState s = of(p);
        if (!s.choosing() || !s.knowsHumanBody()) return false;
        Cocoon c=COCOONS.remove(p);
        if(c!=null)rememberAttackers(p,c);
        // Install the persisted protection before publishing the new path, with no vulnerable tick.
        shieldEmergence(p);
        set(p, s.withPath(full ? ShadowState.Path.FULL : ShadowState.Path.SLOW));
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, AwakeningSafety.GRACE_TICKS, 0, false, false));
        ShadowGift.refresh(p);
        ShadowLink.now.teach(p);
        SlimeForm.refresh(p);
        p.setHealth(p.getMaxHealth());
        // Absorption IV provides eight golden hearts for 30 seconds; vanilla retains stronger effects.
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,AwakeningSafety.ABSORPTION_TICKS,AwakeningSafety.ABSORPTION_AMPLIFIER,false,true));
        emergencePulse(p,c);
        if (full) {
            ShadowLink.now.refill(p);
            show(p, "shadow_rise", true, p.position(), 9);
            sound(p, "rise", 2, 1);
            if (!s.slime()) ShadowArms.summon(p);
        } else {
            show(p, "shadow_hush", true, p.position(), 3);
            sound(p, "hush", 1, 1);
        }
        p.sendSystemMessage(text(full ? "chosen.full" : "chosen.slow").withStyle(ChatFormatting.DARK_PURPLE));
        p.sendSystemMessage(text(full ? "chosen.full.how" : "chosen.slow.how").withStyle(ChatFormatting.GRAY));
        return true;
    }

    // ---- the slow path ----

    /** Close to death the background character is, for ten seconds, somebody else. */
    private static void stir(ServerPlayer p) {
        if (until(AWAKE, p) || until(RESTS, p)) return;
        long now = p.level().getGameTime();
        AWAKE.put(p.getUUID(), now + LATENT_LASTS);
        RESTS.put(p.getUUID(), now + LATENT_RESTS);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        show(p, "shadow_latent", true, p.position(), 2);
        sound(p, "latent", 1, 1);
        p.displayClientMessage(text("latent").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    public static boolean latent(ServerPlayer p) { return until(AWAKE, p); }

    /** A foe that brought them to the edge is beaten. Every kind of enemy counts once. */
    public static void grow(ServerPlayer p, LivingEntity foe) {
        ShadowState s = of(p);
        if (s.path() != ShadowState.Path.SLOW || s.growth() >= ShadowRules.WHOLE) return;
        String kind = BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()).toString();
        if (s.foes().contains(kind)) {
            p.sendSystemMessage(text("known", foe.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        ripen(p, kind);
    }

    /** The next step, however it was earned. */
    public static void ripen(ServerPlayer p, String kind) {
        ShadowState s = of(p);
        if (s.path() != ShadowState.Path.SLOW || s.growth() >= ShadowRules.WHOLE) return;
        s = s.grown(kind);
        set(p, s);
        ShadowGift.refresh(p);
        ShadowLink.now.teach(p);
        boolean whole = s.whole();
        p.sendSystemMessage(text("grown." + s.growth()).withStyle(ChatFormatting.DARK_PURPLE));
        show(p, whole ? "shadow_rise" : "shadow_hush", true, p.position(), whole ? 9 : 3);
        sound(p, whole ? "rise" : "hush", whole ? 2 : 1, 1);
        if (!whole) return;
        p.setHealth(p.getMaxHealth());
        ShadowLink.now.refill(p);
    }

    /** Nobody looks for them for so many ticks; 0 ends it. */
    static void unseen(ServerPlayer p, int ticks) {
        if (ticks <= 0) { UNSEEN.remove(p.getUUID()); return; }
        UNSEEN.put(p.getUUID(), p.level().getGameTime() + ticks);
        forgetMe(p, 64);
    }

    /** Back to a slime that has not even picked a color. */
    public static void reset(ServerPlayer p) {
        if(quarantined(p)) { p.sendSystemMessage(text("owner.legacy_conflict")); return; }
        boolean rememberBody=of(p).knowsHumanBody();
        ShadowOwnership.get(p).clearSupport(p.getUUID());
        ShadowArms.dismiss(p, false);
        ShadowMoves.stop(p);
        COCOONS.remove(p);
        BRINKS.remove(p);
        p.getPersistentData().remove(EMERGENCE_SAFE);
        for (var times : List.of(SAFE, UNSEEN, AWAKE, RESTS)) times.remove(p.getUUID());
        ShadowLink.now.forget(p);
        SlimeForm.clear(p);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0, AttributeModifier.Operation.ADD_VALUE);
        ASKED.remove(p);
        set(p, rememberBody?ShadowState.NEW.withBodyKnowledge(ShadowState.BodyKnowledge.ACQUIRED):ShadowState.NEW);
        ShadowGift.refresh(p);
    }

    /** Owner-only passive resistance remains unchanged; support is an explicit native skill action. */
    static void cover(ServerPlayer p) {
        if (!BackgroundSupport.canGrant(p) || of(p).path()!=ShadowState.Path.NONE) return;
        passive(p,MobEffects.DAMAGE_RESISTANCE,2);
    }
    private static void passive(LivingEntity p,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,int amp) {
        var current=p.getEffect(effect);
        // Never remove or overwrite external stronger or longer effects.
        if(current==null || current.getAmplifier()<=amp && !current.isInfiniteDuration() && current.getDuration()<30)
            // Regeneration I heals on every 50th remaining effect tick. A 40-tick aura
            // never reaches that boundary; use 60 only for regeneration so it really heals.
            p.addEffect(new MobEffectInstance(effect,effect==MobEffects.REGENERATION?60:40,amp,true,false,true));
    }

    // ---- events ----
    @SubscribeEvent
    public static void onSupportTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living) BackgroundSupport.tick(living);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onSupportDamagePre(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p) BackgroundSupport.beforeSettledHit(p,event.getSource(),event.getNewDamage());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onSupportHit(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) BackgroundSupport.afterSettledHit(p,event.getSource(),event.getNewDamage());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SuperPatchConfig.SHADOW_SLIME.get()) return;
        ShadowState s = of(p);
        if (quarantined(p)) { if(p.tickCount%20==0) { ShadowGift.refresh(p); ShadowArms.dismiss(p,false); } return; }
        if (s.choosing()) { hold(p); return; }
        if (emerging(p)) {
            // Retarget prevention is intentionally server-side, including after a reconnect.
            if(p.tickCount%5==0)forgetMe(p,48);
        } else if(p.getPersistentData().contains(EMERGENCE_SAFE))p.getPersistentData().remove(EMERGENCE_SAFE);
        SlimeForm.tick(p);
        if (s.armed()) ShadowArms.tick(p);
        if (p.tickCount % 10 != 0) return;
        if (!latent(p)) SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0, AttributeModifier.Operation.ADD_VALUE);
        if (!TensuraBridge.isSlimeRace(p)) {
            if (s.color()<0 && s.path()==ShadowState.Path.NONE || quarantined(p)) return;
            if (NOT_SLIME.merge(p, 10, Integer::sum) >= 200) { NOT_SLIME.remove(p); reset(p); } // another race: this life is over
            return;
        }
        NOT_SLIME.remove(p);
        if (owner(p) && s.color()==ShadowRules.BLACK && !s.awake()) {
            ShadowLink.now.teach(p);
            if(p.tickCount%20==0) cover(p);
        }
        if (s.color() < 0 && McaSlimeEntry.seedCommitted(p)) s=of(p);
        if (s.color() < 0 && p.tickCount > 60 && !McaSlimeEntry.blocksColor(p) && ASKED.put(p, true) == null) {
            ShadowScreenPayload.open(p, ShadowScreenPayload.COLOR);
            p.sendSystemMessage(text("color.ask").withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/hearthwright slime color"))));
        }
        SlimeForm.refresh(p);
        ShadowGift.refresh(p);
        SlowWorld.check(p);
        if (s.wings() && p.tickCount % 20 == 0) ShadowMoves.flap(p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        // Defense in depth: some modded damage is changed after IncomingDamage.
        if(sheltered(p)&&!BossYield.absolute(event.getSource())) { event.setNewDamage(0); return; }
        if (latent(p) && !BossYield.absolute(event.getSource())) event.setNewDamage(event.getNewDamage() * 0.6f);
        if (event.getNewDamage() > 0 && nearDeath(p, event.getSource(), p.getHealth() - event.getNewDamage())) event.setNewDamage(0);
    }

    /** Some of Tensura's attacks take the health away without a blow. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!BossYield.absolute(event.getSource()) && (sheltered(p) || nearDeath(p, event.getSource(), 0))) {
            event.setCanceled(true);
            p.setHealth(emerging(p)?p.getMaxHealth():Math.max(p.getHealth(), p.getMaxHealth() * 0.3f));
            ShadowLink.now.refill(p);
            return;
        }
        ShadowArms.dismiss(p, false);
        ShadowMoves.stop(p);
        BRINKS.remove(p);
        p.getPersistentData().remove(EMERGENCE_SAFE);
        if (of(p).choosing()) set(p, of(p).withPath(ShadowState.Path.NONE)); // only the void and /kill get here
    }

    /** Before bosses who give up take their death back. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFoeDeath(LivingDeathEvent event) {
        LivingEntity foe = event.getEntity();
        if (foe.level().isClientSide || foe instanceof Player || BRINKS.isEmpty()) return;
        for (var e : List.copyOf(BRINKS.entrySet())) {
            if (!e.getValue().foe().equals(foe.getUUID())) continue;
            ServerPlayer p = e.getKey();
            BRINKS.remove(p);
            boolean mine = event.getSource().getEntity() == p || foe.getKillCredit() == p;
            if (mine && p.isAlive() && !p.isRemoved() && p.level() == foe.level() && foe.level().getGameTime() - e.getValue().tick() <= REMEMBERS) grow(p, foe);
        }
    }

    /** Nothing hurts them for so many ticks. */
    static void shelter(ServerPlayer p, int ticks) { SAFE.merge(p.getUUID(), p.level().getGameTime() + ticks, Math::max); }

    /** Inside the cocoon, for a moment after it opened, and in their own light. */
    public static boolean sheltered(Entity e) { return e instanceof ServerPlayer p && (of(p).choosing() || emerging(p) || until(SAFE, p)); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlow(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        Entity by = event.getSource().getEntity();
        if (hurt.level().isClientSide) return;
        boolean absolute = BossYield.absolute(event.getSource());
        if (sheltered(hurt) && !absolute || choosing(by) || hurt instanceof ServerPlayer p && by instanceof LivingEntity l && l != p && !absolute && event.getAmount() > 0 && ShadowMoves.dodge(p, l)) {
            event.setCanceled(true);
            return;
        }
        if (by instanceof ServerPlayer p && hurt != p && event.getAmount() > 0) {
            double more = ShadowMoves.outOfNowhere(p);
            if (more > 1) event.setAmount((float) (event.getAmount() * more));
        }
    }

    private static boolean choosing(Entity e) { return e instanceof Player p && of(p).choosing(); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (!event.getEntity().level().isClientSide && event.getEffectInstance() != null && !event.getEffectInstance().getEffect().value().isBeneficial() && sheltered(event.getEntity()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && (of(p).choosing() || emerging(p) || until(UNSEEN, p))) event.setCanceled(true);
    }

    /** Nobody acts out of the cocoon. */
    private static void still(Entity who, ICancellableEvent event) { if (choosing(who)) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onAttack(AttackEntityEvent event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.RightClickItem event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.RightClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.LeftClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.EntityInteract event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.EntityInteractSpecific event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onBreak(BlockEvent.BreakEvent event) { still(event.getPlayer(), event); }

    // ---- telling the clients ----

    @SubscribeEvent
    public static void onSeen(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer seen && !of(seen).equals(ShadowState.NEW)) ShadowStatePayload.tell(viewer, seen);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) wakeUp(p); }
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        wakeUp(p);
        if (event.isEndConquered() || !of(p).awake()) return;
        ShadowGift.refresh(p);
        p.setHealth(p.getMaxHealth());
    }
    @SubscribeEvent
    public static void onTravel(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) ShadowStatePayload.tell(p); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p && of(p).awake()) ShadowMoves.stop(p); }

    private static void wakeUp(ServerPlayer p) {
        reconcile(p);
        if(owner(p) && of(p).color()==ShadowRules.BLACK) ShadowLink.now.teach(p);
        if (of(p).armed() || of(p).wings()) set(p, of(p).withArmed(false).withWings(false)); // neither outlasts a night away or a death
        else ShadowStatePayload.tell(p);
    }
}
