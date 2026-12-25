package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.EnumMap;
import java.util.Map;

/**
 * 8x8 Elemental Affinity & "Special-Against" Matrix for bosses, dragons, and NPCs.
 * Encodes lore-faithful elemental advantages and resistances:
 * - STORM > SKY, WIND | resisted by EARTH
 * - FROST > WIND, EARTH | resisted by SCORCH
 * - SCORCH > FROST, WIND | resisted by EARTH, SKY
 * - WIND > EARTH, SKY | resisted by STORM, FROST
 * - SKY > SCORCH, EARTH | resisted by STORM, WIND
 * - EARTH > STORM, SCORCH | resisted by FROST, WIND
 * - ELEMENTAL > CHAOS | balanced vs primaries
 * - CHAOS > ELEMENTAL, SKY, EARTH | weak vs ELEMENTAL (volatile order-vs-chaos)
 */
public final class ElementalAffinityMatrix {
    public static final double DEFAULT_WEAKNESS_MULT = 1.35;
    public static final double DEFAULT_RESIST_MULT = 0.70;
    public static final double SAME_ELEMENT_RESIST = 0.75;

    public enum Matchup {
        SUPER_EFFECTIVE,
        NEUTRAL,
        RESISTED,
        SAME_ELEMENT
    }

    private static final Map<ElementalAffinity, Map<ElementalAffinity, Matchup>> MATRIX = new EnumMap<>(ElementalAffinity.class);

    static {
        for (ElementalAffinity atk : ElementalAffinity.values()) {
            Map<ElementalAffinity, Matchup> row = new EnumMap<>(ElementalAffinity.class);
            for (ElementalAffinity def : ElementalAffinity.values()) {
                row.put(def, atk == def ? Matchup.SAME_ELEMENT : Matchup.NEUTRAL);
            }
            MATRIX.put(atk, row);
        }

        // STORM
        set(ElementalAffinity.STORM, ElementalAffinity.SKY, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.STORM, ElementalAffinity.WIND, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.STORM, ElementalAffinity.EARTH, Matchup.RESISTED);

        // FROST
        set(ElementalAffinity.FROST, ElementalAffinity.WIND, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.FROST, ElementalAffinity.EARTH, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.FROST, ElementalAffinity.SCORCH, Matchup.RESISTED);

        // SCORCH
        set(ElementalAffinity.SCORCH, ElementalAffinity.FROST, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.SCORCH, ElementalAffinity.WIND, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.SCORCH, ElementalAffinity.EARTH, Matchup.RESISTED);
        set(ElementalAffinity.SCORCH, ElementalAffinity.SKY, Matchup.RESISTED);

        // WIND
        set(ElementalAffinity.WIND, ElementalAffinity.EARTH, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.WIND, ElementalAffinity.SKY, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.WIND, ElementalAffinity.STORM, Matchup.RESISTED);
        set(ElementalAffinity.WIND, ElementalAffinity.FROST, Matchup.RESISTED);

        // SKY
        set(ElementalAffinity.SKY, ElementalAffinity.SCORCH, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.SKY, ElementalAffinity.EARTH, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.SKY, ElementalAffinity.STORM, Matchup.RESISTED);
        set(ElementalAffinity.SKY, ElementalAffinity.WIND, Matchup.RESISTED);

        // EARTH
        set(ElementalAffinity.EARTH, ElementalAffinity.STORM, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.EARTH, ElementalAffinity.SCORCH, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.EARTH, ElementalAffinity.FROST, Matchup.RESISTED);
        set(ElementalAffinity.EARTH, ElementalAffinity.WIND, Matchup.RESISTED);

        // ELEMENTAL (harmonic order)
        set(ElementalAffinity.ELEMENTAL, ElementalAffinity.CHAOS, Matchup.SUPER_EFFECTIVE);

        // CHAOS (volatile entropy)
        set(ElementalAffinity.CHAOS, ElementalAffinity.ELEMENTAL, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.CHAOS, ElementalAffinity.SKY, Matchup.SUPER_EFFECTIVE);
        set(ElementalAffinity.CHAOS, ElementalAffinity.EARTH, Matchup.SUPER_EFFECTIVE);
    }

    private static void set(ElementalAffinity atk, ElementalAffinity def, Matchup m) {
        MATRIX.get(atk).put(def, m);
    }

    private ElementalAffinityMatrix() {}

    public static Matchup matchup(ElementalAffinity attack, ElementalAffinity defense) {
        if (attack == null || defense == null) return Matchup.NEUTRAL;
        return MATRIX.get(attack).getOrDefault(defense, Matchup.NEUTRAL);
    }

    public static double multiplier(ElementalAffinity attack, ElementalAffinity defense) {
        return multiplier(attack, defense, DEFAULT_WEAKNESS_MULT, DEFAULT_RESIST_MULT);
    }

    public static double multiplier(ElementalAffinity attack, ElementalAffinity defense,
                                    double weaknessMult, double resistMult) {
        return switch (matchup(attack, defense)) {
            case SUPER_EFFECTIVE -> weaknessMult;
            case RESISTED -> resistMult;
            case SAME_ELEMENT -> SAME_ELEMENT_RESIST;
            case NEUTRAL -> 1.0;
        };
    }

    /** Infers an attack's ElementalAffinity from a Minecraft damage type ID string (zero hard mod links). */
    public static ElementalAffinity inferFromDamageTypeId(String damageTypeId) {
        if (damageTypeId == null || damageTypeId.isBlank()) return null;
        String id = damageTypeId.toLowerCase(java.util.Locale.ROOT);
        if (id.contains("lightning") || id.contains("thunder") || id.contains("storm") || id.contains("electro")) {
            return ElementalAffinity.STORM;
        }
        if (id.contains("freeze") || id.contains("frost") || id.contains("ice") || id.contains("cold")) {
            return ElementalAffinity.FROST;
        }
        if (id.contains("fire") || id.contains("flame") || id.contains("lava") || id.contains("scorch") || id.contains("burn") || id.contains("magma")) {
            return ElementalAffinity.SCORCH;
        }
        if (id.contains("wind") || id.contains("gale") || id.contains("sonic")) {
            return ElementalAffinity.WIND;
        }
        if (id.contains("sky") || id.contains("star") || id.contains("holy") || id.contains("radiant")) {
            return ElementalAffinity.SKY;
        }
        if (id.contains("earth") || id.contains("quake") || id.contains("stalagmite") || id.contains("falling_block") || id.contains("cramming")) {
            return ElementalAffinity.EARTH;
        }
        if (id.contains("wither") || id.contains("void") || id.contains("chaos") || id.contains("abyss") || id.contains("eldritch") || id.contains("dragon_breath")) {
            return ElementalAffinity.CHAOS;
        }
        if (id.contains("magic") || id.contains("arcane") || id.contains("spell") || id.contains("elemental")) {
            return ElementalAffinity.ELEMENTAL;
        }
        return null;
    }
}
