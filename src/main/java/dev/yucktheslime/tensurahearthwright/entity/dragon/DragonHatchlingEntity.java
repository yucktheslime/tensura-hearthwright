package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.modules.boss.DragonPactService;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Locale;
import java.util.UUID;

/**
 * Age-appropriate True Dragon Hatchling (storm, frost, scorch, chaos).
 * Supports imprinting and bonding toward Path 2 (RAISED_FROM_HATCHLING) of DragonPactService.
 */
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;

public class DragonHatchlingEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<String> DATA_ELEMENT =
        SynchedEntityData.defineId(DragonHatchlingEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_BOND =
        SynchedEntityData.defineId(DragonHatchlingEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private UUID imprintedOwner;

    /** v0.6.3: ritual Chaos Dragon baby grows into a chaos True Dragon over time (3 in-game days). */
    public static final int CHAOS_GROWTH_TICKS = 72000;
    private boolean ritualChaosBaby = false;
    private int growthTicks = 0;

    public void markRitualChaosBaby() {
        this.ritualChaosBaby = true;
        this.growthTicks = 0;
    }

    public boolean isRitualChaosBaby() { return ritualChaosBaby; }
    public int getGrowthTicks() { return growthTicks; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || !ritualChaosBaby || !(this.level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        growthTicks++;
        // Growing up is handled by DragonGrowthHandler, for every element.
    }

    /** In-place maturation of the raised Chaos hatchling into the adult chaos True Dragon (no egg/ritual change). */
    public TrueDragonEntity growIntoChaosTrueDragon(net.minecraft.server.level.ServerLevel sl) {
        TrueDragonEntity dragon = ModEntities.TRUE_DRAGON.get().create(sl);
        ritualChaosBaby = false;
        if (dragon != null) {
            dragon.configureSpecies("chaos", false);
            dragon.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0f);
            if (imprintedOwner != null) {
                dragon.bindPact(imprintedOwner, dev.yucktheslime.tensurahearthwright.modules.boss.PactPath.RAISED_FROM_HATCHLING);
            }
            sl.addFreshEntity(dragon);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL,
                this.getX(), this.getY() + 1.0, this.getZ(), 60, 1.0, 1.0, 1.0, 0.1);
            sl.playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.7f);
        }
        this.discard();
        return dragon;
    }

    public DragonHatchlingEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 40.0)
            .add(Attributes.MOVEMENT_SPEED, 0.28)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ELEMENT, "storm");
        builder.define(DATA_BOND, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public void configureElement(String rawElement, UUID owner) {
        String el = normalizeElement(rawElement);
        this.entityData.set(DATA_ELEMENT, el);
        this.imprintedOwner = owner;
        this.setCustomName(Component.literal(dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.title(el) + " Dragon Hatchling"));
        this.setPersistenceRequired();
    }

    public static String normalizeElement(String raw) {
        return dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.normalize(raw);
    }

    public String getElementId() { return this.entityData.get(DATA_ELEMENT); }
    public ElementalAffinity getElementalAffinity() { return ElementalAffinity.fromId(getElementId()); }
    public int getBondScore() { return this.entityData.get(DATA_BOND); }
    public UUID getImprintedOwner() { return imprintedOwner; }

    public int addBond(UUID playerId, int delta) {
        if (imprintedOwner == null) imprintedOwner = playerId;
        int next = Math.min(DragonPactService.HATCHLING_BOND_REQUIRED, Math.max(0, getBondScore() + delta));
        this.entityData.set(DATA_BOND, next);
        return next;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        if (imprintedOwner == null) imprintedOwner = player.getUUID();
        if (!imprintedOwner.equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("[Hearthwright] This hatchling is imprinted on another guardian.").withStyle(ChatFormatting.YELLOW));
            return InteractionResult.CONSUME;
        }
        int bond = addBond(player.getUUID(), 20);
        if (bond >= DragonPactService.HATCHLING_BOND_REQUIRED) {
            DragonPactService.PactResult res = DragonPactService.completeHatchlingPact(player.getUUID(), imprintedOwner, bond);
            player.sendSystemMessage(Component.literal("[Hearthwright] " + res.message()).withStyle(ChatFormatting.GOLD));
        } else {
            player.sendSystemMessage(Component.literal("[Hearthwright] Hatchling bond increased (" + bond + "/" + DragonPactService.HATCHLING_BOND_REQUIRED + ").").withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("HwElement", getElementId());
        tag.putInt("HwBond", getBondScore());
        if (imprintedOwner != null) tag.putUUID("HwOwner", imprintedOwner);
        tag.putBoolean("HwRitualChaosBaby", ritualChaosBaby);
        tag.putInt("HwGrowthTicks", growthTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HwElement")) this.entityData.set(DATA_ELEMENT, normalizeElement(tag.getString("HwElement")));
        if (tag.contains("HwBond")) this.entityData.set(DATA_BOND, tag.getInt("HwBond"));
        if (tag.hasUUID("HwOwner")) this.imprintedOwner = tag.getUUID("HwOwner");
        this.ritualChaosBaby = tag.getBoolean("HwRitualChaosBaby");
        this.growthTicks = tag.getInt("HwGrowthTicks");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        final DragonAnimationPlayback playback = new DragonAnimationPlayback();
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            boolean walking = playback.walking(state.isMoving(), this.tickCount);
            String prefix = "animation.hatchling_" + getElementId() + ".";
            if (walking) {
                return state.setAndContinue(playback.clip(prefix, "walk", true));
            }
            return state.setAndContinue(playback.clip(prefix, "idle", true));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }
}
