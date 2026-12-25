package dev.yucktheslime.tensurahearthwright.client.body.physics;

import java.util.Locale;

/**
 * v0.6.3 pure decision logic for the unified spring-damper body physics:
 * mode coverage (OG MCA / TOI / Hearthwright), adult-only age gate, mcabp deferral, armor dampening.
 * Pure Java (no Minecraft types).
 */
public final class UnifiedPhysicsRules {
    public static final String MODE_OG_MCA = "og_mca";
    public static final String MODE_TOI = "toi";
    public static final String MODE_HEARTHWRIGHT = "hearthwright";

    private UnifiedPhysicsRules() {}

    /** Immutable snapshot of the unifiedBodyPhysics config (already clamped). */
    public record Settings(
            boolean enabled,
            boolean applyToOgMca,
            boolean applyToToi,
            boolean applyToHearthwright,
            float stiffness,
            float damping,
            float maxDisplacement,
            float armorDampeningFactor,
            float landingImpulseScale,
            float yawSwayScale,
            boolean deferIfExternalPhysicsPresent) {

        public static final Settings DEFAULTS = new Settings(
                true, true, true, true,
                52.0f, 5.0f, 1.8f, 0.45f, 2.0f, 1.8f,
                false);

        public Settings clamped() {
            return new Settings(
                    enabled, applyToOgMca, applyToToi, applyToHearthwright,
                    clampFinite(stiffness, 10f, 400f, 52.0f),
                    clampFinite(damping, 1f, 80f, 5.0f),
                    clampFinite(maxDisplacement, 0f, 2f, 1.8f),
                    clampFinite(armorDampeningFactor, 0f, 1f, 0.45f),
                    clampFinite(landingImpulseScale, 0f, 4f, 2.0f),
                    clampFinite(yawSwayScale, 0f, 4f, 1.8f),
                    deferIfExternalPhysicsPresent);
        }
    }

    public static float clampFinite(float v, float lo, float hi, float fallback) {
        if (!SpringDamper.finite(v)) return fallback;
        return SpringDamper.clamp(v, lo, hi);
    }

    /** Normalizes accepted mode names; returns null for unknown modes. */
    public static String normalizeMode(String modeName) {
        if (modeName == null) return null;
        String m = modeName.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return switch (m) {
            case "og_mca", "ogmca", "og", "mca", "original_mca" -> MODE_OG_MCA;
            case "toi", "trade_of_immersion", "tradeofimmersion", "mcabodyshapes" -> MODE_TOI;
            case "hearthwright", "hw" -> MODE_HEARTHWRIGHT;
            default -> null;
        };
    }

    /** Hearthwright owns the unified physics unless disabled, or deferral is on and mcabp is present. */
    public static boolean isActive(Settings s, boolean mcabpLoaded) {
        if (s == null || !s.enabled()) return false;
        if (s.deferIfExternalPhysicsPresent() && mcabpLoaded) return false;
        return s.applyToOgMca() || s.applyToToi() || s.applyToHearthwright();
    }

    public static boolean isModeToggleOn(Settings s, String modeName) {
        String m = normalizeMode(modeName);
        if (s == null || m == null) return false;
        return switch (m) {
            case MODE_OG_MCA -> s.applyToOgMca();
            case MODE_TOI -> s.applyToToi();
            case MODE_HEARTHWRIGHT -> s.applyToHearthwright();
            default -> false;
        };
    }

    public static boolean isModeCovered(Settings s, boolean mcabpLoaded, String modeName) {
        return isActive(s, mcabpLoaded) && isModeToggleOn(s, modeName);
    }

    /**
     * Strict adult-only gate: babies, MCA children/teens, and any non-adult entity get zero physics.
     * adultShapeable is the result of HearthwrightAgeGate.isShapeableAdult (players or adult MCA villagers only).
     */
    public static boolean eligibleAdult(boolean adultShapeable, boolean baby, boolean adultFemaleOrPlayer) {
        return adultShapeable && !baby && adultFemaleOrPlayer;
    }

    /** Chestplate coverage dampens the clothed response; factor 0 = fully suppressed, 1 = no dampening. */
    public static float armorScale(boolean wearingChestArmor, float armorDampeningFactor) {
        if (!wearingChestArmor) return 1f;
        return clampFinite(armorDampeningFactor, 0f, 1f, 0.45f);
    }

    /** Taller/larger entities move a touch more, smaller ones less; bounded. */
    public static float sizeScale(float entityScale, float bbHeight) {
        float s = SpringDamper.finite(entityScale) && entityScale > 0f ? entityScale : 1f;
        float h = SpringDamper.finite(bbHeight) && bbHeight > 0f ? bbHeight / 1.8f : 1f;
        return SpringDamper.clamp((float) Math.sqrt(s * h), 0.5f, 1.5f);
    }

    /** Wrapped yaw delta in degrees (-180..180). */
    public static float yawDelta(float previousYaw, float currentYaw) {
        if (!SpringDamper.finite(previousYaw) || !SpringDamper.finite(currentYaw)) return 0f;
        float d = (currentYaw - previousYaw) % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }
}
