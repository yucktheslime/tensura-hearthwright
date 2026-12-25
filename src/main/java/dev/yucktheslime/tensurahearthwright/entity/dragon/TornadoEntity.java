package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A funnel made by a dragon: wind, fire, or a void vortex that drags people in instead of lifting them. It chases the target, pulls in and lifts whoever it catches, then throws them. It never breaks blocks. */
public class TornadoEntity extends Entity {
    public enum Style { WIND, FIRE, VOID, WATER }

    private static final EntityDataAccessor<Integer> STYLE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);

    /** After this many ticks caught, a victim is thrown clear and can't be caught by this tornado again. */
    private static final int MAX_HOLD = 70;

    private final Map<UUID, Integer> held = new HashMap<>();
    private LivingEntity caster, target;
    private float damage = 2.0f;
    private double speed = 0.2;

    public TornadoEntity(EntityType<? extends TornadoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static void spawn(ServerLevel level, LivingEntity caster, LivingEntity target, Vec3 at, Style style, float height, float radius, int life, float damage, double speed) {
        TornadoEntity t = new TornadoEntity(TornadoRegistry.type(), level);
        t.caster = caster;
        t.target = target;
        t.damage = damage;
        t.speed = speed;
        t.entityData.set(STYLE, style.ordinal());
        t.entityData.set(HEIGHT, height);
        t.entityData.set(RADIUS, radius);
        t.entityData.set(LIFE, life);
        t.setPos(at.x, at.y, at.z);
        level.addFreshEntity(t);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STYLE, 0);
        builder.define(HEIGHT, 7.0f);
        builder.define(RADIUS, 2.2f);
        builder.define(LIFE, 100);
    }

    public Style style() { return Style.values()[Math.floorMod(this.entityData.get(STYLE), Style.values().length)]; }
    public float funnelHeight() { return this.entityData.get(HEIGHT); }
    public float funnelRadius() { return this.entityData.get(RADIUS); }
    public int life() { return this.entityData.get(LIFE); }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > life()) {
            if (!this.level().isClientSide) this.discard();
            return;
        }
        if (this.level() instanceof ServerLevel level) {
            follow();
            pull(level);
            if (style() == Style.VOID && this.tickCount == life() - 18) implode(level);
            if (this.tickCount % 20 == 1) {
                boolean huge = funnelHeight() > 15;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.HOSTILE, huge ? 4.0f : 1.5f, huge ? 0.5f : 0.8f);
            }
        } else {
            baseDust();
        }
    }

    /** Drifts toward the target and stays on the ground, climbing or dropping gently. */
    private void follow() {
        Vec3 step = Vec3.ZERO;
        if (target != null && target.isAlive() && target.level() == this.level()) {
            Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
            if (to.lengthSqr() > 0.25) step = to.normalize().scale(speed);
        }
        Vec3 next = position().add(step);
        HitResult ground = this.level().clip(new ClipContext(next.add(0, 3, 0), next.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        double y = ground.getType() == HitResult.Type.MISS ? next.y - 0.4 : next.y + Math.max(-0.4, Math.min(0.4, ground.getLocation().y - next.y));
        this.setPos(next.x, y, next.z);
    }

    private void pull(ServerLevel level) {
        double height = funnelHeight(), top = funnelRadius(), power = TornadoShape.strength(this.tickCount, life());
        double reach = top * 1.6 + 1;
        AABB box = new AABB(getX() - reach, getY() - 1, getZ() - reach, getX() + reach, getY() + height + 1, getZ() + reach);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, v -> DragonHits.canHit(caster, v))) {
            double h = (e.getY() - getY()) / height;
            double wall = style() == Style.VOID ? top : TornadoShape.radius(h, top);
            double dx = e.getX() - getX() - TornadoShape.bendX(Math.max(0, h), top, this.tickCount);
            double dz = e.getZ() - getZ() - TornadoShape.bendZ(Math.max(0, h), top, this.tickCount);
            if (dx * dx + dz * dz > Math.pow(wall * 1.5 + 1.2, 2)) continue;
            // a huge tornado lifts people high enough that the drop alone would kill them
            if (e.getY() - getY() > 9) e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false), this);
            int time = held.merge(e.getUUID(), 1, Integer::sum);
            if (time > MAX_HOLD && style() != Style.VOID) continue;
            double grip = power * (1 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
            Vec3 v = e.getDeltaMovement();
            if (time == MAX_HOLD && style() != Style.VOID) {
                double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                e.setDeltaMovement(dx / d * 1.2 * grip, 0.5 * grip, dz / d * 1.2 * grip);
                e.hurtMarked = true;
                continue;
            }
            double[] n = TornadoShape.swirl(v.x, v.y, v.z, dx, dz, h, wall, grip);
            if (style() == Style.VOID) { // sideways drag only, so running straight out still works
                double d = Math.max(0.6, Math.sqrt(dx * dx + dz * dz)), in = 0.085 * grip;
                n = new double[] {v.x * 0.9 - dx / d * in - dz / d * 0.03 * grip, v.y, v.z * 0.9 - dz / d * in + dx / d * 0.03 * grip};
            }
            e.setDeltaMovement(n[0], n[1], n[2]);
            if (style() == Style.FIRE && this.tickCount % 10 == 0) e.igniteForSeconds(3);
            e.hurtMarked = true; // sends the new motion to players
            e.fallDistance = 0;  // the fall only counts from where it lets go
            if (this.tickCount % 10 == 0 && power > 0.5) e.hurt(source(), damage);
        }
    }

    /** The void vortex closes: one hard hit for everyone still inside, thrown outward. */
    private void implode(ServerLevel level) {
        Vec3 mid = position().add(0, 1, 0);
        for (LivingEntity e : DragonHits.around(level, caster, mid, funnelRadius() * 0.7)) {
            e.hurt(source(), damage * 5);
            DragonHits.push(e, position(), 1.2, 0.6);
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, mid.x, mid.y + 1, mid.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, mid.x, mid.y, mid.z, 120, 1, 1, 1, 0.6);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 0.7f);
    }

    private DamageSource source() { return DragonHits.source(this, caster); }

    /** Client only: bits of the ground under the tornado fly around its foot. */
    private void baseDust() {
        BlockState under = this.level().getBlockState(this.blockPosition().below());
        double r = TornadoShape.radius(0.1, funnelRadius());
        int count = funnelHeight() > 15 ? 10 : 3;
        for (int i = 0; i < count; i++) {
            double a = this.random.nextDouble() * Math.PI * 2, d = r * (0.8 + this.random.nextDouble());
            double x = getX() + Math.cos(a) * d, z = getZ() + Math.sin(a) * d, y = getY() + this.random.nextDouble() * funnelHeight() * 0.15;
            if (style() == Style.WATER) {
                this.level().addParticle(ParticleTypes.SPLASH, x, y + 0.2, z, -Math.sin(a) * 0.4, 0.4, Math.cos(a) * 0.4);
                if (i % 3 == 0) this.level().addParticle(ParticleTypes.CLOUD, x, y, z, -Math.sin(a) * 0.25, 0.08, Math.cos(a) * 0.25);
                continue;
            }
            if (style() != Style.WIND) {
                this.level().addParticle(style() == Style.FIRE ? ParticleTypes.FLAME : ParticleTypes.REVERSE_PORTAL, x, y + 0.2, z, -Math.sin(a) * 0.2, 0.2, Math.cos(a) * 0.2);
                continue;
            }
            if (!under.isAir()) this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), x, y + 0.2, z, -Math.sin(a) * 0.4, 0.4, Math.cos(a) * 0.4);
            if (i % 3 == 0) this.level().addParticle(ParticleTypes.CLOUD, x, y, z, -Math.sin(a) * 0.25, 0.08, Math.cos(a) * 0.25);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = funnelRadius() * 1.5;
        return new AABB(getX() - r, getY(), getZ() - r, getX() + r, getY() + funnelHeight(), getZ() + r);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 192.0 * 192.0; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
