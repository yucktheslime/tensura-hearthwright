package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Pure, deterministic major legendary-power allocation and exact species matching.
 *  Major powers occupy one of the existing six trait slots, without changing the old item codec.
 */
public final class LegacyWeaponRules {
    private LegacyWeaponRules() {}
    public static final List<String> ORIGINAL_IDS = List.of(
        "genocide", "true_edge", "sovereign_vitality", "life_reaver", "skyfall", "abyssal_feast");
    public static final List<String> EXPANDED_IDS = List.of(
        "death_sentence", "glacial_prison", "storm_vortex", "inferno_eruption", "thunder_chain",
        "void_rift", "seismic_pulse", "tidal_cage", "echo_strike", "adaptive_aegis", "death_ward", "sovereign_rally");
    public static final List<String> MAJOR_IDS = java.util.stream.Stream.concat(ORIGINAL_IDS.stream(), EXPANDED_IDS.stream()).toList();
    private static final int[] WEIGHTS = {3,6,8,12,13,10, 4,7,8,9,9,6,9,8,8,10,4,8};

    public static boolean isMajor(String id) { return id != null && MAJOR_IDS.contains(id); }

    /** Every new UUID makes a weighted random roll; names, victim types and variants are LORE ONLY. */
    public static String select(UUID legendId, String exactVictimType, String exactVariant) {
        return select(legendId, true);
    }
    public static String select(UUID legendId, boolean expanded) {
        int count = expanded ? MAJOR_IDS.size() : ORIGINAL_IDS.size();
        int total = 0;
        for (int i=0; i<count; i++) total += WEIGHTS[i];
        // UUIDs originate from UUID.randomUUID; mix both halves before reducing.
        long mixed=legendId.getMostSignificantBits() ^ Long.rotateLeft(legendId.getLeastSignificantBits(),23);
        int roll=(int)Math.floorMod(mixed,total);
        for (int i=0;i<count;i++) {
            roll-=WEIGHTS[i];
            if(roll<0)return MAJOR_IDS.get(i);
        }
        throw new AssertionError("weight table");
    }

    public static String displayName(String id) {
        return switch (id) {
            case "genocide" -> "Genocide";
            case "true_edge" -> "True Edge";
            case "sovereign_vitality" -> "Sovereign Vitality";
            case "life_reaver" -> "Life Reaver";
            case "skyfall" -> "Skyfall";
            case "abyssal_feast" -> "Abyssal Feast";
            case "death_sentence" -> "Death Sentence";
            case "glacial_prison" -> "Glacial Prison";
            case "storm_vortex" -> "Storm Vortex";
            case "inferno_eruption" -> "Inferno Eruption";
            case "thunder_chain" -> "Thunder Chain";
            case "void_rift" -> "Void Rift";
            case "seismic_pulse" -> "Seismic Pulse";
            case "tidal_cage" -> "Tidal Cage";
            case "echo_strike" -> "Echo Strike";
            case "adaptive_aegis" -> "Adaptive Aegis";
            case "death_ward" -> "Death Ward";
            case "sovereign_rally" -> "Sovereign Rally";
            default -> "Legend";
        };
    }

    public static String description(String id) {
        return switch (id) {
            case "genocide" -> "A direct critical killing blow slays nearby hostile mobs of the exact same type and variant.";
            case "true_edge" -> "Direct melee strikes ignore armor, protection enchantments and resistance.";
            case "sovereign_vitality" -> "Gain Strength X and Regeneration VI while holding this weapon.";
            case "life_reaver" -> "Direct melee kills of enemies restore 40% of your maximum health.";
            case "skyfall" -> "Gain Speed IV, Haste IV and Jump Boost II while holding this weapon.";
            case "abyssal_feast" -> "Direct melee kills return a substantial portion of the slain enemy's native magicules.";
            case "death_sentence" -> "The second damaging strike on a marked enemy by the same wielder and legend executes it.";
            case "glacial_prison" -> "Damaging strikes imprison enemies in frost: severe slowness, weakness and freezing.";
            case "storm_vortex" -> "Damaging strikes lift and pull nearby enemies into the vortex.";
            case "inferno_eruption" -> "Damaging strikes erupt with burning magic against nearby enemies.";
            case "thunder_chain" -> "Damaging strikes arc lightning through nearby enemies.";
            case "void_rift" -> "Damaging strikes open a gravity rift: nearby enemies are dragged in and blasted.";
            case "seismic_pulse" -> "Damaging strikes send a heavy shockwave knocking nearby enemies away.";
            case "tidal_cage" -> "Damaging strikes trap enemies in a heavy magical tide with exhaustion and slowed movement.";
            case "echo_strike" -> "Damaging melee strikes deliver a second magical blow equal to the original health damage.";
            case "adaptive_aegis" -> "While wielding, incoming combat damage is reduced by 75%.";
            case "death_ward" -> "While wielding, survive a fatal blow and restore half health once every 60 seconds.";
            case "sovereign_rally" -> "While wielding, nearby allies receive immense strength, speed and regeneration.";
            default -> "";
        };
    }

    /** Stable title on the actual threshold-crossing kill; command path never fabricates a victim. */
    public static String title(String existingBaseTitle, String power, String victimName, boolean admin) {
        String base = isMajor(power) ? displayName(power) : existingBaseTitle;
        if (admin) return base + " — Awakened by Decree";
        return victimName == null || victimName.isBlank() ? base : base + " — " + victimName + " Legacy";
    }

    public static String existingMajor(Map<String, Integer> old) {
        for (String major : MAJOR_IDS) if (old.containsKey(major)) return major;
        return "";
    }

    /** Never evict existing traits or alter stored magicules to add a major power. */
    public static Map<String, Integer> grant(Map<String, Integer> old, String power) {
        if (!isMajor(power) || !existingMajor(old).isEmpty() || old.size() >= 6) return Map.copyOf(old);
        Map<String, Integer> out = new TreeMap<>(old);
        out.put(power, 1);
        return Map.copyOf(out);
    }

    public static boolean exactMatch(String type, String variant, String otherType, String otherVariant) {
        return type != null && type.equals(otherType) && variant != null && variant.equals(otherVariant);
    }

    /** The range is a sphere around the killed mob, not the caster; only loaded candidates are considered. */
    public static boolean inRange(double squaredDistance, double radius) {
        return Double.isFinite(squaredDistance) && squaredDistance >= 0 && Double.isFinite(radius)
            && radius > 0 && squaredDistance <= radius * radius;
    }
}
