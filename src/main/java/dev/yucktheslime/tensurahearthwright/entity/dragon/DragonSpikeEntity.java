package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GroundBlocks;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One cluster of spikes (stone ones copy the block they rise from): a warning circle, then it shoots up, stands for two seconds and sinks. It isn't solid and changes no blocks. */
public class DragonSpikeEntity extends Entity {
    public enum Kind {
        ICE(0xBFEFFF, "packed_ice"), STONE(0xFF8A1E, "stone"), CRYSTAL(0xC04BFF, "crying_obsidian");
        public final int color;
        public final String block;
        Kind(int color, String block) { this.color = color; this.block = block; }
        public static Kind of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public static final int STAND = 40, SINK = 10;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(DragonSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(DragonSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(DragonSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockState> GROUND = SynchedEntityData.defineId(DragonSpikeEntity.class, EntityDataSerializers.BLOCK_STATE);
    private LivingEntity caster;
    private float damage;

    public DragonSpikeEntity(EntityType<? extends DragonSpikeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static void spawn(ServerLevel level, LivingEntity caster, Vec3 at, Kind kind, float height, int delay, float damage) {
        DragonSpikeEntity s = new DragonSpikeEntity(TornadoRegistry.spike(), level);
        s.caster = caster;
        s.damage = damage;
        s.entityData.set(KIND, kind.ordinal());
        s.entityData.set(HEIGHT, height);
        s.entityData.set(DELAY, delay);
        if (kind == Kind.STONE) s.entityData.set(GROUND, GroundBlocks.under(level, at, caster.position()));
        s.setPos(at.x, at.y, at.z);
        level.addFreshEntity(s);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(HEIGHT, 4f);
        builder.define(DELAY, 12);
        builder.define(GROUND, Blocks.STONE.defaultBlockState());
    }

    public Kind kind() { return Kind.of(this.entityData.get(KIND)); }
    /** The block a stone spike is made of. */
    public BlockState ground() { return this.entityData.get(GROUND); }
    public float spikeHeight() { return this.entityData.get(HEIGHT); }

    /** 0 = under the ground, 1 = fully out. Shoots up in three ticks. */
    public static float out(float age, int delay) {
        float t = age - delay;
        if (t <= 0) return 0;
        if (t < 3) return t / 3f * 1.12f;
        if (t < 6) return 1.12f - (t - 3) / 3f * 0.12f;
        return Math.max(0, Math.min(1, (STAND + SINK - t) / SINK));
    }

    public float out(float partial) { return out(this.tickCount + partial, this.entityData.get(DELAY)); }

    @Override
    public void tick() {
        super.tick();
        int delay = this.entityData.get(DELAY);
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.tickCount < delay && this.tickCount % 5 == 1) DragonHits.warn(level, position(), 1.1, kind().color);
        if (this.tickCount == delay + 1) hit(level);
        if (this.tickCount > delay + STAND + SINK) this.discard();
    }

    private void hit(ServerLevel level) {
        float h = spikeHeight();
        AABB box = new AABB(getX() - 1.2, getY() - 0.5, getZ() - 1.2, getX() + 1.2, getY() + h * 0.8, getZ() + 1.2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, v -> DragonHits.canHit(caster, v))) {
            if (!e.hurt(DragonHits.source(this, caster), damage)) continue; // the usual half second of safety stops double hits
            DragonHits.push(e, position(), 0.25, 0.65);
            switch (kind()) {
                case ICE -> {
                    e.setTicksFrozen(e.getTicksRequiredToFreeze() + 100);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), caster);
                }
                case STONE -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), caster);
                case CRYSTAL -> e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), caster);
            }
        }
        if (kind() == Kind.STONE) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground()), getX(), getY() + 0.3, getZ(), 14, 0.6, 0.3, 0.6, 0.15);
        level.playSound(null, getX(), getY(), getZ(), kind() == Kind.STONE ? ground().getSoundType().getBreakSound() : SoundEvents.GLASS_BREAK,
            SoundSource.HOSTILE, 0.9f, 0.6f + this.random.nextFloat() * 0.3f);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
