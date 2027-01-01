package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossAction;
import dev.yucktheslime.tensurahearthwright.modules.boss.BreathAttackMode;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossCombatState;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossPhase;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossSpellController;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossTacticalBrain;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonBreathAnchor;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonBreathController;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonBreathResource;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonFormAdapter;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonIdentityData;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonMeleeReach;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonPactService;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossHardeningRules;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import dev.yucktheslime.tensurahearthwright.modules.boss.FlightStuckWatchdog;
import dev.yucktheslime.tensurahearthwright.modules.boss.GluttonyEscalationHandler;
import dev.yucktheslime.tensurahearthwright.modules.boss.RollingDpsCap;
import dev.yucktheslime.tensurahearthwright.modules.boss.PactPath;
import dev.yucktheslime.tensurahearthwright.modules.boss.PlayerCombatMemory;
import dev.yucktheslime.tensurahearthwright.modules.boss.TitledBossRegistry;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningConfig;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Primary True Dragon Boss Entity (storm, frost, scorch, elemental, chaos, base).
 * - Driven by BossTacticalBrain (3-phase state machine, PlayerCombatMemory, ThreatTable, dynamic counters)
 * - Synced GeckoLib animation controller playing all 31 approved v0.4.0 clips
 * - ServerBossEvent boss bar with dynamic phase color & style shifts
 * - Supports 3-path DragonPactService (explicitly rejecting feed-to-tame) & DragonFormAdapter
 */
