package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GroundBlocks;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A meteor, boulder or mud ball on a fixed path. Boulders are made of the block under the dragon. It bursts where its warning circle is and never changes blocks. */
public class DragonMeteorEntity extends Entity {
    public enum Kind {
        FIRE(0xFF7A2A), ROCK(0xFF8A1E), MUD(0x6B7A3A);
        public final int color;
        Kind(int color) { this.color = color; }
        public static Kind of(int i) { return values()[Math.floorMod(i, values().length)]; }
        public Block block() { return this == FIRE ? Blocks.MAGMA_BLOCK : this == ROCK ? Blocks.STONE : Blocks.MUD; }
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIME = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ARC = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> FROM = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> TO = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<BlockState> MADE_OF = SynchedEntityData.defineId(DragonMeteorEntity.class, EntityDataSerializers.BLOCK_STATE);
    private LivingEntity caster;
    private float damage;

    public DragonMeteorEntity(EntityType<? extends DragonMeteorEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static void spawn(ServerLevel level, LivingEntity caster, Vec3 from, Vec3 to, Kind kind, float size, int time, float arc, float damage) {
        DragonMeteorEntity m = new DragonMeteorEntity(TornadoRegistry.meteor(), level);
        m.caster = caster;
        m.damage = damage;
        m.entityData.set(KIND, kind.ordinal());
        m.entityData.set(SIZE, size);
        m.entityData.set(TIME, time);
        m.entityData.set(ARC, arc);
        m.entityData.set(FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
        m.entityData.set(TO, new Vector3f((float) to.x, (float) to.y, (float) to.z));
        m.entityData.set(MADE_OF, kind == Kind.ROCK ? GroundBlocks.under(level, caster.position(), to) : kind.block().defaultBlockState());
        m.setPos(from.x, from.y, from.z);
        level.addFreshEntity(m);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(SIZE, 2f);
        builder.define(TIME, 26);
        builder.define(ARC, 0f);
        builder.define(FROM, new Vector3f());
        builder.define(TO, new Vector3f());
        builder.define(MADE_OF, Blocks.STONE.defaultBlockState());
    }

    public Kind kind() { return Kind.of(this.entityData.get(KIND)); }
    public BlockState madeOf() { return this.entityData.get(MADE_OF); }
    public float size() { return this.entityData.get(SIZE); }

    /** Both sides follow the same path, so it moves smoothly without extra packets. */
    public Vec3 pathAt(double age) {
        double k = Math.max(0, Math.min(1, age / this.entityData.get(TIME)));
        Vector3f a = this.entityData.get(FROM), b = this.entityData.get(TO);
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k + this.entityData.get(ARC) * 4 * k * (1 - k), a.z + (b.z - a.z) * k);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 p = pathAt(this.tickCount);
        this.setPos(p.x, p.y, p.z);
        double radius = size() * 1.25 + 0.6;
        if (this.level() instanceof ServerLevel level) {
            Vector3f to = this.entityData.get(TO);
            if (this.tickCount % 5 == 1) DragonHits.warn(level, new Vec3(to.x, to.y, to.z), radius, kind().color);
            if (this.tickCount >= this.entityData.get(TIME)) { burst(level, p, radius); this.discard(); }
        } else {
            for (int i = 0; i < 4; i++) {
                double s = size() * 0.4;
                this.level().addParticle(kind() == Kind.FIRE ? (i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME) : ParticleTypes.POOF,
                    p.x + (this.random.nextDouble() - 0.5) * s * 2, p.y + (this.random.nextDouble() - 0.5) * s * 2, p.z + (this.random.nextDouble() - 0.5) * s * 2, 0, 0.05, 0);
            }
        }
    }

    private void burst(ServerLevel level, Vec3 at, double radius) {
        for (LivingEntity e : DragonHits.around(level, caster, at.add(0, 0.8, 0), radius)) {
            if (!e.hurt(DragonHits.source(this, caster), damage)) continue;
            DragonHits.push(e, at, 0.7, 0.45);
            switch (kind()) {
                case FIRE -> e.igniteForSeconds(4);
                case ROCK -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), caster);
                case MUD -> e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), caster);
            }
        }
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, madeOf()),
            at.x, at.y + 0.5, at.z, 60, radius * 0.4, 0.5, radius * 0.4, 0.3);
        level.sendParticles(kind() == Kind.FIRE ? ParticleTypes.LAVA : ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 24, radius * 0.4, 0.4, radius * 0.4, 0.1);
        if (size() > 1.8f) level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 3, radius * 0.3, 0.3, radius * 0.3, 0);
        if (kind() == Kind.ROCK) level.playSound(null, at.x, at.y, at.z, madeOf().getSoundType().getBreakSound(), SoundSource.HOSTILE, 2f, 0.6f);
        level.playSound(null, at.x, at.y, at.z, kind() == Kind.MUD ? SoundEvents.MUD_BREAK : SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.HOSTILE, 2f, 0.8f);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128.0 * 128.0; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
