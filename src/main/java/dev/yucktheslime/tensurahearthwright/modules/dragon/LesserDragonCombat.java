package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonMeteorEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonSpikeEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonAttacks;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GroundBlocks;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Breaths and wind attacks of the lesser dragons, one instance per dragon, server side.
 * Cave Drake: rock breath, stone spikes, boulders. Marsh Drake: poison breath, mud bombs, mud geysers.
 * Gale Wyvern: wind charge blast, wing tornado, wind blades.
 */
public final class LesserDragonCombat {
    public enum Move {
        BREATH(86), WIND_BLAST(54), WING_TORNADO(33), STONE_SPIKES(36), BOULDERS(26), MUD_BOMBS(31), MUD_GEYSERS(36), WIND_BLADES(26);
        public final int ticks;
        Move(int ticks) { this.ticks = ticks; }
    }

    private static final int CHARGE = 29, BREATH_END = 61;
    private static final double BREATH_REACH = 11, BLAST_REACH = 36;

    private Move move;
    private int t, cooldown = 60;
    private Move last;
    private Vec3 bolt, boltStep;

    /** Runs once per tick. True while an attack is playing, so the dragon's older special attack waits its turn. */
    public boolean tick(SecondaryDragonEntity dragon, LivingEntity target, boolean busy) {
        if (!(dragon.level() instanceof ServerLevel level)) return false;
        flyBolt(level, dragon);
        if (move == null) {
            if (cooldown > 0) { cooldown--; return false; }
            if (busy || target == null || !target.isAlive() || !dragon.hasLineOfSight(target)) return false;
            List<Move> options = choices(dragon.getSpecies(), dragon.distanceTo(target), last);
            if (options.isEmpty()) return false;
            move = options.get(dragon.getRandom().nextInt(options.size()));
            t = 0;
        }
        dragon.getNavigation().stop();
        if (target != null && target.isAlive()) dragon.getLookControl().setLookAt(target, 12f, 25f);
        switch (move) {
            case BREATH -> breath(level, dragon);
            case WIND_BLAST -> windBlast(level, dragon, target);
            case WING_TORNADO -> cast(dragon, target, "wing_buffet", 16, () -> DragonAttacks.tornado(level, dragon, target, TornadoEntity.Style.WIND, 7.5f, 2.4f, 110, 2.5f, 0.24));
            case STONE_SPIKES -> cast(dragon, target, "slam", 18, () -> DragonAttacks.spikeLanes(level, dragon, target, DragonSpikeEntity.Kind.STONE, 1, 9, 2.6f, 7));
            case BOULDERS -> cast(dragon, target, "claw_swipe_right", 12, () -> DragonAttacks.lob(level, dragon, target, DragonMeteorEntity.Kind.ROCK, 2, 1.4f, 8));
            case MUD_BOMBS -> cast(dragon, target, "spit", 14, () -> DragonAttacks.lob(level, dragon, target, DragonMeteorEntity.Kind.MUD, 4, 0.9f, 5));
            case MUD_GEYSERS -> cast(dragon, target, "tail_whip", 16, () -> DragonAttacks.mudGeysers(level, dragon, target, 1));
            case WIND_BLADES -> cast(dragon, target, "claw_swipe_left", 12, () -> DragonAttacks.windBlades(level, dragon, target, 3, 26, 6));
        }
        if (++t >= move.ticks) {
            last = move;
            cooldown = move == Move.WING_TORNADO ? 130 : 80;
            move = null;
        }
        return true;
    }

    /** Everything this dragon can use from here, except the attack it just used. */
    static List<Move> choices(String species, double distance, Move last) {
        List<Move> out = new ArrayList<>();
        switch (species) {
            case "gale_wyvern" -> {
                if (distance >= 4 && distance <= BLAST_REACH) out.add(Move.WIND_BLAST);
                if (distance <= 18) out.add(Move.WING_TORNADO);
                if (distance <= 24) out.add(Move.WIND_BLADES);
            }
            case "marsh_drake" -> {
                if (distance <= BREATH_REACH - 1) out.add(Move.BREATH);
                if (distance >= 4 && distance <= 24) out.add(Move.MUD_BOMBS);
                if (distance <= 20) out.add(Move.MUD_GEYSERS);
            }
            default -> {
                if (distance <= BREATH_REACH - 1) out.add(Move.BREATH);
                if (distance <= 18) out.add(Move.STONE_SPIKES);
                if (distance >= 5 && distance <= 26) out.add(Move.BOULDERS);
            }
        }
        out.remove(last);
        return out;
    }

    /** Plays the clip and lets the attack go at the moment the body does. */
    private void cast(SecondaryDragonEntity dragon, LivingEntity target, String clip, int release, Runnable attack) {
        if (t == 0) dragon.playAttackClip(clip, move.ticks);
        if (t == release && target != null && target.isAlive()) attack.run();
    }

