package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * Faceted Hollow Elemental Dragon Egg (storm, frost, scorch, elemental, chaos).
 * Incubates and progresses through wobble/crack animation stages before hatching into an imprinted DragonHatchlingEntity.
 */
public class HollowDragonEggEntity extends Mob implements GeoEntity {
    public static final int INCUBATION_COMPLETE_TICKS = 6000;

    private static final EntityDataAccessor<String> DATA_ELEMENT =
        SynchedEntityData.defineId(HollowDragonEggEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_INCUBATION =
        SynchedEntityData.defineId(HollowDragonEggEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private UUID keeperUuid;
    /** v0.6.1: egg born from the player Ender Dragon Egg ritual; hatching awakens a chaos True Dragon. */
    private boolean ritualChaosEgg;

    public void markRitualChaosEgg() { this.ritualChaosEgg = true; }
    public boolean isRitualChaosEgg() { return ritualChaosEgg && "chaos".equals(getElementId()); }

    public HollowDragonEggEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 30.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ELEMENT, "storm");
        builder.define(DATA_INCUBATION, 0);
    }

    public void configureElement(String rawElement, UUID keeper) {
        String el = normalizeElement(rawElement);
        this.entityData.set(DATA_ELEMENT, el);
        this.keeperUuid = keeper;
        this.setCustomName(Component.literal("Hollow " + dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.title(el) + " Dragon Egg"));
    }

    public static String normalizeElement(String raw) {
        return dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.normalize(raw);
    }

    public String getElementId() { return this.entityData.get(DATA_ELEMENT); }
    public int getIncubationTicks() { return this.entityData.get(DATA_INCUBATION); }
    public void setIncubationTicks(int ticks) { this.entityData.set(DATA_INCUBATION, Math.max(0, ticks)); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        int next = getIncubationTicks() + 1;
        this.entityData.set(DATA_INCUBATION, next);

        if (next >= INCUBATION_COMPLETE_TICKS && this.level() instanceof ServerLevel sl) {
            hatch(sl);
        }
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        var result = dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonEggPickup.click(this, player, hand, keeperUuid);
        return result == net.minecraft.world.InteractionResult.PASS ? super.mobInteract(player, hand) : result;
    }

    public DragonHatchlingEntity hatch(ServerLevel sl) {
        boolean ritualChaos = isRitualChaosEgg();
        DragonHatchlingEntity hatchling = ModEntities.DRAGON_HATCHLING.get().create(sl);
        if (hatchling != null) {
            UUID owner = keeperUuid;
            if (owner == null) {
                Player nearest = sl.getNearestPlayer(this, 16.0);
                if (nearest != null) owner = nearest.getUUID();
            }
            hatchling.configureElement(ritualChaos ? "chaos" : getElementId(), ritualChaos && keeperUuid != null ? keeperUuid : owner);
            hatchling.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0f);
            sl.addFreshEntity(hatchling);
            if (ritualChaos) {
                // v0.6.3: the ritual Chaos Dragon Egg hatches a BABY Chaos Dragon that grows up over time.
                hatchling.markRitualChaosBaby();
                sl.playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.9f);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL,
                    this.getX(), this.getY() + 1.0, this.getZ(), 80, 1.0, 1.0, 1.0, 0.1);
                if (keeperUuid != null) {
                    net.minecraft.server.level.ServerPlayer keeper = sl.getServer().getPlayerList().getPlayer(keeperUuid);
                    if (keeper != null) {
                        keeper.sendSystemMessage(Component.literal("The Chaos Dragon Egg hatches - a Chaos Dragon hatchling awakens!")
                            .withStyle(net.minecraft.ChatFormatting.DARK_PURPLE, net.minecraft.ChatFormatting.BOLD));
                    }
                }
            }
        }
        this.discard();
        return hatchling;
    }

    /**
     * v0.6.1 legacy path (unused since v0.6.3): ritual Chaos Dragon Eggs now hatch a baby Chaos Dragon hatchling.
     */
    public TrueDragonEntity awakenChaosTrueDragon(ServerLevel sl) {
        TrueDragonEntity dragon = ModEntities.TRUE_DRAGON.get().create(sl);
        if (dragon != null) {
            dragon.configureSpecies("chaos", false);
            dragon.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0f);
            sl.addFreshEntity(dragon);
            sl.playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.7f);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL,
                this.getX(), this.getY() + 1.0, this.getZ(), 80, 1.0, 1.0, 1.0, 0.1);
            if (keeperUuid != null) {
                net.minecraft.server.level.ServerPlayer keeper = sl.getServer().getPlayerList().getPlayer(keeperUuid);
                if (keeper != null) {
                    keeper.sendSystemMessage(Component.literal("The Chaos Dragon Egg shatters - the Chaos Dragon awakens!")
                        .withStyle(net.minecraft.ChatFormatting.DARK_PURPLE, net.minecraft.ChatFormatting.BOLD));
                }
            }
        }
        this.discard();
        return dragon;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("HwElement", getElementId());
        tag.putInt("HwIncubation", getIncubationTicks());
        if (keeperUuid != null) tag.putUUID("HwKeeper", keeperUuid);
        tag.putBoolean("HwRitualChaos", ritualChaosEgg);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HwElement")) this.entityData.set(DATA_ELEMENT, normalizeElement(tag.getString("HwElement")));
        if (tag.contains("HwIncubation")) this.entityData.set(DATA_INCUBATION, tag.getInt("HwIncubation"));
        if (tag.hasUUID("HwKeeper")) this.keeperUuid = tag.getUUID("HwKeeper");
        this.ritualChaosEgg = tag.getBoolean("HwRitualChaos");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "egg", 4, state -> {
            int inc = getIncubationTicks();
            if (inc >= INCUBATION_COMPLETE_TICKS * 0.85) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.dragon_egg.hatching_crack"));
            }
            if (inc >= INCUBATION_COMPLETE_TICKS * 0.50) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.dragon_egg.wobble"));
            }
            return state.setAndContinue(RawAnimation.begin().thenLoop("animation.dragon_egg.idle_pulse"));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }
}
