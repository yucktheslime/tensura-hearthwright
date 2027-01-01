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
        "void_rift", "seismic_pulse", "tidal_cage", "echo_strike", "adaptive_aegis", "death_ward", "sovereign_rally",
        "demon_lords_ambition", "law_of_collapse", "stormcaller", "winters_grasp", "ashen_wake", "gravity_well", "blood_tempo", "second_dawn", "final_judgment", "crimson_pact", "plague_bearer", "starfall", "mirage", "bulwark", "all_seeing", "warlords_banner",
        "absolute_severance", "mirror_reflection", "predators_gluttony", "shadow_step", "eternal_oath", "magicule_feedback", "world_eaters_echo", "spirit_bane", "aegis_shatter", "rulers_command");
    public static final List<String> MAJOR_IDS = java.util.stream.Stream.concat(ORIGINAL_IDS.stream(), EXPANDED_IDS.stream()).toList();
    private static final int[] WEIGHTS = {3,6,8,12,13,10, 4,7,8,9,9,6,9,8,8,10,4,8,
        8,8,8,9,10,8,10,4,5,10,10,7,10,9,10,9, 3,5,6,7,8,6,4,7,6,8};
    private static final List<List<String>> EXCLUSIONS=List.of(
        List.of("genocide","death_sentence","final_judgment"),
        List.of("true_edge","absolute_severance","aegis_shatter"),
        List.of("death_ward","second_dawn"),
        List.of("thunder_chain","stormcaller"),
        List.of("glacial_prison","winters_grasp"),
        List.of("inferno_eruption","ashen_wake"),
        List.of("storm_vortex","void_rift","gravity_well"),
        List.of("seismic_pulse","law_of_collapse"),
        List.of("life_reaver","crimson_pact"),
        List.of("sovereign_rally","warlords_banner","eternal_oath"),
        List.of("sovereign_vitality","sovereign_rally","blood_tempo"),
        List.of("demon_lords_ambition","rulers_command"));
    public static final int MAX_MAJOR=3, MAX_TOTAL=6;


    private static final List<String> SHOOTER_WORDS = List.of("bow", "gun", "rifle", "pistol", "revolver", "musket", "blunderbuss", "flintlock", "cannon", "launcher",
        "staff", "wand", "scepter", "sceptre", "grimoire", "spellbook", "slingshot", "blowgun", "blowpipe", "railgun");
    /** Does an item's own id say that it shoots or casts? For modded guns and staves that share no class with the vanilla bow. */
    public static boolean shooterName(String path) {
        if (path == null) return false;
        for (String word : path.toLowerCase(java.util.Locale.ROOT).split("[^a-z]+")) {
            if (word.equals("rainbow") || word.equals("elbow") || word.equals("oxbow") || word.equals("quarterstaff") || word.equals("bowstaff")) continue;
            for (String end : SHOOTER_WORDS) if (word.endsWith(end)) return true;
        }
        return false;
    }

    public static boolean isMajor(String id) { return id != null && MAJOR_IDS.contains(id); }

    /** Every new UUID makes a weighted random roll; names, victim types and variants are LORE ONLY. */
    public static String select(UUID legendId, String exactVictimType, String exactVariant) {
        return select(legendId, true);
    }
    public static String select(UUID legendId, boolean expanded) {
        return selectNext(legendId,1,Map.of(),expanded);
    }

    /** More tiers: stable random from UUID and slot, not title, final victim, age or damage source. */
    public static String selectNext(UUID legendId,int slot,Map<String,Integer> old,boolean expanded) {
        if(slot<1||slot>MAX_MAJOR||majorCount(old)>=MAX_MAJOR||old.size()>=MAX_TOTAL)return "";
        int count=expanded?MAJOR_IDS.size():ORIGINAL_IDS.size(),total=0;
        for(int i=0;i<count;i++) if(canGrant(old,MAJOR_IDS.get(i)))total+=WEIGHTS[i];
        if(total==0)return "";
        long mixed=legendId.getMostSignificantBits() ^ Long.rotateLeft(legendId.getLeastSignificantBits(),23);
        // Preserve prior slot-1 random behavior for the same pool; independent later salts.
        if(slot>1){mixed^=0x9E3779B97F4A7C15L*slot;mixed=(mixed^(mixed>>>30))*0xBF58476D1CE4E5B9L;mixed=(mixed^(mixed>>>27))*0x94D049BB133111EBL;mixed^=mixed>>>31;}
        int roll=(int)Math.floorMod(mixed,total);
        for(int i=0;i<count;i++)if(canGrant(old,MAJOR_IDS.get(i))){roll-=WEIGHTS[i];if(roll<0)return MAJOR_IDS.get(i);}
        throw new AssertionError("weight table");
    }

    public static List<String> existingMajors(Map<String,Integer> old){
        return MAJOR_IDS.stream().filter(id->old.getOrDefault(id,0)>0).toList();
    }
    public static int majorCount(Map<String,Integer> old){return existingMajors(old).size();}
    public static String tier(Map<String,Integer> old){return switch(majorCount(old)){case 0->"Dormant";case 1->"Awakened";case 2->"Mythic";default->"God-Grade";};}
    public static int earnedMajorSlots(int kills,int bosses,int mythicKills,int mythicBosses,int godKills,int godBosses){
        if(kills>=Math.max(mythicKills,godKills)&&bosses>=Math.max(mythicBosses,godBosses))return 3;
        if(kills>=mythicKills&&bosses>=mythicBosses)return 2;
        return 1;
    }
    public static boolean canGrant(Map<String,Integer> old,String id){
        if(!isMajor(id)||old.containsKey(id)||old.size()>=MAX_TOTAL||majorCount(old)>=MAX_MAJOR)return false;
        for(var family:EXCLUSIONS)if(family.contains(id)&&family.stream().anyMatch(old::containsKey))return false;
        return true;
    }
    public static Map<String,Integer> grantAdditional(Map<String,Integer> old,String id){
        if(!canGrant(old,id))return Map.copyOf(old);
        var updated=new TreeMap<>(old);updated.put(id,1);return Map.copyOf(updated);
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
            case "absolute_severance" -> "Absolute Severance";
            case "mirror_reflection" -> "Mirror Reflection";
            case "predators_gluttony" -> "Predator's Gluttony";
            case "shadow_step" -> "Shadow Step";
            case "eternal_oath" -> "Eternal Oath";
            case "magicule_feedback" -> "Magicule Feedback";
            case "world_eaters_echo" -> "World Eater's Echo";
            case "spirit_bane" -> "Spirit Bane";
            case "aegis_shatter" -> "Aegis Shatter";
            case "rulers_command" -> "Ruler's Command";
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
            case "absolute_severance" -> "Direct hostile melee hits bypass armor, protection, resistance and absorption.";
            case "mirror_reflection" -> "Reflect hostile projectile damage back as doubled magic damage instead of taking the hit.";
            case "predators_gluttony" -> "The last hostile slain gives this weapon a persistent adaptive aspect; wield it to gain the slain creature family's power.";
            case "shadow_step" -> "Sneaking direct melee hits blink you safely behind your enemy if a loaded collision-free landing exists.";
            case "eternal_oath" -> "Slaying enemies restores the nearby companions you truly named, own or fight beside; shares a portion of native magicules.";
            case "magicule_feedback" -> "Damaging enemies siphons actual usable native magicules from their pool into your own.";
            case "world_eaters_echo" -> "A hostile boss slain creates a devastating echo using its maximum health against nearby enemies.";
            case "spirit_bane" -> "Direct hits against spiritual beings and undead pierce their resistance and deal triple health damage.";
            case "aegis_shatter" -> "Direct hostile melee breaks blocking shields and bypasses absorption; actual damaging hits shatter remaining absorption.";
            case "rulers_command" -> "Damaging strikes command nearby non-boss enemies to drop shields, retreat and stop targeting you.";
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