    private void breath(ServerLevel level, SecondaryDragonEntity dragon) {
        boolean marsh = "marsh_drake".equals(dragon.getSpecies());
        if (t == 0) dragon.playAttackClip("breath_charge", CHARGE + 1);
        if (t == CHARGE) {
            dragon.playAttackClip("breath_loop", BREATH_END - CHARGE + 1);
            sound(level, dragon, SoundEvents.ENDER_DRAGON_GROWL, 0.8f, marsh ? 1.5f : 1.1f);
        }
        if (t == BREATH_END) dragon.playAttackClip("breath_release", Move.BREATH.ticks - BREATH_END);
        if (t < CHARGE || t >= BREATH_END) return;

        Vec3 mouth = mouth(dragon), aim = dragon.getViewVector(1.0f);
        ParticleOptions main = marsh ? ParticleTypes.SNEEZE : new BlockParticleOption(ParticleTypes.BLOCK, GroundBlocks.under(level, dragon.position(), dragon.position()));
        ParticleOptions extra = marsh ? ParticleTypes.ITEM_SLIME : ParticleTypes.DUST_PLUME;
        for (int i = 0; i < 12; i++) {
            // fills the cone from mouth to tip, so it reads as one stream
            double along = dragon.getRandom().nextDouble() * BREATH_REACH, wide = 0.15 + along * 0.22;
            Vec3 at = mouth.add(aim.scale(along)).add(spread(dragon) * wide, spread(dragon) * wide, spread(dragon) * wide);
            level.sendParticles(i % 3 == 0 ? extra : main, at.x, at.y, at.z, 0, aim.x, aim.y, aim.z, 0.45);
        }
        if ((t - CHARGE) % 10 != 0) return;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, dragon.getBoundingBox().inflate(BREATH_REACH + 1), v -> hits(dragon, v))) {
            if (!inCone(mouth, aim, e.getBoundingBox().getCenter(), BREATH_REACH) || !dragon.hasLineOfSight(e)) continue;
            if (!e.hurt(dragon.damageSources().mobAttack(dragon), 5.0f)) continue;
            if (marsh) e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), dragon);
            else e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), dragon);
        }
    }

    static boolean inCone(Vec3 from, Vec3 aim, Vec3 point, double reach) {
        Vec3 to = point.subtract(from);
        double along = to.dot(aim);
        if (along < -0.5 || along > reach) return false;
        return to.subtract(aim.scale(along)).length() <= 1.2 + Math.max(0, along) * 0.35;
    }

    private void windBlast(ServerLevel level, SecondaryDragonEntity dragon, LivingEntity target) {
        if (t == 0) dragon.playAttackClip("breath_charge", CHARGE + 1);
        if (t < CHARGE) {
            Vec3 m = mouth(dragon);
            if (t % 3 == 0) level.sendParticles(ParticleTypes.SMALL_GUST, m.x, m.y, m.z, 2, 0.5, 0.5, 0.5, 0);
            return;
        }
        if (t > CHARGE) return;
        dragon.playAttackClip("breath_release", Move.WIND_BLAST.ticks - CHARGE);
        bolt = mouth(dragon);
        Vec3 at = target != null && target.isAlive() ? target.getBoundingBox().getCenter() : bolt.add(dragon.getViewVector(1.0f));
        boltStep = at.subtract(bolt).normalize().scale(1.5);
        boltTicks = (int) (BLAST_REACH / 1.5);
        sound(level, dragon, SoundEvents.BREEZE_SHOOT, 2.0f, 0.6f);
    }

    private int boltTicks;

    /** The blast is a fast ball of wind that bursts on the first thing it touches. */
    private void flyBolt(ServerLevel level, SecondaryDragonEntity dragon) {
        if (bolt == null) return;
        Vec3 next = bolt.add(boltStep);
        HitResult wall = level.clip(new ClipContext(bolt, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, dragon));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) next = wall.getLocation();
        Vec3 from = bolt, to = next;
        boolean touched = !level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(from, to).inflate(1.0), v -> hits(dragon, v)).isEmpty();
        level.sendParticles(ParticleTypes.GUST, to.x, to.y, to.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CLOUD, to.x, to.y, to.z, 4, 0.3, 0.3, 0.3, 0.02);
        bolt = next;
        if (!blocked && !touched && --boltTicks > 0) return;

        bolt = null;
        level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, to.x, to.y, to.z, 1, 0, 0, 0, 0);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 2.0f, 0.7f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(to, to).inflate(4.5), v -> hits(dragon, v))) {
            Vec3 away = e.getBoundingBox().getCenter().subtract(to);
            double near = 1 - Math.min(1, away.length() / 5.5);
            if (near <= 0) continue;
            e.hurt(dragon.damageSources().mobAttack(dragon), (float) (4 + 8 * near));
            Vec3 flat = new Vec3(away.x, 0, away.z);
            Vec3 push = (flat.lengthSqr() < 0.01 ? boltStep : flat).normalize().scale(0.5 + near);
            e.push(push.x, 0.45 + 0.5 * near, push.z);
            e.hurtMarked = true;
        }
    }

    private static boolean hits(SecondaryDragonEntity dragon, LivingEntity e) { return DragonHits.canHit(dragon, e); }

    private static Vec3 mouth(SecondaryDragonEntity dragon) {
        return dragon.getEyePosition().add(dragon.getViewVector(1.0f).scale(dragon.getBbWidth() * 0.5 + 1.2));
    }

    private static double spread(SecondaryDragonEntity dragon) { return dragon.getRandom().nextDouble() * 2 - 1; }

    private static void sound(ServerLevel level, SecondaryDragonEntity dragon, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }
}
