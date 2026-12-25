package dev.yucktheslime.tensurahearthwright.client.body.physics;

import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.UnifiedPhysicsCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * v0.6.3 client-side driver for the unified spring-damper body physics.
 *
 * - OG MCA / TOI modes: native visible vertices deform during the actual draw, after setupAnim.
 *   Base and clothing layers reuse the same frame sample, with no duplicate render or bone mutation.
 * - Hearthwright mode: feeds the same solver output into the existing covered voxel torso deformation
 *   (see HearthwrightMotionBridge) and never offsets the hidden vanilla body.
 * - Strict adult-only: babies, children, teens, and non-adult entities always get zero physics.
 */
public final class UnifiedBodyPhysicsClient {
    private static final UnifiedPhysicsStateCache CACHE = new UnifiedPhysicsStateCache();
    private static long lastEvictNanos = 0L;
    private static long appliedOgMca = 0L;
    private static long appliedToi = 0L;
    private static long appliedHearthwright = 0L;
    private static long skippedNonAdult = 0L;

    /**
     * TH-57: bigger bust / hip-glute proportions bounce more. 1.0 at the default slider (multiplier 1.0),
     * up to 1.8 at the maximum slider (multiplier 5.0); never below 0.6. Bounded and finite.
     */
    public static float proportionScale(LivingEntity entity, boolean bust) {
        try {
            if (entity == null || !entity.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) return 1f;
            HearthwrightBodyData d = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
            if (d == null) return 1f;
            HearthwrightBodyProfile p = d.resolveGeometry().profile();
            float m = bust ? Math.max(p.chestSize(), p.upperVolume()) : Math.max(p.hipDepth(), p.hips());
            if (!Float.isFinite(m)) return 1f;
            return Mth.clamp(1f + 0.2f * (m - 1f), 0.6f, 1.8f);
        } catch (Throwable t) {
            return 1f;
        }
    }

    private UnifiedBodyPhysicsClient() {}

    public static UnifiedPhysicsStateCache cache() { return CACHE; }
    public static long appliedCount(String mode) {
        String m = UnifiedPhysicsRules.normalizeMode(mode);
        if (m == null) return 0L;
        return switch (m) {
            case UnifiedPhysicsRules.MODE_OG_MCA -> appliedOgMca;
            case UnifiedPhysicsRules.MODE_TOI -> appliedToi;
            default -> appliedHearthwright;
        };
    }
    public static long skippedNonAdultCount() { return skippedNonAdult; }

    public static UnifiedPhysicsRules.Settings settings() {
        try {
            return new UnifiedPhysicsRules.Settings(
                    SuperPatchConfig.UNIFIED_PHYSICS_ENABLED.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_OG_MCA.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_TOI.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_HEARTHWRIGHT.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_STIFFNESS.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_DAMPING.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_MAX_DISPLACEMENT.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_ARMOR_DAMPENING.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_LANDING_IMPULSE_SCALE.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_YAW_SWAY_SCALE.get().floatValue(),
                    SuperPatchConfig.UNIFIED_PHYSICS_DEFER_IF_EXTERNAL.get()).clamped();
        } catch (Throwable notLoaded) {
            return UnifiedPhysicsRules.Settings.DEFAULTS;
        }
    }

    /** Resolves the entity's selected body mode id ("og_mca", "toi", "hearthwright"). */
    public static String modeOf(LivingEntity entity) {
        HearthwrightBodyProfile.Mode mode = HearthwrightBodyProfile.Mode.OG_MCA;
        if (entity != null && entity.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            HearthwrightBodyData data = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
            if (data != null && data.mode() != null) mode = data.mode();
        }
        if (mode == HearthwrightBodyProfile.Mode.TRADE_OF_IMMERSION && !ModCompat.isToiLoaded()) {
            mode = HearthwrightBodyProfile.Mode.OG_MCA;
        }
        return mode.id;
    }

    private static boolean adultEligible(LivingEntity e) {
        if (e == null) return false;
        boolean baby = e.isBaby();
        boolean shapeable = !(e instanceof Player) && HearthwrightAgeGate.isShapeableAdult(e);
        boolean femaleOrPlayer = e instanceof Player || HearthwrightAgeGate.isAdultFemaleOrPlayer(e);
        return UnifiedPhysicsRules.eligibleAdult(shapeable, baby, femaleOrPlayer);
    }

