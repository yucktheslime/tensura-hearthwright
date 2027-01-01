package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Next-level utility-scored tactical boss brain.
 * - Tracks per-player rolling combat telemetry via PlayerCombatMemory
 * - Manages multi-target aggro via ThreatTable
 * - Transitions across 3 escalating HP phases (TERRITORIAL -> AWAKENED -> CATASTROPHE)
 *   with phase-transition shockwaves and brief telegraph immunity windows
 * - Dynamically counters pillar-cheesing, shield-turtling, ranged kiting, aerial foes, and melee dogpiling
 * - Chains combos in Phase 3 (Catastrophe)
 */
public final class BossTacticalBrain {
    private final ElementalAffinity affinity;
    private final Map<UUID, PlayerCombatMemory> memories = new HashMap<>();
    private final ThreatTable threatTable = new ThreatTable();
    private final Map<BossAction, Integer> cooldowns = new EnumMap<>(BossAction.class);

    private BossPhase currentPhase = BossPhase.TERRITORIAL;
    private BossAction lastAction;
    private BossAction queuedComboAction;
    private int phaseImmunityTicks;
    private boolean pendingPhaseTransitionRoar;
    private double phase2Threshold = 0.65;
    private double phase3Threshold = 0.30;

    public BossTacticalBrain(ElementalAffinity affinity) {
        this.affinity = affinity == null ? ElementalAffinity.ELEMENTAL : affinity;
    }

    public ElementalAffinity affinity() { return affinity; }
    public BossPhase currentPhase() { return currentPhase; }
    public ThreatTable threatTable() { return threatTable; }
    public int phaseImmunityTicks() { return phaseImmunityTicks; }
    public BossAction lastAction() { return lastAction; }

    public void configurePhaseThresholds(double phase2, double phase3) {
        this.phase2Threshold = Math.max(0.35, Math.min(0.90, phase2));
        this.phase3Threshold = Math.max(0.10, Math.min(this.phase2Threshold - 0.10, phase3));
    }

    public PlayerCombatMemory memoryFor(UUID playerId) {
        return memories.computeIfAbsent(playerId, PlayerCombatMemory::new);
    }

    public void tickCooldowns() {
        if (phaseImmunityTicks > 0) phaseImmunityTicks--;
        cooldowns.entrySet().removeIf(e -> {
            int next = e.getValue() - 1;
            if (next <= 0) return true;
            e.setValue(next);
            return false;
        });
    }

    public int getCooldown(BossAction action) {
        return cooldowns.getOrDefault(action, 0);
    }

    public boolean isOnCooldown(BossAction action) {
        return getCooldown(action) > 0;
    }

    /**
     * Checks HP ratio and advances phase monotonically (TERRITORIAL -> AWAKENED -> CATASTROPHE).
     * Returns true if a phase transition just triggered!
     */
    public boolean updatePhase(double hpRatio) {
        BossPhase target = BossPhase.fromHpRatio(hpRatio, phase2Threshold, phase3Threshold);
        if (target.tier() > currentPhase.tier()) {
            currentPhase = target;
            phaseImmunityTicks = 30; // 1.5s telegraph immunity during phase roar
            pendingPhaseTransitionRoar = true;
            // Reset ultimate cooldown on phase shift for dramatic escalation
            cooldowns.remove(BossAction.ULTIMATE_ROAR_CAST);
            cooldowns.remove(BossAction.TAKEOFF_REPOSITION);
            return true;
        }
        return false;
    }

    /** Restores persisted BossPhase from entity NBT without re-triggering the transition roar. */
    public void restorePhaseFromNbt(BossPhase phase) {
        if (phase != null) {
            this.currentPhase = phase;
        }
    }

    public boolean consumePendingPhaseTransitionRoar() {
        if (pendingPhaseTransitionRoar) {
            pendingPhaseTransitionRoar = false;
            return true;
        }
        return false;
    }

    /**
     * Selects the highest-utility tactical action for the current combat state and target memory.
     */
    public Optional<BossAction> selectNextAction(BossCombatState state, UUID targetId) {
        return selectNextAction(state, targetId, a -> state == null ? Double.POSITIVE_INFINITY : state.targetDistance());
    }

