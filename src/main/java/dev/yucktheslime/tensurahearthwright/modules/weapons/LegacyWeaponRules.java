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
    public static final List<String> MAJOR_IDS = List.of(
        "genocide", "true_edge", "sovereign_vitality", "life_reaver", "skyfall", "abyssal_feast");

    public static boolean isMajor(String id) { return id != null && MAJOR_IDS.contains(id); }

    /** Deterministic, rare powers: Wither naturally favors True Edge. No invented boss kill for admin-awakened weapons. */
    public static String select(UUID legendId, String exactVictimType, String exactVariant) {
        if ("minecraft:wither".equals(exactVictimType)) return "true_edge";
        if ("minecraft:ender_dragon".equals(exactVictimType)) return "genocide";
        int roll = Math.floorMod((legendId.toString() + "|" + exactVictimType + "|" + exactVariant).hashCode(), 100);
        return roll < 5 ? "genocide" : roll < 17 ? "true_edge" : roll < 32 ? "sovereign_vitality"
             : roll < 54 ? "life_reaver" : roll < 77 ? "skyfall" : "abyssal_feast";
    }

    public static String displayName(String id) {
        return switch (id) {
            case "genocide" -> "Genocide";
            case "true_edge" -> "True Edge";
            case "sovereign_vitality" -> "Sovereign Vitality";
            case "life_reaver" -> "Life Reaver";
            case "skyfall" -> "Skyfall";
            case "abyssal_feast" -> "Abyssal Feast";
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
