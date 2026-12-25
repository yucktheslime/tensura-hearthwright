package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * Distinct True Dragon breath attack modes for Hearthwright v0.4.2.
 *
 * Canon vs. Original Mod Mechanics:
 * - Canon (Tensura Light Novel Vol. 15 / Vol. 20): Velgrynd's Burning Breath is a tightly
 *   concentrated, superheated ray rather than a generic fire cone; Veldora's Storm Blast is a
 *   distinct storm/vibration technique; Velzard's frost stems from deceleration/stasis; Milim's
 *   Drago Nova uses stardust (a distinct substance surpassing spiritrons, NOT compressed magicules
 *   and NOT universal to all dragons).
 * - Original Hearthwright Mechanics: Splitting dragon breath into FOCUSED_DISCHARGE vs.
 *   WIDE_SUSTAINED_BREATH, plus an optional rare high-tier lineage/skill-gated STARDUST_NOVA
 *   ultimate, with explicit magicule costs, telegraph lead-times, hitboxes, cooldowns, and recovery.
 */
public enum BreathAttackMode {
    /**
     * Narrow, high-compression thermal/elemental ray (Velgrynd Burning Breath inspiration).
     * Tighter cylinder hitbox, longer range, sharper armor/resistance pierce, shorter telegraph.
     */
    FOCUSED_DISCHARGE(
        "focused",
        28.0,   // baseMagiculeCost
        18,     // telegraphTicks
        34,     // sustainTicks
        22,     // recoveryTicks (exhaustion window)
        80,     // cooldownTicks
        26.0,   // baseRangeBlocks
        1.45,   // baseHalfWidthBlocks
        13.5,   // baseDamage
        0.58f,  // vfxScaleX
        0.58f,  // vfxScaleY
        1.45f,  // vfxScaleZ
        false
    ),

    /**
     * Wider billowing anime breath cone (Storm Blast / sweeping True Dragon breath).
     * Expanding cone hitbox, multi-target turbulence/elemental pressure, sustained sweep.
     */
    WIDE_SUSTAINED_BREATH(
        "wide",
        34.0,   // baseMagiculeCost
        22,     // telegraphTicks
        46,     // sustainTicks
        28,     // recoveryTicks
        95,     // cooldownTicks
        18.0,   // baseRangeBlocks
        4.80,   // baseHalfWidthBlocks (at far end of cone)
        11.0,   // baseDamage
        1.35f,  // vfxScaleX
        1.30f,  // vfxScaleY
        1.05f,  // vfxScaleZ
        false
    ),

    /**
     * Optional rare high-tier Drago Nova-inspired stardust ultimate (Vol. 20 Milim vs. Zelanus inspiration).
     * Strictly gated behind a rare high-tier lineage/skill unlock AND config toggle — NEVER available
     * to regular dragons. Uses multi-stage charge, sparkling star-light visual layer, massive magicule
     * expenditure, heavy recovery window, and interruptible/dodgeable counterplay telegraph.
     */
    STARDUST_NOVA(
        "stardust",
        85.0,   // baseMagiculeCost
        44,     // telegraphTicks (long multi-stage counterplay window)
        52,     // sustainTicks
        70,     // recoveryTicks (heavy post-ultimate exhaustion)
        240,    // cooldownTicks
        32.0,   // baseRangeBlocks
        3.80,   // baseHalfWidthBlocks
        24.0,   // baseDamage
        1.55f,  // vfxScaleX
        1.55f,  // vfxScaleY
        1.65f,  // vfxScaleZ
        true
    );

    private final String id;
    private final double baseMagiculeCost;
    private final int telegraphTicks;
    private final int sustainTicks;
    private final int recoveryTicks;
    private final int cooldownTicks;
    private final double baseRangeBlocks;
    private final double baseHalfWidthBlocks;
    private final double baseDamage;
    private final float vfxScaleX;
    private final float vfxScaleY;
    private final float vfxScaleZ;
    private final boolean requiresStardustLineage;

    BreathAttackMode(String id, double baseMagiculeCost, int telegraphTicks, int sustainTicks,
                     int recoveryTicks, int cooldownTicks, double baseRangeBlocks,
                     double baseHalfWidthBlocks, double baseDamage,
                     float vfxScaleX, float vfxScaleY, float vfxScaleZ,
                     boolean requiresStardustLineage) {
        this.id = id;
        this.baseMagiculeCost = baseMagiculeCost;
        this.telegraphTicks = telegraphTicks;
        this.sustainTicks = sustainTicks;
        this.recoveryTicks = recoveryTicks;
        this.cooldownTicks = cooldownTicks;
        this.baseRangeBlocks = baseRangeBlocks;
        this.baseHalfWidthBlocks = baseHalfWidthBlocks;
        this.baseDamage = baseDamage;
        this.vfxScaleX = vfxScaleX;
        this.vfxScaleY = vfxScaleY;
        this.vfxScaleZ = vfxScaleZ;
        this.requiresStardustLineage = requiresStardustLineage;
    }

    public String id() { return id; }
    public double baseMagiculeCost() { return baseMagiculeCost; }
    public int telegraphTicks() { return telegraphTicks; }
    public int sustainTicks() { return sustainTicks; }
    public int recoveryTicks() { return recoveryTicks; }
    public int cooldownTicks() { return cooldownTicks; }
    public double baseRangeBlocks() { return baseRangeBlocks; }
    public double baseHalfWidthBlocks() { return baseHalfWidthBlocks; }
    public double baseDamage() { return baseDamage; }
    public float vfxScaleX() { return vfxScaleX; }
    public float vfxScaleY() { return vfxScaleY; }
    public float vfxScaleZ() { return vfxScaleZ; }
    public boolean requiresStardustLineage() { return requiresStardustLineage; }

    public String vfxPhaseId(String stage) {
        String s = (stage == null || stage.isBlank()) ? "sustain" : stage.toLowerCase(java.util.Locale.ROOT);
        return s + "_" + id;
    }

    public static BreathAttackMode fromBossAction(BossAction action) {
        if (action == null) return WIDE_SUSTAINED_BREATH;
        return switch (action) {
            case FOCUSED_BREATH_RAY, FEINT_BITE_TO_BREATH -> FOCUSED_DISCHARGE;
            case STARDUST_NOVA_CAST -> STARDUST_NOVA;
            default -> WIDE_SUSTAINED_BREATH;
        };
    }
}
