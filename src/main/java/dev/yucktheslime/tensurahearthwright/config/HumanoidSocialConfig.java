package dev.yucktheslime.tensurahearthwright.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.function.Predicate;

/** Bind once to the existing SuperPatchConfig builder; no separate config registration. */
public final class HumanoidSocialConfig {
    private HumanoidSocialConfig() {}
    public record Policy(boolean enabled, boolean allowNativeHumanoids, boolean trustUnknownHumanLike,
                         Set<String> naturalRaces, Set<String> monsterRaces,
                         Set<String> naturalEntities, Set<String> monsterEntities) {
        public Policy {
            naturalRaces = Set.copyOf(naturalRaces); monsterRaces = Set.copyOf(monsterRaces);
            naturalEntities = Set.copyOf(naturalEntities); monsterEntities = Set.copyOf(monsterEntities);
        }
    }
    // IDs are exact allow/deny candidates, not a claim all of these are registered by every version.
    // Unknown races fail closed by default; pack authors may extend either list.
    private static Set<String> ids(String namespace, String paths) {
        Set<String> result = new HashSet<>();
        for (String path : paths.split(" ")) if (!path.isBlank()) result.add(namespace + ":" + path);
        return Set.copyOf(result);
    }
    private static final Set<String> NATURAL_RACES = ids("tensura",
        "human enlightened_human human_saint divine_human dwarf enlightened_dwarf dwarf_saint divine_dwarf "
        + "elf high_elf enlightened_elf elf_saint divine_elf beastman beastmen beastfolk lycanthrope "
        + "enlightened_beastman beastman_saint divine_beastman merfolk mermaid merman");
    private static final Set<String> MONSTER_RACES = ids("tensura",
        "goblin hobgoblin goblina enlightened_hobgoblin hobgoblin_saint ogre kijin oni fair_oni "
        + "orc high_orc royal_orc orc_lord orc_king orc_disaster spirit_boar lizardman lizardmen "
        + "dragonewt dragonewts dragonnewt divine_dragonewt dragonoid slime demon_slime ultimate_slime "
        + "dragon lesser_dragon arch_dragon divine_dragon true_dragon chaos_dragon wyvern drake "
        + "direwolf dire_wolf tempest_wolf star_wolf tempest_star_wolf black_fang elemental_fang "
        + "insectar insectoid insect_king spirit_insect insectar_king cryptid "
        + "daemon lesser_daemon greater_daemon arch_daemon daemon_lord devil_lord dryad treant "
        + "ghoul vampire wight undead spider black_spider giant");
    private static final Set<String> NATURAL_ENTITIES = Set.of("minecraft:villager", "minecraft:wandering_trader",
        "mca:male_villager", "mca:female_villager", "minecolonies:citizen", "minecolonies:visitor",
        "tensura:human", "tensura:dwarf", "tensura:elf", "tensura:beastman", "tensura:lycanthrope");
    private static final Set<String> MONSTER_ENTITIES = Set.of("tensura_hearthwright:true_dragon",
        "tensura_hearthwright:secondary_dragon", "tensura_hearthwright:dragon_hatchling",
        "tensura_hearthwright:hollow_dragon_egg", "minecraft:slime", "minecraft:magma_cube",
        "minecraft:wolf", "minecraft:ender_dragon", "minecraft:spider", "minecraft:cave_spider");
    public static final Policy DEFAULT = new Policy(true, true, false, NATURAL_RACES, MONSTER_RACES,
        NATURAL_ENTITIES, MONSTER_ENTITIES);
    private record Values(ModConfigSpec.BooleanValue enabled, ModConfigSpec.BooleanValue nativeHumanoids,
        ModConfigSpec.BooleanValue trustUnknown, ModConfigSpec.ConfigValue<List<? extends String>> naturalRaces,
        ModConfigSpec.ConfigValue<List<? extends String>> monsterRaces,
        ModConfigSpec.ConfigValue<List<? extends String>> naturalEntities,
        ModConfigSpec.ConfigValue<List<? extends String>> monsterEntities) {}
    private static volatile Values values;
    private static final Predicate<Object> VALID_ID = o -> o instanceof String s && s.contains(":")
        && ResourceLocation.tryParse(s) != null;
    public static synchronized void define(ModConfigSpec.Builder b) {
        if (values != null) throw new IllegalStateException("HumanoidSocialConfig already defined");
        b.push("humanoidSocialGate");
        var enabled = b.comment("When false this module does not veto eligible server-side callers.").define("enabled", true);
        var nativeHumanoids = b.comment("Allow specifically listed natural humanoid entity types when race storage is absent.").define("allowNativeHumanoids", true);
        var trustUnknown = b.comment("Opt in to trusting human_like for unclassified race IDs; false prevents unknown evolved monsters bypassing promotion.").define("trustUnclassifiedHumanLikeTag", false);
        var natural = b.defineListAllowEmpty("naturalRaceIds", DEFAULT.naturalRaces().stream().sorted().toList(), VALID_ID);
        var monsters = b.defineListAllowEmpty("monsterRaceIds", DEFAULT.monsterRaces().stream().sorted().toList(), VALID_ID);
        var naturalEntity = b.defineListAllowEmpty("naturalEntityIds", DEFAULT.naturalEntities().stream().sorted().toList(), VALID_ID);
        var monsterEntity = b.defineListAllowEmpty("monsterEntityIds", DEFAULT.monsterEntities().stream().sorted().toList(), VALID_ID);
        b.pop();
        values = new Values(enabled, nativeHumanoids, trustUnknown, natural, monsters, naturalEntity, monsterEntity);
    }
    /** What the config said last time; its lists are new objects whenever it is read again. */
    private record Read(boolean enabled, boolean nativeHumanoids, boolean trustUnknown, List<? extends String> a,
        List<? extends String> b, List<? extends String> c, List<? extends String> d, Policy policy) {
        boolean same(Read o) {
            return enabled == o.enabled && nativeHumanoids == o.nativeHumanoids && trustUnknown == o.trustUnknown
                && a == o.a && b == o.b && c == o.c && d == o.d;
        }
    }
    private static volatile Read last;
    public static Policy policy() {
        var v = values;
        if (v == null) return DEFAULT;
        // During early startup before the SERVER config loads, use strict defaults.
        try {
            // Asked for every villager, every step: the sets are only copied again after the config has changed.
            Read now = new Read(v.enabled().get(), v.nativeHumanoids().get(), v.trustUnknown().get(),
                v.naturalRaces().get(), v.monsterRaces().get(), v.naturalEntities().get(), v.monsterEntities().get(), null);
            Read known = last;
            if (known != null && known.same(now)) return known.policy();
            Policy fresh = new Policy(now.enabled(), now.nativeHumanoids(), now.trustUnknown(),
                Set.copyOf(now.a()), Set.copyOf(now.b()), Set.copyOf(now.c()), Set.copyOf(now.d()));
            last = new Read(now.enabled(), now.nativeHumanoids(), now.trustUnknown(), now.a(), now.b(), now.c(), now.d(), fresh);
            return fresh;
        } catch (IllegalStateException e) {
            return DEFAULT;
        }
    }
}
