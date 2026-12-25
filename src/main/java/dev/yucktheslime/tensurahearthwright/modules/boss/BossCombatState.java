package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * Immutable tactical state snapshot passed into BossTacticalBrain for action scoring.
 */
public record BossCombatState(
    double hpRatio,
    BossPhase phase,
    boolean airborne,
    double mana,
    double maxMana,
    double targetDistance,
    double targetElevationDelta,
    int nearbyAttackerCount,
    boolean mobGriefingAllowed,
    boolean canFly
) {
    public boolean isLowMana() {
        return maxMana > 0 && (mana / maxMana) < 0.25;
    }
}
