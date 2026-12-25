package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;

import java.util.Locale;
import java.util.Random;

/**
 * Config-toggled v0.6.2 Goblin Offspring Inheritance service.
 * When enabled, offspring of a Goblin parent (with a player or any MCA race) inherits the
 * tensura:goblin race and rolls ~90% male across generations.
 * Zero static optional-mod imports.
 */
public final class GoblinInheritanceService {
    public static final String GOBLIN_RACE_ID = "tensura:goblin";
    public static final double DEFAULT_MALE_CHANCE = 0.90;

    public enum OffspringGender {
        MALE,
        FEMALE
    }

    public record InheritanceOutcome(
        boolean goblinRuleApplied,
        String resolvedRaceId,
        OffspringGender gender
    ) {}

    private GoblinInheritanceService() {}

    public static boolean isGoblinRaceId(String raceId) {
        if (raceId == null || raceId.isBlank()) return false;
        String norm = raceId.trim().toLowerCase(Locale.ROOT);
        return norm.equals(GOBLIN_RACE_ID)
            || norm.equals("goblin")
            || norm.contains(":goblin")
            || norm.contains("hobgoblin")
            || norm.contains("goblin_king")
            || norm.contains("goblin");
    }

    public static boolean isEnabled() {
        try {
            return SuperPatchConfig.GOBLIN_SOCIETY_ENABLED.get()
                && SuperPatchConfig.GOBLIN_INHERITANCE_ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static double configuredMaleChance() {
        try {
            return SuperPatchConfig.GOBLIN_MALE_CHANCE.get();
        } catch (IllegalStateException e) {
            return DEFAULT_MALE_CHANCE;
        }
    }

    /**
     * Pure deterministic evaluation for unit testing and runtime hooks.
     */
    public static InheritanceOutcome resolve(
        boolean inheritanceEnabled,
        double maleChance,
        String parentARaceId,
        String parentBRaceId,
        String fallbackRaceId,
        Random rng
    ) {
        boolean hasGoblinParent = isGoblinRaceId(parentARaceId) || isGoblinRaceId(parentBRaceId);
        double clampedMaleChance = Math.max(0.0, Math.min(1.0, maleChance));
        Random safeRng = rng != null ? rng : new Random();

        if (!inheritanceEnabled || !hasGoblinParent) {
            OffspringGender standardGender = safeRng.nextDouble() < 0.5 ? OffspringGender.MALE : OffspringGender.FEMALE;
            String race = (fallbackRaceId == null || fallbackRaceId.isBlank()) ? "tensura:human" : fallbackRaceId;
            return new InheritanceOutcome(false, race, standardGender);
        }

        OffspringGender goblinGender = safeRng.nextDouble() < clampedMaleChance
            ? OffspringGender.MALE
            : OffspringGender.FEMALE;
        return new InheritanceOutcome(true, GOBLIN_RACE_ID, goblinGender);
    }

    public static InheritanceOutcome resolveConfigured(
        String parentARaceId,
        String parentBRaceId,
        String fallbackRaceId,
        long seed
    ) {
        return resolve(isEnabled(), configuredMaleChance(), parentARaceId, parentBRaceId, fallbackRaceId, new Random(seed));
    }
}
