package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TsunamiEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** The Water True Dragon's own attacks. Particles and pushes only: no water blocks are placed. */
public final class WaterAttacks {
    private WaterAttacks() {}

    /** Four columns of water burst up, each where the target stands when its circle appears. */
    public static void geysers(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        AttackQueue.repeat(caster, 0, 13, 4, i -> {
            Vec3 at = DragonHits.ground(level, target.position(), caster);
            if (at == null) return target.isAlive();
            DragonHits.warn(level, at, 2.8, 0x4FE0E8);
            AttackQueue.later(caster, 14, () -> {
                for (int k = 0; k < 12; k++) {
                    level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + k * 0.8, at.z, 30, 0.7, 0.4, 0.7, 0.3);
                    level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + k * 0.8, at.z, 6, 0.5, 0.3, 0.5, 0.05);
                }
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 24, 1.2, 0.2, 1.2, 0.08);
                DragonAttacks.sound(level, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 3f, 0.6f);
                for (LivingEntity e : DragonHits.around(level, caster, at.add(0, 1.5, 0), 2.8)) {
                    e.hurt(DragonHits.source(caster, caster), 8 * power);
                    e.clearFire();
                    DragonHits.push(e, at, 0.15, 1.05);
                }
            });
            return target.isAlive();
        });
    }

    /** The special move: a wave taller than the dragon rises behind it and rolls over everything ahead. Bigger still if the dragon stands in water or rain. */
    public static void tsunami(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        Vec3 dir = DragonHits.flat(target.position().subtract(caster.position()));
        boolean wet = caster.isInWaterOrRain();
        float height = wet ? 23f : 18f, width = wet ? 72f : 56f;
        TsunamiEntity.spawn(level, caster, caster.position().subtract(dir.scale(caster.getBbWidth() * 0.5 + 9)), dir, height, width, 150, 14 * power);
        DragonAttacks.sound(level, caster.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 5f, 0.5f);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(caster) < 90 * 90 && DragonHits.canHit(caster, p)) {
                p.displayClientMessage(Component.literal("A tsunami is rising! Get up high or behind a wall!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
            }
        }
    }

    /** A wall of water rolls out from the dragon, 13 blocks wide. It carries everyone it catches along with it. */
    public static void tidalWave(ServerLevel level, LivingEntity caster, LivingEntity target, float power) {
        Vec3 dir = DragonHits.flat(target.position().subtract(caster.position())), side = new Vec3(-dir.z, 0, dir.x), from = caster.position().add(dir.scale(caster.getBbWidth() * 0.5 + 1));
        Set<LivingEntity> hit = new HashSet<>();
        DragonAttacks.sound(level, from, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 4f, 0.4f);
        AttackQueue.repeat(caster, 0, 1, 34, i -> {
            for (int k = -6; k <= 6; k++) {
                Vec3 at = DragonHits.ground(level, from.add(dir.scale(i * 0.95)).add(side.scale(k)), caster);
                if (at == null) continue;
                double top = 3.4 - Math.abs(k) * 0.22;
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + top * 0.5, at.z, 9, 0.45, top * 0.35, 0.45, 0.1);
                if ((i + k) % 2 == 0) level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + top, at.z, 1, 0.3, 0.1, 0.3, 0.02);
                for (LivingEntity e : DragonHits.around(level, caster, at.add(0, 1.2, 0), 1.5)) {
                    if (hit.add(e)) {
                        e.hurt(DragonHits.source(caster, caster), 9 * power);
                        e.clearFire();
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), caster);
                    }
                    e.setDeltaMovement(dir.x * 0.85, Math.max(0.12, e.getDeltaMovement().y), dir.z * 0.85); // carried, not launched
                    e.hurtMarked = true;
                }
            }
            return true;
        });
    }
}
