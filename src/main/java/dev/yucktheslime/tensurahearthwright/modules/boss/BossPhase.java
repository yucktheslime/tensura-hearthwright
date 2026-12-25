package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * 3-Phase Escalating Boss State Machine.
 */
public enum BossPhase {
    /** 100% - 65% HP: Grounded dominance, measured attacks, assessing attacker patterns. */
    TERRITORIAL(1, "Territorial", 1.0, 1.0),
    /** 65% - 30% HP: Awakened flight, dual elemental spell circles, phase-transition roar shockwave. */
    AWAKENED(2, "Awakened", 1.20, 1.35),
    /** < 30% HP: True Dragon Release — aggressive combo chaining, heightened mana regen, arena ultimates. */
    CATASTROPHE(3, "Catastrophe", 1.40, 1.85);

    private final int tier;
    private final String label;
    private final double damageMultiplier;
    private final double manaRegenMultiplier;

    BossPhase(int tier, String label, double damageMultiplier, double manaRegenMultiplier) {
        this.tier = tier;
        this.label = label;
        this.damageMultiplier = damageMultiplier;
        this.manaRegenMultiplier = manaRegenMultiplier;
    }

    public int tier() { return tier; }
    public String label() { return label; }
    public double damageMultiplier() { return damageMultiplier; }
    public double manaRegenMultiplier() { return manaRegenMultiplier; }

    public static BossPhase fromHpRatio(double hpRatio, double phase2Threshold, double phase3Threshold) {
        if (hpRatio <= phase3Threshold) return CATASTROPHE;
        if (hpRatio <= phase2Threshold) return AWAKENED;
        return TERRITORIAL;
    }

    public static BossPhase fromHpRatio(double hpRatio) {
        return fromHpRatio(hpRatio, 0.65, 0.30);
    }
}
