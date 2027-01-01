package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Water True Dragon's special move. A wave taller than the dragon rises behind it, then rolls over everything in front. It sweeps people
 * along and slams them down when it lets go. Being above it, or behind a solid wall, saves you. It places no water and breaks no blocks.
 */
public class TsunamiEntity extends Entity {
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.INT);

    private static final double SPEED = 0.8;
    /** After this many ticks in the water, it lets go. */
    private static final int MAX_HOLD = 45;

    private final Map<UUID, Integer> held = new HashMap<>();
    private LivingEntity caster;
    private float damage = 14f;

    public TsunamiEntity(EntityType<? extends TsunamiEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /** dir is flat and one block long. */
    public static void spawn(ServerLevel level, LivingEntity caster, Vec3 at, Vec3 dir, float height, float width, int life, float damage) {
        TsunamiEntity wave = new TsunamiEntity(TornadoRegistry.tsunami(), level);
        wave.caster = caster;
        wave.damage = damage;
        wave.entityData.set(HEIGHT, height);
        wave.entityData.set(WIDTH, width);
        wave.entityData.set(HEADING, (float) Math.atan2(dir.z, dir.x));
        wave.entityData.set(LIFE, life);
        wave.setPos(at.x, at.y, at.z);
        level.addFreshEntity(wave);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEIGHT, 18f);
        builder.define(WIDTH, 56f);
        builder.define(HEADING, 0f);
        builder.define(LIFE, 150);
    }

    public float waveHeight() { return this.entityData.get(HEIGHT); }
    public float waveWidth() { return this.entityData.get(WIDTH); }
    public float heading() { return this.entityData.get(HEADING); }
    public int life() { return this.entityData.get(LIFE); }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > life()) {
            if (!this.level().isClientSide) this.discard();
            return;
        }
        double dx = Math.cos(heading()), dz = Math.sin(heading());
        if (this.level() instanceof ServerLevel level) {
            roll(dx, dz);
            sweep(level, dx, dz);
            if (this.tickCount == 1 || this.tickCount % 18 == 0) {
                level.playSound(null, getX(), getY() + 4, getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 6f, 0.3f + 0.1f * this.random.nextFloat());
                level.playSound(null, getX(), getY() + 4, getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 1.5f, 0.5f);
            }
            if (this.tickCount == life() - TsunamiShape.FALL) level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.5f);
        } else {
            spray(dx, dz);
        }
    }

    /** Forward, following the ground gently. */
    private void roll(double dx, double dz) {
        double v = TsunamiShape.speed(this.tickCount, SPEED);
        Vec3 next = position().add(dx * v, 0, dz * v);
        HitResult ground = this.level().clip(new ClipContext(next.add(0, 6, 0), next.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        double y = ground.getType() == HitResult.Type.MISS ? next.y - 0.3 : next.y + Math.max(-0.35, Math.min(0.35, ground.getLocation().y - next.y));
        this.setPos(next.x, y, next.z);
    }

    private void sweep(ServerLevel level, double dx, double dz) {
        double reach = waveWidth() / 2 + waveHeight(), v = TsunamiShape.speed(this.tickCount, SPEED);
        AABB box = new AABB(getX() - reach, getY() - 5, getZ() - reach, getX() + reach, getY() + waveHeight() + 2, getZ() + reach);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> DragonHits.canHit(caster, x))) {
            double ox = e.getX() - getX(), oz = e.getZ() - getZ(), forward = ox * dx + oz * dz, side = oz * dx - ox * dz;
            if (!TsunamiShape.inside(forward, side, e.getY() - getY(), waveHeight(), waveWidth(), this.tickCount, life())) continue;
            int time = held.getOrDefault(e.getUUID(), 0);
            if (time > MAX_HOLD) continue; // washed over, and safe from this wave now
            if (time == 0 && behindWall(e, dx, dz)) {
                held.put(e.getUUID(), MAX_HOLD + 1);
                level.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 1, e.getZ(), 40, 0.8, 0.8, 0.8, 0.2);
                continue;
            }
            held.put(e.getUUID(), ++time);
            double grip = 1 - Math.min(0.85, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.clearFire();
            e.fallDistance = 0;
            if (time == 1) {
                e.hurt(DragonHits.source(this, caster), damage);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), this);
            } else if (time % 15 == 0) {
                e.hurt(DragonHits.source(this, caster), damage * 0.25f);
            }
            if (time >= MAX_HOLD || this.tickCount >= life() - TsunamiShape.FALL) { // slammed down in front of it
                held.put(e.getUUID(), MAX_HOLD + 1);
                e.hurt(DragonHits.source(this, caster), damage * 0.4f);
                e.setDeltaMovement(dx * 1.1 * grip, 0.35 * grip, dz * 1.1 * grip);
            } else {
                double up = e.getY() - getY() < waveHeight() * 0.3 ? 0.22 : -0.02;
                e.setDeltaMovement(dx * v * grip, up * grip, dz * v * grip);
            }
            e.hurtMarked = true;
        }
    }

    /** Solid blocks close by, on the side the wave comes from, at both foot and head height. */
    private boolean behindWall(LivingEntity e, double dx, double dz) {
        for (double h : new double[] {0.4, e.getBbHeight() * 0.9}) {
            Vec3 from = new Vec3(e.getX(), e.getY() + h, e.getZ());
            if (this.level().clip(new ClipContext(from, from.add(-dx * 4, 0, -dz * 4), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS) return false;
        }
        return true;
    }

    /** Client only: foam off the lip and spray along the foot. */
    private void spray(double dx, double dz) {
        double strength = TsunamiShape.strength(this.tickCount, life()), curl = TsunamiShape.curl(this.tickCount);
        for (int i = 0; i < 46; i++) {
            double side = this.random.nextDouble() * 2 - 1, tall = waveHeight() * strength * TsunamiShape.along(side, this.tickCount);
            if (tall < 0.5) continue;
            boolean lip = i % 2 == 0;
            double[] p = TsunamiShape.point(lip ? 0.5 : 1.0, curl);
            double f = p[0] * tall, s = side * waveWidth() / 2, x = getX() + dx * f - dz * s, z = getZ() + dz * f + dx * s, y = getY() + p[1] * tall;
            this.level().addAlwaysVisibleParticle(lip ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, true, x, y + 0.3, z, dx * 0.5, lip ? 0.05 : 0.5, dz * 0.5);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = waveWidth() / 2 + waveHeight();
        return new AABB(getX() - r, getY() - 2, getZ() - r, getX() + r, getY() + waveHeight() + 2, getZ() + r);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 192.0 * 192.0; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