    public Optional<BossAction> selectNextAction(BossCombatState state, UUID targetId,
            java.util.function.ToDoubleFunction<BossAction> distanceFor) {
        if (state == null) return Optional.empty();

        // Phase transition guarantees an immediate cinematic roar shockwave!
        if (pendingPhaseTransitionRoar && isActionEligible(BossAction.ULTIMATE_ROAR_CAST,state)
            && Double.isFinite(distanceFor.applyAsDouble(BossAction.ULTIMATE_ROAR_CAST))
            && consumePendingPhaseTransitionRoar()) {
            commitAction(BossAction.ULTIMATE_ROAR_CAST, state.phase());
            return Optional.of(BossAction.ULTIMATE_ROAR_CAST);
        }

        // Phase 3 Catastrophe combo follow-up
        if (queuedComboAction != null && state.phase() == BossPhase.CATASTROPHE
                && isActionEligible(queuedComboAction,state)
                && Double.isFinite(distanceFor.applyAsDouble(queuedComboAction))) {
            BossAction combo = queuedComboAction;
            queuedComboAction = null;
            commitAction(combo, state.phase());
            return Optional.of(combo);
        }
        queuedComboAction = null;

        PlayerCombatMemory mem = targetId != null ? memoryFor(targetId) : null;
        BossAction best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (BossAction action : BossAction.values()) {
            if (!isActionEligible(action, state)) continue;
            double actionDistance = distanceFor.applyAsDouble(action);
            if (!Double.isFinite(actionDistance)) continue;
            double score = scoreAction(action, state, mem, actionDistance);
            if (score > bestScore) {
                bestScore = score;
                best = action;
            }
        }

        if (best == null) return Optional.empty();

        commitAction(best, state.phase());

        // Phase 3 combo chaining: Breath -> Dive or Magic Barrage -> Ultimate Roar
        if (state.phase() == BossPhase.CATASTROPHE) {
            if (best == BossAction.BREATH_SWEEP && state.canFly()) {
                queuedComboAction = BossAction.AERIAL_DIVE_SWOOP;
            } else if (best == BossAction.AERIAL_DIVE_SWOOP) {
                queuedComboAction = BossAction.MAGIC_CIRCLE_BARRAGE;
            } else if (best == BossAction.FEINT_BITE_TO_BREATH) {
                queuedComboAction = BossAction.TAIL_WHIP_GUARD_BREAK;
            }
        }

        return Optional.of(best);
    }

    private boolean isActionEligible(BossAction action, BossCombatState state) {
        if (isOnCooldown(action)) return false;
        if (state.mana() < action.manaCost()) return false;
        if (action.requiresPhase2OrHigher() && state.phase().tier() < BossPhase.AWAKENED.tier()) return false;
        if ((action == BossAction.TAKEOFF_REPOSITION || action == BossAction.AERIAL_DIVE_SWOOP || action == BossAction.BANKED_STRAFE)
                && !state.canFly()) {
            return false;
        }
        if (action == BossAction.TAKEOFF_REPOSITION && state.airborne()) return false;
        return true;
    }

    public double scoreAction(BossAction action, BossCombatState state, PlayerCombatMemory mem) {
        return scoreAction(action, state, mem, state.targetDistance());
    }

