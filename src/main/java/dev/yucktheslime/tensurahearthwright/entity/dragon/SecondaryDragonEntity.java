package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossAction;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossPhase;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossSpellController;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossHardeningRules;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import dev.yucktheslime.tensurahearthwright.modules.boss.FlightStuckWatchdog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Locale;

/**
 * Secondary Drakes & Wyvern (explicitly non-True Dragon species):
 * - cave_drake (quadruped burrower + seismic slam, EARTH affinity)
 * - marsh_drake (amphibious lunger + spit, ELEMENTAL affinity)
 * - gale_wyvern (2-hind-leg + winged-forelimb aerial strafer, WIND affinity)
 */
public class SecondaryDragonEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<String> DATA_SPECIES =
        SynchedEntityData.defineId(SecondaryDragonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_CLIP =
        SynchedEntityData.defineId(SecondaryDragonEntity.class, EntityDataSerializers.STRING);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final FlightStuckWatchdog flightWatchdog = new FlightStuckWatchdog();
    private int specialCooldown = 40;
    private int clipTimer = 0;
    private final dev.yucktheslime.tensurahearthwright.modules.dragon.LesserDragonCombat combat =
        new dev.yucktheslime.tensurahearthwright.modules.dragon.LesserDragonCombat();

    public SecondaryDragonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 65;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 140.0)
            .add(Attributes.MOVEMENT_SPEED, 0.32)
            .add(Attributes.ATTACK_DAMAGE, 11.0)
            .add(Attributes.ARMOR, 8.0)
            .add(Attributes.FOLLOW_RANGE, 36.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIES, "cave_drake");
        builder.define(DATA_CLIP, "idle");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public void configureSpecies(String rawSpecies) {
        String sp = normalizeSpecies(rawSpecies);
        this.entityData.set(DATA_SPECIES, sp);
        String name = switch (sp) {
            case "marsh_drake" -> "Marsh Drake";
            case "gale_wyvern" -> "Gale Wyvern";
            default -> "Cave Drake";
        };
        this.setCustomName(Component.literal(name));
        this.setPersistenceRequired();
    }

    public static String normalizeSpecies(String raw) {
        if (raw == null) return "cave_drake";
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "marsh_drake", "gale_wyvern", "cave_drake" -> raw.trim().toLowerCase(Locale.ROOT);
            default -> "cave_drake";
        };
    }

    public void playAttackClip(String clip, int ticks) {
        this.entityData.set(DATA_CLIP, clip);
        this.clipTimer = Math.max(1, ticks);
    }

    public String getSpecies() { return this.entityData.get(DATA_SPECIES); }
    public ElementalAffinity getElementalAffinity() { return ElementalAffinity.fromId(getSpecies()); }

    /** Hardening 1: Frustum culling inflation covering gale_wyvern wingspan and adult drake tails. */
    public static double cullingInflationForSpecies(String species) {
        return BossHardeningRules.secondaryDragonCullingInflation(species);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double inflate = cullingInflationForSpecies(getSpecies());
        return super.getBoundingBoxForCulling().inflate(inflate, Math.max(4.0, inflate * 0.6), inflate);
    }

    /** Hardening 2: Secondary adult dragons/wyverns cannot be trapped in boats or minecarts. */
    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return BossHardeningRules.allowVehicleRiding();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !SuperPatchConfig.BOSS_AI_ENABLED.get()) return;

        if (clipTimer > 0) {
            clipTimer--;
            if (clipTimer == 0) this.entityData.set(DATA_CLIP, "idle");
        }
        if (specialCooldown > 0) specialCooldown--;

        LivingEntity target = this.getTarget();

        // Hardening 2: Crush colliding boats/minecarts when active in combat
        if (target != null && target.isAlive() && (this.tickCount % 5 == 0) && this.level() instanceof ServerLevel slVeh) {
            AABB box = this.getBoundingBox().inflate(1.8, 0.8, 1.8);
            for (Boat boat : slVeh.getEntitiesOfClass(Boat.class, box)) {
                boat.hurt(this.damageSources().mobAttack(this), 100.0f);
                if (boat.isAlive()) boat.discard();
            }
            for (AbstractMinecart cart : slVeh.getEntitiesOfClass(AbstractMinecart.class, box)) {
                cart.hurt(this.damageSources().mobAttack(this), 100.0f);
                if (cart.isAlive()) cart.discard();
            }
        }

        // Hardening 4: 40-tick flight stuck-velocity watchdog for airborne gale_wyvern
        if ("gale_wyvern".equals(getSpecies())) {
            boolean wyvernAirborne = !this.onGround();
            if (flightWatchdog.tickAndCheckStuck(wyvernAirborne, this.getX(), this.getY(), this.getZ())) {
                Vec3 horiz = (target != null)
                    ? new Vec3(target.getX() - this.getX(), 0.0, target.getZ() - this.getZ())
                    : new Vec3(this.random.nextDouble() - 0.5, 0.0, this.random.nextDouble() - 0.5);
                Vec3 dir = horiz.lengthSqr() > 0.001 ? horiz.normalize().scale(0.6) : new Vec3(0.6, 0.0, 0.0);
                this.setDeltaMovement(dir.x, 0.8, dir.z);
                this.hasImpulse = true;
            }
        }

        // Breaths and wind attacks. The older special attack below waits until they are done.
        if (combat.tick(this, target, clipTimer > 0)) specialCooldown = Math.max(specialCooldown, 50);

        if (target != null && target.isAlive() && specialCooldown <= 0 && clipTimer <= 0 && this.level() instanceof ServerLevel sl) {
            double dist = this.distanceTo(target);
            if (dist <= 18.0) {
                switch (getSpecies()) {
                    case "cave_drake" -> {
                        this.entityData.set(DATA_CLIP, "burrow");
                        clipTimer = 56;
                        BossSpellController.executeAction(sl, this, target, BossAction.SEISMIC_SLAM, ElementalAffinity.EARTH, BossPhase.TERRITORIAL);
                    }
                    case "marsh_drake" -> {
                        this.entityData.set(DATA_CLIP, "lunge");
                        clipTimer = 29;
                        BossSpellController.executeAction(sl, this, target, BossAction.BREATH_SWEEP, ElementalAffinity.ELEMENTAL, BossPhase.TERRITORIAL);
                    }
                    case "gale_wyvern" -> {
                        this.entityData.set(DATA_CLIP, "dive_swoop");
                        clipTimer = 49;
                        BossSpellController.executeAction(sl, this, target, BossAction.AERIAL_DIVE_SWOOP, ElementalAffinity.WIND, BossPhase.AWAKENED);
                    }
                }
                specialCooldown = 80;
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("HwSpecies", getSpecies());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HwSpecies")) configureSpecies(tag.getString("HwSpecies"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        final DragonAnimationPlayback playback = new DragonAnimationPlayback();
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            boolean walking = playback.walking(state.isMoving(), this.tickCount);
            String prefix = "animation." + getSpecies() + ".";
            String clip = this.entityData.get(DATA_CLIP);
            if (clip != null && !clip.isEmpty() && !clip.equals("idle")) {
                return state.setAndContinue(playback.clip(prefix, clip, clip.equals("breath_loop")));
            }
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
