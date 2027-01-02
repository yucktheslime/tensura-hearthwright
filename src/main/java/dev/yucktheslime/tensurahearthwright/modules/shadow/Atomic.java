package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ShadowDestruction;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The strikes of light. While the key is held, everything around is drawn into one point; let go, and he says it: the words, the pause, the whisper.
 * Nobody near moves while he speaks, and then it opens. Atomic flies to the place the player looks at, hurts what stands there and leaves a crater.
 * All-Range, controlled, closes a box of light around everybody near, and the whole force stays in it: more than anything else it hurts, but not one
 * block breaks. All-Range, full release, is a pillar of light that gets bigger, and bigger, and bigger, and pushes the land aside. What each of them
 * may break, and how far it goes, are server settings. Only enemies are ever hurt: whoever does not mean harm walks out of it.
 */
public final class Atomic {
    private Atomic() {}

    private static final ResourceKey<DamageType> KIND = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "atomic"));
    private static final double SIGHT = 32;
    /** How far from the middle enemies stand still while he speaks. */
    private static final double HUSH = 48;
    private static final ResourceLocation HOVER = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "full_release");
    /** When the box closes while the key is held. */
    private static final int CLOSES = 14;
    /** After the edge has gone all the way, those it could not count yet are still hurt. */
    private static final int REST = 14;

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final List<Crater> CRATERS = new ArrayList<>();
    // Visual-only held session; gameplay charge/cost/cooldown remain authoritative in native skill.
    private static final java.util.Map<ServerPlayer,ChargeVisual> CHARGE_VISUALS = new java.util.WeakHashMap<>();
    private record ClosedCharge(ServerLevel level,long at) {}
    private static final java.util.Map<ServerPlayer,ClosedCharge> CLOSED_CHARGES = new java.util.WeakHashMap<>();
    private static final class ChargeVisual {
        final ServerLevel level; final Strike strike; final int seed;
        long seen, sent = Long.MIN_VALUE; int progress; boolean readySent,halfSent;
        ChargeVisual(ServerPlayer p, Strike strike, int held) {
            this.level=p.serverLevel();this.strike=strike;this.seed=p.getRandom().nextInt();
            this.seen=level.getGameTime();this.progress=Math.max(0,held);
        }
    }
    private static double cueRadius(Strike strike) { return strike.grand() ? 3 : strike == Strike.RECOVERY ? 2.5 : strike.around() ? 2 : 1; }
    /** Existing payload: HELD carries stable session seed and monotonic held ticks in height;
     * SECOND closes precisely that session. No wire fields or gameplay effects added. */
    private static void chargeCue(ServerPlayer p, ChargeVisual visual, boolean end) {
        double radius=cueRadius(visual.strike);
        Vec3 at=p.position(), look=p.getLookAngle();
        LegendVfxCue cue=new LegendVfxCue("shadow_charge",end?LegendVfxCue.SECOND:LegendVfxCue.HELD,p.getId(),p.getId(),
            at.x,at.y,at.z,p.getBbHeight(),at.x,at.y,at.z,visual.progress,p.getBbWidth(),(float)radius,
            (float)Math.toDegrees(Math.atan2(look.z,look.x)),visual.seed,new double[0]);
        LegendVfxPayload.sendNear(visual.level,cue,radius>=3?640:80+radius);
    }
    private static void endCharge(ServerPlayer p) {
        ChargeVisual old=CHARGE_VISUALS.remove(p);
        if(old!=null){
            CLOSED_CHARGES.put(p,new ClosedCharge(p.serverLevel(),p.level().getGameTime()));
            if(p.serverLevel()==old.level)chargeCue(p,old,true);
        }
    }
    private static ChargeVisual advanceCharge(ServerPlayer p,Strike strike,int held) {
        long now=p.level().getGameTime(); ChargeVisual v=CHARGE_VISUALS.get(p);
        if(v==null||v.level!=p.level()||v.strike!=strike||now<v.seen||now-v.seen>26) {
            if(v==null){
                ClosedCharge closed=CLOSED_CHARGES.get(p);
                // Stale old held callback after release cannot create a new visual. A legitimate
                // new key press starts at held 0/1, after the closing tick. This is visual-only.
                if(closed!=null&&closed.level()==p.level()&&now>=closed.at()&&(held>1||now==closed.at()))return null;
            }
            endCharge(p);CLOSED_CHARGES.remove(p);v=new ChargeVisual(p,strike,held);CHARGE_VISUALS.put(p,v);
        }
        v.seen=now;v.progress=Math.max(v.progress,Math.max(0,held));
        // Native callback may repeat or rewind held; never rewind or start a new visual session.
        if(v.sent==Long.MIN_VALUE||now-v.sent>=10) { chargeCue(p,v,false);v.sent=now; }
        return v;
    }

    /** Which strike a player's own strength allows. */
    public static boolean may(ServerPlayer p, Strike strike) {
        ShadowState s = ShadowSlime.of(p);
        return switch (strike) {
            case QUIET, ATOMIC -> Move.ATOMIC.open(s) && Move.ATOMIC.strike(s) == strike;
            case RECOVERY -> Move.RECOVERY.open(s);
            case BOX -> Move.ALL_RANGE.open(s);
            case BIOME -> Move.ALL_RANGE_RELEASE.open(s);
            case WORLD -> Move.WORLD_BUSTER.open(s) && spirits(p);
            case GALAXY -> Move.ALMIGHTY.open(s);
        };
    }

    /** The shortcut costs something after all: without a spirit of every element the world buster does not answer. The long way has paid already. */
    public static boolean spirits(ServerPlayer p) { return !SuperPatchConfig.SHADOW_SPIRITS.get() || ShadowSlime.of(p).path() != ShadowState.Path.FULL || ShadowLink.now.spirits(p); }

    public static double radius(Strike strike) { return switch (strike) { case BOX -> SuperPatchConfig.SHADOW_BOX.get(); case BIOME -> SuperPatchConfig.SHADOW_BIOME_SIZE.get(); case WORLD -> SuperPatchConfig.SHADOW_WORLD_SIZE.get(); case GALAXY -> SuperPatchConfig.SHADOW_GALAXY_SIZE.get(); default -> strike.radius; }; }

    /** Every tick while the key is held. False ends it. */
    public static boolean charge(ServerPlayer p, Strike strike, int held) {
        if (!may(p, strike) || !p.isAlive() || ShadowSlime.of(p).slime()) { endCharge(p); return false; }
        ChargeVisual visual=advanceCharge(p,strike,held);
        int full = strike.charge;
        if (strike == Strike.BOX) {
            if (held == CLOSES) close(p);
            LightBox box = LightBox.of(p);
            if (box != null) box.until = Math.max(box.until, p.level().getGameTime() + 8);
        }
        if (held % 10 == 0) gather(p, strike);
        if (visual!=null && held == full && !visual.readySent) {
            visual.readySent=true;
            ShadowSlime.sound(p, "ready", 1, 1);
            p.displayClientMessage(ShadowSlime.text("ready").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        } else if (visual!=null && strike.grand() && held == full / 2 && !visual.halfSent) {
            visual.halfSent=true;
            p.displayClientMessage(ShadowSlime.text("release.soon." + breaks(strike).name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return true;
    }

    /** The light that is drawn in, for everybody to see and hear. */
    private static void gather(ServerPlayer p, Strike strike) {
        // The held session is renewed by advanceCharge; this legacy cadence still renews the box.
        LightBox box = strike == Strike.BOX ? LightBox.of(p) : null;
        if (box != null) ShadowSlime.show(p, "shadow_box", false, box.mid, box.half);
    }

    /** What the server lets it destroy. */
    public static ShadowDestruction breaks(Strike strike) {
        return switch (strike) { case ATOMIC -> SuperPatchConfig.SHADOW_DESTRUCTION.get(); case BIOME -> SuperPatchConfig.SHADOW_RELEASE_DESTRUCTION.get(); case WORLD -> SuperPatchConfig.SHADOW_WORLD_DESTRUCTION.get(); default -> ShadowDestruction.OFF; };
    }

    /** Not this time: the box falls. */
    public static void calm(ServerPlayer p) { endCharge(p); LightBox.ALL.removeIf(b -> b.by == p && !b.ball); }

    /** Four walls and a roof of light come up around everybody. */
    private static void close(ServerPlayer p) {
        double half = radius(Strike.BOX);
        LightBox.ALL.removeIf(b -> b.by == p && !b.ball);
        LightBox box = new LightBox(p, p.position(), half, half * 1.25, false, 12);
        LightBox.ALL.add(box);
        box.tick(); // whoever is inside now, stays
        ShadowSlime.show(p, "shadow_box", false, box.mid, half);
        p.displayClientMessage(ShadowSlime.text("box", box.in.size()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Where it will land: the enemy in sight, or the place. */
    static Vec3 aim(ServerPlayer p, double far) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(far));
        HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        LivingEntity foe = foe(p, end);
        if (foe != null) return foe.position();
        HitResult floor = p.level().clip(new ClipContext(end, end.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return floor.getType() == HitResult.Type.MISS ? end : floor.getLocation();
    }

    /** The first enemy between the eyes and a place. */
    static LivingEntity foe(ServerPlayer p, Vec3 end) {
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, p.getEyePosition(), end, new AABB(p.getEyePosition(), end).inflate(1.5), e -> e instanceof LivingEntity l && ShadowSlime.enemy(p, l), 0.6f);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    /** charged: 0.5 to 1. The magicules are already paid. */
    public static void release(ServerPlayer p, Strike strike, double charged) {
        endCharge(p);
        boolean words = SuperPatchConfig.SHADOW_WORDS.get();
        int wait = ShadowRules.wait(strike, words), spread = ShadowRules.spread(strike);
        double radius = radius(strike), size = 0.5 + 0.5 * charged;
        LightBox box = strike == Strike.BOX ? LightBox.of(p) : null;
        if (strike == Strike.BOX && box == null) {
            close(p);
            box = LightBox.of(p);
        }
        // Standard Atomic is a circular blast at the caster's feet, not a ranged projectile.
        // The same exact origin feeds damage, direct terrain replacement and client FX.
        Vec3 at = box != null ? box.mid : (strike == Strike.ATOMIC || strike.around()) ? p.position() : aim(p, SIGHT);
        if (box != null) box.until = p.level().getGameTime() + wait + spread + 66;
        else if (strike != Strike.RECOVERY) radius *= size;
        double damage = ShadowRules.damage(strike, ShadowSlime.power(p), charged, ShadowSlime.of(p).whole()) * SuperPatchConfig.SHADOW_POWER.get();
        ShadowDestruction how = breaks(strike);
        if (how != ShadowDestruction.OFF) CRATERS.add(strike == Strike.ATOMIC ? new Crater(p, at, SuperPatchConfig.SHADOW_ATOMIC_SIZE.get() * size, 0.45, how, strike, wait) : new Crater(p, at, radius, 0.27, how, strike, wait));
        BLASTS.add(new Blast(p, at, radius, damage, strike, box, how != ShadowDestruction.OFF, wait));
        ShadowSlime.shelter(p, wait + (strike.land() ? spread + 80 : strike == Strike.GALAXY ? 120 : 20));
        String effect = switch (strike) { case QUIET -> "shadow_quiet"; case ATOMIC -> "shadow_atomic"; case RECOVERY -> "shadow_recovery"; case BOX -> "shadow_box_blast"; case BIOME -> "shadow_biome"; case WORLD -> "shadow_world"; case GALAXY -> "shadow_galaxy"; };
        List<Vec3> foes = List.of();
        if (strike == Strike.WORLD) { // the strings find the nearest of them
            List<LivingEntity> all = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(Math.min(64, radius)), e -> ShadowSlime.enemy(p, e)));
            all.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at)));
            foes = all.stream().limit(LegendVfxCue.MAX_POINTS).map(e -> e.getBoundingBox().getCenter()).toList();
        }
        if (strike == Strike.GALAXY) { // his strings take hold of them
            List<LivingEntity> all = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(Math.min(ShadowRules.GALAXY_REACH, radius)), e -> ShadowSlime.enemy(p, e)));
            all.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at)));
            List<LivingEntity> caught = all.stream().limit(ShadowRules.GALAXY_CATCH).toList();
            if (words) BLASTS.get(BLASTS.size() - 1).caught.addAll(caught);
            foes = caught.stream().map(e -> e.getBoundingBox().getCenter()).toList();
        }
        ShadowSlime.open(p, effect, at, radius, wait, foes);
        if (strike != Strike.QUIET && (!words || !ShadowRules.speaks(strike)))
            p.displayClientMessage(ShadowSlime.text("strike." + switch (strike) { case RECOVERY -> "recovery"; case BOX -> "box"; case BIOME -> "biome"; case WORLD -> "world_buster"; case GALAXY -> "almighty"; default -> "atomic"; }).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
    }

    static DamageSource source(ServerPlayer by) { return new DamageSource(by.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(KIND), by, by); }

    private static final class Blast {
        final ServerPlayer by;
        final ServerLevel level;
        final Vec3 at;
        final double radius, damage;
        final Strike strike;
        final LightBox box;
        final boolean digs;
        final int wait, spread;
        final Set<UUID> hit = new HashSet<>();
        int age;
        /** The world buster hits harder with what it took from everybody. */
        double gathered = 1;
        /** Who hangs on his strings. */
        final List<LivingEntity> caught = new ArrayList<>();

        Blast(ServerPlayer by, Vec3 at, double radius, double damage, Strike strike, LightBox box, boolean digs, int wait) {
            this.by = by;
            this.level = by.serverLevel();
            this.at = at;
            this.radius = radius;
            this.damage = damage;
            this.strike = strike;
            this.box = box;
            this.digs = digs;
            this.wait = wait;
            this.spread = ShadowRules.spread(strike);
        }

        /** False when it is over. */
        boolean tick() {
            age++;
            if (by.isRemoved() || by.level() != level) return false;
            if (age < wait) { before(); return true; }
            if (age == wait + 1) for (LivingEntity e : caught) if (e.isAlive()) e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false)); // whoever is strong enough to survive comes down softly
            boolean biome = strike.land();
            if (age == wait && digs) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 8), e -> !ShadowSlime.enemy(by, e)))
                e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, spread + 240, 0, false, false)); // the ground goes, everybody else floats down
            if (biome) hover(age - wait);
            double front = radius * ShadowRules.front(strike, (age - wait + 1) / (double) spread);
            if (strike == Strike.RECOVERY) { heal(front); return age < wait + spread; }
            DamageSource source = source(by);
            AABB room = box != null ? box.room() : new AABB(at, at).inflate(front + 2);
            int left = 24; // a whole herd at once would make everybody wait
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, room, e -> !hit.contains(e.getUUID()) && ShadowSlime.enemy(by, e))) {
                double far = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
                if (far > (box != null ? front * 1.8 : front) || left-- <= 0) continue;
                hit.add(e.getUUID());
                e.invulnerableTime = 0;
                double part = box != null || strike == Strike.GALAXY ? 1 : 1 - 0.35 * Math.min(1, far / radius);
                if (!e.hurt(source, (float) (damage * gathered * part)) || strike == Strike.QUIET) continue;
                Vec3 away = new Vec3(e.getX() - at.x, 0, e.getZ() - at.z).normalize();
                double push = biome ? 2.2 : 1.1;
                e.push(away.x * push, biome ? 0.9 : 0.45, away.z * push);
                e.hurtMarked = true;
            }
            return age < wait + spread + (biome ? 81 : REST);
        }

        /** He speaks. The light waits for him, and every enemy near it stands still. */
        private void before() {
            int left = wait - age;
            if (strike == Strike.RECOVERY) return;
            if (strike != Strike.QUIET && left > ShadowRules.lead(strike) && age % 10 == 1) gather(by, strike);
            if (age % 5 == 1) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(strike == Strike.WORLD || strike == Strike.GALAXY ? radius : Math.min(HUSH, radius * 1.2)), e -> ShadowSlime.enemy(by, e))) SlowWorld.hold(e, Math.min(6, left));
            double up = ShadowRules.hang(age) - ShadowRules.hang(age - 1);
            if (up > 0) for (LivingEntity e : caught) if (e.isAlive() && e.level() == level && !e.isPassenger()) { e.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, up, 0)); e.resetFallDistance(); }
            if ((strike == Strike.WORLD || strike == Strike.GALAXY) && age == (wait > ShadowRules.lead(strike) + 2 ? ShadowRules.WORLD_PULL + 20 : 2)) pull();
        }

        /** The strings take a part of the magicules of every enemy; only their number makes the blast stronger, nothing of it comes back to him. */
        private void pull() {
            int n = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), e -> ShadowSlime.enemy(by, e))) {
                TensuraBridge.spendMagicules(e, TensuraBridge.getMagicules(e).orElse(0) * ShadowRules.WORLD_TAKES);
                n++;
            }
            gathered = ShadowRules.gathered(n);
        }

        /** In the middle of the full release he hangs in the air, and only then goes down to what is left. */
        private void hover(int t) {
            if (t == 0) {
                SlimeForm.put(by.getAttribute(Attributes.GRAVITY), HOVER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                by.setDeltaMovement(0, 0.066, 0); // a good three blocks in the end
                by.hurtMarked = true;
            }
            by.resetFallDistance();
            if (t < spread + 80) return;
            SlimeForm.put(by.getAttribute(Attributes.GRAVITY), HOVER, 0, AttributeModifier.Operation.ADD_VALUE);
            by.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
        }

        private void heal(double front) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(front), e -> e.isAlive() && !hit.contains(e.getUUID()) && !(e instanceof Enemy && LuminousTalk.master(e) == null) && !ShadowSlime.enemy(by, e))) {
                hit.add(e.getUUID());
                e.heal(e.getMaxHealth());
                for (MobEffectInstance q : List.copyOf(e.getActiveEffects())) if (!q.getEffect().value().isBeneficial()) e.removeEffect(q.getEffect());
                e.clearFire();
                e.setTicksFrozen(0);
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                ShadowLink.now.mend(e);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        // An interrupted hold or logout may never invoke native onRelease. Close its visual lease.
        for (var entry : List.copyOf(CHARGE_VISUALS.entrySet())) {
            ServerPlayer p=entry.getKey(); ChargeVisual v=entry.getValue();
            if(p!=null&&v!=null&&(p.isRemoved()||!p.isAlive()||p.level()!=v.level||v.level.getGameTime()-v.seen>26))endCharge(p);
        }
        if (!LightBox.ALL.isEmpty()) LightBox.ALL.removeIf(b -> !b.tick());
        if (!BLASTS.isEmpty()) for (Blast b : List.copyOf(BLASTS)) if (!b.tick()) BLASTS.remove(b);
        ShadowMoves.tick();
        if (!CRATERS.isEmpty()) CRATERS.removeIf(c -> {
            if (c.tick()) return false;
            TensuraHearthwrightMod.LOGGER.info("[Shadow Slime] crater finished: {} blocks, {} containers moved, {} ms in all, longest tick {} ms", c.gone, c.moved, c.all / 1_000_000, c.longest / 1_000_000.0);
            return true;
        });
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BLASTS.clear();
        CRATERS.clear();
        CHARGE_VISUALS.clear();
        CLOSED_CHARGES.clear();
        LightBox.ALL.clear();
        ShadowMoves.clear();
    }
}
