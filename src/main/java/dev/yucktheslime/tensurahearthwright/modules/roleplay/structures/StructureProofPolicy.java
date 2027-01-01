package dev.yucktheslime.tensurahearthwright.modules.roleplay.structures;

import java.util.List;

/** Exact inspected/public identifiers only; the actual live registry + structure-start proof are separate gates. */
public final class StructureProofPolicy {
    public static final String GRIM_STANDARD="mr_grim_kingdomsloststructuresruins", GRIM_VANILLA="mr_grim_kingdomsloststructuresruinsvanillaedition";
    public static final String GRIM_STANDARD_VERSION="2.0.5", GRIM_VANILLA_VERSION="2.0.2";
    public static final List<String> VANILLA=List.of(
        "minecraft:trial_chambers","minecraft:stronghold","minecraft:ancient_city","minecraft:mineshaft","minecraft:mineshaft_mesa",
        "minecraft:desert_pyramid","minecraft:jungle_pyramid","minecraft:pillager_outpost","minecraft:woodland_mansion",
        "minecraft:ruined_portal","minecraft:fortress","minecraft:bastion_remnant","minecraft:end_city","minecraft:monument");
    // Exact overlapping resources inspected from the two official public Grim JARs, not assumed to be in Esau's installed pack.
    public static final List<String> GRIM=List.of(
        "grim_kingdoms:blackridge_watch","grim_kingdoms:blackridge_watch_taiga","grim_kingdoms:meadow_ruin","grim_kingdoms:meadow_flower_ruin",
        "grim_kingdoms:old_timber_watch","grim_kingdoms:weathered_colosseum","grim_kingdoms:sandfell_outpost","grim_kingdoms:stonyfell_outpost",
        "grim_kingdoms:stonyfell_outpost_plains","grim_kingdoms:glimmervault_fortress","grim_kingdoms:glimmervault_fortress_plains",
        "grim_kingdoms:frostbloom_bastion","grim_kingdoms:snowgrave_citadel","grim_kingdoms:shardspire_castle",
        "grim_kingdoms:silentgale_citadel","grim_kingdoms:silentgale_citadel_plains","grim_kingdoms:whitewarden_keep");
    private StructureProofPolicy(){}
    public static boolean grimAllowed(boolean standardLoaded,String standard,boolean vanillaLoaded,String vanilla){
        if(standardLoaded==vanillaLoaded)return false;
        return standardLoaded?GRIM_STANDARD_VERSION.equals(standard):GRIM_VANILLA_VERSION.equals(vanilla);
    }
}