    private double scoreAction(BossAction action, BossCombatState state, PlayerCombatMemory mem, double dist) {
        double score = 10.0;
        double elev = Math.abs(state.targetElevationDelta());

        // Anti-repetition penalty so combat feels fluid and unpredictable
        if (action == lastAction) {
            score -= 8.0;
        }

        // Distance suitability
        switch (action) {
            case BITE_LUNGE, CLAW_SWIPE -> {
                score += dist <= 5.5 ? 18.0 : (dist <= 9.0 ? 4.0 : -18.0);
                if (state.airborne()) score -= 12.0;
            }
            case TAIL_WHIP_GUARD_BREAK -> {
                score += dist <= 7.0 ? 15.0 : -12.0;
            }
            case WING_BUFFET -> {
                score += dist <= 8.5 ? 14.0 : -10.0;
                if (state.nearbyAttackerCount() >= 2) score += 22.0 + state.nearbyAttackerCount() * 4.0;
            }
            case AIR_VORTEX_DOWNDRAFT -> {
                double elevAbove = state.targetElevationDelta();
                if (elevAbove >= 3.0) {
                    score += 28.0 + Math.min(24.0, elevAbove * 2.6);
                    if (dist <= 28.0) score += 10.0;
                } else {
                    score -= 14.0;
                }
            }
            case SEISMIC_SLAM -> {
                score += dist <= 13.0 ? 12.0 : -4.0;
                if (elev >= 2.5) score += 16.0;
            }
            case FEINT_BITE_TO_BREATH -> {
                score += dist <= 9.5 ? 14.0 : -6.0;
            }
            case BREATH_SWEEP -> {
                score += (dist >= 5.0 && dist <= 22.0) ? 16.0 : 4.0;
            }
            case FOCUSED_BREATH_RAY -> score += dist>=8&&dist<=30?24:-18;
            case STARDUST_NOVA_CAST -> score += state.phase()==BossPhase.CATASTROPHE&&dist>=10?30:-24;
            case TAKEOFF_REPOSITION -> {
                score += state.phase().tier() >= 2 ? 12.0 : -20.0;
                if (state.nearbyAttackerCount() >= 3) score += 18.0;
                if (dist > 16.0) score += 14.0;
            }
            case AERIAL_DIVE_SWOOP -> {
                score += (state.airborne() ? 18.0 : 8.0);
                if (dist >= 10.0) score += 18.0;
            }
            case BANKED_STRAFE -> {
                score += (state.airborne() ? 16.0 : 6.0);
                if (dist >= 12.0) score += 15.0;
            }
            case MAGIC_CIRCLE_BARRAGE -> {
                score += dist >= 8.0 ? 15.0 : 8.0;
                if (state.phase().tier() >= 2) score += 10.0;
            }
            case ULTIMATE_ROAR_CAST -> {
                score += state.phase() == BossPhase.CATASTROPHE ? 24.0 : (state.phase() == BossPhase.AWAKENED ? 12.0 : -6.0);
                if (state.nearbyAttackerCount() >= 2) score += 12.0;
            }
        }

        // Dynamic Counter-Tactic Scoring against PlayerCombatMemory
        if (mem != null) {
            // 1. Counter Pillar-Cheesing / Ceiling Bunkers
            if (mem.pillarCheeseScore() >= 3.0) {
                double w = mem.pillarCheeseScore() * 2.4;
                if (action == BossAction.SEISMIC_SLAM) score += w * 1.4;
                if (action == BossAction.AIR_VORTEX_DOWNDRAFT && state.targetElevationDelta() >= 2.5) score += w * 1.5;
                if (action == BossAction.WING_BUFFET) score += w * 1.1;
                if (action == BossAction.BREATH_SWEEP) score += w * 1.05;
                if (action == BossAction.BITE_LUNGE || action == BossAction.CLAW_SWIPE) score -= w * 0.8;
            }

            // 2. Counter Shield-Turtling
            if (mem.shieldTurtleScore() >= 3.0) {
                double w = mem.shieldTurtleScore() * 2.5;
                if (action == BossAction.TAIL_WHIP_GUARD_BREAK) score += w * 1.35;
                if (action == BossAction.FEINT_BITE_TO_BREATH) score += w * 1.25;
                if (action == BossAction.MAGIC_CIRCLE_BARRAGE) score += w * 1.15;
                if (action == BossAction.BITE_LUNGE || action == BossAction.CLAW_SWIPE) score -= w * 0.9;
            }

            // 3. Counter Ranged Kiting
            if (mem.rangedKiteScore() >= 3.0) {
                double w = mem.rangedKiteScore() * 2.3;
                if (action == BossAction.AERIAL_DIVE_SWOOP) score += w * 1.4;
                if (action == BossAction.BANKED_STRAFE) score += w * 1.15;
                if (action == BossAction.MAGIC_CIRCLE_BARRAGE) score += w * 1.25;
                if (action == BossAction.TAKEOFF_REPOSITION && !state.airborne()) score += w * 0.9;
            }

            // 4. Counter Aerial / Elytra players
            if (mem.aerialScore() >= 3.0) {
                double w = mem.aerialScore() * 2.2;
                if (action == BossAction.AIR_VORTEX_DOWNDRAFT) score += w * 1.65;
                if (action == BossAction.AERIAL_DIVE_SWOOP) score += w * 1.3;
                if (action == BossAction.TAKEOFF_REPOSITION) score += w * 1.1;
                if (action == BossAction.BANKED_STRAFE) score += w * 1.15;
            }

            // 5. Counter Melee Dogpiling / Rush
            if (mem.meleeRushScore() >= 3.0) {
                double w = mem.meleeRushScore() * 1.8;
                if (action == BossAction.WING_BUFFET) score += w * 1.25;
                if (action == BossAction.TAIL_WHIP_GUARD_BREAK) score += w * 1.0;
                if (action == BossAction.TAKEOFF_REPOSITION && state.nearbyAttackerCount() >= 2) score += w * 1.1;
            }

            // 6. Counter Burst Magic Spikes
            if (mem.burstMagicScore() >= 3.0) {
                double w = mem.burstMagicScore() * 2.0;
                if (action == BossAction.ULTIMATE_ROAR_CAST) score += w * 1.1;
                if (action == BossAction.AERIAL_DIVE_SWOOP) score += w * 1.0;
            }
        }

        return score;
    }

    private void commitAction(BossAction action, BossPhase phase) {
        this.lastAction = action;
        double cdScale = phase == BossPhase.CATASTROPHE ? 0.70 : (phase == BossPhase.AWAKENED ? 0.85 : 1.0);
        int cd = Math.max(10, (int) Math.round(action.cooldownTicks() * cdScale));
        cooldowns.put(action, cd);
    }

    public String inspectSummary(UUID primaryTargetId) {
        PlayerCombatMemory mem = primaryTargetId != null ? memories.get(primaryTargetId) : null;
        return String.format(java.util.Locale.ROOT,
            "phase=%s affinity=%s lastAction=%s threatTargets=%d activeCooldowns=%d targetMem=[%s]",
            currentPhase.name(), affinity.id(), lastAction == null ? "none" : lastAction.name(),
            threatTable.size(), cooldowns.size(), mem == null ? "none" : mem.summary());
    }
}