    /**
     * Samples the unified solver for this entity. Returns ZERO when ineligible, disabled, or not covered.
     * Idempotent within a render frame window (multiple callers per frame share one integration step).
     */
    public static UnifiedPhysicsSolver.Output sample(LivingEntity entity, float motionStrength) {
        return sample(entity, motionStrength, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }

    public static UnifiedPhysicsSolver.Output sample(LivingEntity entity, float motionStrength, float partialTick) {
        if (entity == null) return UnifiedPhysicsSolver.Output.ZERO;
        if (!adultEligible(entity)) {
            skippedNonAdult++;
            CACHE.remove(entity.getId());
            return UnifiedPhysicsSolver.Output.ZERO;
        }
        UnifiedPhysicsRules.Settings s = settings();
        String mode = modeOf(entity);
        boolean mcabp = ModCompat.isMcaBodyPhysicsLoaded();
        if (!UnifiedPhysicsCompat.isUnifiedPhysicsActive() || !UnifiedPhysicsRules.isModeCovered(s, mcabp, mode)) {
            CACHE.remove(entity.getId());
            return UnifiedPhysicsSolver.Output.ZERO;
        }

        long now = System.nanoTime();
        if (now - lastEvictNanos > 2_000_000_000L) {
            CACHE.evictExpired(now);
            lastEvictNanos = now;
        }
        UnifiedPhysicsStateCache.State st = CACHE.getOrCreate(entity.getId(), now);
        if (!mode.equals(st.lastMode)) { st.resetMotion(); st.lastMode=mode; st.lastNanos=-1L; st.lastYaw=Float.NaN; }
        if (st.lastNanos > 0L && now - st.lastNanos < 1_000_000L) {
            return UnifiedPhysicsSolver.current(st); // same frame, reuse
        }
        float dt = st.lastNanos < 0L ? 1f / 60f : (now - st.lastNanos) / 1.0e9f;
        if (dt > 1.0f) { // long gap (unload/reload or teleport): restart at rest
            st.resetMotion();
            st.lastYaw = Float.NaN;
            dt = 1f / 60f;
        }
        st.lastNanos = now;

        float pt = Float.isFinite(partialTick) ? Mth.clamp(partialTick,0f,1f) : 0f;
        float yaw = Mth.rotLerp(pt, entity.yBodyRotO, entity.yBodyRot);
        float yawRate = Float.isNaN(st.lastYaw) ? 0f : UnifiedPhysicsRules.yawDelta(st.lastYaw, yaw) / Math.max(dt, 1f / 240f);
        st.lastYaw = yaw;

        boolean onGround = entity.onGround();
        float landing = 0f;
        if (onGround && !st.wasOnGround) {
            landing = Math.max(0.15f, st.lastFallDistance / 4f);
        }
        if (!onGround) st.lastFallDistance = entity.fallDistance;
        st.wasOnGround = onGround;

        double vy = entity.getDeltaMovement().y;
        double hs = entity.getDeltaMovement().horizontalDistance();
        // v0.6.3 TH-57: scripted/teleported or position-synced movement can leave deltaMovement at zero.
        // Fall back to the actual per-tick displacement so walking/running still drives the gait bob and sway.
        double mdx = entity.getX() - entity.xOld;
        double mdy = entity.getY() - entity.yOld;
        double mdz = entity.getZ() - entity.zOld;
        double movedH = Math.sqrt(mdx * mdx + mdz * mdz);
        if (movedH < 1.5) hs = Math.max(hs, movedH);
        if (Math.abs(vy) < 1.0e-4 && Math.abs(mdy) < 1.5) vy = mdy;
        boolean chestArmor = !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        boolean legArmor = !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
        float strength = motionStrength;
        if (entity.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            HearthwrightBodyData d = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
            if (d != null) strength = Math.min(strength, d.resolveGeometry().motionStrength());
        }

        UnifiedPhysicsSolver.RegionInput in = new UnifiedPhysicsSolver.RegionInput(
                dt, (float) vy, (float) hs, entity.isSprinting(), landing, yawRate,
                (entity.tickCount + pt) / 20f,
                UnifiedPhysicsRules.armorScale(chestArmor, s.armorDampeningFactor()),
                UnifiedPhysicsRules.armorScale(legArmor, s.armorDampeningFactor()),
                UnifiedPhysicsRules.sizeScale(entity.getScale(), entity.getBbHeight()),
                strength);
        // Damage / hit impulse: fires once when hurtTime jumps up to its fresh-hit value (or knockback spikes).
        float hit = 0f;
        int hurt = entity.hurtTime;
        if (hurt > st.lastHurtTime && hurt >= 8) hit = 1f;
        st.lastHurtTime = hurt;
        if (hit > 0f) {
            in = new UnifiedPhysicsSolver.RegionInput(in.dtSeconds(), in.verticalVelocity(), in.horizontalSpeed(), in.sprinting(),
                    in.landingImpulse(), in.yawAngularVelocity(), in.walkPhase(), in.chestArmorScale(), in.legArmorScale(),
                    in.sizeScale(), in.motionStrength(), hit);
        }
        UnifiedPhysicsSolver.Output out = UnifiedPhysicsSolver.stepRegions(st, in, s);
        switch (mode) {
            case UnifiedPhysicsRules.MODE_OG_MCA -> appliedOgMca++;
            case UnifiedPhysicsRules.MODE_TOI -> appliedToi++;
            default -> appliedHearthwright++;
        }
        return out;
    }

    /** True when the unified solver (not the legacy bridge) should drive the Hearthwright voxel torso. */
    public static boolean drivesHearthwrightMode(LivingEntity entity) {
        return entity != null
                && UnifiedPhysicsRules.MODE_HEARTHWRIGHT.equals(modeOf(entity))
                && UnifiedPhysicsCompat.isModeCovered(UnifiedPhysicsRules.MODE_HEARTHWRIGHT)
                && adultEligible(entity);
    }

    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() != null) {
            CACHE.remove(event.getEntity().getId());
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) { CACHE.clear(); PhysicsDrawDiagnostics.clear(); }
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CACHE.clear();
        PhysicsDrawDiagnostics.clear();
    }
}
