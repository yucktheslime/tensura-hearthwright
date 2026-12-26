package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * Network-synced elemental magic circle cue data.
 * Matches SPELL_CIRCLE_ADAPTER.json anchor modes:
 * - MOUTH_BREATH: mounted at dragon head/mouth during breath attacks
 * - BODY_ULTIMATE: concentric rings around the dragon body during ultimate casts
 * - GROUND_TRANSFORM: ground seal during dragon <-> humanoid transformation or seismic slam
 * - HAND_CAST: hand seal during humanoid casting
 */
public record SpellCircleRenderData(
    int cueId,
    String element,
    String anchorMode,
    int entityId,
    double x,
    double y,
    double z,
    float radius,
    int chargeTicks,
    int activeTicks
) {
    public static final String ANCHOR_MOUTH_BREATH = "MOUTH_BREATH";
    public static final String ANCHOR_BODY_ULTIMATE = "BODY_ULTIMATE";
    public static final String ANCHOR_GROUND_TRANSFORM = "GROUND_TRANSFORM";
    public static final String ANCHOR_DRAGON_TO_HUMANOID = "DRAGON_TO_HUMANOID_TRANSFORM";
    public static final String ANCHOR_HUMANOID_TO_DRAGON = "HUMANOID_TO_DRAGON_TRANSFORM";

    public boolean isDragonTransformation() {
        return ANCHOR_DRAGON_TO_HUMANOID.equals(anchorMode) || ANCHOR_HUMANOID_TO_DRAGON.equals(anchorMode);
    }

    public boolean transformsToHumanoid() {
        return ANCHOR_DRAGON_TO_HUMANOID.equals(anchorMode);
    }

    public static final String ANCHOR_HAND_CAST = "HAND_CAST";
    /** Upright in front of whoever casts: at the open mouth of a dragon, at the hands of a person. */
    public static final String ANCHOR_SPELL_FRONT = "SPELL_FRONT";

    public int totalTicks() {
        return Math.max(1, chargeTicks + activeTicks);
    }
}
