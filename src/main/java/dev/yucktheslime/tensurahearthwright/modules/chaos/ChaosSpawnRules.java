package dev.yucktheslime.tensurahearthwright.modules.chaos;

import java.util.Locale;
import java.util.Set;

/**
 * v0.6.1: the {@code chaos} species (Chaos Dragon) is never naturally spawnable.
 * The only legitimate sources are the player-completed Ender Dragon Egg ritual and explicit
 * admin/dev commands ({@code /summon}, {@code /hearthwright boss spawn chaos}, creative spawn eggs).
 *
 * Pure Java (no Minecraft classes) so it is unit-testable and safe on dedicated servers.
 */
public final class ChaosSpawnRules {
    public static final String CHAOS = "chaos";

    /** Spawn reasons that represent world-driven / natural generation rather than a player or admin action. */
    public static final Set<String> NATURAL_SPAWN_REASONS = Set.of(
        "NATURAL", "CHUNK_GENERATION", "SPAWNER", "TRIAL_SPAWNER", "STRUCTURE", "PATROL",
        "REINFORCEMENT", "JOCKEY", "EVENT", "MOB_SUMMONED", "CONVERSION", "BREEDING", "TRIGGERED"
    );

    /** Spawn reasons that are explicit player/admin actions and stay allowed for chaos. */
    public static final Set<String> EXPLICIT_SPAWN_REASONS = Set.of("COMMAND", "SPAWN_EGG", "DISPENSER", "BUCKET");

    private ChaosSpawnRules() {}

    public static boolean isChaos(String species) {
        return species != null && CHAOS.equals(species.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean isNaturalReason(String spawnReasonName) {
        if (spawnReasonName == null) return false;
        return NATURAL_SPAWN_REASONS.contains(spawnReasonName.trim().toUpperCase(Locale.ROOT));
    }

    /** True when a chaos dragon/egg/hatchling arriving through this spawn reason must be refused. */
    public static boolean blocksNaturalChaos(String species, String spawnReasonName) {
        return isChaos(species) && isNaturalReason(spawnReasonName);
    }

    /** True when this species may ever appear in a natural species roll / nest / roost table. */
    public static boolean allowedInNaturalRoll(String species) {
        return !isChaos(species);
    }

    /**
     * Filters a natural species roll: chaos is replaced by the supplied fallback (never chaos).
     * Non-chaos rolls pass through unchanged.
     */
    public static String sanitizeNaturalRoll(String rolled, String fallback) {
        if (!isChaos(rolled)) return rolled;
        if (fallback == null || isChaos(fallback)) return "storm";
        return fallback;
    }
}
