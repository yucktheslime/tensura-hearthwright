package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.UUID;

/**
 * 3-Path Difficult Pact System for True Dragons.
 * Explicitly rejects simple feed-to-tame shortcuts!
 * - Path 1 (BATTLE_DEFEAT): Defeating an adult True Dragon down to its yield threshold (<=12% HP)
 *   after surviving Phase 2+ opens a timed Pact Yield window.
 * - Path 2 (RAISED_FROM_HATCHLING): Incubating a HollowDragonEggEntity and raising/bonding with the
 *   imprinted hatchling to full bond threshold (>= 100 bond points).
 * - Path 3 (MAJOR_FAVOR): Granting a pact via high reputation (>= 100) or verified major world deed.
 */
public final class DragonPactService {
    public static final double BATTLE_YIELD_HP_RATIO = 0.12;
    public static final int BATTLE_YIELD_WINDOW_TICKS = 600; // 30 seconds
    public static final int HATCHLING_BOND_REQUIRED = 100;
    public static final int MAJOR_FAVOR_REPUTATION_REQUIRED = 100;

    public record PactResult(boolean accepted, PactPath path, String message) {}

    private DragonPactService() {}

    /**
     * Explicitly rejects simple feed-to-tame attempts on adult True Dragons.
     */
    public static PactResult attemptFeedTame(UUID playerId, String species) {
        return new PactResult(
            false,
            PactPath.NONE,
            "A True Dragon (" + species + ") cannot be tamed with food. Earn a Pact through Trial of Combat, raising a Hatchling from an egg, or an Oath of Major Favor."
        );
    }

    /**
     * Evaluates whether an adult True Dragon has met the Trial of Combat yield condition.
     */
    public static boolean canOpenBattleYield(double hpRatio, BossPhase highestPhaseReached, boolean alreadyBound) {
        return !alreadyBound
            && hpRatio > 0.0
            && hpRatio <= BATTLE_YIELD_HP_RATIO
            && highestPhaseReached != null
            && highestPhaseReached.tier() >= BossPhase.AWAKENED.tier();
    }

    public static PactResult completeBattlePact(UUID playerId, boolean yieldWindowOpen, int remainingWindowTicks) {
        if (playerId == null) return new PactResult(false, PactPath.NONE, "Invalid player.");
        if (!yieldWindowOpen || remainingWindowTicks <= 0) {
            return new PactResult(false, PactPath.NONE, "The dragon has not yielded in combat.");
        }
        return new PactResult(true, PactPath.BATTLE_DEFEAT, "Pact forged via Trial of Combat!");
    }

    public static PactResult completeHatchlingPact(UUID playerId, UUID imprintedOwnerId, int bondScore) {
        if (playerId == null) return new PactResult(false, PactPath.NONE, "Invalid player.");
        if (imprintedOwnerId != null && !imprintedOwnerId.equals(playerId)) {
            return new PactResult(false, PactPath.NONE, "This hatchling is imprinted on another guardian.");
        }
        if (bondScore < HATCHLING_BOND_REQUIRED) {
            return new PactResult(false, PactPath.NONE,
                "Hatchling bond too low (" + bondScore + "/" + HATCHLING_BOND_REQUIRED + ").");
        }
        return new PactResult(true, PactPath.RAISED_FROM_HATCHLING, "Pact forged via Bond of the Hatchling!");
    }

    public static PactResult completeMajorFavorPact(UUID playerId, int reputationScore, boolean hasMajorDeed) {
        if (playerId == null) return new PactResult(false, PactPath.NONE, "Invalid player.");
        if (!hasMajorDeed && reputationScore < MAJOR_FAVOR_REPUTATION_REQUIRED) {
            return new PactResult(false, PactPath.NONE,
                "Requires Major Favor deed or reputation >= " + MAJOR_FAVOR_REPUTATION_REQUIRED + " (current: " + reputationScore + ").");
        }
        return new PactResult(true, PactPath.MAJOR_FAVOR, "Pact forged via Oath of Major Favor!");
    }
}