public class TrueDragonEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<String> DATA_SPECIES =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_ACTIVE_CLIP =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_AIRBORNE =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_VISUAL_SCALE =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> DATA_DUEL = SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_TITLE =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<Boolean> DATA_HUMANOID_FORM =
        SynchedEntityData.defineId(TrueDragonEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
        Component.literal("True Dragon"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10
    );

    private BossTacticalBrain brain = new BossTacticalBrain(ElementalAffinity.STORM);
    private ElementalAffinity secondaryElement;
    private double mana = 200.0;
    private double maxMana = 200.0;
    public static final float MAX_SUFFOCATION_DAMAGE = BossHardeningRules.MAX_SUFFOCATION_DAMAGE;
    public static final int MIN_ACTION_LOCK_TICKS = BossHardeningRules.MIN_ACTION_LOCK_TICKS;
    public static final double BRAIN_TRACKING_RANGE = BossHardeningRules.BRAIN_TRACKING_RANGE;

    private final RollingDpsCap dpsCap = new RollingDpsCap();
    private final DragonBreathResource breathResource = new DragonBreathResource();
    private final FlightStuckWatchdog flightWatchdog = new FlightStuckWatchdog();
    private final dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonPilot pilot = new dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonPilot(this);
    /** Fighting another True Dragon: how long already, and how long it leaves the others alone afterwards. */
    private int rivalTime, rivalRest;

    private int actionTicksRemaining = 0;
    private int actionLockTicks = 0;
    private int decisionTicker = 0;
    private int formDwell = 180, formRetry = 240;
    /** What it costs to take human form in a fight, and how long it can't act while changing. */
    private static final double FORM_MANA = 50.0;
    private static final int FORM_LOCK = 48;
    private boolean lastCombatForm;
    private int battleYieldWindowTicks = 0;
    private int gluttonyStage = 0;
    private PendingTelegraphedCast pendingCast = null;

    private record PendingTelegraphedCast(
        BossAction action,
        ElementalAffinity element,
        BossPhase phase,
        UUID targetUuid,
        int ticksRemaining
    ) {
        PendingTelegraphedCast tickDown() {
            return new PendingTelegraphedCast(action, element, phase, targetUuid, ticksRemaining - 1);
        }
    }

    /**
     * Real length of each one-shot clip in ticks. v0.6.6 held clips for less time than they run (bite_lunge 20 of 29),
     * which cut them off and snapped the dragon back to idle: that was the attack twitching.
     */
    private static final Map<String, Integer> CLIP_TICKS = Map.ofEntries(
        Map.entry("bite_lunge", 24), Map.entry("claw_swipe_left", 30), Map.entry("claw_swipe_right", 30),
        Map.entry("tail_whip", 36), Map.entry("wing_buffet", 33), Map.entry("stagger_hit", 12),
        Map.entry("takeoff", 32), Map.entry("landing", 34), Map.entry("dive_swoop", 49),
        Map.entry("bank_left", 31), Map.entry("bank_right", 31), Map.entry("roar", 68),
        Map.entry("magic_cast_aoe", 50), Map.entry("ultimate_roar_cast", 63), Map.entry("breath_release", 16),
        Map.entry("dragon_to_humanoid_transform", 48), Map.entry("humanoid_to_dragon_transform", 48)
    );
    /** Ticks from clip start to visible contact, so melee damage lands when the hit is seen. */
    private static final Map<String, Integer> CONTACT_TICKS = Map.of(
        "bite_lunge", 11, "claw_swipe_left", 13, "claw_swipe_right", 13, "tail_whip", 17, "wing_buffet", 13
    );

    private final TrueDragonPart[] parts;

    public TrueDragonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.parts = TrueDragonPart.createAll(this);
        // Same id reservation the Ender Dragon uses, so the parts resolve on the client.
        this.setId(ENTITY_COUNTER.getAndAdd(this.parts.length + 1) + 1);
        this.xpReward = 250;
        this.setPersistenceRequired();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (this.parts == null) return; // called once by the Entity constructor
        for (int i = 0; i < this.parts.length; i++) this.parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() { return this.parts != null; }

    @Override
    public PartEntity<?>[] getParts() { return this.parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 750.0)
            .add(Attributes.MOVEMENT_SPEED, 0.34)
            .add(Attributes.ATTACK_DAMAGE, 26.0)
            .add(Attributes.ARMOR, 24.0)
            .add(Attributes.ARMOR_TOUGHNESS, 16.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIES, "storm");
        builder.define(DATA_ACTIVE_CLIP, "idle");
        builder.define(DATA_AIRBORNE, false);
        builder.define(DATA_VISUAL_SCALE, 1.35f);
        builder.define(DATA_DUEL, (byte) 0);
        builder.define(DATA_TITLE, "");
        builder.define(DATA_HUMANOID_FORM, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_VISUAL_SCALE.equals(key)) this.refreshDimensions();
        if (DATA_HUMANOID_FORM.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        if (isHumanoidForm()) {
            return net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 1.8f).withEyeHeight(1.62f);
        }
        return dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonGrowth.size(super.getDefaultDimensions(pose), getVisualScale());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            // In a fight and in the air DragonPilot decides where it goes.
            @Override public boolean canUse() { return getTarget() == null && !isAirborne() && super.canUse(); }
            @Override public boolean canContinueToUse() { return getTarget() == null && !isAirborne() && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** The dragon body points where the dragon faces, on both sides, so the snout and the breath never disagree. */
    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override public void clientTick() { if (isHumanoidForm()) super.clientTick(); else yBodyRot = getYRot(); }
        };
    }

    private static final int HEALTH_VERSION = 2;

    /** Full health of an adult. Minecraft itself stops at 1024; AttributeFix, which is in the pack, lifts that. */
    private static double adultHealth(String species) {
        return SuperPatchConfig.TRUE_DRAGON_HEALTH.get() * (species.equals("chaos") ? 1.5 : species.startsWith("elemental") ? 1.15 : 1.0);
    }

    public void configureSpecies(String rawSpecies, boolean titled) {
        String sp = normalizeSpecies(rawSpecies);
        this.entityData.set(DATA_SPECIES, sp);
        ElementalAffinity elem = ElementalAffinity.fromId(dev.yucktheslime.tensurahearthwright.modules.dragon.water.WaterDragon.affinity(sp));
        this.brain = new BossTacticalBrain(elem);
        this.brain.configurePhaseThresholds(
            SuperPatchConfig.BOSS_PHASE2_HP_THRESHOLD.get(),
            SuperPatchConfig.BOSS_PHASE3_HP_THRESHOLD.get()
        );

        // Adult scale metadata (Storm ~25b, Elemental ~28b, Chaos ~35b visual proportion)
        float scale = switch (sp) {
            case "chaos" -> 1.75f;
            case "elemental" -> 1.50f;
            case "scorch", "frost" -> 1.38f;
            default -> 1.35f;
        };

        double hp = adultHealth(sp);
        double dmg = sp.equals("chaos") ? 34.0 : 26.0;
        String displayName = dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.title(sp) + " True Dragon";

        if (titled) {
            Optional<TitledBossRegistry.TitledBossSpec> specOpt = TitledBossRegistry.forSpecies(sp);
            if (specOpt.isPresent()) {
                TitledBossRegistry.TitledBossSpec spec = specOpt.get();
                hp *= spec.hpMultiplier();
                dmg *= spec.damageMultiplier();
                scale *= spec.scaleBonus();
                this.secondaryElement = spec.secondaryElement();
                displayName = spec.displayTitle();
                this.entityData.set(DATA_TITLE, spec.displayTitle());
            }
        }

        this.entityData.set(DATA_VISUAL_SCALE, scale);
        if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
            this.setHealth((float) hp);
        }
        if (this.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(dmg);
        }
        this.setCustomName(Component.literal(dev.yucktheslime.tensurahearthwright.modules.dragon.DragonNames.pick(sp, this.random.nextInt(1 << 16)) + ", " + displayName).withStyle(ChatFormatting.AQUA));
        this.bossEvent.setName(this.getDisplayName());
        this.setPersistenceRequired();
        ensureIdentityAttachment();
    }

    /** Hardening 1: Giant frustum culling inflation so 25-35 block wingspans never pop invisible. */
    public static double cullingInflationForScale(float visualScale) {
        return BossHardeningRules.trueDragonCullingInflation(visualScale);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double inflate = Math.max(cullingInflationForScale(getVisualScale()), 19.0 * getVisualScale());
        return super.getBoundingBoxForCulling().inflate(inflate, Math.max(10.0, inflate * 0.65), inflate);
    }

    /** Hardening 2: True Dragons can never be trapped inside boats or minecarts. */
    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return BossHardeningRules.allowVehicleRiding();
    }

    public static float capSuffocationDamage(boolean isInWall, float amount) {
        return BossHardeningRules.capSuffocationDamage(isInWall, amount);
    }

    public static String normalizeSpecies(String raw) {
        if (raw == null || raw.isBlank()) return "storm";
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "storm", "frost", "scorch", "elemental", "chaos", "base",
                 "elemental_earth", "elemental_wind", "elemental_sky", "elemental_water" -> raw.trim().toLowerCase(Locale.ROOT);
            default -> "storm";
        };
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "Storm";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public String getSpecies() { return this.entityData.get(DATA_SPECIES); }
    public String getActiveClip() { return this.entityData.get(DATA_ACTIVE_CLIP); }
    public boolean isAirborne() { return this.entityData.get(DATA_AIRBORNE); }
    public void setAirborne(boolean airborne) { if (airborne != isAirborne()) { this.entityData.set(DATA_AIRBORNE, airborne); this.flightWatchdog.reset(); } }
    /** What its body does in a fight with another dragon in the air. Set by the pilot on the server, seen by everybody. */
    public void duelPose(dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DuelPath.Pose pose) {
        this.entityData.set(DATA_DUEL, (byte) pose.ordinal());
        String clip = switch (pose) { case FLY -> "flight"; case STOOP -> "duel_stoop"; default -> "duel_lock"; }, now = getActiveClip();
        if (pose != dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DuelPath.Pose.FLY) { // these moves go before anything else
            if (now.equals(clip)) return;
            this.actionTicksRemaining = 0;
            this.pendingCast = null;
            this.entityData.set(DATA_ACTIVE_CLIP, clip);
        } else if (now.startsWith("duel_")) this.entityData.set(DATA_ACTIVE_CLIP, isAirborne() ? "flight" : "idle");
        else if (isAirborne() && dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel.fighting(this)) loopClip("flight");
    }

    private final dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightTilt tilt = new dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightTilt();
    /** How it leans, dives and rolls. The hittable parts and the picture both follow this. */
    public dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightTilt tilt() { return tilt; }

    /** The mouth while it breathes or throws a spell, also when the body leans, dives or climbs. */
    public Vec3 mouth() {
        double scale = getVisualScale(), forward = dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightPlan.mouthForward(0), up = dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightPlan.mouthHeight(0) - TrueDragonPart.MIDDLE;
        double pitch = Math.toRadians(tilt.pitch), roll = Math.toRadians(tilt.roll), yaw = Math.toRadians(yBodyRot);
        double side = up * Math.sin(roll), high = up * Math.cos(roll), f = forward * Math.cos(pitch) + high * Math.sin(pitch);
        double y = high * Math.cos(pitch) - forward * Math.sin(pitch) + TrueDragonPart.MIDDLE;
        return new Vec3(getX() + (-Math.sin(yaw) * f - Math.cos(yaw) * side) * scale, getY() + y * scale, getZ() + (Math.cos(yaw) * f - Math.sin(yaw) * side) * scale);
    }

    private void tickTilt() {
        String clip = getActiveClip();
        boolean steady = clip.startsWith("breath") || clip.equals("landing") || clip.equals("takeoff");
        var pose = dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DuelPath.Pose.values()[Math.floorMod(this.entityData.get(DATA_DUEL), dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DuelPath.Pose.values().length)];
        tilt.tick(isAirborne() && !isHumanoidForm() && isAlive(), steady, pose, getX() - xo, getY() - yo, getZ() - zo, net.minecraft.util.Mth.wrapDegrees(yBodyRot - yBodyRotO));
    }

    public float getVisualScale() { return this.entityData.get(DATA_VISUAL_SCALE); }
    /** Used while a dragon grows up; the parts, breath and hitbox follow it. */
    public void setVisualScale(float scale) { this.entityData.set(DATA_VISUAL_SCALE, scale); }
    public String getBossTitle() { return this.entityData.get(DATA_TITLE); }
    public ElementalAffinity getElementalAffinity() { return ElementalAffinity.fromId(dev.yucktheslime.tensurahearthwright.modules.dragon.water.WaterDragon.affinity(getSpecies())); }
    public BossTacticalBrain getTacticalBrain() { return brain; }
    public double getMana() { return mana; }
    public double getMaxMana() { return maxMana; }
    public boolean isBattleYieldWindowOpen() { return battleYieldWindowTicks > 0; }
    public int getBattleYieldWindowTicks() { return battleYieldWindowTicks; }
    public int getGluttonyStage() { return gluttonyStage; }
    public void setGluttonyStage(int stage) { this.gluttonyStage = Math.max(0, stage); }
    public int incrementGluttonyStage() { this.gluttonyStage++; return this.gluttonyStage; }
    public int getActionLockTicks() { return actionLockTicks; }
    /** True for the first moments in a new form. */
    public boolean isChangingForm() { return lastCombatForm != isHumanoidForm() || formDwell < FORM_LOCK; }
    public RollingDpsCap getDpsCap() { return dpsCap; }
    public FlightStuckWatchdog getFlightWatchdog() { return flightWatchdog; }

    /** A clip that just keeps playing while nothing else is going on. */
    public void loopClip(String clip) { if (actionTicksRemaining <= 0) this.entityData.set(DATA_ACTIVE_CLIP, clip); }

    public void setActiveClip(String clipSuffix, int durationTicks) {
        this.entityData.set(DATA_ACTIVE_CLIP, clipSuffix == null ? "idle" : clipSuffix);
        int held = Math.max(durationTicks, CLIP_TICKS.getOrDefault(clipSuffix == null ? "idle" : clipSuffix, 1));
        this.actionTicksRemaining = Math.max(1, held);
        this.actionLockTicks = Math.max(MIN_ACTION_LOCK_TICKS, held);
    }

    public DragonIdentityData ensureIdentityAttachment() {
        DragonIdentityData existing = this.getData(ModAttachments.DRAGON_IDENTITY.get());
        if (!existing.isPresent()) {
            DragonIdentityData fresh = DragonIdentityData.createFresh(this.getUUID(), getSpecies(), getElementalAffinity());
            this.setData(ModAttachments.DRAGON_IDENTITY.get(), fresh);
            return fresh;
        }
        return existing;
    }

    public boolean isPactBound() {
        DragonIdentityData id = ensureIdentityAttachment();
        return id.ownerUuidParsed().isPresent() && !PactPath.NONE.id().equals(id.pactPath());
    }

    public boolean bindPact(UUID playerId, PactPath path) {
        DragonIdentityData id = ensureIdentityAttachment();
        this.setData(ModAttachments.DRAGON_IDENTITY.get(), id.withPact(playerId, path, 50));
        this.battleYieldWindowTicks = 0;
        this.setTarget(null);
        return true;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossEvent.removeAllPlayers();
        if (reason.shouldDestroy() && this.level() instanceof ServerLevel sl) dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones.leave(sl, this.getUUID());
        super.remove(reason);
    }

    private DamageSource lastBlow;
    private float lastBlowAmount;
    private int lastBlowTick = -1;

    /** True when this same blow, or a stronger part of it, has already arrived in this tick through another section of the body. */
    boolean alreadyHitBy(DamageSource source, float amount) {
        return lastBlow != null && lastBlowTick == this.tickCount && amount <= lastBlowAmount && lastBlow.type() == source.type()
            && lastBlow.getEntity() == source.getEntity() && lastBlow.getDirectEntity() == source.getDirectEntity();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        lastBlow = source;
        lastBlowAmount = amount;
        lastBlowTick = this.tickCount;
        boolean bypassInvuln = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        // v0.4.2 Stardust Nova counterplay: staggering the dragon during its 44-tick charge interrupts the cast!
        if (!this.level().isClientSide && DragonBreathController.isStardustTelegraphActive(this.getId())) {
            double threshold = 18.0;
            try { threshold = SuperPatchConfig.DRAGON_BREATH_STARDUST_INTERRUPT_DAMAGE.get(); } catch (Throwable ignored) {}
            if (DragonBreathController.recordTelegraphCounterplayDamage(this.getId(), amount, threshold)) {
                this.pendingCast = null;
                this.breathResource.setExhaustionTicks(Math.max(this.breathResource.getExhaustionTicks(), 30));
            }
        }
        if (brain.phaseImmunityTicks() > 0 && !source.isCreativePlayer() && !bypassInvuln) {
            return false; // Brief phase-transition telegraph immunity
        }
        // Hardening 2: Cap IN_WALL suffocation so giant bodies grazing leaves/stone cannot be suffocation-cheesed
        amount = capSuffocationDamage(source.is(DamageTypes.IN_WALL), amount);

        // Hardening 3: Rolling 20-tick per-second DPS soft cap (/kill and void explicitly exempt)
        if (!this.level().isClientSide) {
            float capped = dpsCap.applyCap(
                this.level().getGameTime(),
                amount,
                this.getMaxHealth(),
                SuperPatchConfig.BOSS_MAX_DPS_PERCENT_PER_SECOND.get(),
                bypassInvuln
            );
            if (capped <= 0.0001f && !bypassInvuln) {
                return false;
            }
            amount = capped;
        }
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide && source.getEntity() instanceof LivingEntity attacker) {
            brain.threatTable().addDamageThreat(attacker.getUUID(), amount);
            if (attacker instanceof Player p) {
                boolean isProj = source.getDirectEntity() != attacker;
                String msgId = source.getMsgId() == null ? "" : source.getMsgId().toLowerCase(Locale.ROOT);
                boolean isMagic = msgId.contains("magic") || msgId.contains("spell") || msgId.contains("wither");
                brain.memoryFor(p.getUUID()).recordDamage(amount, this.distanceTo(p), isProj, isMagic);
            }
            if (!isPactBound() && !(attacker instanceof TrueDragonEntity && rivalRest > 0)) {
                this.setTarget(attacker);
            }
        }
        return result;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);
        if (!SuperPatchConfig.DRAGON_PACT_SYSTEM_ENABLED.get()) return super.mobInteract(player, hand);

        // If battle yield window is open, allow completing Trial of Combat pact!
        if (battleYieldWindowTicks > 0 && !isPactBound()) {
            DragonPactService.PactResult res = DragonPactService.completeBattlePact(player.getUUID(), true, battleYieldWindowTicks);
            if (res.accepted()) {
                bindPact(player.getUUID(), res.path());
                player.sendSystemMessage(Component.literal("[Hearthwright] " + res.message()).withStyle(ChatFormatting.GOLD));
                return InteractionResult.SUCCESS;
            }
        }

        // Explicitly reject simple feed-to-tame shortcuts!
        if (!held.isEmpty() && held.getFoodProperties(player) != null && !isPactBound()) {
            DragonPactService.PactResult rejected = DragonPactService.attemptFeedTame(player.getUUID(), getSpecies());
            player.sendSystemMessage(Component.literal("[Hearthwright] " + rejected.message()).withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }
        if (isHumanoidForm() && hand == InteractionHand.MAIN_HAND && !player.isShiftKeyDown() && (held.isEmpty() || held.isDamageableItem()) && player instanceof ServerPlayer talker) {
            dev.yucktheslime.tensurahearthwright.modules.dragon.DragonTalk.open(talker, this);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private int lastSlash;

    /** In human form it fights with its weapon when somebody comes close; between spells it closes in by itself. */
    private void fightByHand(LivingEntity foe) {
        double far = this.distanceTo(foe);
        if (far > 9) return;
        getLookControl().setLookAt(foe, 30f, 30f);
        if (far > 2.6) { if (tickCount % 5 == 0) getNavigation().moveTo(foe, 1.25); } else getNavigation().stop();
        if (far > 3.4 || tickCount - lastSlash < 20 || !hasLineOfSight(foe) || !DragonCombatSpellPolicy.mayTarget(this, foe, true)) return;
        lastSlash = tickCount;
        swing(InteractionHand.MAIN_HAND);
        foe.hurt(damageSources().mobAttack(this), (float) (10 * brain.currentPhase().damageMultiplier()));
    }

    @Override
    public void tick() {
        super.tick();
        if (isHumanoidForm()) updateSwingTime();
        if (!this.level().isClientSide && isAggressive() != (isHumanoidForm() && getTarget() != null)) setAggressive(isHumanoidForm() && getTarget() != null); // draws its weapon
        tickTilt();
        TrueDragonPart.positionAll(this, this.parts);
        if (this.level().isClientSide) return;
        this.breathResource.tickRegen();

        // Boss bar sync
        float hpRatio = Math.max(0.0f, Math.min(1.0f, this.getHealth() / Math.max(1.0f, this.getMaxHealth())));
        this.bossEvent.setProgress(hpRatio);
        // Guardian uses its own narrowly filtered bite/withdraw controller; no wild boss
        // player/rival acquisition, broad breath, terrain attacks or normal combat pilot.
        if (this.level() instanceof ServerLevel oceanLevel && getPersistentData().contains(
            dev.yucktheslime.tensurahearthwright.modules.dragon.water.OceanGuardian.KEY)) {
            if(dev.yucktheslime.tensurahearthwright.modules.dragon.water.OceanGuardian.tick(oceanLevel,this)){
                bossEvent.setVisible(!dev.yucktheslime.tensurahearthwright.modules.dragon.water.OceanGuardian.hidden(this));
                return;
            }
            bossEvent.setVisible(true); // newly bonded guardian resumes the normal native boss behavior
        }

        if (lastCombatForm != isHumanoidForm()) {
            lastCombatForm = isHumanoidForm(); formDwell = 0;
        }
        formDwell = Math.min(10000, formDwell+1);
        formRetry = Math.min(10000, formRetry+1);
        if (!SuperPatchConfig.BOSS_AI_ENABLED.get()) { if (isNoGravity() && !isAirborne()) setNoGravity(false); return; }
        if (rivalRest > 0) rivalRest--;
        if (getTarget() instanceof TrueDragonEntity rival) { if (++rivalTime > 1800 || getHealth() < getMaxHealth() * 0.4f) { makePeace(); rival.makePeace(); } }
        else if (rivalTime > 0) rivalTime--;
        if (getTarget()!=null && !DragonCombatSpellPolicy.mayTarget(this,getTarget(),true)) setTarget(null);

        // Hardening 5: Gate BossTacticalBrain ticking when zero players are within tracking range
        if (this.level() instanceof ServerLevel sl) {
            if (!hasPlayersInTrackingRange(sl)) {
                return;
            }
            // Hardening 2: Crush nearby colliding boats/minecarts when active in combat
            if (this.getTarget() != null && (this.tickCount % 5 == 0)) {
                crushNearbyVehicles(sl);
            }
            // Hardening 6: Resolve pending 20-tick telegraphed spell-circle casts
            if (pendingCast != null) {
                Entity locked = pendingCast.targetUuid()!=null ? sl.getEntity(pendingCast.targetUuid()) : null;
                if (locked instanceof LivingEntity aim && DragonCombatSpellPolicy.mayTarget(this,aim,true))
                    getLookControl().setLookAt(aim,30f,30f);
                pendingCast = pendingCast.tickDown();
                if (pendingCast.ticksRemaining() <= 0) {
                    PendingTelegraphedCast ready = pendingCast;
                    pendingCast = null;
                    Entity targetEnt = ready.targetUuid() != null ? sl.getEntity(ready.targetUuid()) : this.getTarget();
                    if(targetEnt instanceof LivingEntity resolvedTarget
                        && DragonCombatSpellPolicy.mayTarget(this,resolvedTarget,true)
                        && (!SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)||DragonCombatSpellPolicy.allowsTacticalAction(isHumanoidForm(),ready.action()))) {
                        boolean breath=DragonCombatSpellPolicy.isBreath(ready.action())&&!isHumanoidForm();
                        BossSpellController.resolveActionPayload(sl,this,resolvedTarget,ready.action(),ready.element(),ready.phase());
                        if(breath&&DragonBreathController.isOnCooldown(getId(),sl.getGameTime())){
                            // the beam stays for this long, so the jaws stay open and the head stays on the target as long
                            int sustain=BreathAttackMode.fromBossAction(ready.action()).sustainTicks();
                            setActiveClip("breath_loop",sustain);
                            pilot.aimAt(resolvedTarget,sustain);
                        }
                    }
                }
            }
        }

        brain.tickCooldowns();
        if (battleYieldWindowTicks > 0) battleYieldWindowTicks--;
        if (actionLockTicks > 0) actionLockTicks--;

        // Phase transitions
        if (brain.updatePhase(hpRatio)) {
            updateBossBarForPhase(brain.currentPhase());
        }

        // Open Trial of Combat yield window if beaten down below 12% HP in Phase 2+
        if (!isPactBound() && battleYieldWindowTicks == 0
                && DragonPactService.canOpenBattleYield(hpRatio, brain.currentPhase(), false)) {
            battleYieldWindowTicks = DragonPactService.BATTLE_YIELD_WINDOW_TICKS;
            if (this.level() instanceof ServerLevel sl) {
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 64.0 * 64.0) {
                        sp.sendSystemMessage(Component.literal(
                            "[Hearthwright] " + this.getDisplayName().getString()
                                + " yields! Interact within 30s to forge a Trial of Combat Pact!")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    }
                }
            }
        }

        // Mana regeneration scales by phase
        this.mana = Math.min(maxMana, this.mana + 0.45 * brain.currentPhase().manaRegenMultiplier());

        // Action animation timer
        if (actionTicksRemaining > 0) {
            actionTicksRemaining--;
            if (actionTicksRemaining == 0) {
                String ended = getActiveClip();
                if (ended.equals("breath_loop") || ended.equals("breath_charge")) {
                    setActiveClip("breath_release", 16); // close the jaws and lift the neck instead of snapping
                } else {
                    this.entityData.set(DATA_ACTIVE_CLIP, isAirborne() ? "flight_hover" : "idle");
                }
            }
        }

        // Walking, flying, landing, turning and aiming
        if (this.level() instanceof ServerLevel sl) {
            LivingEntity foe = this.getTarget();
            if (isHumanoidForm() && foe != null && foe.isAlive() && pendingCast == null && actionTicksRemaining <= 0) fightByHand(foe);
            pilot.tick(sl, foe != null && foe.isAlive() ? foe : null, (actionTicksRemaining > 0 && !getActiveClip().startsWith("spit_")) || pendingCast != null);
            // Hardening 4: hung up on something in the air for two seconds
            if (isAirborne() && actionTicksRemaining <= 0 && pendingCast == null && flightWatchdog.tickAndCheckStuck(true, this.getX(), this.getY(), this.getZ())) {
                this.setDeltaMovement((this.random.nextDouble() - 0.5) * 1.3, 0.85, (this.random.nextDouble() - 0.5) * 1.3);
                this.hasImpulse = true;
            }
        }

        decisionTicker++;
        if (decisionTicker % 10 != 0) return;

        // Gather valid nearby threats & update PlayerCombatMemory
        if (this.level() instanceof ServerLevel sl) {
            runTacticalTick(sl, hpRatio);
        }
    }

    /** True Dragons don't share a sky, unless they share a master. Only wild, grown ones start it. */
    private boolean isRival(LivingEntity e) {
        if (!(e instanceof TrueDragonEntity other) || rivalRest > 0 || isPactBound() || !SuperPatchConfig.TRUE_DRAGON_RIVALRY.get()) return false;
        return getVisualScale() >= 1.3f && other.getVisualScale() >= 1.3f && !other.isHumanoidForm() && !isHumanoidForm();
    }

    /** The fight is decided: both leave each other alone for half a day. */
    private void makePeace() {
        rivalRest = 12000;
        rivalTime = 0;
        if (getTarget() instanceof TrueDragonEntity) setTarget(null);
        if (getLastHurtByMob() instanceof TrueDragonEntity) setLastHurtByMob(null);
    }

    private void runTacticalTick(ServerLevel sl, double hpRatio) {
        if (dev.yucktheslime.tensurahearthwright.modules.dragon.water.WaterDragon.busy(this)) return; // diving on a sea serpent
        double decay = SuperPatchConfig.BOSS_ADAPTIVE_MEMORY_DECAY.get();
        brain.threatTable().decayAll(decay);

        AABB scanBox = this.getBoundingBox().inflate(48.0, 24.0, 48.0);
        UUID masterId=ensureIdentityAttachment().ownerUuidParsed().orElse(null);
        Entity master=masterId==null?null:sl.getEntity(masterId);
        LivingEntity masterAttacker=master instanceof LivingEntity owner
            && owner.tickCount-owner.getLastHurtByMobTimestamp()<=200 ? owner.getLastHurtByMob():null;
        LivingEntity ownAttacker=tickCount-getLastHurtByMobTimestamp()<=200?getLastHurtByMob():null;
        LivingEntity existing=getTarget();
        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, scanBox,
            e -> {
                if(e instanceof TrueDragonEntity&&rivalRest>0)return false;
                boolean threat=e==existing||e==ownAttacker||e==masterAttacker||isRival(e);
                // As a person it walks among people and only fights whoever it was already fighting, or who starts it.
                return (threat||e instanceof Player&&!isPactBound()&&!isHumanoidForm())
                    && DragonCombatSpellPolicy.mayTarget(this,e,threat);
            });

        Map<UUID, LivingEntity> byId = new HashMap<>();
        int closeAttackers = 0;
        for (LivingEntity cand : candidates) {
            byId.put(cand.getUUID(), cand);
            double dist = this.distanceTo(cand);
            if (dist <= 7.0) closeAttackers++;
            brain.threatTable().addProximityThreat(cand.getUUID(), dist);

            if (cand instanceof Player p) {
                boolean narrowPillar = isLikelyPillarOrBunker(sl, p);
                boolean aerial = p.isFallFlying() || !p.onGround() && (p.getY() - this.getY() > 4.0);
                brain.memoryFor(p.getUUID()).recordSample(
                    dist, p.getY() - this.getY(), p.isBlocking(), narrowPillar, aerial, decay
                );
            }
        }

        if (byId.isEmpty() || isBattleYieldWindowOpen()) { setTarget(null); return; }

        Optional<UUID> primaryOpt = brain.threatTable().selectPrimaryTarget(byId.keySet());
        LivingEntity target = primaryOpt.map(byId::get).orElse(null);
        if (target == null || !target.isAlive()) return;
        this.setTarget(target);
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);

        if (dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel.busy(this) || actionTicksRemaining > 0 || actionLockTicks > 0 || pendingCast != null) {if(isHumanoidForm())getNavigation().stop();return;}
        if(SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)){
            boolean busy=isVehicle()||isPassenger()||dev.yucktheslime.tensurahearthwright.modules.dragon.attack.SignatureAttacks.isCasting(this);
            var decision=DragonCombatSpellPolicy.desiredForm(isHumanoidForm(),mana>=FORM_MANA&&DragonHumanizationService.mayEnterHumanoid(this),busy,
                target.isAlive(),DragonCombatSpellPolicy.hasHumanSpells(this),isAirborne(),distanceTo(target),hpRatio,formDwell,formRetry);
            if(decision!=DragonCombatSpellPolicy.FormDecision.KEEP){
                formRetry=0;getNavigation().stop();
                if(triggerFormShift(decision==DragonCombatSpellPolicy.FormDecision.TO_HUMAN).success()){
                    // same dragon, same target: only the body changes. Becoming human costs its own mana, turning back is free.
                    if(isHumanoidForm())mana=Math.max(0.0,mana-FORM_MANA);
                    formDwell=0;actionLockTicks=Math.max(actionLockTicks,FORM_LOCK);setTarget(target);return;
                }
            }
        }

        BossCombatState state = new BossCombatState(
            hpRatio,
            brain.currentPhase(),
            isAirborne(),
            mana,
            maxMana,
            this.distanceTo(target),
            target.getY() - this.getY(),
            closeAttackers,
            sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING),
            !isHumanoidForm() && (isAirborne() || pilot.canFly())
        );

        Optional<BossAction> chosenOpt = brain.selectNextAction(state,target.getUUID(),a->{
            if(SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)&&!DragonCombatSpellPolicy.allowsTacticalAction(isHumanoidForm(),a))return Double.POSITIVE_INFINITY;
            if(SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)&&isHumanoidForm() && (!DragonCombatSpellPolicy.hasHumanSpells(this)||distanceTo(target)>DragonCombatSpellPolicy.HUMAN_CAST_RANGE||!hasLineOfSight(target)))return Double.POSITIVE_INFINITY;
            boolean pass=a==BossAction.AERIAL_DIVE_SWOOP||a==BossAction.BANKED_STRAFE;
            if(pass&&!isAirborne())return Double.POSITIVE_INFINITY;
            // from the ground it walks up between ranged attacks instead of standing still and casting
            if(!pass&&a!=BossAction.TAKEOFF_REPOSITION&&!isHumanoidForm()&&!DragonMeleeReach.isPhysical(a)&&pilot.closingIn(target))return Double.POSITIVE_INFINITY;
            if(dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel.fighting(this))return Double.POSITIVE_INFINITY; // flying against another dragon: claws and thrown spells, nothing it has to stop for
            if(DragonCombatSpellPolicy.isBreath(a)){
                var mode=BreathAttackMode.fromBossAction(a);
                if(!SuperPatchConfig.DRAGON_BREATH_V042_ENABLED.get()||DragonBreathController.isOnCooldown(getId(),sl.getGameTime())
                    ||!breathResource.canCast(mode,SuperPatchConfig.DRAGON_BREATH_STARDUST_NOVA_ENABLED.get())
                    ||pilot.breathDistance(target)>breathResource.effectiveBeamRange(mode)||!hasLineOfSight(target))return Double.POSITIVE_INFINITY;
                if(!isHumanoidForm())return pilot.breathDistance(target);
            }
            if(DragonMeleeReach.isPhysical(a)&&!DragonMeleeReach.canHit(this,target,a,6.5))return Double.POSITIVE_INFINITY;
            return DragonMeleeReach.tacticalDistance(this,target,a);
        });
        if(chosenOpt.isEmpty()){if(isHumanoidForm())getNavigation().moveTo(target,1.0);return;}
        if(isHumanoidForm())getNavigation().stop();

        BossAction action = chosenOpt.get();
        this.mana = Math.max(0.0, this.mana - action.manaCost());
        String clip = action.clipSuffix();
        boolean dragonBreath = action == BossAction.BREATH_SWEEP || action == BossAction.FEINT_BITE_TO_BREATH
            || action == BossAction.FOCUSED_BREATH_RAY || action == BossAction.STARDUST_NOVA_CAST;
        int telegraphTicks = dragonBreath
            ? Math.max(22, BreathAttackMode.fromBossAction(action).telegraphTicks())
            : BossSpellController.SPELL_CIRCLE_LEAD_TICKS;
        if (dragonBreath) clip = "breath_charge";
        if (clip.equals("claw_swipe_left") && this.random.nextBoolean()) clip = "claw_swipe_right";
        if (clip.equals("bank_left") && this.random.nextBoolean()) clip = "bank_right";
        setActiveClip(clip, dragonBreath ? telegraphTicks : action.durationTicks());

        if (action == BossAction.TAKEOFF_REPOSITION) pilot.takeOff();
        else if (!DragonMeleeReach.isPhysical(action)) pilot.closeIn(50 + this.random.nextInt(40));
        if (dragonBreath && !isHumanoidForm()) pilot.aimAt(target, telegraphTicks);

        // Titled bosses alternate primary and secondary elements in Phase 2+
        ElementalAffinity castElem = (secondaryElement != null && brain.currentPhase().tier() >= 2 && this.random.nextBoolean())
            ? secondaryElement : getElementalAffinity();
        castElem=DragonCombatSpellPolicy.actionElement(action,getElementalAffinity(),castElem);

        // Hardening 6: 20-tick (1-second) telegraph lead-time for heavy breath/ultimate spell-circle casts
        if (action.usesTelegraphedLeadTime()) {
            BossSpellController.beginTelegraph(sl, this, target, action, castElem);
            this.pendingCast = new PendingTelegraphedCast(
                action, castElem, brain.currentPhase(), target.getUUID(), telegraphTicks
            );
        } else if (CONTACT_TICKS.containsKey(clip)) {
            // Resolve melee when the blow visibly lands. No spell circle is drawn for these.
            this.pendingCast = new PendingTelegraphedCast(
                action, castElem, brain.currentPhase(), target.getUUID(), CONTACT_TICKS.get(clip)
            );
        } else {
            BossSpellController.executeAction(sl, this, target, action, castElem, brain.currentPhase());
        }
    }

    private boolean hasPlayersInTrackingRange(ServerLevel sl) {
        double maxDistSqr = BRAIN_TRACKING_RANGE * BRAIN_TRACKING_RANGE;
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(this) <= maxDistSqr) {
                return true;
            }
        }
        return false;
    }

    private void crushNearbyVehicles(ServerLevel sl) {
        AABB box = this.getBoundingBox().inflate(2.0, 1.0, 2.0);
        for (Boat boat : sl.getEntitiesOfClass(Boat.class, box)) {
            boat.hurt(this.damageSources().mobAttack(this), 100.0f);
            if (boat.isAlive()) boat.discard();
        }
        for (AbstractMinecart cart : sl.getEntitiesOfClass(AbstractMinecart.class, box)) {
            cart.hurt(this.damageSources().mobAttack(this), 100.0f);
            if (cart.isAlive()) cart.discard();
        }
    }

    private boolean isLikelyPillarOrBunker(ServerLevel sl, Player p) {
        BlockPos pos = p.blockPosition();
        // 2-block-high ceiling bunker check
        boolean lowCeiling = !sl.getBlockState(pos.above(2)).isAir();
        // Narrow 1x1 elevated pillar check
        BlockPos below = pos.below();
        boolean narrowPillar = !sl.getBlockState(below).isAir()
            && sl.getBlockState(below.north()).isAir()
            && sl.getBlockState(below.south()).isAir()
            && sl.getBlockState(below.east()).isAir()
            && sl.getBlockState(below.west()).isAir()
            && (p.getY() - this.getY() >= 2.0);
        return lowCeiling || narrowPillar;
    }

    private void updateBossBarForPhase(BossPhase phase) {
        switch (phase) {
            case TERRITORIAL -> {
                bossEvent.setColor(BossEvent.BossBarColor.BLUE);
                bossEvent.setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);
            }
            case AWAKENED -> {
                bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                bossEvent.setOverlay(BossEvent.BossBarOverlay.NOTCHED_12);
            }
            case CATASTROPHE -> {
                bossEvent.setColor(BossEvent.BossBarColor.RED);
                bossEvent.setOverlay(BossEvent.BossBarOverlay.NOTCHED_20);
                bossEvent.setDarkenScreen(true);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("HwSpecies", getSpecies());
        tag.putFloat("HwScale", getVisualScale());
        tag.putString("HwTitle", getBossTitle());
        tag.putDouble("HwMana", mana);
        tag.putInt("HwHealthV", HEALTH_VERSION);
        tag.putBoolean("HwHumanoidForm", isHumanoidForm());
        tag.put(DragonBreathResource.NBT_KEY, breathResource.saveToTag());
        tag.putBoolean("HwAirborne", isAirborne());
        tag.putString("HwBossPhase", brain.currentPhase().name());
        tag.putInt("HwGluttonyStage", gluttonyStage);
        tag.putInt("HwGluttonyAbsorptions", GluttonyEscalationHandler.getAbsorptionCount(this.getUUID()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HwSpecies")) {
            this.entityData.set(DATA_SPECIES, normalizeSpecies(tag.getString("HwSpecies")));
            this.brain = new BossTacticalBrain(getElementalAffinity());
        }
        if (tag.contains("HwScale")) this.entityData.set(DATA_VISUAL_SCALE, tag.getFloat("HwScale"));
        if (tag.contains("HwTitle")) this.entityData.set(DATA_TITLE, tag.getString("HwTitle"));
        if (tag.contains("HwMana")) this.mana = tag.getDouble("HwMana");
        if (tag.contains("HwHumanoidForm")) setHumanoidForm(tag.getBoolean("HwHumanoidForm"));
        if (tag.contains(DragonBreathResource.NBT_KEY)) {
            this.breathResource.loadFromTag(tag.getCompound(DragonBreathResource.NBT_KEY));
        }
        this.breathResource.setAffinity(getElementalAffinity());
        if (tag.contains("HwAirborne")) this.entityData.set(DATA_AIRBORNE, tag.getBoolean("HwAirborne"));
        if (tag.contains("HwBossPhase")) {
            try {
                BossPhase persisted = BossPhase.valueOf(tag.getString("HwBossPhase"));
                this.brain.restorePhaseFromNbt(persisted);
                updateBossBarForPhase(persisted);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (tag.contains("HwGluttonyStage")) {
            this.gluttonyStage = Math.max(0, tag.getInt("HwGluttonyStage"));
        }
        if (tag.contains("HwGluttonyAbsorptions")) {
            GluttonyEscalationHandler.setAbsorptionCount(this.getUUID(), tag.getInt("HwGluttonyAbsorptions"));
        }
        if (tag.getInt("HwHealthV") < HEALTH_VERSION && getVisualScale() >= 1.3f && getAttribute(Attributes.MAX_HEALTH) != null) {
            // dragons from before keep the share of health they had
            float share = getHealth() / Math.max(1f, getMaxHealth());
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(adultHealth(getSpecies()));
            setHealth(Math.max(1f, getMaxHealth() * share));
        }
        this.setPersistenceRequired();
        if (this.hasCustomName()) this.bossEvent.setName(this.getDisplayName());
    }

    public DragonBreathResource getBreathResource() {
        return breathResource;
    }

    public boolean isHumanoidForm() {
        return this.entityData.get(DATA_HUMANOID_FORM);
    }

    public void setHumanoidForm(boolean humanoidForm) {
        this.entityData.set(DATA_HUMANOID_FORM, humanoidForm);
        if (this.level().isClientSide) return;
        // a person is quicker, the dragon is tougher
        bodyBonus(Attributes.MOVEMENT_SPEED, "person_speed", humanoidForm ? 0.25 : 0);
        bodyBonus(Attributes.ARMOR, "person_armor", humanoidForm ? -0.5 : 0);
        bodyBonus(Attributes.ARMOR_TOUGHNESS, "person_toughness", humanoidForm ? -0.5 : 0);
        if (humanoidForm) { setNoGravity(false); setAirborne(false); }
    }

    private void bodyBonus(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, String key, double share) {
        var a = getAttribute(what);
        if (a == null) return;
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", key);
        a.removeModifier(id);
        if (share != 0) a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, share,
            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public DragonBreathAnchor.AnchorPose getBreathAnchor() {
        return DragonBreathAnchor.computeAnchor(
            this.position(), this.getEyeHeight(), isHumanoidForm() ? this.getYHeadRot() : this.yBodyRot, this.getXRot(),
            isHumanoidForm(), this.getVisualScale(), true
        );
    }

    public String animationPrefix() {
        return "chaos".equals(getSpecies()) ? "animation.chaos." : "animation.true_dragon.";
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        final DragonAnimationPlayback playback = new DragonAnimationPlayback();
        controllers.add(new AnimationController<>(this, "main", 8, state -> {
            boolean walking = playback.walking(state.isMoving(), this.tickCount);
            String prefix = animationPrefix();
            String clip = getActiveClip();
            if (clip != null && !clip.isEmpty() && !clip.equals("idle")) {
                boolean loop = clip.equals("flight") || clip.equals("flight_hover") || clip.equals("glide")
                    || clip.equals("breath_loop") || clip.equals("sleep_curled") || clip.equals("swim") || clip.equals("stoop") || clip.equals("carry") || clip.startsWith("duel_");
                return state.setAndContinue(loop
                    ? playback.clip(prefix, clip, true)
                    : playback.clip(prefix, clip, false));
            }
            if (isAirborne()) {
                return state.setAndContinue(playback.clip(prefix, "flight_hover", true));
            }
            if (dev.yucktheslime.tensurahearthwright.modules.dragon.water.WaterDragon.swims(this)) {
                return state.setAndContinue(playback.clip(prefix, "swim", true));
            }
            if (walking) {
                return state.setAndContinue(playback.clip(prefix, "walk", true));
            }
            return state.setAndContinue(playback.clip(prefix, "idle", true));
        }));
        // Wings stay folded on the ground and open in the air. This runs after "main" and only moves wing bones.
        final DragonAnimationPlayback wingsPlayback = new DragonAnimationPlayback();
        controllers.add(new AnimationController<>(this, "wings", 6, state -> {
            String clip = getActiveClip();
            if (clip == null || clip.isEmpty() || clip.equals("idle") || WING_CLIPS.contains(clip)) return PlayState.STOP;
            return state.setAndContinue(wingsPlayback.clip(animationPrefix(), isAirborne() ? "wings_flap" : "wings_folded", true));
        }));
    }

    /** Clips that move the wings on purpose: flying, taking off, landing, folding and the wing attack. */
    private static final java.util.Set<String> WING_CLIPS = java.util.Set.of(
        "swim", "stoop", "carry", "duel_stoop", "duel_lock", "spit_air", "spit_walk", "walk", "sleep_curled", "fly", "flight", "flight_fast", "flight_hover", "glide", "dive_swoop", "bank_left", "bank_right",
        "takeoff", "landing", "fold_wings", "wing_fold", "unfold_wings", "wing_unfold", "wing_buffet");

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    public DragonFormAdapter.TransitionResult triggerFormShift(boolean toHumanoid) {
        if (!(this.level() instanceof ServerLevel sl)) {
            return new DragonFormAdapter.TransitionResult(false, false, "", DragonIdentityData.EMPTY, "Client side.");
        }
        if (!toHumanoid && isHumanoidForm() && !dev.yucktheslime.tensurahearthwright.modules.dragon.DragonFormToggle.hasRoom(sl, this)) {
            return new DragonFormAdapter.TransitionResult(false, true, "", DragonIdentityData.EMPTY, "Not enough room for the dragon form.");
        }
        DragonFormAdapter.TransitionResult res = DragonFormAdapter.transitionEntity(sl, this, toHumanoid);
        if (res.success()) {
            this.pendingCast = null; // a blow that was on its way belongs to the old body
            setActiveClip(res.animationClip(), 45);
        }
        return res;
    }
}
