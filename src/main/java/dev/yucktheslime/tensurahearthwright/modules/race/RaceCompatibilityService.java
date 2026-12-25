package dev.yucktheslime.tensurahearthwright.modules.race;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * Evaluates mixed-race procreation compatibility for MCA Reborn x Tensura: Reincarnated.
 * Driven by Tensura's verified race tags under data/tensura/tags/manascore_race/races/*.json:
 * - tensura:races/human_like
 * - tensura:races/slime, undead, daemon, spiritual, beastfolk, etc.
 */
public final class RaceCompatibilityService {
    public static final String TAG_HUMAN_LIKE = "tensura:races/human_like";

    public enum ProcreationOutcome {
        NATURAL_BIRTH,
        HYBRID_ELIGIBLE,
        ADOPTION_ONLY
    }

    private RaceCompatibilityService() {}

    public static ProcreationOutcome evaluate(
        ResourceLocation parentARace,
        Set<String> parentATags,
        ResourceLocation parentBRace,
        Set<String> parentBTags
    ) {
        if (!SuperPatchConfig.RACE_COMPATIBILITY_ENABLED.get()) {
            return ProcreationOutcome.NATURAL_BIRTH;
        }

        if (parentARace == null || parentBRace == null) {
            return ProcreationOutcome.NATURAL_BIRTH;
        }

        // Same exact race is always naturally compatible.
        if (parentARace.equals(parentBRace)) {
            return ProcreationOutcome.NATURAL_BIRTH;
        }

        // Check if either parent belongs to an incompatible non-mortal race tag (Slime, Undead, Daemon, Spiritual).
        var blockedTags = SuperPatchConfig.INCOMPATIBLE_RACE_TAGS.get();
        boolean aBlocked = parentATags.stream().anyMatch(blockedTags::contains);
        boolean bBlocked = parentBTags.stream().anyMatch(blockedTags::contains);
        if (aBlocked || bBlocked) {
            return ProcreationOutcome.ADOPTION_ONLY;
        }

        // Cross-race human-like pairs (Human, Elf, Dwarf, Merfolk, Beastfolk)
        if (SuperPatchConfig.ALLOW_HUMAN_LIKE_CROSS_BIRTH.get()
            && parentATags.contains(TAG_HUMAN_LIKE)
            && parentBTags.contains(TAG_HUMAN_LIKE)) {
            return SuperPatchConfig.ENABLE_CUSTOM_HYBRID_RACES.get()
                ? ProcreationOutcome.HYBRID_ELIGIBLE
                : ProcreationOutcome.NATURAL_BIRTH;
        }

        return ProcreationOutcome.ADOPTION_ONLY;
    }
}
