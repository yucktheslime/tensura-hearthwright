package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.UUID;

/**
 * Per-player rolling combat telemetry used by BossTacticalBrain to recognize
 * player habits in real time and pick dynamic counter-tactics.
 */
public final class PlayerCombatMemory {
    public enum DominantPattern {
        BALANCED,
        RANGED_KITE,
        PILLAR_CHEESE,
        SHIELD_TURTLE,
        MELEE_RUSH,
        AERIAL,
        BURST_MAGIC
    }

    private final UUID playerId;
    private double rangedKiteScore;
    private double pillarCheeseScore;
    private double shieldTurtleScore;
    private double meleeRushScore;
    private double aerialScore;
    private double burstMagicScore;

    private int observedTicks;
    private int blockingTicks;

    public PlayerCombatMemory(UUID playerId) {
        this.playerId = playerId;
    }

    public UUID playerId() { return playerId; }
    public double rangedKiteScore() { return rangedKiteScore; }
    public double pillarCheeseScore() { return pillarCheeseScore; }
    public double shieldTurtleScore() { return shieldTurtleScore; }
    public double meleeRushScore() { return meleeRushScore; }
    public double aerialScore() { return aerialScore; }
    public double burstMagicScore() { return burstMagicScore; }

    /**
     * Records one observation sample (called every ~5-10 ticks or per combat tick).
     */
    public void recordSample(double distanceBlocks, double elevationDeltaBlocks,
                             boolean playerBlocking, boolean narrowPillarOrBunker,
                             boolean playerAirborneOrElytra, double decayFactor) {
        decay(decayFactor);
        observedTicks++;
        if (playerBlocking) blockingTicks++;

        if (distanceBlocks > 14.0) {
            rangedKiteScore = clamp(rangedKiteScore + 1.4);
        }
        if (narrowPillarOrBunker || Math.abs(elevationDeltaBlocks) >= 3.0) {
            pillarCheeseScore = clamp(pillarCheeseScore + (narrowPillarOrBunker ? 2.2 : 1.1));
        }
        if (playerBlocking) {
            shieldTurtleScore = clamp(shieldTurtleScore + 1.8);
        } else if (observedTicks >= 10 && ((double) blockingTicks / observedTicks) > 0.40) {
            shieldTurtleScore = clamp(shieldTurtleScore + 0.5);
        }
        if (distanceBlocks < 4.5 && !narrowPillarOrBunker) {
            meleeRushScore = clamp(meleeRushScore + 1.3);
        }
        if (playerAirborneOrElytra) {
            aerialScore = clamp(aerialScore + 1.7);
        }
    }

    /**
     * Records incoming player damage to refine ranged/melee/magic burst profiling.
     */
    public void recordDamage(double damageAmount, double distanceBlocks, boolean isProjectile, boolean isMagicOrSkill) {
        if (isProjectile && distanceBlocks > 12.0) {
            rangedKiteScore = clamp(rangedKiteScore + 2.5);
        }
        if (isMagicOrSkill && damageAmount >= 8.0) {
            burstMagicScore = clamp(burstMagicScore + Math.min(4.0, damageAmount * 0.25));
        }
        if (!isProjectile && distanceBlocks < 4.5) {
            meleeRushScore = clamp(meleeRushScore + Math.min(3.0, damageAmount * 0.2));
        }
    }

    public void decay(double decayFactor) {
        double f = Math.max(0.5, Math.min(0.995, decayFactor));
        rangedKiteScore *= f;
        pillarCheeseScore *= f;
        shieldTurtleScore *= f;
        meleeRushScore *= f;
        aerialScore *= f;
        burstMagicScore *= f;
    }

    public DominantPattern dominantPattern() {
        DominantPattern best = DominantPattern.BALANCED;
        double bestScore = 3.0; // minimum threshold before classifying as a strong habit
        if (pillarCheeseScore > bestScore) { bestScore = pillarCheeseScore; best = DominantPattern.PILLAR_CHEESE; }
        if (shieldTurtleScore > bestScore) { bestScore = shieldTurtleScore; best = DominantPattern.SHIELD_TURTLE; }
        if (rangedKiteScore > bestScore) { bestScore = rangedKiteScore; best = DominantPattern.RANGED_KITE; }
        if (aerialScore > bestScore) { bestScore = aerialScore; best = DominantPattern.AERIAL; }
        if (burstMagicScore > bestScore) { bestScore = burstMagicScore; best = DominantPattern.BURST_MAGIC; }
        if (meleeRushScore > bestScore) { best = DominantPattern.MELEE_RUSH; }
        return best;
    }

    public String summary() {
        return String.format(java.util.Locale.ROOT,
            "pattern=%s [kite=%.1f pillar=%.1f shield=%.1f melee=%.1f aerial=%.1f magic=%.1f]",
            dominantPattern().name(), rangedKiteScore, pillarCheeseScore, shieldTurtleScore,
            meleeRushScore, aerialScore, burstMagicScore);
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(25.0, v));
    }
}
