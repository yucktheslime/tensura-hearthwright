package dev.yucktheslime.tensurahearthwright.data;
import java.util.*;

/** Presentation profiles for exact registry declarations inspected from seven optional mod artifacts.
 * Never registers or fabricates native races, stats, capabilities or evolution requirements.
 * A native beast stays beast; a spirit still requires an independently established body.
 * Each id was extracted from its actual registrar <clinit> with constructor and registry field.
 */
public final class AddonRaceAppearance {
    private AddonRaceAppearance(){}
    public enum Body { NATURAL_HUMANOID, MONSTER_HUMANOID, NATIVE_BEAST, SPIRIT_NEEDS_BODY }
    public record Profile(Body body,String subtype,String family,int rank){}
    private static final Map<String,Profile> PROFILES=new LinkedHashMap<>();
    static {
        add("mysticism:insect",Body.NATIVE_BEAST,"addon:insect_base","insect_base",0);
        add("mysticism:ant",Body.NATIVE_BEAST,"addon:insect_ant","insect_ant",0);
        add("mysticism:beetle",Body.NATIVE_BEAST,"addon:insect_beetle","insect_beetle",0);
        add("mysticism:centipede",Body.NATIVE_BEAST,"addon:insect_centipede","insect_centipede",0);
        add("mysticism:mantis",Body.NATIVE_BEAST,"addon:insect_mantis","insect_mantis",0);
        add("mysticism:scorpion",Body.NATIVE_BEAST,"addon:insect_scorpion","insect_scorpion",0);
        add("mysticism:wasp",Body.NATIVE_BEAST,"addon:insect_wasp","insect_wasp",0);
        add("mysticism:fire_ant",Body.NATIVE_BEAST,"addon:insect_ant","insect_ant",1);
        add("mysticism:fire_ant_insectar",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",2);
        add("mysticism:fire_ant_savant",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",3);
        add("mysticism:flame_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",3);
        add("mysticism:divine_fire_ant",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",4);
        add("mysticism:hardshell_ant",Body.NATIVE_BEAST,"addon:insect_ant","insect_ant",1);
        add("mysticism:hardshell_ant_insectar",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",2);
        add("mysticism:hardshell_ant_savant",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",3);
        add("mysticism:earth_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",3);
        add("mysticism:divine_hardshell_ant",Body.MONSTER_HUMANOID,"addon:insect_ant","insect_ant",4);
        add("mysticism:stag_beetle",Body.NATIVE_BEAST,"addon:insect_beetle","insect_beetle",1);
        add("mysticism:stag_beetle_insectar",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",2);
        add("mysticism:stag_beetle_savant",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",3);
        add("mysticism:fantasy_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",3);
        add("mysticism:divine_stag_beetle",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",4);
        add("mysticism:drone_beetle",Body.NATIVE_BEAST,"addon:insect_beetle","insect_beetle",1);
        add("mysticism:drone_beetle_insectar",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",2);
        add("mysticism:drone_beetle_savant",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",3);
        add("mysticism:lightning_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",3);
        add("mysticism:divine_drone_beetle",Body.MONSTER_HUMANOID,"addon:insect_beetle","insect_beetle",4);
        add("mysticism:blue_centipede",Body.NATIVE_BEAST,"addon:insect_centipede","insect_centipede",1);
        add("mysticism:blue_centipede_insectar",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",2);
        add("mysticism:blue_centipede_savant",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:water_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:divine_blue_centipede",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",4);
        add("mysticism:purple_centipede",Body.NATIVE_BEAST,"addon:insect_centipede","insect_centipede",1);
        add("mysticism:purple_centipede_insectar",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",2);
        add("mysticism:purple_centipede_savant",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:spatial_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:divine_purple_centipede",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",4);
        add("mysticism:yellow_centipede",Body.NATIVE_BEAST,"addon:insect_centipede","insect_centipede",1);
        add("mysticism:yellow_centipede_insectar",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",2);
        add("mysticism:yellow_centipede_savant",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:paralysis_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",3);
        add("mysticism:divine_yellow_centipede",Body.MONSTER_HUMANOID,"addon:insect_centipede","insect_centipede",4);
        add("mysticism:lixivant_mantis",Body.NATIVE_BEAST,"addon:insect_mantis","insect_mantis",1);
        add("mysticism:lixivant_mantis_insectar",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",2);
        add("mysticism:lixivant_mantis_savant",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",3);
        add("mysticism:corrosion_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",3);
        add("mysticism:divine_lixivant_mantis",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",4);
        add("mysticism:preying_mantis",Body.NATIVE_BEAST,"addon:insect_mantis","insect_mantis",1);
        add("mysticism:preying_mantis_insectar",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",2);
        add("mysticism:preying_mantis_savant",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",3);
        add("mysticism:steel_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",3);
        add("mysticism:divine_preying_mantis",Body.MONSTER_HUMANOID,"addon:insect_mantis","insect_mantis",4);
        add("mysticism:loxodrome_scorpion",Body.NATIVE_BEAST,"addon:insect_scorpion","insect_scorpion",1);
        add("mysticism:loxodrome_scorpion_insectar",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",2);
        add("mysticism:loxodrome_scorpion_savant",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",3);
        add("mysticism:poison_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",3);
        add("mysticism:divine_loxodrome_scorpion",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",4);
        add("mysticism:singularity_scorpion",Body.NATIVE_BEAST,"addon:insect_scorpion","insect_scorpion",1);
        add("mysticism:singularity_scorpion_insectar",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",2);
        add("mysticism:singularity_scorpion_savant",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",3);
        add("mysticism:gravity_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",3);
        add("mysticism:divine_singularity_scorpion",Body.MONSTER_HUMANOID,"addon:insect_scorpion","insect_scorpion",4);
        add("mysticism:queen_wasp",Body.NATIVE_BEAST,"addon:insect_wasp","insect_wasp",1);
        add("mysticism:queen_wasp_insectar",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",2);
        add("mysticism:queen_wasp_savant",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",3);
        add("mysticism:star_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",3);
        add("mysticism:divine_queen_wasp",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",4);
        add("mysticism:army_wasp",Body.NATIVE_BEAST,"addon:insect_wasp","insect_wasp",1);
        add("mysticism:army_wasp_insectar",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",2);
        add("mysticism:army_wasp_savant",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",3);
        add("mysticism:wind_soul_insect",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",3);
        add("mysticism:divine_army_wasp",Body.MONSTER_HUMANOID,"addon:insect_wasp","insect_wasp",4);
        add("mysticism:forgotten",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",0);
        add("mysticism:remnant",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",1);
        add("mysticism:empty",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",2);
        add("mysticism:revenant",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",3);
        add("mysticism:divine_inferius",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",4);
        add("mysticism:whole",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",2);
        add("mysticism:ascended",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",3);
        add("mysticism:divine_excelsius",Body.SPIRIT_NEEDS_BODY,"addon:phantom","forgotten",4);
        add("mysticism:lesser_elemental",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",0);
        add("mysticism:medium_elemental",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",1);
        add("mysticism:greater_elemental",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",2);
        add("mysticism:elemental_lord",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",3);
        add("mysticism:majin_lord",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",3);
        add("mysticism:divine_majin_elemental",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",4);
        add("mysticism:divine_elemental",Body.SPIRIT_NEEDS_BODY,"addon:elemental","elemental",4);
        add("mysticism:lesser_angel",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",0);
        add("mysticism:greater_angel",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",1);
        add("mysticism:arch_angel",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",2);
        add("mysticism:cherub",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",3);
        add("mysticism:seraph",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",4);
        add("mysticism:fallen_lesser_angel",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",0);
        add("mysticism:fallen_greater_angel",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",1);
        add("mysticism:fallen_arch_angel",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",2);
        add("mysticism:fallen_cherub",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",3);
        add("mysticism:fallen_seraph",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",4);
        add("mysticism:lesser_fallen",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",0);
        add("mysticism:greater_fallen",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",1);
        add("mysticism:arch_fallen",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",2);
        add("mysticism:fallen_lord",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",3);
        add("mysticism:fallen",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",4);
        add("mysticism:phantom",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",0);
        add("mysticism:field_officer",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",1);
        add("mysticism:general",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",2);
        add("mysticism:staff_officer",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",3);
        add("mysticism:mystic_angel",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",4);
        add("mysticism:tengu",Body.MONSTER_HUMANOID,"harpy:feathered","tengu",0);
        add("mysticism:tengu_saint",Body.MONSTER_HUMANOID,"harpy:feathered","tengu",1);
        add("mysticism:divine_tengu",Body.MONSTER_HUMANOID,"harpy:feathered","tengu",2);
        add("mysticism:greater_doll",Body.MONSTER_HUMANOID,"addon:machine","doll",0);
        add("mysticism:arch_doll",Body.MONSTER_HUMANOID,"addon:machine","doll",1);
        add("mysticism:chaos_doll",Body.MONSTER_HUMANOID,"addon:machine","doll",2);
        add("mysticism:chaos_metalloid",Body.MONSTER_HUMANOID,"addon:machine","doll",3);
        add("mysticism:daemon_doll",Body.MONSTER_HUMANOID,"addon:machine","doll",2);
        add("mysticism:devil_doll",Body.MONSTER_HUMANOID,"addon:machine","doll",3);
        add("mysticism:dragonoid",Body.MONSTER_HUMANOID,"dragonewt:winged","dragonoid",0);
        add("mysticism:true_dragonoid",Body.MONSTER_HUMANOID,"dragonewt:winged","dragonoid",1);
        add("mysticism:sculk_worm",Body.NATIVE_BEAST,"addon:sculk","sculk",0);
        add("mysticism:soul_shrieker",Body.NATIVE_BEAST,"addon:sculk","sculk",1);
        add("mysticism:warden",Body.NATIVE_BEAST,"addon:sculk","sculk",4);
        add("mysticism:soul_aberration",Body.NATIVE_BEAST,"addon:sculk","sculk",4);
        add("mysticism:reaper_aberration",Body.NATIVE_BEAST,"addon:sculk","sculk",4);
        add("mysticism:molten_perforator",Body.NATIVE_BEAST,"addon:sculk","sculk",1);
        add("mysticism:magma_worm",Body.NATIVE_BEAST,"addon:sculk","sculk",2);
        add("mysticism:enflamed_aberration",Body.NATIVE_BEAST,"addon:sculk","sculk",3);
        add("mysticism:violence_deity",Body.NATIVE_BEAST,"addon:sculk","sculk",4);
        add("mysticism:charged_perforator",Body.NATIVE_BEAST,"addon:sculk","sculk",1);
        add("mysticism:overloading_worm",Body.NATIVE_BEAST,"addon:sculk","sculk",2);
        add("mysticism:lightning_aberration",Body.NATIVE_BEAST,"addon:sculk","sculk",3);
        add("mysticism:dissonance_deity",Body.NATIVE_BEAST,"addon:sculk","sculk",4);
        add("mysticism:direwolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",0);
        add("mysticism:black_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_black_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:magic_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:blue_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_blue_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:ocean_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:brown_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_brown_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:mountain_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:darkness_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_darkness_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:penumbra_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:frost_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:nivalis_frost_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:glacier_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:green_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_green_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:gale_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:guitar_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:amped_guitar_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:string_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:light_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_light_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:antumbra_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:purple_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_purple_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:planet_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:red_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:mystical_red_fang",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:volcanic_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:scorch_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:blazing_scorch_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:molten_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:star_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",1);
        add("mysticism:tempest_star_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",2);
        add("mysticism:storm_spirit_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",3);
        add("mysticism:divine_wolf",Body.NATIVE_BEAST,"beastfolk:wolf","wolf",4);
        add("mysticism:attuned_wyrm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",0);
        add("mysticism:lesser_glacier_wyrm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",1);
        add("mysticism:greater_glacier_wyrm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",2);
        add("mysticism:frostcoil_sea_serpent",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",3);
        add("mysticism:frostwrought_leviathan",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",4);
        add("mysticism:rimefang_drake",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",3);
        add("mysticism:rimeblight_hydra",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",4);
        add("mysticism:lesser_pyre_wyrm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",1);
        add("mysticism:greater_pyre_wyrm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",2);
        add("mysticism:scorchtail_salamander",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",3);
        add("mysticism:scorchtalon_wyvern",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",4);
        add("mysticism:sunfire_lindwurm",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",3);
        add("mysticism:sundeity_loong",Body.NATIVE_BEAST,"dragonewt:winged","wyrm",4);
        add("mysticism:restricted_human",Body.NATURAL_HUMANOID,"human:standard","restricted",0);
        add("mysticism:restricted_saint",Body.NATURAL_HUMANOID,"human:standard","restricted",1);
        add("mysticism:bound_enlightenment",Body.NATURAL_HUMANOID,"human:standard","restricted",2);
        add("mysticism:heavenly_restriction",Body.NATURAL_HUMANOID,"human:standard","restricted",3);
        add("tensura_kumodesu:small_lesser_taratect",Body.NATIVE_BEAST,"addon:insect","spider",0);
        add("tensura_kumodesu:orthocadinaht",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:small_taratect",Body.NATIVE_BEAST,"addon:insect","spider",1);
        add("tensura_kumodesu:taratect",Body.NATIVE_BEAST,"addon:insect","spider",2);
        add("tensura_kumodesu:great_taratect",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:greater_taratect",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:arch_taratect",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:queen_taratect",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:small_poison_taratect",Body.NATIVE_BEAST,"addon:insect","spider",2);
        add("tensura_kumodesu:zoa_ele",Body.NATIVE_BEAST,"addon:insect","spider",3);
        add("tensura_kumodesu:ede_saine",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:zana_horowa",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:arachne",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:lesser_taratect",Body.NATIVE_BEAST,"addon:insect","spider",1);
        add("tensura_kumodesu:lesser_poison_taratect",Body.NATIVE_BEAST,"addon:insect","spider",2);
        add("tensura_kumodesu:poison_taratect",Body.NATIVE_BEAST,"addon:insect","spider",3);
        add("tensura_kumodesu:great_poison_taratect",Body.NATIVE_BEAST,"addon:insect","spider",4);
        add("tensura_kumodesu:ogre_shaman",Body.MONSTER_HUMANOID,"ogre:dual_horn","ogre",0);
        add("tensura_kumodesu:high_ogre",Body.MONSTER_HUMANOID,"ogre:dual_horn","ogre",1);
        add("tensura_kumodesu:ogre_general",Body.MONSTER_HUMANOID,"ogre:dual_horn","ogre",2);
        add("tensura_kumodesu:ogre_king",Body.MONSTER_HUMANOID,"ogre:dual_horn","ogre",3);
        add("tensura_kumodesu:wrath_oni",Body.MONSTER_HUMANOID,"ogre:dual_horn","ogre",4);
        add("trorigins:true_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:primordial_arch_daemon",Body.MONSTER_HUMANOID,"daemon:primordial_humanoid","daemon",0);
        add("trorigins:primordial_daemon_lord",Body.MONSTER_HUMANOID,"daemon:primordial_humanoid","daemon",1);
        add("trorigins:primordial_devil_lord",Body.MONSTER_HUMANOID,"daemon:primordial_humanoid","daemon",2);
        add("trorigins:origin_arch_angel",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",0);
        add("trorigins:cherub_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",1);
        add("trorigins:seraph_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",2);
        add("trorigins:fallen_origin_arch_angel",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",0);
        add("trorigins:fallen_cherub_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",1);
        add("trorigins:fallen_seraph_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",2);
        add("trorigins:arch_fallen_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",0);
        add("trorigins:fallen_lord_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",1);
        add("trorigins:fallen_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:fallen","fallen",2);
        add("trorigins:mystic_angel_of_origin",Body.SPIRIT_NEEDS_BODY,"addon:angel","angel",0);
        add("trorigins:ultimate_slime",Body.MONSTER_HUMANOID,"slime:humanoid","slime",0);
        add("trorigins:daemon_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_oni",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_fish",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:death_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:elemental_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_boar",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:angel_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:insect_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:blood_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:mystic_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:fallen_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_beast",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_wolf",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragonoid",Body.MONSTER_HUMANOID,"dragonewt:winged","dragonoid",0);
        add("trorigins:dragon_bird",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:pure_dragon",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("trorigins:dragon_giant",Body.NATIVE_BEAST,"dragonewt:winged","dragon",0);
        add("tennogamenolife:flugel",Body.MONSTER_HUMANOID,"addon:flugel","flugel",0);
        add("tennogamenolife:jibril",Body.MONSTER_HUMANOID,"addon:flugel","flugel",2);
        add("tennogamenolife:machine",Body.MONSTER_HUMANOID,"addon:machine","machine",0);
        add("tennogamenolife:befehler",Body.MONSTER_HUMANOID,"addon:machine","machine",1);
        add("tennogamenolife:kampf",Body.MONSTER_HUMANOID,"addon:machine","machine",1);
        add("tennogamenolife:zeichen",Body.MONSTER_HUMANOID,"addon:machine","machine",1);
        add("tennogamenolife:pruefer",Body.MONSTER_HUMANOID,"addon:machine","machine",1);
        add("tennogamenolife:seher",Body.MONSTER_HUMANOID,"addon:machine","machine",1);
        add("tennogamenolife:hubie_dora",Body.MONSTER_HUMANOID,"addon:machine","machine",2);
        add("tennogamenolife:einzeig",Body.MONSTER_HUMANOID,"addon:machine","machine",2);
        add("tennogamenolife:emir_eins",Body.MONSTER_HUMANOID,"addon:machine","machine",2);
        add("tennogamenolife:horou",Body.MONSTER_HUMANOID,"addon:machine","machine",3);
        add("tennogamenolife:raphael",Body.MONSTER_HUMANOID,"addon:flugel","flugel",3);
        add("tennogamenolife:azril",Body.MONSTER_HUMANOID,"addon:flugel","flugel",4);
        add("tennogamenolife:arutoshu",Body.MONSTER_HUMANOID,"addon:flugel","flugel",4);
        add("tennogamenolife:puraiya",Body.MONSTER_HUMANOID,"addon:machine","machine",3);
        add("tennogamenolife:fantasuma",Body.SPIRIT_NEEDS_BODY,"addon:phantom","phantom",0);
        add("tennogamenolife:dwarf",Body.NATURAL_HUMANOID,"dwarf:stout_humanoid","dwarf",0);
        add("tennogamenolife:nii_tiruvirugu",Body.NATURAL_HUMANOID,"dwarf:stout_humanoid","dwarf",1);
        add("tennogamenolife:veigu_dorauvuniru",Body.NATURAL_HUMANOID,"dwarf:stout_humanoid","dwarf",2);
        add("tennogamenolife:roni_dorauvuniru",Body.NATURAL_HUMANOID,"dwarf:stout_humanoid","dwarf",3);
        add("tennogamenolife:ocain",Body.NATURAL_HUMANOID,"dwarf:stout_humanoid","dwarf",4);
        add("tennogamenolife:dragonia",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",0);
        add("tennogamenolife:lesser_dragonia",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",1);
        add("tennogamenolife:middle_dragonia",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",2);
        add("tennogamenolife:higher_dragonia",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",3);
        add("tennogamenolife:aranreivu",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",4);
        add("tennogamenolife:hartyleif",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",4);
        add("tennogamenolife:reginreivu",Body.NATIVE_BEAST,"dragonewt:winged","dragonia",4);
        add("tennogamenolife:higher_flugel",Body.MONSTER_HUMANOID,"addon:flugel","flugel",1);
        add("trarcane:tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",0);
        add("trarcane:abyssal_tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",1);
        add("trarcane:chthonic_tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",1);
        add("trarcane:infernal_tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",1);
        add("trarcane:greater_tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",2);
        add("trarcane:divine_tiefling",Body.NATURAL_HUMANOID,"daemon:primordial_humanoid","tiefling",3);
        add("trarcane:genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",0);
        add("trarcane:air_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",1);
        add("trarcane:earth_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",1);
        add("trarcane:fire_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",1);
        add("trarcane:water_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",1);
        add("trarcane:ancient_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",2);
        add("trarcane:divine_genasi",Body.NATURAL_HUMANOID,"addon:elemental","genasi",3);
        add("trarcane:lesser_fairy",Body.MONSTER_HUMANOID,"addon:fairy","fairy",0);
        add("trarcane:fairy",Body.MONSTER_HUMANOID,"addon:fairy","fairy",1);
        add("trarcane:fairy_lord",Body.MONSTER_HUMANOID,"addon:fairy","fairy",2);
        add("trarcane:fairy_queen",Body.MONSTER_HUMANOID,"addon:fairy","fairy",3);
        add("trstarlight:lesser_aspect_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",0);
        add("trstarlight:aspect_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",1);
        add("trstarlight:greater_aspect_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",2);
        add("trstarlight:lesser_convergence_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",3);
        add("trstarlight:convergence_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:greater_convergence_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:elder_convergence_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:lesser_memory_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",3);
        add("trstarlight:memory_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:greater_memory_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:grand_memory_born",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:false_aspect_of_regression",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:aspect_of_regression",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("trstarlight:mythos",Body.MONSTER_HUMANOID,"addon:aspect","aspect",4);
        add("traddon:shardling",Body.NATIVE_BEAST,"addon:lithoid","lithoid",0);
        add("traddon:geode_golem",Body.MONSTER_HUMANOID,"addon:lithoid","lithoid",1);
        add("traddon:prism_knight",Body.MONSTER_HUMANOID,"addon:lithoid","lithoid",2);
        add("traddon:diamond_sovereign",Body.MONSTER_HUMANOID,"addon:lithoid","lithoid",3);
        // MoreSkills 0.0.5.8: exact MoreskillsRaces registrar and nextRace/previousRaces chain.
        // This is separate from Ascension's Fledgling Bloodfiend line.
        add("tensuramoreskills:bloodfiend",Body.MONSTER_HUMANOID,"vampire:noble_humanoid","moreskills_bloodfiend",0);
        add("tensuramoreskills:elder_bloodfiend",Body.MONSTER_HUMANOID,"vampire:noble_humanoid","moreskills_bloodfiend",1);
        add("tensuramoreskills:blood_noble",Body.MONSTER_HUMANOID,"vampire:noble_humanoid","moreskills_bloodfiend",2);
        add("tensuramoreskills:blood_monarch",Body.MONSTER_HUMANOID,"vampire:noble_humanoid","moreskills_bloodfiend",3);
        add("tensuramoreskills:crimson_progenitor",Body.MONSTER_HUMANOID,"vampire:noble_humanoid","moreskills_bloodfiend",4);
        // Native fragile parasite form is never turned into an MCA humanoid.
        add("tensuramoreskills:parasite",Body.NATIVE_BEAST,"addon:insect","parasite",0);
    }
    private static void add(String id,Body body,String subtype,String family,int rank){
        if(PROFILES.put(id,new Profile(body,subtype,family,rank))!=null)throw new IllegalStateException(id);
    }
    public static Set<String> ids(){return Collections.unmodifiableSet(PROFILES.keySet());}
    public static Profile get(String id){return PROFILES.get(id);}
    public static boolean natural(String id){Profile p=get(id);return p!=null&&p.body==Body.NATURAL_HUMANOID;}
    public static boolean beast(String id){Profile p=get(id);return p!=null&&p.body==Body.NATIVE_BEAST;}
    public static boolean needsBody(String id){Profile p=get(id);return p!=null&&p.body==Body.SPIRIT_NEEDS_BODY;}
    public static boolean acceptsForm(String id,boolean humanoid){return !beast(id)&&(!needsBody(id)||humanoid);}
    public static boolean defaultsHumanoid(String id){Profile p=get(id);return p!=null&&(p.body==Body.NATURAL_HUMANOID||p.body==Body.MONSTER_HUMANOID);}
    public static boolean winged(String id){Profile p=get(id);return p!=null&&switch(p.family){
        case "flugel","angel","fallen","fairy","tengu","dragonoid","insect_wasp" -> true;
        default -> false;
    };}
    public static String subtype(String id){Profile p=get(id);return p==null?"human:standard":p.subtype;}
    public static int rank(String id){Profile p=get(id);return p==null?0:p.rank;}
    public static List<String> extra(String id) {
        Profile p=get(id);if(p==null)return List.of();
        return switch(p.family){
            case "angel","flugel"-> p.rank>=2?List.of("halo_saint_radiance"):List.of();
            case "fallen"->p.rank>=2?List.of("aura_wight_wisps"):List.of();
            case "daemon"->List.of("wings_daemon_bat");
            case "tiefling"->p.rank>=3?List.of("wings_daemon_bat"):List.of();
            case "elemental","genasi","aspect","lithoid"->p.rank>=2?List.of("addon_elemental_gem"):List.of();
            case "machine","doll"->p.rank>=2?List.of("addon_machine_back"):List.of();
            // Existing original animated wisps, tinted crimson rather than lich/undead greens.
            // No automatic armor, weapon, crown, flight, or additional native skills.
            case "moreskills_bloodfiend"->p.rank>=2?List.of("aura_wight_wisps"):List.of();
            default -> List.of();
        };
    }
    private static int[] colors(int... c){return c;}
    public static RaceColorLock.Palette palette(String id){
        Profile p=get(id);if(p==null)return null;
        int[] skin=colors(0xF2D8BE,0xD2AE91,0xA47458,0x805740);
        int[] hair=colors(0x2C2731,0x654B39,0xB49A69,0xDFD8CC);
        int[] eyes=colors(0x83B5C4,0xAD814A,0x48594A), accent=colors(0xC6BDB1,0x657881,0xB68B4D);
        switch(p.family){
            case "angel","flugel","tengu"->{hair=colors(0xEDE2D7,0xC8AB74,0xB4A9E1,0xD189AA,0x302A38);eyes=colors(0xCDB16B,0x83BCDB,0xA68CC8);accent=colors(0xE8E5E1,0xC5BCE6,0xB99A67);}
            case "fallen","phantom","forgotten"->{skin=colors(0xC8C4D2,0xAAA9BA,0x737585,0x575C6C);hair=colors(0x25232D,0x575364,0xC3BBC9);eyes=colors(0xC2A0EC,0x86C4D5,0xD6B195);accent=colors(0x50475D,0x75678F,0x8A9EAB);}
            case "machine","doll"->{skin=colors(0xC4C9D0,0xABAEB5,0x6B727C,0xD8D2C8);hair=colors(0x292E35,0x858F9C,0xC7BFC2,0x5C3E48);eyes=colors(0x72C2D7,0xE4AF62,0xD58177,0xBCCDF7);accent=colors(0x728C9B,0xA2B7B4,0xB78C5F);}
            case "fairy"->{hair=colors(0xD9B976,0xB8D9C4,0xC5AEDB,0xE2D5BD);eyes=colors(0x75BA96,0xA5C8EA,0xDBC173);accent=colors(0x9CDCCB,0xBCA9E9,0xE9D7A7);}
            case "tiefling","daemon"->{skin=colors(0xA86469,0x987BA4,0xB39A80,0xBFC6CE,0x744D53);hair=colors(0x25222B,0x63303A,0x817291,0xDBD0BE);eyes=colors(0xCE724B,0xB8A1DF,0xE1BE5E);accent=colors(0x3B2939,0x81536A,0xAA835F);}
            case "moreskills_bloodfiend"->{
                skin=colors(0xD5D3CF,0xC4C5C4,0xABA9A4,0x80736A);
                hair=colors(0x27232A,0x44272F,0x77747A,0xD5D0CC);
                eyes=colors(0x8F283A,0xBE4557,0xC9878E);
                // Rank-specific defaults with a shared customizable blood palette.
                accent=switch(p.rank){
                    case 0->colors(0x6A2B38,0x8E3C4C,0x713646);
                    case 1->colors(0x873346,0xA34452,0x673044);
                    case 2->colors(0x9C4250,0xB44C62,0x752B43);
                    case 3->colors(0xB3354C,0xC65A67,0x82283C);
                    default->colors(0xD04D66,0xA92F46,0x8A3B54);
                };
            }
            case "genasi","elemental"->{
                if(id.contains("fire")){skin=colors(0xC18665,0xA56350,0xDBAC7C);hair=colors(0x8F3334,0xD89B58,0x492F37);eyes=colors(0xEDA64F,0xC95331);accent=colors(0xE99147,0xAF493C);}
                else if(id.contains("water")){skin=colors(0x86B1B4,0x6E91AE,0xB5D3CB);hair=colors(0x326D87,0x678F9A,0xA2C5CA);eyes=colors(0x70D0D6,0x96C1EB);accent=colors(0x4C91AD,0x8CCEC4);}
                else if(id.contains("earth")){skin=colors(0xAB967F,0x86795F,0xC2B59A);hair=colors(0x574A39,0x8E795D,0x536949);eyes=colors(0xC5AF70,0x91AE62);accent=colors(0x9B8759,0x6D8856);}
                else {skin=colors(0xB7C7CC,0xD6D9DF,0xA7A7CE);hair=colors(0xB1C9D6,0xE0E6E3,0x827EAB);eyes=colors(0x93CDE3,0xD1C9F0);accent=colors(0xA7D7DC,0xB8B4E8,0xD6C4A1);}
            }
            case "aspect"->{hair=colors(0x423952,0xC0B5D8,0xB2A078,0x587E8C);eyes=colors(0xC99DDF,0x9ECFD8,0xE4C77E);accent=colors(0x866DAC,0x6AA9B7,0xC4A064);}
            case "lithoid"->{skin=colors(0x999CA0,0x758285,0xB4A58E);hair=colors(0x586579,0x879FA0,0xA59A7B);eyes=colors(0x83D5E5,0xBBA0E2,0xD5BA75);accent=colors(0x6DBAC8,0xA68BB8,0xCDAF75);}
            case "dragonoid"->{hair=colors(0x324F68,0x763B4D,0x397260,0x343441);eyes=colors(0xD7B453,0x80BCCE);accent=colors(0x4C8194,0x874555,0x568C73);}
            case "slime"->{return RaceColorLock.paletteFor("tensura:slime","slime:humanoid",0);}
            case "ogre"->{return RaceColorLock.paletteFor("tensura:ogre",p.subtype,0);}
            default -> {if(p.family.startsWith("insect")||p.family.equals("spider")){
                skin=colors(0x887F70,0x626C62,0x8A7D98,0xAF967A);hair=colors(0x49413C,0x34514A,0x493A59);eyes=colors(0xC6A659,0xB8D997,0xC393D7);accent=colors(0x797364,0x567B6A,0x8E759C);
            }}
        }
        return new RaceColorLock.Palette(id,skin,hair,eyes,accent);
    }
    public static AppearanceGenetics appearance(String id,String style) {
        Profile p=get(id);if(p==null)return null;
        var a=palette(id);
        // No forced native entity scale for newly audited beast/disembodied forms.
        return new AppearanceGenetics(id,p.subtype,"",defaultsHumanoid(id),a.skin()[0],a.hair()[0],a.eye()[0],a.accent()[0],style,1f);
    }
}
