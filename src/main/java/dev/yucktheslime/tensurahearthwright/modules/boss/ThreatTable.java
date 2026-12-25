package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Multi-target threat tracker with damage, healing, proximity, and betrayal/pact grudge weights,
 * smooth decay, and 15% switch hysteresis to prevent erratic target ping-ponging.
 */
public final class ThreatTable {
    public static final double SWITCH_HYSTERESIS = 1.15;

    private final Map<UUID, Double> threat = new HashMap<>();
    private final Map<UUID, Double> grudgeWeight = new HashMap<>();
    private UUID currentPrimary;

    public void addDamageThreat(UUID sourceId, double damage) {
        if (sourceId == null || damage <= 0) return;
        double bonus = grudgeWeight.getOrDefault(sourceId, 1.0);
        threat.merge(sourceId, damage * bonus, Double::sum);
    }

    public void addHealingThreat(UUID healerId, double healAmount) {
        if (healerId == null || healAmount <= 0) return;
        // Punish glass-cannon healers/supports with elevated threat
        threat.merge(healerId, healAmount * 1.45, Double::sum);
    }

    public void addProximityThreat(UUID entityId, double distanceBlocks) {
        if (entityId == null) return;
        if (distanceBlocks < 6.0) {
            threat.merge(entityId, (6.0 - distanceBlocks) * 0.4, Double::sum);
        }
    }

    public void setGrudgeMultiplier(UUID entityId, double multiplier) {
        if (entityId == null) return;
        grudgeWeight.put(entityId, Math.max(1.0, Math.min(3.5, multiplier)));
    }

    public void decayAll(double factor) {
        double f = Math.max(0.5, Math.min(0.995, factor));
        threat.entrySet().removeIf(e -> {
            double next = e.getValue() * f;
            if (next < 0.25) return true;
            e.setValue(next);
            return false;
        });
        if (currentPrimary != null && !threat.containsKey(currentPrimary)) {
            currentPrimary = null;
        }
    }

    public void remove(UUID id) {
        threat.remove(id);
        if (id != null && id.equals(currentPrimary)) {
            currentPrimary = null;
        }
    }

    public Optional<UUID> selectPrimaryTarget(Set<UUID> validCandidates) {
        if (validCandidates == null || validCandidates.isEmpty()) {
            currentPrimary = null;
            return Optional.empty();
        }
        UUID bestId = null;
        double bestScore = -1.0;
        for (UUID id : validCandidates) {
            double score = threat.getOrDefault(id, 0.0);
            if (score > bestScore) {
                bestScore = score;
                bestId = id;
            }
        }
        if (bestId == null) return Optional.empty();

        if (currentPrimary != null && validCandidates.contains(currentPrimary) && !currentPrimary.equals(bestId)) {
            double currentScore = threat.getOrDefault(currentPrimary, 0.0);
            if (bestScore < currentScore * SWITCH_HYSTERESIS) {
                return Optional.of(currentPrimary);
            }
        }
        currentPrimary = bestId;
        return Optional.of(bestId);
    }

    public double getThreat(UUID id) {
        return threat.getOrDefault(id, 0.0);
    }

    public Map<UUID, Double> snapshot() {
        return Collections.unmodifiableMap(new HashMap<>(threat));
    }

    public int size() {
        return threat.size();
    }
}
