package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ShadowDestruction;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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
import java.util.Set;
import java.util.UUID;

/**
 * The strikes of light. While the key is held, everything around is drawn into one point; let go, and it opens.
 * Atomic flies to the place the player looks at, hurts what stands there and leaves a crater. All-Range, controlled, closes a box of light around
 * everybody near, and the whole force stays in it: more than anything else it hurts, but not one block breaks. All-Range, full release, holds nothing
 * back and takes the land with it. How much may break, and how far it goes, are server settings. Only enemies and wild animals are ever hurt.
 */
public final class Atomic {
    private Atomic() {}

    private static final ResourceKey<DamageType> KIND = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "atomic"));
    private static final double SIGHT = 32;
    /** When the box closes while the key is held. */
    private static final int CLOSES = 14;
    /** After the edge has gone all the way, those it could not count yet are still hurt. */
    private static final int REST = 14;

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final List<Crater> CRATERS = new ArrayList<>();

    /** Which strike a player's own strength allows. */
    public static boolean may(ServerPlayer p, Strike strike) {
        ShadowState s = ShadowSlime.of(p);
        return switch (strike) {
            case QUIET, ATOMIC -> Move.ATOMIC.open(s) && Move.ATOMIC.strike(s) == strike;
            case RECOVERY -> Move.RECOVERY.open(s);
            case BOX -> Move.ALL_RANGE.open(s);
            case BIOME -> Move.ALL_RANGE_RELEASE.open(s);
        };
    }

    public static double radius(Strike strike) { return switch (strike) { case BOX -> SuperPatchConfig.SHADOW_BOX.get(); case BIOME -> SuperPatchConfig.SHADOW_BIOME_SIZE.get(); default -> strike.radius; }; }

    /** Every tick while the key is held. False ends it. */
    public static boolean charge(ServerPlayer p, Strike strike, int held) {
        if (!may(p, strike) || !p.isAlive() || ShadowSlime.of(p).slime()) return false;
        int full = strike.charge;
        double part = Math.min(1, held / (double) full);
        if (strike == Strike.BOX) {
            if (held == CLOSES) close(p);
            LightBox box = LightBox.of(p);
            if (box != null) box.until = Math.max(box.until, p.level().getGameTime() + 8);
        }
        if (held % 10 == 0) {
            ShadowSlime.show(p, "shadow_charge", true, p.position(), strike == Strike.BIOME ? 3 : strike.around() ? 2 : 1);
            LightBox box = strike == Strike.BOX ? LightBox.of(p) : null;
            if (box != null) ShadowSlime.show(p, "shadow_box", false, box.mid, box.half);
        }
        if (strike != Strike.QUIET && held % 15 == 0 && held < full) ShadowSlime.sound(p, SoundEvents.BEACON_AMBIENT, strike == Strike.BIOME ? 4 : 1.6f, 0.5f + 0.9f * (float) part);
        if (strike == Strike.BIOME && held == 20) loud(p.serverLevel(), p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 8, 0.5f);
        if (held == full) {
            ShadowSlime.sound(p, SoundEvents.BELL_RESONATE, 1, 1.4f);
            p.displayClientMessage(ShadowSlime.text("ready").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        } else if (strike == Strike.BIOME && held == full / 2) p.displayClientMessage(ShadowSlime.text(SuperPatchConfig.SHADOW_DESTRUCTION.get() == ShadowDestruction.OFF ? "release.soon" : "release.soon.land").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    /** Not this time: the box falls. */
    public static void calm(ServerPlayer p) { LightBox.ALL.removeIf(b -> b.by == p && !b.ball); }

    /** Four walls and a roof of light come up around everybody. */
    private static void close(ServerPlayer p) {
        double half = radius(Strike.BOX);
        LightBox.ALL.removeIf(b -> b.by == p && !b.ball);
        LightBox box = new LightBox(p, p.position(), half, half * 1.25, false, 12);
        LightBox.ALL.add(box);
        box.tick(); // whoever is inside now, stays
        ShadowSlime.show(p, "shadow_box", false, box.mid, half);
        loud(p.serverLevel(), box.mid, SoundEvents.BEACON_ACTIVATE, 3, 0.6f);
        loud(p.serverLevel(), box.mid, SoundEvents.IRON_DOOR_CLOSE, 2.5f, 0.5f);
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
        int wait = ShadowRules.wait(strike), spread = ShadowRules.spread(strike);
        double radius = radius(strike), size = 0.5 + 0.5 * charged;
        LightBox box = strike == Strike.BOX ? LightBox.of(p) : null;
        if (strike == Strike.BOX && box == null) {
            close(p);
            box = LightBox.of(p);
        }
        Vec3 at = box != null ? box.mid : strike.around() ? p.position() : aim(p, SIGHT);
        if (box != null) box.until = p.level().getGameTime() + wait + spread + 66;
        else if (strike != Strike.RECOVERY) radius *= size;
        double damage = ShadowRules.damage(strike, ShadowSlime.power(p), charged, ShadowSlime.of(p).whole()) * SuperPatchConfig.SHADOW_POWER.get();
        Crater crater = SuperPatchConfig.SHADOW_DESTRUCTION.get() == ShadowDestruction.OFF ? null
            : strike == Strike.ATOMIC ? new Crater(p, at, SuperPatchConfig.SHADOW_ATOMIC_SIZE.get() * size, 0.45, wait, spread + 4)
            : strike == Strike.BIOME ? new Crater(p, at, radius, 0.27, wait, spread) : null;
        if (crater != null) CRATERS.add(crater);
        BLASTS.add(new Blast(p, at, radius, damage, strike, box, crater));
        String effect = switch (strike) { case QUIET -> "shadow_quiet"; case ATOMIC -> "shadow_atomic"; case RECOVERY -> "shadow_recovery"; case BOX -> "shadow_box_blast"; case BIOME -> "shadow_biome"; };
        ShadowSlime.show(p, effect, false, at, radius);
        if (strike == Strike.QUIET) { ShadowSlime.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.5f); return; }
        if (strike == Strike.RECOVERY) loud(p.serverLevel(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.6f);
        else loud(p.serverLevel(), at, SoundEvents.WARDEN_SONIC_BOOM, strike == Strike.BIOME ? 20 : 3, 0.6f);
        p.displayClientMessage(ShadowSlime.text("strike." + switch (strike) { case RECOVERY -> "recovery"; case BOX -> "box"; case BIOME -> "biome"; default -> "atomic"; }).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
    }

    static void loud(ServerLevel level, Vec3 at, SoundEvent what, float loud, float pitch) { level.playSound(null, at.x, at.y, at.z, what, SoundSource.PLAYERS, loud, pitch); }

    static DamageSource source(ServerPlayer by) { return new DamageSource(by.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(KIND), by, by); }

    /** Animals nobody owns and nobody named. The full release takes them with their land, but not from the pens around a house. */
    private static boolean wildlife(LivingEntity e) { return (e instanceof Animal || e instanceof WaterAnimal || e instanceof AmbientCreature) && !e.hasCustomName() && !(e instanceof Enemy) && LuminousTalk.master(e) == null; }

    private static final class Blast {
        final ServerPlayer by;
        final ServerLevel level;
        final Vec3 at;
        final double radius, damage;
        final Strike strike;
        final LightBox box;
        final Crater crater;
        final int wait, spread;
        final Set<UUID> hit = new HashSet<>();
        int age;

        Blast(ServerPlayer by, Vec3 at, double radius, double damage, Strike strike, LightBox box, Crater crater) {
            this.by = by;
            this.level = by.serverLevel();
            this.at = at;
            this.radius = radius;
            this.damage = damage;
            this.strike = strike;
            this.box = box;
            this.crater = crater;
            this.wait = ShadowRules.wait(strike);
            this.spread = ShadowRules.spread(strike);
        }

        /** False when it is over. */
        boolean tick() {
            age++;
            if (by.isRemoved() || by.level() != level) return false;
            if (age < wait) return true;
            boolean biome = strike == Strike.BIOME;
            if (age == wait && strike != Strike.QUIET && strike != Strike.RECOVERY) {
                loud(level, at, SoundEvents.GENERIC_EXPLODE.value(), biome ? 40 : 5, biome ? 0.35f : 0.5f);
                loud(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, biome ? 40 : 4, biome ? 0.4f : 0.6f);
                if (biome) loud(level, at, SoundEvents.WITHER_DEATH, 20, 0.4f);
            }
            if (crater != null && age == wait) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 8), e -> e instanceof Player || LuminousTalk.master(e) != null))
                e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, spread + 200, 0, false, false)); // the ground goes, friends float down
            if (biome && age == wait + spread / 2) loud(level, at, SoundEvents.GENERIC_EXPLODE.value(), 40, 0.25f);
            double front = radius * ShadowRules.front((age - wait + 1) / (double) spread);
            if (strike == Strike.RECOVERY) { heal(front); return age < wait + spread; }
            DamageSource source = source(by);
            AABB room = box != null ? box.room() : new AABB(at, at).inflate(front + 2);
            int left = 24; // a whole herd at once would make everybody wait
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, room, e -> !hit.contains(e.getUUID()) && (ShadowSlime.enemy(by, e) || biome && wildlife(e) && crater != null && !crater.spares(e.getBlockX(), e.getBlockZ())))) {
                double far = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
                if (far > (box != null ? front * 1.8 : front) || left-- <= 0) continue;
                hit.add(e.getUUID());
                e.invulnerableTime = 0;
                double part = box != null ? 1 : 1 - 0.35 * Math.min(1, far / radius);
                if (!e.hurt(source, (float) (damage * part)) || strike == Strike.QUIET) continue;
                Vec3 away = new Vec3(e.getX() - at.x, 0, e.getZ() - at.z).normalize();
                double push = biome ? 2.2 : 1.1;
                e.push(away.x * push, biome ? 0.9 : 0.45, away.z * push);
                e.hurtMarked = true;
            }
            return age < wait + spread + REST;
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
        if (!LightBox.ALL.isEmpty()) LightBox.ALL.removeIf(b -> !b.tick());
        if (!BLASTS.isEmpty()) for (Blast b : List.copyOf(BLASTS)) if (!b.tick()) BLASTS.remove(b);
        ShadowMoves.tick();
        if (!CRATERS.isEmpty()) CRATERS.removeIf(c -> {
            if (c.tick()) return false;
            TensuraHearthwrightMod.LOGGER.info("[Shadow Slime] crater finished: {} blocks, longest tick {} ms", c.gone, c.longest / 1_000_000.0);
            return true;
        });
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BLASTS.clear();
        CRATERS.clear();
        LightBox.ALL.clear();
        ShadowMoves.clear();
    }
}
