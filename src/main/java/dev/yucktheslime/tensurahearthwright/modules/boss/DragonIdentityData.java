package dev.yucktheslime.tensurahearthwright.modules.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Canonical identity record preserved 100% intact across dragon <-> humanoid transitions.
 * Zero entity replacement on MCA Reborn or Tensura entities.
 */
public record DragonIdentityData(
    String dragonIdentityUuid,
    String species,
    String element,
    String ownerUuid,
    String pactPath,
    int trustScore,
    int progressionStage,
    List<String> storedInventoryTags,
    double mana,
    double maxMana,
    Map<String, Integer> cooldowns,
    List<String> learnedSkills,
    boolean humanoidFormActive,
    HumanoidLayerProfile humanoidLayers
) {
    /**
     * Independent MCA-compatible swappable humanoid layer profile matching humanoid_mca/ assets.
     */
    public record HumanoidLayerProfile(
        String baseSkin,
        String outfit,
        String hairstyle,
        String ears,
        String horns,
        String tail,
        boolean wingsEnabled
    ) {
        public static final HumanoidLayerProfile DEFAULT = new HumanoidLayerProfile(
            "storm_base", "storm_regalia", "layered_medium", "dragon_pointed", "storm_horns", "storm_tail", true
        );

        public static HumanoidLayerProfile defaultForSpecies(String species) {
            String s = (species == null || species.isBlank()) ? "storm" : species.toLowerCase(java.util.Locale.ROOT);
            return new HumanoidLayerProfile(
                s + "_base", s + "_regalia", "layered_medium", "dragon_pointed", s + "_horns", s + "_tail", true
            );
        }

        public static final Codec<HumanoidLayerProfile> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.fieldOf("baseSkin").forGetter(HumanoidLayerProfile::baseSkin),
            Codec.STRING.fieldOf("outfit").forGetter(HumanoidLayerProfile::outfit),
            Codec.STRING.fieldOf("hairstyle").forGetter(HumanoidLayerProfile::hairstyle),
            Codec.STRING.fieldOf("ears").forGetter(HumanoidLayerProfile::ears),
            Codec.STRING.fieldOf("horns").forGetter(HumanoidLayerProfile::horns),
            Codec.STRING.fieldOf("tail").forGetter(HumanoidLayerProfile::tail),
            Codec.BOOL.fieldOf("wingsEnabled").forGetter(HumanoidLayerProfile::wingsEnabled)
        ).apply(inst, HumanoidLayerProfile::new));
    }

    public static final DragonIdentityData EMPTY = new DragonIdentityData(
        "", "storm", "storm", "", PactPath.NONE.id(), 0, 1,
        List.of(), 100.0, 100.0, Map.of(), List.of(), false, HumanoidLayerProfile.DEFAULT
    );

    public static DragonIdentityData createFresh(UUID dragonUuid, String species, ElementalAffinity element) {
        String id = dragonUuid != null ? dragonUuid.toString() : UUID.randomUUID().toString();
        String sp = species == null ? "storm" : species;
        String el = element == null ? "storm" : element.id();
        return new DragonIdentityData(
            id, sp, el, "", PactPath.NONE.id(), 0, 1,
            List.of(), 200.0, 200.0, Map.of(), List.of(), false,
            HumanoidLayerProfile.defaultForSpecies(sp)
        );
    }

    public boolean isPresent() {
        return dragonIdentityUuid != null && !dragonIdentityUuid.isBlank();
    }

    public Optional<UUID> ownerUuidParsed() {
        if (ownerUuid == null || ownerUuid.isBlank()) return Optional.empty();
        try { return Optional.of(UUID.fromString(ownerUuid)); } catch (IllegalArgumentException e) { return Optional.empty(); }
    }

    public DragonIdentityData withFormActive(boolean humanoid) {
        return new DragonIdentityData(
            dragonIdentityUuid, species, element, ownerUuid, pactPath, trustScore, progressionStage,
            storedInventoryTags, mana, maxMana, cooldowns, learnedSkills, humanoid, humanoidLayers
        );
    }

    public DragonIdentityData withPact(UUID owner, PactPath path, int initialTrust) {
        return new DragonIdentityData(
            dragonIdentityUuid, species, element, owner == null ? "" : owner.toString(),
            path == null ? PactPath.NONE.id() : path.id(),
            Math.max(trustScore, initialTrust), progressionStage,
            storedInventoryTags, mana, maxMana, cooldowns, learnedSkills, humanoidFormActive, humanoidLayers
        );
    }

    public static final Codec<DragonIdentityData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Codec.STRING.optionalFieldOf("dragonIdentityUuid", "").forGetter(DragonIdentityData::dragonIdentityUuid),
        Codec.STRING.optionalFieldOf("species", "storm").forGetter(DragonIdentityData::species),
        Codec.STRING.optionalFieldOf("element", "storm").forGetter(DragonIdentityData::element),
        Codec.STRING.optionalFieldOf("ownerUuid", "").forGetter(DragonIdentityData::ownerUuid),
        Codec.STRING.optionalFieldOf("pactPath", PactPath.NONE.id()).forGetter(DragonIdentityData::pactPath),
        Codec.INT.optionalFieldOf("trustScore", 0).forGetter(DragonIdentityData::trustScore),
        Codec.INT.optionalFieldOf("progressionStage", 1).forGetter(DragonIdentityData::progressionStage),
        Codec.STRING.listOf().optionalFieldOf("storedInventoryTags", List.of()).forGetter(DragonIdentityData::storedInventoryTags),
        Codec.DOUBLE.optionalFieldOf("mana", 100.0).forGetter(DragonIdentityData::mana),
        Codec.DOUBLE.optionalFieldOf("maxMana", 100.0).forGetter(DragonIdentityData::maxMana),
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("cooldowns", Collections.emptyMap()).forGetter(d -> new LinkedHashMap<>(d.cooldowns())),
        Codec.STRING.listOf().optionalFieldOf("learnedSkills", List.of()).forGetter(DragonIdentityData::learnedSkills),
        Codec.BOOL.optionalFieldOf("humanoidFormActive", false).forGetter(DragonIdentityData::humanoidFormActive),
        HumanoidLayerProfile.CODEC.optionalFieldOf("humanoidLayers", HumanoidLayerProfile.DEFAULT).forGetter(DragonIdentityData::humanoidLayers)
    ).apply(inst, DragonIdentityData::new));
}
