package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.Locale;
import java.util.Map;

/**
 * Pure common/network data record for the 5 Boss Combat VFX assets
 * (breath_beam, roar_shockwave, ground_fissure, elemental_spire, chaos_rift)
 * across all 8 canonical elemental palettes. Zero client imports.
 */
public record BossCombatVfxData(
    int vfxId,
    String effectId,
    String elementId,
    String phaseId,
    int casterEntityId,
    double x,
    double y,
    double z,
    float yawDeg,
    float pitchDeg,
    float scaleX,
    float scaleY,
    float scaleZ,
    int durationTicks
) {
    public enum EffectType {
        BREATH_BEAM("breath_beam", "posed_head_mouth"),
        ROAR_SHOCKWAVE("roar_shockwave", "world_ground_at_cast_origin"),
        GROUND_FISSURE("ground_fissure", "world_ground_at_impact"),
        ELEMENTAL_SPIRE("elemental_spire", "world_ground_at_target"),
        CHAOS_RIFT("chaos_rift", "world_effect_center");

        private final String id;
        private final String anchor;

        EffectType(String id, String anchor) {
            this.id = id;
            this.anchor = anchor;
        }

        public String id() { return id; }
        public String anchor() { return anchor; }

        public static EffectType fromId(String id) {
            if (id == null) return ROAR_SHOCKWAVE;
            String norm = id.toLowerCase(Locale.ROOT).trim();
            for (EffectType t : values()) {
                if (t.id.equals(norm)) return t;
            }
            return ROAR_SHOCKWAVE;
        }
    }

    public static final Map<String, String> ELEMENT_ALIASES = Map.of(
        "fire", "scorch",
        "ice", "frost",
        "lightning", "storm",
        "void", "chaos",
        "elemental_earth", "earth",
        "elemental_wind", "wind",
        "elemental_sky", "sky"
    );

    public static String canonicalElement(String raw) {
        if (raw == null || raw.isBlank()) return "elemental";
        String norm = raw.toLowerCase(Locale.ROOT).trim();
        if (ELEMENT_ALIASES.containsKey(norm)) return ELEMENT_ALIASES.get(norm);
        return switch (norm) {
            case "storm", "frost", "scorch", "wind", "sky", "earth", "elemental", "chaos" -> norm;
            default -> "elemental";
        };
    }

    public static EffectType forBossAction(BossAction action, BossPhase phase) {
        if (action == null) return EffectType.ROAR_SHOCKWAVE;
        return switch (action) {
            case FEINT_BITE_TO_BREATH, BREATH_SWEEP, FOCUSED_BREATH_RAY, STARDUST_NOVA_CAST -> EffectType.BREATH_BEAM;
            case SEISMIC_SLAM -> EffectType.GROUND_FISSURE;
            case MAGIC_CIRCLE_BARRAGE, AIR_VORTEX_DOWNDRAFT -> EffectType.ELEMENTAL_SPIRE;
            case ULTIMATE_ROAR_CAST -> (phase != null && phase.tier() >= 3)
                ? EffectType.CHAOS_RIFT
                : EffectType.ROAR_SHOCKWAVE;
            default -> EffectType.ROAR_SHOCKWAVE;
        };
    }

    public BossCombatVfxData {
        effectId = EffectType.fromId(effectId).id();
        elementId = canonicalElement(elementId);
        phaseId = (phaseId == null || phaseId.isBlank()) ? "sustain" : phaseId.toLowerCase(Locale.ROOT);
        scaleX = Math.max(0.1f, Math.min(8.0f, scaleX));
        scaleY = Math.max(0.1f, Math.min(8.0f, scaleY));
        scaleZ = Math.max(0.1f, Math.min(10.0f, scaleZ));
        durationTicks = Math.max(10, Math.min(200, durationTicks));
    }
}
