package dev.yucktheslime.tensurahearthwright.client.body.physics;

/**
 * v0.6.3 unified spring-damper driver shared by all three adult body modes
 * (OG MCA, Trade of Immersion, Hearthwright). Converts motion inputs into subtle,
 * bounded, clothed vertical + lateral offsets. Pure Java (no Minecraft types).
 */
public final class UnifiedPhysicsSolver {
    private UnifiedPhysicsSolver() {}

    /** Motion inputs sampled for one render frame. */
    public record Input(
            float dtSeconds,
            float verticalVelocity,     // blocks/tick, +up
            float horizontalSpeed,      // blocks/tick
            boolean sprinting,
            float landingImpulse,       // >= 0, downward impact strength
            float yawAngularVelocity,   // degrees/second of body yaw
            float walkPhase,            // seconds * cadence, for subtle bob
            float armorScale,           // 0..1
            float sizeScale,            // 0.5..1.5
            float motionStrength) {     // 0..1 user motion slider / outfit fit
    }

    /** Output offsets in model units (model pixels / 16 ~ blocks), always finite and bounded. */
    public record Output(float vertical, float lateral, float lowerVertical, float lowerLateral) {
        public Output(float vertical, float lateral) { this(vertical, lateral, vertical, lateral); }
        public static final Output ZERO = new Output(0f, 0f, 0f, 0f);
        public boolean isZero() { return vertical == 0f && lateral == 0f && lowerVertical == 0f && lowerLateral == 0f; }
        public boolean upperZero() { return vertical == 0f && lateral == 0f; }
        public boolean lowerZero() { return lowerVertical == 0f && lowerLateral == 0f; }
    }

    /** v0.6.3 region-aware input: chestplate dampens the bust region, leggings dampen the hip/glute region. */
    public record RegionInput(
            float dtSeconds,
            float verticalVelocity,
            float horizontalSpeed,
            boolean sprinting,
            float landingImpulse,
            float yawAngularVelocity,
            float walkPhase,
            float chestArmorScale,   // 0..1 bust-region multiplier
            float legArmorScale,     // 0..1 hip/glute-region multiplier
            float sizeScale,
            float motionStrength,
            float hitImpulse) {     // >= 0, damage/knockback jolt strength
        public RegionInput(float dtSeconds, float verticalVelocity, float horizontalSpeed, boolean sprinting,
                           float landingImpulse, float yawAngularVelocity, float walkPhase, float chestArmorScale,
                           float legArmorScale, float sizeScale, float motionStrength) {
            this(dtSeconds, verticalVelocity, horizontalSpeed, sprinting, landingImpulse, yawAngularVelocity, walkPhase,
                    chestArmorScale, legArmorScale, sizeScale, motionStrength, 0f);
        }
    }

    /** Legacy single-region entry: both regions use the same armor scale. */
    public static Output step(UnifiedPhysicsStateCache.State st, Input in, UnifiedPhysicsRules.Settings raw) {
        if (st == null || in == null) return Output.ZERO;
        return stepRegions(st, new RegionInput(in.dtSeconds(), in.verticalVelocity(), in.horizontalSpeed(), in.sprinting(),
                in.landingImpulse(), in.yawAngularVelocity(), in.walkPhase(), in.armorScale(), in.armorScale(),
                in.sizeScale(), in.motionStrength()), raw);
    }

