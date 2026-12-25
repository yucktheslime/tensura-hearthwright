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
        "genocide", "true_edge", "sovereign_vitality", "life_reaver", "skyfall", "abyssal_feast",
        // LegendPowers
        "demon_lords_ambition", "law_of_collapse", "stormcaller", "winters_grasp",
        "ashen_wake", "gravity_well", "blood_tempo", "second_dawn",
        "final_judgment", "crimson_pact", "plague_bearer", "starfall",
        "mirage", "bulwark", "all_seeing", "warlords_banner");

    /** How often a power turns up, before the last victim has its say. The strongest are the rarest. */
    static int weight(String id) {
        return switch (id) {
            case "genocide" -> 4;
            case "second_dawn", "final_judgment", "true_edge" -> 6;
            case "sovereign_vitality", "law_of_collapse", "stormcaller" -> 8;
            default -> 10;
        };
    }

    /** What the last victim was makes some powers five times as likely, but anything can happen. */
    static List<String> favors(String type, String variant) {
        String who = (type == null ? "" : type.substring(type.indexOf(':') + 1)) + " " + (variant == null ? "" : variant);
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        if (has(who, "ender_dragon")) out.addAll(List.of("genocide", "gravity_well", "skyfall"));
        if (has(who, "wither")) out.addAll(List.of("true_edge", "plague_bearer", "second_dawn"));
        if (has(who, "warden", "guardian", "enderman")) out.addAll(List.of("all_seeing", "demon_lords_ambition"));
        if (has(who, "storm", "lightning", "creeper", "breeze")) out.addAll(List.of("stormcaller", "skyfall"));
        if (has(who, "frost", "ice", "snow", "stray", "water", "drowned")) out.add("winters_grasp");
        if (has(who, "scorch", "fire", "blaze", "magma", "ghast", "salamander", "ifrit")) out.addAll(List.of("ashen_wake", "starfall"));
        if (has(who, "earth", "golem", "giant", "ravager", "ogre")) out.addAll(List.of("bulwark", "law_of_collapse"));
        if (has(who, "wind", "sky", "phantom", "bird", "charybdis")) out.addAll(List.of("skyfall", "starfall"));
        if (has(who, "chaos", "shulker", "slime")) out.addAll(List.of("gravity_well", "abyssal_feast"));
        if (has(who, "zombie", "husk", "skeleton", "undead", "ghoul", "wight")) out.addAll(List.of("plague_bearer", "second_dawn"));
        if (has(who, "vampire", "bat", "spider")) out.addAll(List.of("crimson_pact", "life_reaver", "mirage"));
        if (has(who, "pillager", "vindicator", "evoker", "orc", "goblin", "piglin")) out.addAll(List.of("warlords_banner", "blood_tempo", "final_judgment"));
        if (has(who, "daemon", "demon", "lord", "ascended")) out.addAll(List.of("demon_lords_ambition", "sovereign_vitality"));
        return List.copyOf(out);
    }

    private static boolean has(String who, String... words) {
        for (String w : words) if (who.contains(w)) return true;
        return false;
    }

    public static boolean isMajor(String id) { return id != null && MAJOR_IDS.contains(id); }

    /**
     * Picks one power for good, from the weapon's own random id and its last victim. The same weapon always gets the same answer, so a crash or a
     * reload in the middle can't reroll it.
     */
    public static String select(UUID legendId, String exactVictimType, String exactVariant) {
        List<String> favored = favors(exactVictimType, exactVariant);
        int all = 0;
        for (String id : MAJOR_IDS) all += weight(id) * (favored.contains(id) ? 5 : 1);
        long h = legendId.getMostSignificantBits() * 31 + legendId.getLeastSignificantBits();
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        long roll = Math.floorMod(h ^ h >>> 31, (long) all);
        for (String id : MAJOR_IDS) {
            roll -= weight(id) * (favored.contains(id) ? 5 : 1);
            if (roll < 0) return id;
        }
        return MAJOR_IDS.getLast();
    }

    public static String displayName(String id) {
        return switch (id) {
            case "genocide" -> "Genocide";
            case "true_edge" -> "True Edge";
            case "sovereign_vitality" -> "Sovereign Vitality";
            case "life_reaver" -> "Life Reaver";
            case "skyfall" -> "Skyfall";
            case "abyssal_feast" -> "Abyssal Feast";
            case "demon_lords_ambition" -> "Demon Lord's Ambition";
            case "law_of_collapse" -> "Law of Collapse";
            case "stormcaller" -> "Stormcaller";
            case "winters_grasp" -> "Winter's Grasp";
            case "ashen_wake" -> "Ashen Wake";
            case "gravity_well" -> "Gravity Well";
            case "blood_tempo" -> "Blood Tempo";
            case "second_dawn" -> "Second Dawn";
            case "final_judgment" -> "Final Judgment";
            case "crimson_pact" -> "Crimson Pact";
            case "plague_bearer" -> "Plague Bearer";
            case "starfall" -> "Starfall";
            case "mirage" -> "Mirage";
            case "bulwark" -> "Bulwark";
            case "all_seeing" -> "All-Seeing";
            case "warlords_banner" -> "Warlord's Banner";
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
            case "demon_lords_ambition" -> "Weaker enemies within 10 blocks are slowed and lose their strength.";
            case "law_of_collapse" -> "Critical hits send out a shockwave that throws enemies back and drops their shields.";
            case "stormcaller" -> "Every hit sends lightning jumping through up to four more enemies.";
            case "winters_grasp" -> "Hits freeze. Whatever dies frozen shatters and hurts everything around it.";
            case "ashen_wake" -> "Kills burst into flame and set nearby enemies alight. Blocks don't burn.";
            case "gravity_well" -> "Every fifth hit drags all enemies within 10 blocks to your target.";
            case "blood_tempo" -> "Each kill in a row makes you faster and stronger, up to ten. Lasts 12 seconds after the last one.";
            case "second_dawn" -> "When you would die, you stand up again with half your health. Once every ten minutes.";
            case "final_judgment" -> "A hit that leaves an enemy under a fifth of its health kills it. Not bosses or dragons.";
            case "crimson_pact" -> "You heal for 15% of the damage you deal.";
            case "plague_bearer" -> "Hits make enemies wither. When one dies, the plague jumps to four others.";
            case "starfall" -> "Every eighth hit brings down a falling star on everything around your target.";
            case "mirage" -> "A kill turns you invisible and fast for a moment, and enemies lose track of you.";
            case "bulwark" -> "Every kill gives you golden hearts, more with each one.";
            case "all_seeing" -> "You see in the dark, and enemies within 28 blocks glow through walls.";
            case "warlords_banner" -> "Friends and everyone you named within 14 blocks fight harder, take less damage and heal.";
            default -> "";
        };
    }

    /** The plain title from before LegendTitles. Weapons that already have one keep it. */
    /* Stable title on the actual threshold-crossing kill; command path never fabricates a victim. */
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
