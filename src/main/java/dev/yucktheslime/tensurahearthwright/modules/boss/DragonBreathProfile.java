package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.EnumMap;
import java.util.Map;

/**
 * Distinct 8-element Hearthwright breath profiles + optional Stardust Nova overlay profile.
 *
 * Note (Canon vs. Mod Variants):
 * These 8 elemental profiles are original Hearthwright mod variants inspired by Tensura concepts
 * (e.g. Velgrynd's accelerating thermal ray, Veldora's storm/vibration turbulence, Velzard's
 * deceleration/stasis, Milim's stardust Drago Nova), NOT literal canon named True Dragons.
 */
public record DragonBreathProfile(
    String profileId,
    ElementalAffinity affinity,
    String signatureTag,
    double armorPierceFraction,
    double horizontalImpulse,
    double verticalImpulse,
    int slownessTicks,
    int slownessAmplifier,
    int freezeTicks,
    int burnSeconds,
    boolean triggersLightningPulse,
    boolean appliesSpatialPull,
    boolean adaptiveElemental,
    boolean bypassesStandardElementalResist
) {
    private static final Map<ElementalAffinity, DragonBreathProfile> BY_ELEMENT = new EnumMap<>(ElementalAffinity.class);

    public static final DragonBreathProfile STARDUST_NOVA_PROFILE = new DragonBreathProfile(
        "stardust_nova",
        ElementalAffinity.SKY,
        "sparkling_stardust_annihilation",
        0.55,   // high barrier/armor penetration (Drago Nova inspiration)
        1.15,   // heavy recoil knockback
        0.45,
        40,
        1,
        0,
        0,
        false,
        false,
        false,
        true    // stardust surpasses standard elemental resistance
    );

    static {
        // Storm: pulsing lightning/pressure & turbulence knockback/impulse
        BY_ELEMENT.put(ElementalAffinity.STORM, new DragonBreathProfile(
            "storm_turbulence", ElementalAffinity.STORM, "pulsing_lightning_turbulence",
            0.15, 0.95, 0.36, 0, 0, 0, 0, true, false, false, false
        ));
        // Frost: deceleration/slowing/freezing/stasis (Velzard conceptual foundation)
        BY_ELEMENT.put(ElementalAffinity.FROST, new DragonBreathProfile(
            "frost_stasis", ElementalAffinity.FROST, "deceleration_stasis_frost",
            0.10, 0.20, 0.05, 110, 3, 180, 0, false, false, false, false
        ));
        // Scorch: focused accelerating thermal ray with resistance-piercing heat build-up (Velgrynd inspiration)
        BY_ELEMENT.put(ElementalAffinity.SCORCH, new DragonBreathProfile(
            "scorch_accelerating_ray", ElementalAffinity.SCORCH, "accelerating_thermal_ray",
            0.40, 0.45, 0.12, 0, 0, 0, 7, false, false, false, false
        ));
        // Wind: high-pressure vortex shear & lift
        BY_ELEMENT.put(ElementalAffinity.WIND, new DragonBreathProfile(
            "wind_pressure_vortex", ElementalAffinity.WIND, "pressure_vortex_shear",
            0.12, 1.15, 0.55, 0, 0, 0, 0, false, false, false, false
        ));
        // Sky: luminous air-current shear & upward burst
        BY_ELEMENT.put(ElementalAffinity.SKY, new DragonBreathProfile(
            "sky_luminous_shear", ElementalAffinity.SKY, "luminous_air_energy",
            0.20, 0.85, 0.62, 0, 0, 0, 0, false, false, false, false
        ));
        // Earth: dense particulate shock & crystalline stagger
        BY_ELEMENT.put(ElementalAffinity.EARTH, new DragonBreathProfile(
            "earth_particulate_shock", ElementalAffinity.EARTH, "dense_particulate_crystal_shock",
            0.25, 0.70, 0.18, 70, 2, 0, 0, false, false, false, false
        ));
        // Elemental: adaptive elemental profile
        BY_ELEMENT.put(ElementalAffinity.ELEMENTAL, new DragonBreathProfile(
            "elemental_adaptive", ElementalAffinity.ELEMENTAL, "adaptive_elemental_flux",
            0.22, 0.55, 0.22, 50, 1, 60, 3, false, false, true, false
        ));
        // Chaos: unstable violet dark energy / spatial distortion pull & disrupt
        BY_ELEMENT.put(ElementalAffinity.CHAOS, new DragonBreathProfile(
            "chaos_spatial_distortion", ElementalAffinity.CHAOS, "unstable_violet_spatial_distortion",
            0.30, -0.55, 0.18, 80, 1, 0, 0, false, true, false, false
        ));
    }

    public static DragonBreathProfile forElement(ElementalAffinity affinity) {
        return BY_ELEMENT.getOrDefault(affinity == null ? ElementalAffinity.ELEMENTAL : affinity,
            BY_ELEMENT.get(ElementalAffinity.ELEMENTAL));
    }

    public static DragonBreathProfile resolve(ElementalAffinity affinity, BreathAttackMode mode) {
        if (mode == BreathAttackMode.STARDUST_NOVA) {
            return STARDUST_NOVA_PROFILE;
        }
        return forElement(affinity);
    }

    public static Map<ElementalAffinity, DragonBreathProfile> allElementalProfiles() {
        return Map.copyOf(BY_ELEMENT);
    }
}