    public static Output stepRegions(UnifiedPhysicsStateCache.State st, RegionInput in, UnifiedPhysicsRules.Settings raw) {
        if (st == null || in == null) return Output.ZERO;
        UnifiedPhysicsRules.Settings s = (raw == null ? UnifiedPhysicsRules.Settings.DEFAULTS : raw).clamped();

        float dt = in.dtSeconds();
        if (!SpringDamper.finite(dt) || dt <= 0f) {
            return current(st);
        }
        dt = Math.min(dt, SpringDamper.MAX_DT_SECONDS);

        float vy = safe(in.verticalVelocity());
        float hs = Math.max(0f, safe(in.horizontalSpeed()));
        float land = Math.max(0f, safe(in.landingImpulse()));
        float yawRate = safe(in.yawAngularVelocity());
        float phase = safe(in.walkPhase());
        float armor = UnifiedPhysicsRules.clampFinite(in.chestArmorScale(), 0f, 1f, 1f);
        float legArmor = UnifiedPhysicsRules.clampFinite(in.legArmorScale(), 0f, 1f, 1f);
        float size = UnifiedPhysicsRules.clampFinite(in.sizeScale(), 0.5f, 1.5f, 1f);
        float strength = UnifiedPhysicsRules.clampFinite(in.motionStrength(), 0f, 1f, 1f);

        // Vertical: counter-motion to vertical velocity + subtle gait bob + landing compression.
        float bob = (float) Math.sin(phase * (in.sprinting() ? 14.0 : 10.0)) * Math.min(hs, 0.4f) * (in.sprinting() ? 1.6f : 1.0f);
        float targetV = SpringDamper.clamp(-vy * 0.9f + bob * 1.8f, -0.7f, 0.7f);
        if (land > 0f) {
            st.vertical.impulse(-Math.min(land, 2f) * 6f * s.landingImpulseScale(), s.maxDisplacement());
        }
        float hit = Math.max(0f, safe(in.hitImpulse()));
        if (hit > 0f) {
            // Hit/knockback jolt on the clothed bust region (scaled by landing impulse scale; clamped by spring bounds).
            st.vertical.impulse(-Math.min(hit, 2f) * 4f * s.landingImpulseScale(), s.maxDisplacement());
            st.lateral.impulse(Math.min(hit, 2f) * 1.5f * s.landingImpulseScale() * (st.hitFlip ? -1f : 1f), s.maxDisplacement());
        }
        st.vertical.step(dt, s.stiffness(), s.damping(), targetV, 0f, s.maxDisplacement());

        // Lateral: body-yaw angular velocity sway + small alternating gait sway.
        float sway = (float) Math.sin(phase * 5.0) * Math.min(hs, 0.4f) * 0.40f;
        float targetL = SpringDamper.clamp(-yawRate / 720f * s.yawSwayScale() + sway, -0.6f, 0.6f);
        st.lateral.step(dt, s.stiffness() * 0.8f, s.damping(), targetL, 0f, s.maxDisplacement());

        float gain = size * strength * s.maxDisplacement();
        st.outVertical = clampOut(st.vertical.position() * gain, s.maxDisplacement()) * armor;
        st.outLateral = clampOut(st.lateral.position() * gain, s.maxDisplacement()) * armor;

        // Hip/glute region: follows the chest targets with a short natural lag, slightly softer spring.
        float lagV = st.prevUpperTargetV * 0.85f;
        float lagL = st.prevUpperTargetL * 0.85f;
        st.prevUpperTargetV = targetV;
        st.prevUpperTargetL = targetL;
        if (land > 0f) {
            st.lowerVertical.impulse(-Math.min(land, 2f) * 4.5f * s.landingImpulseScale(), s.maxDisplacement());
        }
        if (hit > 0f) {
            st.lowerVertical.impulse(-Math.min(hit, 2f) * 3f * s.landingImpulseScale(), s.maxDisplacement());
            st.lowerLateral.impulse(Math.min(hit, 2f) * 1.2f * s.landingImpulseScale() * (st.hitFlip ? 1f : -1f), s.maxDisplacement());
        }
        if (hit > 0f) st.hitFlip = !st.hitFlip;
        st.lowerVertical.step(dt, s.stiffness() * 0.75f, s.damping() * 0.9f, lagV, 0f, s.maxDisplacement());
        st.lowerLateral.step(dt, s.stiffness() * 0.65f, s.damping() * 0.9f, lagL, 0f, s.maxDisplacement());
        float lowerGain = size * strength * s.maxDisplacement();
        st.outLowerVertical = clampOut(st.lowerVertical.position() * lowerGain, s.maxDisplacement()) * legArmor;
        st.outLowerLateral = clampOut(st.lowerLateral.position() * lowerGain, s.maxDisplacement()) * legArmor;
        st.samples++;
        return current(st);
    }

    public static Output current(UnifiedPhysicsStateCache.State st) {
        if (st == null) return Output.ZERO;
        float v = SpringDamper.finite(st.outVertical) ? st.outVertical : 0f;
        float l = SpringDamper.finite(st.outLateral) ? st.outLateral : 0f;
        float lv = SpringDamper.finite(st.outLowerVertical) ? st.outLowerVertical : 0f;
        float ll = SpringDamper.finite(st.outLowerLateral) ? st.outLowerLateral : 0f;
        return new Output(v, l, lv, ll);
    }

    private static float safe(float v) {
        return SpringDamper.finite(v) ? v : 0f;
    }

    private static float clampOut(float v, float max) {
        if (!SpringDamper.finite(v)) return 0f;
        return SpringDamper.clamp(v, -max, max);
    }
}
