package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonMeteorEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonSpikeEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Every new dragon attack. Each one shows where it will land before it lands, and none of them break or burn blocks.
 * power is 1 for lesser dragons and grows with a True Dragon's phase.
 */
public final class DragonAttacks {
    private DragonAttacks() {}

    // ---- Storm

    /** Lightning falls again and again where the target is standing, plus a few strikes around it. */
    public static void lightningStorm(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        AttackQueue.repeat(caster, 0, 11, 9, i -> {
            if (!target.isAlive()) return false;
            double spread = i % 3 == 0 ? 0 : 7;
            Vec3 at = DragonHits.ground(level, target.position().add(rand(caster) * spread, 0, rand(caster) * spread), caster);
            if (at == null) return true;
            DragonHits.warn(level, at, 2.8, 0x9BE4FF);
            AttackQueue.later(caster, 16, () -> strike(level, caster, at, 2.8, 9 * power));
            return true;
        });
    }

    private static void strike(ServerLevel level, LivingEntity caster, Vec3 at, double radius, float damage) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(at.x, at.y, at.z);
            bolt.setVisualOnly(true); // the flash and thunder only, so nothing catches fire
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 40, radius * 0.4, 0.6, radius * 0.4, 0.4);
        for (LivingEntity e : DragonHits.around(level, caster, at.add(0, 1, 0), radius)) {
            e.hurt(DragonHits.source(caster, caster), damage);
            DragonHits.push(e, at, 0.4, 0.35);
        }
    }

    /** One arc of lightning that jumps from victim to victim, weaker each time. */
    public static void chainLightning(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        if (!DragonHits.canHit(caster, target)) return;
        Set<LivingEntity> done = new HashSet<>();
        LivingEntity[] now = {target};
        Vec3[] from = {caster.getEyePosition()};
        AttackQueue.repeat(caster, 0, 4, 6, i -> {
            LivingEntity e = now[0];
            Vec3 to = e.getBoundingBox().getCenter();
            line(level, from[0], to);
            e.hurt(DragonHits.source(caster, caster), (float) (12 * power * Math.pow(0.8, i)));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), caster);
            sound(level, to, SoundEvents.TRIDENT_RETURN, 1.5f, 1.6f);
            done.add(e);
            from[0] = to;
            LivingEntity next = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity n : DragonHits.around(level, caster, to, 9)) {
                double d = n.getBoundingBox().getCenter().distanceTo(to);
                if (!done.contains(n) && d < best) { best = d; next = n; }
            }
            now[0] = next;
            return next != null;
        });
    }

    private static void line(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = (int) Math.min(80, d.length() * 3) + 1;
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.add(d.scale(i / (double) n));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.12, 0.12, 0.12, 0.02);
        }
    }

    // ---- Spikes: ice for Frost, stone for the Cave Drake and the earth dragon, crystal for Chaos

    /** Lanes of spikes that race toward the target, each a little later than the one before. */
    public static void spikeLanes(ServerLevel level, LivingEntity caster, LivingEntity target, DragonSpikeEntity.Kind kind, int lanes, int length, float height, float damage) {
        Vec3 dir = DragonHits.flat(target.position().subtract(caster.position()));
        double start = caster.getBbWidth() * 0.5 + 1.5;
        for (int lane = 0; lane < lanes; lane++) {
            Vec3 d = DragonHits.turn(dir, (lane - (lanes - 1) / 2.0) * 22);
            for (int i = 0; i < length; i++) {
                Vec3 at = DragonHits.ground(level, caster.position().add(d.scale(start + i * 1.9)), caster);
                if (at != null) DragonSpikeEntity.spawn(level, caster, at, kind, height * (0.75f + 0.35f * i / length), 12 + i * 2, damage);
            }
        }
        sound(level, caster.position(), SoundEvents.WARDEN_ATTACK_IMPACT, 2f, 0.7f);
    }

    /** Two closing rings of crystals with a gap to run through, then one last crystal under anyone who stayed. */
    public static void spikeRing(ServerLevel level, LivingEntity caster, LivingEntity target, DragonSpikeEntity.Kind kind, float height, float damage) {
        AttackQueue.repeat(caster, 0, 18, 3, ring -> {
            if (ring == 2) {
                Vec3 at = DragonHits.ground(level, target.position(), caster);
                if (at != null) DragonSpikeEntity.spawn(level, caster, at, kind, height * 1.5f, 16, damage * 1.3f);
                return false;
            }
            double radius = ring == 0 ? 6.5 : 3.2;
            int count = ring == 0 ? 16 : 9, gap = caster.getRandom().nextInt(count);
            for (int i = 0; i < count; i++) {
                if (i == gap || i == (gap + 1) % count) continue;
                double a = i * Math.PI * 2 / count;
                Vec3 at = DragonHits.ground(level, target.position().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), caster);
                if (at != null) DragonSpikeEntity.spawn(level, caster, at, kind, height, 20, damage);
            }
            return target.isAlive();
        });
    }

    // ---- Frost

    /** A snowstorm that slowly follows the target, freezes and slows. */
    public static void blizzard(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        double radius = 8;
        Vec3[] center = {target.position()};
        AttackQueue.repeat(caster, 0, 5, 36, i -> {
            Vec3 to = target.position().subtract(center[0]);
            if (target.isAlive() && to.length() > 0.5) center[0] = center[0].add(to.normalize().scale(Math.min(0.55, to.length())));
            Vec3 c = center[0];
            level.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 3, c.z, 70, radius * 0.5, 2.2, radius * 0.5, 0.12);
            level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 4.5, c.z, 6, radius * 0.4, 0.6, radius * 0.4, 0.01);
            if (i % 4 == 0) {
                DragonHits.warn(level, c, radius, 0xCFEFFF);
                sound(level, c, SoundEvents.POWDER_SNOW_STEP, 3f, 0.6f);
                for (LivingEntity e : DragonHits.around(level, caster, c.add(0, 1, 0), radius)) {
                    e.hurt(DragonHits.source(caster, caster), 2.5f * power);
                    e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 80, e.getTicksFrozen() + 60));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), caster);
                }
            }
            return true;
        });
    }

    // ---- Things that fall or fly

    /** Burning rocks fall from high above, each with its own warning circle. */
    public static void meteors(ServerLevel level, LivingEntity caster, LivingEntity target, DragonMeteorEntity.Kind kind, int count, float size, float damage) {
        AttackQueue.repeat(caster, 0, 7, count, i -> {
            double spread = i % 3 == 0 ? 1 : 9;
            Vec3 at = DragonHits.ground(level, target.position().add(rand(caster) * spread, 0, rand(caster) * spread), caster);
            if (at != null) DragonMeteorEntity.spawn(level, caster, at.add(rand(caster) * 9, 30, rand(caster) * 9), at, kind, size, 26, 0, damage);
            return target.isAlive();
        });
    }

    /** Thrown from the mouth in an arc. shots land around the target. */
    public static void lob(ServerLevel level, LivingEntity caster, LivingEntity target, DragonMeteorEntity.Kind kind, int shots, float size, float damage) {
        Vec3 from = caster.getEyePosition().add(DragonHits.flat(target.position().subtract(caster.position())).scale(caster.getBbWidth() * 0.5 + 1));
        AttackQueue.repeat(caster, 0, 5, shots, i -> {
            double spread = i == 0 ? 0 : 3.5;
            Vec3 at = DragonHits.ground(level, target.position().add(rand(caster) * spread, 0, rand(caster) * spread), caster);
            if (at != null) DragonMeteorEntity.spawn(level, caster, from, at, kind, size, (int) Math.max(14, from.distanceTo(at) * 1.3), 5, damage);
            sound(level, from, SoundEvents.WITCH_THROW, 1.5f, 0.6f);
            return target.isAlive();
        });
    }

    /** Fast slices of wind in a fan. They go through everyone in the way. */
    public static void windBlades(ServerLevel level, LivingEntity caster, LivingEntity target, int blades, double reach, float damage) {
        Vec3 from = caster.getEyePosition(), aim = target.getBoundingBox().getCenter().subtract(from).normalize();
        for (int b = 0; b < blades; b++) {
            Vec3 flat = DragonHits.turn(DragonHits.flat(aim), (b - (blades - 1) / 2.0) * 13);
            double level3d = Math.sqrt(Math.max(0, 1 - aim.y * aim.y));
            Vec3 step = new Vec3(flat.x * level3d, aim.y, flat.z * level3d).scale(1.7);
            Vec3[] at = {from.add(step)};
            Set<LivingEntity> cut = new HashSet<>();
            AttackQueue.repeat(caster, b * 3, 1, (int) (reach / 1.7), i -> {
                Vec3 p = at[0];
                Vec3 side = new Vec3(-flat.z, 0, flat.x);
                for (int k = -2; k <= 2; k++) {
                    level.sendParticles(k == 0 ? ParticleTypes.SWEEP_ATTACK : ParticleTypes.CLOUD, p.x + side.x * k * 0.55, p.y, p.z + side.z * k * 0.55, 1, 0, 0, 0, 0);
                }
                for (LivingEntity e : DragonHits.around(level, caster, p, 1.6)) {
                    if (!cut.add(e)) continue;
                    e.hurt(DragonHits.source(caster, caster), damage);
                    DragonHits.push(e, caster.position(), 0.6, 0.2);
                }
                at[0] = p.add(step);
                return level.getBlockState(net.minecraft.core.BlockPos.containing(p)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(p)).isEmpty();
            });
        }
        sound(level, from, SoundEvents.PLAYER_ATTACK_SWEEP, 3f, 0.5f);
    }

    // ---- Marsh

    /** Mud bursts out of the ground under the target three times. Keep moving. */
    public static void mudGeysers(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        AttackQueue.repeat(caster, 0, 14, 3, i -> {
            Vec3 at = DragonHits.ground(level, target.position(), caster);
            if (at == null) return target.isAlive();
            DragonHits.warn(level, at, 2.4, 0x6B7A3A);
            AttackQueue.later(caster, 13, () -> {
                var mud = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.MUD.defaultBlockState());
                for (int k = 0; k < 6; k++) level.sendParticles(mud, at.x, at.y + k * 0.7, at.z, 16, 0.5, 0.3, 0.5, 0.25);
                sound(level, at, SoundEvents.MUD_BREAK, 3f, 0.6f);
                for (LivingEntity e : DragonHits.around(level, caster, at.add(0, 1, 0), 2.4)) {
                    e.hurt(DragonHits.source(caster, caster), 6 * power);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), caster);
                    DragonHits.push(e, at, 0, 0.85);
                }
            });
            return target.isAlive();
        });
    }

    // ---- Funnels

    public static void tornado(ServerLevel level, LivingEntity caster, LivingEntity target, TornadoEntity.Style style, float height, float radius, int life, float damage, double speed) {
        Vec3 to = target.position().subtract(caster.position()), dir = DragonHits.flat(to);
        double far = Math.sqrt(to.x * to.x + to.z * to.z);
        // Between the two, never right on top of the target. The void one opens under the target instead, slowly.
        double ahead = style == TornadoEntity.Style.VOID ? far : Math.max(caster.getBbWidth() * 0.5 + radius, Math.min(far - radius, 24));
        Vec3 at = caster.position().add(dir.scale(ahead));
        TornadoEntity.spawn(level, caster, target, new Vec3(at.x, target.getY(), at.z), style, height, radius, life, damage, speed);
    }

    static double rand(LivingEntity e) { return e.getRandom().nextDouble() * 2 - 1; }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
