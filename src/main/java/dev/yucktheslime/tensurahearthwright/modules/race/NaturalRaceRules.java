package dev.yucktheslime.tensurahearthwright.modules.race;

import java.util.ArrayList;
import java.util.List;

/** Which race lives where. No Minecraft in here, so it can be tested on its own. */
public final class NaturalRaceRules {
    /** In a village with a race of its own, this many belong to it. The others are humans who moved in. */
    static final double AT_HOME = 0.8;
    /** In a human village now and then someone from elsewhere has settled. */
    static final double SETTLER = 0.08;

    private static final List<String> ALL = List.of("goblin", "orc", "slime", "dwarf", "elf", "beastfolk", "ogre", "lizardman");

    private NaturalRaceRules() {}

    /** The races that feel at home in a biome. Listed twice means twice as likely. */
    static List<String> homes(String biome) {
        String b = biome == null ? "" : biome;
        List<String> out = new ArrayList<>();
        if (has(b, "swamp", "mangrove", "river", "beach")) out.addAll(List.of("lizardman", "lizardman", "orc", "slime"));
        if (has(b, "jungle", "bamboo")) out.addAll(List.of("beastfolk", "beastfolk", "lizardman", "goblin"));
        if (has(b, "savanna", "badlands", "desert")) out.addAll(List.of("orc", "orc", "beastfolk", "ogre"));
        if (has(b, "forest", "grove", "cherry", "birch")) out.addAll(List.of("elf", "elf", "goblin", "goblin", "slime"));
        if (has(b, "taiga", "snowy", "frozen", "ice")) out.addAll(List.of("beastfolk", "ogre", "goblin", "dwarf"));
        if (has(b, "mountain", "peak", "hill", "slope", "stony", "windswept")) out.addAll(List.of("dwarf", "dwarf", "dwarf", "ogre"));
        if (has(b, "plains", "meadow")) out.addAll(List.of("goblin", "goblin", "beastfolk", "orc", "slime"));
        return out.isEmpty() ? ALL : out;
    }

    private static boolean has(String b, String... words) {
        for (String w : words) if (b.contains(w)) return true;
        return false;
    }

    /** The race a new village belongs to, or an empty text for humans. */
    public static String village(String biome, double humanShare, double roll, double which) {
        if (roll < humanShare) return "";
        List<String> homes = homes(biome);
        return "tensura:" + homes.get(Math.min(homes.size() - 1, (int) (which * homes.size())));
    }

    /** The race of one villager there, or an empty text for a human. */
    public static String villager(String village, String biome, double roll, double which) {
        // Only base lineages can be selected naturally, never elite/evolved forms.
        // Existing dedicated monster settlements remain, but normal human villages
        // have demi-human immigrants, not wild orc/slime/goblin monster populations.
        if (!village.isEmpty()) return roll < AT_HOME && ALL.stream().anyMatch(r->village.equals("tensura:"+r)) ? village : "";
        if(roll>=SETTLER)return "";
        List<String> local=homes(biome).stream().filter(r->r.equals("beastfolk")||r.equals("dwarf")||r.equals("elf")).toList();
        if(local.isEmpty())local=List.of("beastfolk","dwarf","elf");
        return "tensura:"+local.get(Math.min(local.size()-1,(int)(which*local.size())));
    }
}
