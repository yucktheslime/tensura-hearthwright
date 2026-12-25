package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Registry of Rare Titled Boss Dragons with elevated stats, custom titles, and dual-element casting.
 */
public final class TitledBossRegistry {
    public record TitledBossSpec(
        String id,
        String displayTitle,
        String species,
        ElementalAffinity primaryElement,
        ElementalAffinity secondaryElement,
        double hpMultiplier,
        double damageMultiplier,
        float scaleBonus
    ) {}

    public static final List<TitledBossSpec> ALL = List.of(
        new TitledBossSpec("sovereign_of_the_tempest", "Sovereign of the Tempest", "storm",
            ElementalAffinity.STORM, ElementalAffinity.WIND, 1.45, 1.25, 1.12f),
        new TitledBossSpec("glacial_monarch", "Glacial Monarch", "frost",
            ElementalAffinity.FROST, ElementalAffinity.SKY, 1.45, 1.25, 1.12f),
        new TitledBossSpec("ashen_calamity", "Ashen Calamity", "scorch",
            ElementalAffinity.SCORCH, ElementalAffinity.EARTH, 1.50, 1.30, 1.15f),
        new TitledBossSpec("prismatic_arbiter", "Prismatic Arbiter", "elemental",
            ElementalAffinity.ELEMENTAL, ElementalAffinity.SKY, 1.55, 1.30, 1.15f),
        new TitledBossSpec("restless_void_dragon", "Restless Void Dragon", "chaos",
            ElementalAffinity.CHAOS, ElementalAffinity.STORM, 1.70, 1.40, 1.20f)
    );

    private TitledBossRegistry() {}

    public static Optional<TitledBossSpec> forSpecies(String species) {
        if (species == null) return Optional.empty();
        for (TitledBossSpec spec : ALL) {
            if (spec.species().equalsIgnoreCase(species)) return Optional.of(spec);
        }
        return Optional.empty();
    }

    public static TitledBossSpec pickRandom(Random rng) {
        return ALL.get(Math.abs(rng.nextInt()) % ALL.size());
    }
}
