package dev.yucktheslime.tensurahearthwright.data;

import java.util.*;

/** Generated from native mesh manifest. Client-free, deterministic, server-safe. */
public final class ModularTraitCatalog {
    private ModularTraitCatalog() {}
    private static final Map<String,List<String>> RACES=new LinkedHashMap<>(), SUBTYPES=new LinkedHashMap<>(),
        EXTRAS=new LinkedHashMap<>(), VARIANTS=new LinkedHashMap<>();
    private static final Map<String,String> SLOTS=new LinkedHashMap<>(), TINTS=new LinkedHashMap<>();
    public static final List<String> EDITABLE_SLOTS=List.of("ears","tail","horns","wings","beard","crest","mantle","scale_pattern",ReptileEyePlacement.SLOT);
    public static final List<String> BEARDS=List.of("none", "beard_stubble", "beard_goatee", "beard_moustache", "beard_short_full", "beard_long_full", "beard_sideburns", "beard_dwarf_braided");
    static {
        RACES.put("tensura:slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:metal_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:demon_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:god_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:beastfolk", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird", "beastfolk:cat"));
        RACES.put("tensura:beast_lord", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird", "beastfolk:cat"));
        RACES.put("tensura:spirit_beast", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird", "beastfolk:cat"));
        RACES.put("tensura:divine_beast", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird", "beastfolk:cat"));
        RACES.put("tensura:harpy", List.of("harpy:feathered"));
        RACES.put("tensura:harpy_queen", List.of("harpy:feathered"));
        RACES.put("tensura:spirit_bird", List.of("harpy:feathered"));
        RACES.put("tensura:divine_bird", List.of("harpy:feathered"));
        RACES.put("tensura:ogre", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:enlightened_ogre", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:kijin", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:mystic_oni", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:wicked_oni", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:spirit_oni", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:death_oni", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:divine_oni", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:divine_fighter", List.of("ogre:dual_horn", "ogre:single_horn"));
        RACES.put("tensura:goblin", List.of("goblin:classic"));
        RACES.put("tensura:hobgoblin", List.of("goblin:hobgoblin"));
        RACES.put("tensura:enlightened_hobgoblin", List.of("goblin:hobgoblin"));
        RACES.put("tensura:hobgoblin_saint", List.of("goblin:hobgoblin"));
        RACES.put("tensura:giant", List.of("giant:titan_humanoid"));
        RACES.put("tensura:ancient_giant", List.of("giant:titan_humanoid"));
        RACES.put("tensura:divine_giant", List.of("giant:titan_humanoid"));
        RACES.put("tensura:orc", List.of("orc:boar_humanoid"));
        RACES.put("tensura:high_orc", List.of("orc:boar_humanoid"));
        RACES.put("tensura:spirit_boar", List.of("orc:boar_humanoid"));
        RACES.put("tensura:orc_lord", List.of("orc:boar_humanoid"));
        RACES.put("tensura:orc_disaster", List.of("orc:boar_humanoid"));
        RACES.put("tensura:divine_boar", List.of("orc:boar_humanoid"));
        RACES.put("tensura:lizardman", List.of("lizardman:scaled"));
        RACES.put("tensura:dragonewt", List.of("dragonewt:winged", "dragonewt:humanoid"));
        RACES.put("tensura:true_dragonewt", List.of("dragonewt:winged", "dragonewt:humanoid"));
        RACES.put("tensura:divine_dragon", List.of("dragonewt:winged", "dragonewt:humanoid"));
        RACES.put("tensura:merfolk", List.of("merfolk:fin_humanoid"));
        RACES.put("tensura:enlightened_merfolk", List.of("merfolk:fin_humanoid"));
        RACES.put("tensura:merfolk_saint", List.of("merfolk:fin_humanoid"));
        RACES.put("tensura:divine_fish", List.of("merfolk:fin_humanoid"));
        RACES.put("tensura:elf", List.of("elf:high_humanoid"));
        RACES.put("tensura:enlightened_elf", List.of("elf:high_humanoid"));
        RACES.put("tensura:elf_saint", List.of("elf:high_humanoid"));
        RACES.put("tensura:divine_elf", List.of("elf:high_humanoid"));
        RACES.put("tensura:human", List.of("human:standard"));
        RACES.put("tensura:enlightened_human", List.of("human:standard"));
        RACES.put("tensura:human_saint", List.of("human:standard"));
        RACES.put("tensura:divine_human", List.of("human:standard"));
        RACES.put("tensura:dwarf", List.of("dwarf:stout_humanoid"));
        RACES.put("tensura:enlightened_dwarf", List.of("dwarf:stout_humanoid"));
        RACES.put("tensura:dwarf_saint", List.of("dwarf:stout_humanoid"));
        RACES.put("tensura:divine_dwarf", List.of("dwarf:stout_humanoid"));
        RACES.put("tensura:ghoul", List.of("vampire:noble_humanoid"));
        RACES.put("tensura:vampire", List.of("vampire:noble_humanoid"));
        RACES.put("tensura:vampire_overcomer", List.of("vampire:noble_humanoid"));
        RACES.put("tensura:vampire_lord", List.of("vampire:noble_humanoid"));
        RACES.put("tensura:divine_vampire", List.of("vampire:noble_humanoid"));
        RACES.put("tensura:wight", List.of("undead:wight_humanoid"));
        RACES.put("tensura:wight_king", List.of("undead:wight_humanoid"));
        RACES.put("tensura:spirit_skeleton", List.of("undead:wight_humanoid"));
        RACES.put("tensura:divine_skeleton", List.of("undead:wight_humanoid"));
        RACES.put("tensura:lesser_daemon", List.of("daemon:primordial_humanoid"));
        RACES.put("tensura:greater_daemon", List.of("daemon:primordial_humanoid"));
        RACES.put("tensura:arch_daemon", List.of("daemon:primordial_humanoid"));
        RACES.put("tensura:daemon_lord", List.of("daemon:primordial_humanoid"));
        RACES.put("tensura:devil_lord", List.of("daemon:primordial_humanoid"));
        SUBTYPES.put("slime:humanoid", List.of("hair_slime_layered", "slime_hair_gel_tips"));
        SUBTYPES.put("slime:blob", List.of("slime_blob_core", "slime_blob_outer"));
        SUBTYPES.put("beastfolk:wolf", List.of("ears_wolf_pointed", "tail_wolf_bushy", "tail_wolf_bushy_tip"));
        SUBTYPES.put("beastfolk:lion", List.of("ears_lion_rounded", "mane_lion_layered", "tail_lion_tufted", "tail_lion_tufted_tip"));
        SUBTYPES.put("beastfolk:tiger", List.of("ears_tiger_rounded", "tail_tiger_striped", "face_tiger_stripes"));
        SUBTYPES.put("beastfolk:panther", List.of("ears_panther_sleek", "tail_panther_whip"));
        SUBTYPES.put("beastfolk:cat", List.of("ears_panther_sleek", "tail_panther_whip"));
        SUBTYPES.put("beastfolk:fox", List.of("ears_fox_tall", "tail_fox_flared", "tail_fox_flared_tip"));
        SUBTYPES.put("beastfolk:snake", List.of("crest_snake_temple", "tail_snake_scaled"));
        SUBTYPES.put("beastfolk:bear", List.of("ears_bear_rounded", "tail_bear_bobtail"));
        SUBTYPES.put("beastfolk:rabbit", List.of("ears_rabbit_tall", "tail_rabbit_cotton"));
        SUBTYPES.put("beastfolk:bird", List.of("crest_bird_plumes", "tail_bird_fan", "wings_bird_pinions"));
        SUBTYPES.put("harpy:feathered", List.of("ears_harpy_tufts", "wings_harpy_feathered"));
        SUBTYPES.put("ogre:dual_horn", List.of("horns_ogre_dual"));
        SUBTYPES.put("ogre:single_horn", List.of("horns_ogre_single"));
        SUBTYPES.put("goblin:classic", List.of("ears_goblin_swept", "face_goblin_fangs_nose", "face_goblin_fangs", "hair_spiky_crown"));
        SUBTYPES.put("goblin:hobgoblin", List.of("ears_goblin_swept", "face_goblin_fangs", "hair_spiky_crown"));
        SUBTYPES.put("giant:titan_humanoid", List.of("shoulders_giant_wraps"));
        SUBTYPES.put("orc:boar_humanoid", List.of("ears_orc_pointed", "face_orc_boar_snout", "face_orc_tusks"));
        SUBTYPES.put("lizardman:scaled", List.of("crest_lizard_ridges", "tail_dragon_scaled", "face_dragon_scales"));
        SUBTYPES.put("dragonewt:winged", List.of("horns_dragon_swept", "wings_dragon_leathery", "tail_dragon_scaled", "face_dragon_scales"));
        SUBTYPES.put("dragonewt:humanoid", List.of("horns_dragon_swept", "wings_dragon_leathery", "tail_dragon_scaled", "face_dragon_scales"));
        SUBTYPES.put("merfolk:fin_humanoid", List.of("ears_merfolk_fins", "limbs_merfolk_fin_ridges"));
        SUBTYPES.put("elf:high_humanoid", List.of("ears_elf_tapered"));
        SUBTYPES.put("human:standard", List.of());
        SUBTYPES.put("dwarf:stout_humanoid", List.of("beard_dwarf_braided"));
        SUBTYPES.put("vampire:noble_humanoid", List.of("ears_vampire_pointed", "face_vampire_fangs"));
        SUBTYPES.put("undead:wight_humanoid", List.of("mantle_wight_ornamental"));
        SUBTYPES.put("daemon:primordial_humanoid", List.of("horns_daemon_curved", "tail_daemon_spade"));
        EXTRAS.put("tensura:human_saint", List.of("halo_saint_radiance"));
        EXTRAS.put("tensura:divine_human", List.of("halo_saint_radiance"));
        EXTRAS.put("tensura:vampire_lord", List.of("wings_vampire_bat"));
        EXTRAS.put("tensura:divine_vampire", List.of("wings_vampire_bat"));
        EXTRAS.put("tensura:spirit_skeleton", List.of("aura_wight_wisps"));
        EXTRAS.put("tensura:divine_skeleton", List.of("aura_wight_wisps"));
        EXTRAS.put("tensura:arch_daemon", List.of("wings_daemon_bat"));
        EXTRAS.put("tensura:daemon_lord", List.of("wings_daemon_bat"));
        EXTRAS.put("tensura:devil_lord", List.of("wings_daemon_bat"));
        VARIANTS.put("ears_wolf_pointed", List.of("ears_wolf_pointed", "ears_wolf_pointed__compact", "ears_wolf_pointed__tall", "ears_wolf_pointed__wide", "ears_wolf_pointed__swept", "ears_wolf_pointed__droop"));
        VARIANTS.put("ears_lion_rounded", List.of("ears_lion_rounded", "ears_lion_rounded__compact", "ears_lion_rounded__tall", "ears_lion_rounded__wide", "ears_lion_rounded__swept", "ears_lion_rounded__droop"));
        VARIANTS.put("ears_tiger_rounded", List.of("ears_tiger_rounded", "ears_tiger_rounded__compact", "ears_tiger_rounded__tall", "ears_tiger_rounded__wide", "ears_tiger_rounded__swept", "ears_tiger_rounded__droop"));
        VARIANTS.put("ears_panther_sleek", List.of("ears_panther_sleek", "ears_panther_sleek__compact", "ears_panther_sleek__tall", "ears_panther_sleek__wide", "ears_panther_sleek__swept", "ears_panther_sleek__droop"));
        VARIANTS.put("ears_fox_tall", List.of("ears_fox_tall", "ears_fox_tall__compact", "ears_fox_tall__tall", "ears_fox_tall__wide", "ears_fox_tall__swept", "ears_fox_tall__droop"));
        VARIANTS.put("ears_bear_rounded", List.of("ears_bear_rounded", "ears_bear_rounded__compact", "ears_bear_rounded__tall", "ears_bear_rounded__wide", "ears_bear_rounded__swept", "ears_bear_rounded__droop"));
        VARIANTS.put("ears_rabbit_tall", List.of("ears_rabbit_tall", "ears_rabbit_tall__compact", "ears_rabbit_tall__tall", "ears_rabbit_tall__wide", "ears_rabbit_tall__swept", "ears_rabbit_tall__droop"));
        VARIANTS.put("ears_goblin_swept", List.of("ears_goblin_swept", "ears_goblin_swept__compact", "ears_goblin_swept__tall", "ears_goblin_swept__wide", "ears_goblin_swept__swept", "ears_goblin_swept__droop"));
        VARIANTS.put("ears_elf_tapered", List.of("ears_elf_tapered", "ears_elf_tapered__compact", "ears_elf_tapered__tall", "ears_elf_tapered__wide", "ears_elf_tapered__swept", "ears_elf_tapered__droop"));
        VARIANTS.put("ears_vampire_pointed", List.of("ears_vampire_pointed", "ears_vampire_pointed__compact", "ears_vampire_pointed__tall", "ears_vampire_pointed__wide", "ears_vampire_pointed__swept", "ears_vampire_pointed__droop"));
        VARIANTS.put("ears_orc_pointed", List.of("ears_orc_pointed", "ears_orc_pointed__compact", "ears_orc_pointed__tall", "ears_orc_pointed__wide", "ears_orc_pointed__swept", "ears_orc_pointed__droop"));
        VARIANTS.put("ears_harpy_tufts", List.of("ears_harpy_tufts", "ears_harpy_tufts__compact", "ears_harpy_tufts__tall", "ears_harpy_tufts__wide", "ears_harpy_tufts__swept", "ears_harpy_tufts__droop"));
        VARIANTS.put("ears_merfolk_fins", List.of("ears_merfolk_fins", "ears_merfolk_fins__compact", "ears_merfolk_fins__tall", "ears_merfolk_fins__wide", "ears_merfolk_fins__swept", "ears_merfolk_fins__droop"));
        VARIANTS.put("horns_ogre_dual", List.of("horns_ogre_dual", "horns_ogre_dual__compact", "horns_ogre_dual__tall", "horns_ogre_dual__wide"));
        VARIANTS.put("horns_ogre_single", List.of("horns_ogre_single", "horns_ogre_single__compact", "horns_ogre_single__tall", "horns_ogre_single__wide"));
        VARIANTS.put("horns_daemon_curved", List.of("horns_daemon_curved", "horns_daemon_curved__compact", "horns_daemon_curved__tall", "horns_daemon_curved__wide"));
        VARIANTS.put("horns_dragon_swept", List.of("horns_dragon_swept", "horns_dragon_swept__compact", "horns_dragon_swept__tall", "horns_dragon_swept__wide"));
        VARIANTS.put("tail_wolf_bushy", List.of("tail_wolf_bushy", "tail_wolf_bushy__compact", "tail_wolf_bushy__long", "tail_wolf_bushy__full", "tail_wolf_bushy__curled"));
        VARIANTS.put("tail_lion_tufted", List.of("tail_lion_tufted", "tail_lion_tufted__compact", "tail_lion_tufted__long", "tail_lion_tufted__full", "tail_lion_tufted__curled"));
        VARIANTS.put("tail_tiger_striped", List.of("tail_tiger_striped", "tail_tiger_striped__compact", "tail_tiger_striped__long", "tail_tiger_striped__full", "tail_tiger_striped__curled"));
        VARIANTS.put("tail_panther_whip", List.of("tail_panther_whip", "tail_panther_whip__compact", "tail_panther_whip__long", "tail_panther_whip__full", "tail_panther_whip__curled"));
        VARIANTS.put("tail_fox_flared", List.of("tail_fox_flared", "tail_fox_flared__compact", "tail_fox_flared__long", "tail_fox_flared__full", "tail_fox_flared__curled"));
        VARIANTS.put("tail_snake_scaled", List.of("tail_snake_scaled", "tail_snake_scaled__compact", "tail_snake_scaled__long", "tail_snake_scaled__full", "tail_snake_scaled__curled"));
        VARIANTS.put("tail_bear_bobtail", List.of("tail_bear_bobtail", "tail_bear_bobtail__compact", "tail_bear_bobtail__long", "tail_bear_bobtail__full", "tail_bear_bobtail__curled"));
        VARIANTS.put("tail_rabbit_cotton", List.of("tail_rabbit_cotton", "tail_rabbit_cotton__compact", "tail_rabbit_cotton__long", "tail_rabbit_cotton__full", "tail_rabbit_cotton__curled"));
        VARIANTS.put("tail_dragon_scaled", List.of("tail_dragon_scaled", "tail_dragon_scaled__compact", "tail_dragon_scaled__long", "tail_dragon_scaled__full", "tail_dragon_scaled__curled"));
        VARIANTS.put("tail_daemon_spade", List.of("tail_daemon_spade", "tail_daemon_spade__compact", "tail_daemon_spade__long", "tail_daemon_spade__full", "tail_daemon_spade__curled"));
        VARIANTS.put("wings_harpy_feathered", List.of("wings_harpy_feathered", "wings_harpy_feathered__compact", "wings_harpy_feathered__long", "wings_harpy_feathered__broad"));
        VARIANTS.put("wings_dragon_leathery", List.of("wings_dragon_leathery", "wings_dragon_leathery__compact", "wings_dragon_leathery__long", "wings_dragon_leathery__broad"));
        VARIANTS.put("wings_daemon_bat", List.of("wings_daemon_bat", "wings_daemon_bat__compact", "wings_daemon_bat__long", "wings_daemon_bat__broad"));
        VARIANTS.put("wings_vampire_bat", List.of("wings_vampire_bat", "wings_vampire_bat__compact", "wings_vampire_bat__long", "wings_vampire_bat__broad"));
        VARIANTS.put("wings_bird_pinions", List.of("wings_bird_pinions", "wings_bird_pinions__compact", "wings_bird_pinions__long", "wings_bird_pinions__broad"));
        VARIANTS.put("tail_bird_fan", List.of("tail_bird_fan", "tail_bird_fan__compact", "tail_bird_fan__long", "tail_bird_fan__full", "tail_bird_fan__curled"));
        VARIANTS.put("tail_wolf_bushy_tip", List.of("tail_wolf_bushy_tip", "tail_wolf_bushy_tip__compact", "tail_wolf_bushy_tip__long", "tail_wolf_bushy_tip__full", "tail_wolf_bushy_tip__curled"));
        VARIANTS.put("tail_lion_tufted_tip", List.of("tail_lion_tufted_tip", "tail_lion_tufted_tip__compact", "tail_lion_tufted_tip__long", "tail_lion_tufted_tip__full", "tail_lion_tufted_tip__curled"));
        VARIANTS.put("tail_fox_flared_tip", List.of("tail_fox_flared_tip", "tail_fox_flared_tip__compact", "tail_fox_flared_tip__long", "tail_fox_flared_tip__full", "tail_fox_flared_tip__curled"));
        SLOTS.put("ears_wolf_pointed", "ears"); TINTS.put("ears_wolf_pointed", "hair");
        SLOTS.put("ears_lion_rounded", "ears"); TINTS.put("ears_lion_rounded", "hair");
        SLOTS.put("ears_tiger_rounded", "ears"); TINTS.put("ears_tiger_rounded", "hair");
        SLOTS.put("ears_panther_sleek", "ears"); TINTS.put("ears_panther_sleek", "hair");
        SLOTS.put("ears_fox_tall", "ears"); TINTS.put("ears_fox_tall", "hair");
        SLOTS.put("ears_bear_rounded", "ears"); TINTS.put("ears_bear_rounded", "hair");
        SLOTS.put("ears_rabbit_tall", "ears"); TINTS.put("ears_rabbit_tall", "hair");
        SLOTS.put("ears_goblin_swept", "ears"); TINTS.put("ears_goblin_swept", "skin");
        SLOTS.put("ears_elf_tapered", "ears"); TINTS.put("ears_elf_tapered", "skin");
        SLOTS.put("ears_vampire_pointed", "ears"); TINTS.put("ears_vampire_pointed", "skin");
        SLOTS.put("ears_orc_pointed", "ears"); TINTS.put("ears_orc_pointed", "skin");
        SLOTS.put("ears_harpy_tufts", "ears"); TINTS.put("ears_harpy_tufts", "accent");
        SLOTS.put("ears_merfolk_fins", "ears"); TINTS.put("ears_merfolk_fins", "accent");
        SLOTS.put("horns_ogre_dual", "horns"); TINTS.put("horns_ogre_dual", "accent");
        SLOTS.put("horns_ogre_single", "horns"); TINTS.put("horns_ogre_single", "accent");
        SLOTS.put("horns_daemon_curved", "horns"); TINTS.put("horns_daemon_curved", "accent");
        SLOTS.put("horns_dragon_swept", "horns"); TINTS.put("horns_dragon_swept", "accent");
        SLOTS.put("tail_wolf_bushy", "tail"); TINTS.put("tail_wolf_bushy", "hair");
        SLOTS.put("tail_lion_tufted", "tail"); TINTS.put("tail_lion_tufted", "hair");
        SLOTS.put("tail_tiger_striped", "tail"); TINTS.put("tail_tiger_striped", "hair");
        SLOTS.put("tail_panther_whip", "tail"); TINTS.put("tail_panther_whip", "hair");
        SLOTS.put("tail_fox_flared", "tail"); TINTS.put("tail_fox_flared", "hair");
        SLOTS.put("tail_snake_scaled", "tail"); TINTS.put("tail_snake_scaled", "accent");
        SLOTS.put("tail_bear_bobtail", "tail"); TINTS.put("tail_bear_bobtail", "accent");
        SLOTS.put("tail_rabbit_cotton", "tail"); TINTS.put("tail_rabbit_cotton", "accent");
        SLOTS.put("tail_dragon_scaled", "tail"); TINTS.put("tail_dragon_scaled", "accent");
        SLOTS.put("tail_daemon_spade", "tail"); TINTS.put("tail_daemon_spade", "accent");
        SLOTS.put("wings_harpy_feathered", "wings"); TINTS.put("wings_harpy_feathered", "accent");
        SLOTS.put("wings_dragon_leathery", "wings"); TINTS.put("wings_dragon_leathery", "accent");
        SLOTS.put("wings_daemon_bat", "wings"); TINTS.put("wings_daemon_bat", "accent");
        SLOTS.put("wings_vampire_bat", "wings"); TINTS.put("wings_vampire_bat", "accent");
        SLOTS.put("wings_bird_pinions", "wings"); TINTS.put("wings_bird_pinions", "accent");
        SLOTS.put("tail_bird_fan", "tail"); TINTS.put("tail_bird_fan", "accent");
        SLOTS.put("crest_bird_plumes", "crest"); TINTS.put("crest_bird_plumes", "accent");
        SLOTS.put("crest_snake_temple", "crest"); TINTS.put("crest_snake_temple", "accent");
        SLOTS.put("mane_lion_layered", "mane"); TINTS.put("mane_lion_layered", "hair");
        SLOTS.put("face_goblin_fangs_nose", "nose"); TINTS.put("face_goblin_fangs_nose", "skin");
        SLOTS.put("face_vampire_fangs", "fangs"); TINTS.put("face_vampire_fangs", "neutral");
        SLOTS.put("face_orc_boar_snout", "nose"); TINTS.put("face_orc_boar_snout", "skin");
        SLOTS.put("face_orc_tusks", "fangs"); TINTS.put("face_orc_tusks", "neutral");
        SLOTS.put("face_goblin_fangs", "fangs"); TINTS.put("face_goblin_fangs", "neutral");
        SLOTS.put("shoulders_giant_wraps", "shoulders"); TINTS.put("shoulders_giant_wraps", "accent");
        SLOTS.put("limbs_merfolk_fin_ridges", "limb_fin"); TINTS.put("limbs_merfolk_fin_ridges", "accent");
        SLOTS.put("halo_saint_radiance", "halo"); TINTS.put("halo_saint_radiance", "neutral");
        for(String beard:List.of("beard_dwarf_split_braid","beard_dwarf_forked","beard_dwarf_heavy_fan","beard_dwarf_royal_braid")){
            SLOTS.put(beard,"beard");TINTS.put(beard,"hair");
        }
        SLOTS.put("beard_dwarf_braided", "beard"); TINTS.put("beard_dwarf_braided", "hair");
        SLOTS.put("aura_wight_wisps", "aura"); TINTS.put("aura_wight_wisps", "accent");
        SLOTS.put("mantle_wight_ornamental", "mantle"); TINTS.put("mantle_wight_ornamental", "neutral");
        SLOTS.put("hair_slime_layered", "hair"); TINTS.put("hair_slime_layered", "hair");
        SLOTS.put("hair_spiky_crown", "hair"); TINTS.put("hair_spiky_crown", "hair");
        SLOTS.put("anime_layered_medium", "hair"); TINTS.put("anime_layered_medium", "hair");
        SLOTS.put("anime_long_straight", "hair"); TINTS.put("anime_long_straight", "hair");
        SLOTS.put("anime_spiky_wild", "hair"); TINTS.put("anime_spiky_wild", "hair");
        SLOTS.put("anime_short_cropped", "hair"); TINTS.put("anime_short_cropped", "hair");
        SLOTS.put("anime_ponytail_high", "hair"); TINTS.put("anime_ponytail_high", "hair");
        SLOTS.put("anime_twin_braids", "hair"); TINTS.put("anime_twin_braids", "hair");
        SLOTS.put("slime_hair_gel_tips", "gel"); TINTS.put("slime_hair_gel_tips", "hair");
        SLOTS.put("slime_blob_core", "blob_core"); TINTS.put("slime_blob_core", "hair");
        SLOTS.put("slime_blob_outer", "blob_shell"); TINTS.put("slime_blob_outer", "hair");
        SLOTS.put("tail_wolf_bushy_tip", "tail_detail"); TINTS.put("tail_wolf_bushy_tip", "accent");
        SLOTS.put("tail_lion_tufted_tip", "tail_detail"); TINTS.put("tail_lion_tufted_tip", "accent");
        SLOTS.put("tail_fox_flared_tip", "tail_detail"); TINTS.put("tail_fox_flared_tip", "accent");
        SLOTS.put("face_tiger_stripes", "markings"); TINTS.put("face_tiger_stripes", "neutral");
        SLOTS.put("face_dragon_scales", "markings"); TINTS.put("face_dragon_scales", "accent");
        SLOTS.put("crest_lizard_ridges", "crest"); TINTS.put("crest_lizard_ridges", "accent");
        SLOTS.put("ears_wolf_pointed__compact", "ears"); TINTS.put("ears_wolf_pointed__compact", "hair");
        SLOTS.put("ears_wolf_pointed__tall", "ears"); TINTS.put("ears_wolf_pointed__tall", "hair");
        SLOTS.put("ears_wolf_pointed__wide", "ears"); TINTS.put("ears_wolf_pointed__wide", "hair");
        SLOTS.put("ears_wolf_pointed__swept", "ears"); TINTS.put("ears_wolf_pointed__swept", "hair");
        SLOTS.put("ears_wolf_pointed__droop", "ears"); TINTS.put("ears_wolf_pointed__droop", "hair");
        SLOTS.put("ears_lion_rounded__compact", "ears"); TINTS.put("ears_lion_rounded__compact", "hair");
        SLOTS.put("ears_lion_rounded__tall", "ears"); TINTS.put("ears_lion_rounded__tall", "hair");
        SLOTS.put("ears_lion_rounded__wide", "ears"); TINTS.put("ears_lion_rounded__wide", "hair");
        SLOTS.put("ears_lion_rounded__swept", "ears"); TINTS.put("ears_lion_rounded__swept", "hair");
        SLOTS.put("ears_lion_rounded__droop", "ears"); TINTS.put("ears_lion_rounded__droop", "hair");
        SLOTS.put("ears_tiger_rounded__compact", "ears"); TINTS.put("ears_tiger_rounded__compact", "hair");
        SLOTS.put("ears_tiger_rounded__tall", "ears"); TINTS.put("ears_tiger_rounded__tall", "hair");
        SLOTS.put("ears_tiger_rounded__wide", "ears"); TINTS.put("ears_tiger_rounded__wide", "hair");
        SLOTS.put("ears_tiger_rounded__swept", "ears"); TINTS.put("ears_tiger_rounded__swept", "hair");
        SLOTS.put("ears_tiger_rounded__droop", "ears"); TINTS.put("ears_tiger_rounded__droop", "hair");
        SLOTS.put("ears_panther_sleek__compact", "ears"); TINTS.put("ears_panther_sleek__compact", "hair");
        SLOTS.put("ears_panther_sleek__tall", "ears"); TINTS.put("ears_panther_sleek__tall", "hair");
        SLOTS.put("ears_panther_sleek__wide", "ears"); TINTS.put("ears_panther_sleek__wide", "hair");
        SLOTS.put("ears_panther_sleek__swept", "ears"); TINTS.put("ears_panther_sleek__swept", "hair");
        SLOTS.put("ears_panther_sleek__droop", "ears"); TINTS.put("ears_panther_sleek__droop", "hair");
        SLOTS.put("ears_fox_tall__compact", "ears"); TINTS.put("ears_fox_tall__compact", "hair");
        SLOTS.put("ears_fox_tall__tall", "ears"); TINTS.put("ears_fox_tall__tall", "hair");
        SLOTS.put("ears_fox_tall__wide", "ears"); TINTS.put("ears_fox_tall__wide", "hair");
        SLOTS.put("ears_fox_tall__swept", "ears"); TINTS.put("ears_fox_tall__swept", "hair");
        SLOTS.put("ears_fox_tall__droop", "ears"); TINTS.put("ears_fox_tall__droop", "hair");
        SLOTS.put("ears_bear_rounded__compact", "ears"); TINTS.put("ears_bear_rounded__compact", "hair");
        SLOTS.put("ears_bear_rounded__tall", "ears"); TINTS.put("ears_bear_rounded__tall", "hair");
        SLOTS.put("ears_bear_rounded__wide", "ears"); TINTS.put("ears_bear_rounded__wide", "hair");
        SLOTS.put("ears_bear_rounded__swept", "ears"); TINTS.put("ears_bear_rounded__swept", "hair");
        SLOTS.put("ears_bear_rounded__droop", "ears"); TINTS.put("ears_bear_rounded__droop", "hair");
        SLOTS.put("ears_rabbit_tall__compact", "ears"); TINTS.put("ears_rabbit_tall__compact", "hair");
        SLOTS.put("ears_rabbit_tall__tall", "ears"); TINTS.put("ears_rabbit_tall__tall", "hair");
        SLOTS.put("ears_rabbit_tall__wide", "ears"); TINTS.put("ears_rabbit_tall__wide", "hair");
        SLOTS.put("ears_rabbit_tall__swept", "ears"); TINTS.put("ears_rabbit_tall__swept", "hair");
        SLOTS.put("ears_rabbit_tall__droop", "ears"); TINTS.put("ears_rabbit_tall__droop", "hair");
        SLOTS.put("ears_goblin_swept__compact", "ears"); TINTS.put("ears_goblin_swept__compact", "skin");
        SLOTS.put("ears_goblin_swept__tall", "ears"); TINTS.put("ears_goblin_swept__tall", "skin");
        SLOTS.put("ears_goblin_swept__wide", "ears"); TINTS.put("ears_goblin_swept__wide", "skin");
        SLOTS.put("ears_goblin_swept__swept", "ears"); TINTS.put("ears_goblin_swept__swept", "skin");
        SLOTS.put("ears_goblin_swept__droop", "ears"); TINTS.put("ears_goblin_swept__droop", "skin");
        SLOTS.put("ears_elf_tapered__compact", "ears"); TINTS.put("ears_elf_tapered__compact", "skin");
        SLOTS.put("ears_elf_tapered__tall", "ears"); TINTS.put("ears_elf_tapered__tall", "skin");
        SLOTS.put("ears_elf_tapered__wide", "ears"); TINTS.put("ears_elf_tapered__wide", "skin");
        SLOTS.put("ears_elf_tapered__swept", "ears"); TINTS.put("ears_elf_tapered__swept", "skin");
        SLOTS.put("ears_elf_tapered__droop", "ears"); TINTS.put("ears_elf_tapered__droop", "skin");
        SLOTS.put("ears_vampire_pointed__compact", "ears"); TINTS.put("ears_vampire_pointed__compact", "skin");
        SLOTS.put("ears_vampire_pointed__tall", "ears"); TINTS.put("ears_vampire_pointed__tall", "skin");
        SLOTS.put("ears_vampire_pointed__wide", "ears"); TINTS.put("ears_vampire_pointed__wide", "skin");
        SLOTS.put("ears_vampire_pointed__swept", "ears"); TINTS.put("ears_vampire_pointed__swept", "skin");
        SLOTS.put("ears_vampire_pointed__droop", "ears"); TINTS.put("ears_vampire_pointed__droop", "skin");
        SLOTS.put("ears_orc_pointed__compact", "ears"); TINTS.put("ears_orc_pointed__compact", "skin");
        SLOTS.put("ears_orc_pointed__tall", "ears"); TINTS.put("ears_orc_pointed__tall", "skin");
        SLOTS.put("ears_orc_pointed__wide", "ears"); TINTS.put("ears_orc_pointed__wide", "skin");
        SLOTS.put("ears_orc_pointed__swept", "ears"); TINTS.put("ears_orc_pointed__swept", "skin");
        SLOTS.put("ears_orc_pointed__droop", "ears"); TINTS.put("ears_orc_pointed__droop", "skin");
        SLOTS.put("ears_harpy_tufts__compact", "ears"); TINTS.put("ears_harpy_tufts__compact", "accent");
        SLOTS.put("ears_harpy_tufts__tall", "ears"); TINTS.put("ears_harpy_tufts__tall", "accent");
        SLOTS.put("ears_harpy_tufts__wide", "ears"); TINTS.put("ears_harpy_tufts__wide", "accent");
        SLOTS.put("ears_harpy_tufts__swept", "ears"); TINTS.put("ears_harpy_tufts__swept", "accent");
        SLOTS.put("ears_harpy_tufts__droop", "ears"); TINTS.put("ears_harpy_tufts__droop", "accent");
        SLOTS.put("ears_merfolk_fins__compact", "ears"); TINTS.put("ears_merfolk_fins__compact", "accent");
        SLOTS.put("ears_merfolk_fins__tall", "ears"); TINTS.put("ears_merfolk_fins__tall", "accent");
        SLOTS.put("ears_merfolk_fins__wide", "ears"); TINTS.put("ears_merfolk_fins__wide", "accent");
        SLOTS.put("ears_merfolk_fins__swept", "ears"); TINTS.put("ears_merfolk_fins__swept", "accent");
        SLOTS.put("ears_merfolk_fins__droop", "ears"); TINTS.put("ears_merfolk_fins__droop", "accent");
        SLOTS.put("horns_ogre_dual__compact", "horns"); TINTS.put("horns_ogre_dual__compact", "accent");
        SLOTS.put("horns_ogre_dual__tall", "horns"); TINTS.put("horns_ogre_dual__tall", "accent");
        SLOTS.put("horns_ogre_dual__wide", "horns"); TINTS.put("horns_ogre_dual__wide", "accent");
        SLOTS.put("horns_ogre_single__compact", "horns"); TINTS.put("horns_ogre_single__compact", "accent");
        SLOTS.put("horns_ogre_single__tall", "horns"); TINTS.put("horns_ogre_single__tall", "accent");
        SLOTS.put("horns_ogre_single__wide", "horns"); TINTS.put("horns_ogre_single__wide", "accent");
        SLOTS.put("horns_daemon_curved__compact", "horns"); TINTS.put("horns_daemon_curved__compact", "accent");
        SLOTS.put("horns_daemon_curved__tall", "horns"); TINTS.put("horns_daemon_curved__tall", "accent");
        SLOTS.put("horns_daemon_curved__wide", "horns"); TINTS.put("horns_daemon_curved__wide", "accent");
        SLOTS.put("horns_dragon_swept__compact", "horns"); TINTS.put("horns_dragon_swept__compact", "accent");
        SLOTS.put("horns_dragon_swept__tall", "horns"); TINTS.put("horns_dragon_swept__tall", "accent");
        SLOTS.put("horns_dragon_swept__wide", "horns"); TINTS.put("horns_dragon_swept__wide", "accent");
        SLOTS.put("tail_wolf_bushy__compact", "tail"); TINTS.put("tail_wolf_bushy__compact", "hair");
        SLOTS.put("tail_wolf_bushy__long", "tail"); TINTS.put("tail_wolf_bushy__long", "hair");
        SLOTS.put("tail_wolf_bushy__full", "tail"); TINTS.put("tail_wolf_bushy__full", "hair");
        SLOTS.put("tail_wolf_bushy__curled", "tail"); TINTS.put("tail_wolf_bushy__curled", "hair");
        SLOTS.put("tail_lion_tufted__compact", "tail"); TINTS.put("tail_lion_tufted__compact", "hair");
        SLOTS.put("tail_lion_tufted__long", "tail"); TINTS.put("tail_lion_tufted__long", "hair");
        SLOTS.put("tail_lion_tufted__full", "tail"); TINTS.put("tail_lion_tufted__full", "hair");
        SLOTS.put("tail_lion_tufted__curled", "tail"); TINTS.put("tail_lion_tufted__curled", "hair");
        SLOTS.put("tail_tiger_striped__compact", "tail"); TINTS.put("tail_tiger_striped__compact", "hair");
        SLOTS.put("tail_tiger_striped__long", "tail"); TINTS.put("tail_tiger_striped__long", "hair");
        SLOTS.put("tail_tiger_striped__full", "tail"); TINTS.put("tail_tiger_striped__full", "hair");
        SLOTS.put("tail_tiger_striped__curled", "tail"); TINTS.put("tail_tiger_striped__curled", "hair");
        SLOTS.put("tail_panther_whip__compact", "tail"); TINTS.put("tail_panther_whip__compact", "hair");
        SLOTS.put("tail_panther_whip__long", "tail"); TINTS.put("tail_panther_whip__long", "hair");
        SLOTS.put("tail_panther_whip__full", "tail"); TINTS.put("tail_panther_whip__full", "hair");
        SLOTS.put("tail_panther_whip__curled", "tail"); TINTS.put("tail_panther_whip__curled", "hair");
        SLOTS.put("tail_fox_flared__compact", "tail"); TINTS.put("tail_fox_flared__compact", "hair");
        SLOTS.put("tail_fox_flared__long", "tail"); TINTS.put("tail_fox_flared__long", "hair");
        SLOTS.put("tail_fox_flared__full", "tail"); TINTS.put("tail_fox_flared__full", "hair");
        SLOTS.put("tail_fox_flared__curled", "tail"); TINTS.put("tail_fox_flared__curled", "hair");
        SLOTS.put("tail_snake_scaled__compact", "tail"); TINTS.put("tail_snake_scaled__compact", "accent");
        SLOTS.put("tail_snake_scaled__long", "tail"); TINTS.put("tail_snake_scaled__long", "accent");
        SLOTS.put("tail_snake_scaled__full", "tail"); TINTS.put("tail_snake_scaled__full", "accent");
        SLOTS.put("tail_snake_scaled__curled", "tail"); TINTS.put("tail_snake_scaled__curled", "accent");
        SLOTS.put("tail_bear_bobtail__compact", "tail"); TINTS.put("tail_bear_bobtail__compact", "accent");
        SLOTS.put("tail_bear_bobtail__long", "tail"); TINTS.put("tail_bear_bobtail__long", "accent");
        SLOTS.put("tail_bear_bobtail__full", "tail"); TINTS.put("tail_bear_bobtail__full", "accent");
        SLOTS.put("tail_bear_bobtail__curled", "tail"); TINTS.put("tail_bear_bobtail__curled", "accent");
        SLOTS.put("tail_rabbit_cotton__compact", "tail"); TINTS.put("tail_rabbit_cotton__compact", "accent");
        SLOTS.put("tail_rabbit_cotton__long", "tail"); TINTS.put("tail_rabbit_cotton__long", "accent");
        SLOTS.put("tail_rabbit_cotton__full", "tail"); TINTS.put("tail_rabbit_cotton__full", "accent");
        SLOTS.put("tail_rabbit_cotton__curled", "tail"); TINTS.put("tail_rabbit_cotton__curled", "accent");
        SLOTS.put("tail_dragon_scaled__compact", "tail"); TINTS.put("tail_dragon_scaled__compact", "accent");
        SLOTS.put("tail_dragon_scaled__long", "tail"); TINTS.put("tail_dragon_scaled__long", "accent");
        SLOTS.put("tail_dragon_scaled__full", "tail"); TINTS.put("tail_dragon_scaled__full", "accent");
        SLOTS.put("tail_dragon_scaled__curled", "tail"); TINTS.put("tail_dragon_scaled__curled", "accent");
        SLOTS.put("tail_daemon_spade__compact", "tail"); TINTS.put("tail_daemon_spade__compact", "accent");
        SLOTS.put("tail_daemon_spade__long", "tail"); TINTS.put("tail_daemon_spade__long", "accent");
        SLOTS.put("tail_daemon_spade__full", "tail"); TINTS.put("tail_daemon_spade__full", "accent");
        SLOTS.put("tail_daemon_spade__curled", "tail"); TINTS.put("tail_daemon_spade__curled", "accent");
        SLOTS.put("wings_harpy_feathered__compact", "wings"); TINTS.put("wings_harpy_feathered__compact", "accent");
        SLOTS.put("wings_harpy_feathered__long", "wings"); TINTS.put("wings_harpy_feathered__long", "accent");
        SLOTS.put("wings_harpy_feathered__broad", "wings"); TINTS.put("wings_harpy_feathered__broad", "accent");
        SLOTS.put("wings_dragon_leathery__compact", "wings"); TINTS.put("wings_dragon_leathery__compact", "accent");
        SLOTS.put("wings_dragon_leathery__long", "wings"); TINTS.put("wings_dragon_leathery__long", "accent");
        SLOTS.put("wings_dragon_leathery__broad", "wings"); TINTS.put("wings_dragon_leathery__broad", "accent");
        SLOTS.put("wings_daemon_bat__compact", "wings"); TINTS.put("wings_daemon_bat__compact", "accent");
        SLOTS.put("wings_daemon_bat__long", "wings"); TINTS.put("wings_daemon_bat__long", "accent");
        SLOTS.put("wings_daemon_bat__broad", "wings"); TINTS.put("wings_daemon_bat__broad", "accent");
        SLOTS.put("wings_vampire_bat__compact", "wings"); TINTS.put("wings_vampire_bat__compact", "accent");
        SLOTS.put("wings_vampire_bat__long", "wings"); TINTS.put("wings_vampire_bat__long", "accent");
        SLOTS.put("wings_vampire_bat__broad", "wings"); TINTS.put("wings_vampire_bat__broad", "accent");
        SLOTS.put("wings_bird_pinions__compact", "wings"); TINTS.put("wings_bird_pinions__compact", "accent");
        SLOTS.put("wings_bird_pinions__long", "wings"); TINTS.put("wings_bird_pinions__long", "accent");
        SLOTS.put("wings_bird_pinions__broad", "wings"); TINTS.put("wings_bird_pinions__broad", "accent");
        SLOTS.put("tail_bird_fan__compact", "tail"); TINTS.put("tail_bird_fan__compact", "accent");
        SLOTS.put("tail_bird_fan__long", "tail"); TINTS.put("tail_bird_fan__long", "accent");
        SLOTS.put("tail_bird_fan__full", "tail"); TINTS.put("tail_bird_fan__full", "accent");
        SLOTS.put("tail_bird_fan__curled", "tail"); TINTS.put("tail_bird_fan__curled", "accent");
        SLOTS.put("tail_wolf_bushy_tip__compact", "tail_detail"); TINTS.put("tail_wolf_bushy_tip__compact", "accent");
        SLOTS.put("tail_wolf_bushy_tip__long", "tail_detail"); TINTS.put("tail_wolf_bushy_tip__long", "accent");
        SLOTS.put("tail_wolf_bushy_tip__full", "tail_detail"); TINTS.put("tail_wolf_bushy_tip__full", "accent");
        SLOTS.put("tail_wolf_bushy_tip__curled", "tail_detail"); TINTS.put("tail_wolf_bushy_tip__curled", "accent");
        SLOTS.put("tail_lion_tufted_tip__compact", "tail_detail"); TINTS.put("tail_lion_tufted_tip__compact", "accent");
        SLOTS.put("tail_lion_tufted_tip__long", "tail_detail"); TINTS.put("tail_lion_tufted_tip__long", "accent");
        SLOTS.put("tail_lion_tufted_tip__full", "tail_detail"); TINTS.put("tail_lion_tufted_tip__full", "accent");
        SLOTS.put("tail_lion_tufted_tip__curled", "tail_detail"); TINTS.put("tail_lion_tufted_tip__curled", "accent");
        SLOTS.put("tail_fox_flared_tip__compact", "tail_detail"); TINTS.put("tail_fox_flared_tip__compact", "accent");
        SLOTS.put("tail_fox_flared_tip__long", "tail_detail"); TINTS.put("tail_fox_flared_tip__long", "accent");
        SLOTS.put("tail_fox_flared_tip__full", "tail_detail"); TINTS.put("tail_fox_flared_tip__full", "accent");
        SLOTS.put("tail_fox_flared_tip__curled", "tail_detail"); TINTS.put("tail_fox_flared_tip__curled", "accent");
        SLOTS.put("beard_stubble", "beard"); TINTS.put("beard_stubble", "hair");
        SLOTS.put("beard_goatee", "beard"); TINTS.put("beard_goatee", "hair");
        SLOTS.put("beard_moustache", "beard"); TINTS.put("beard_moustache", "hair");
        SLOTS.put("beard_short_full", "beard"); TINTS.put("beard_short_full", "hair");
        SLOTS.put("beard_long_full", "beard"); TINTS.put("beard_long_full", "hair");
        SLOTS.put("beard_sideburns", "beard"); TINTS.put("beard_sideburns", "hair");
    }
    static {
        SUBTYPES.put("cultivation:monkey", List.of("ears_cultivation_monkey","tail_cultivation_monkey"));
        SUBTYPES.put("cultivation:six_eared", List.of("ears_cultivation_six","tail_cultivation_monkey"));
        SUBTYPES.put("cultivation:human", List.of());
        for(String id:CultivationAppearance.ids()){
            RACES.put(id,List.of(CultivationAppearance.subtype(id)));
            EXTRAS.put(id,CultivationAppearance.extra(id));
        }
        SUBTYPES.put("ascension:frog",List.of("face_lizard_eyes","limbs_merfolk_fin_ridges"));
        SUBTYPES.put("ascension:gazer",List.of("face_lizard_eyes","crest_lizard_ridges"));
        for(String id:AscensionAppearance.ids()){
            RACES.put(id,List.of(AscensionAppearance.subtype(id)));
            EXTRAS.put(id,AscensionAppearance.extra(id));
        }
        SUBTYPES.putAll(AddonTraitParts.subtypes());
        AddonTraitParts.parts().forEach((id,part)->{
            SLOTS.put(id,part.slot());TINTS.put(id,part.tint());
            if(!id.contains("__"))VARIANTS.put(id,AddonTraitParts.variants(id));
        });
        for(String id:AddonRaceAppearance.ids()){
            RACES.put(id,id.equals("trorigins:ultimate_slime")?List.of("slime:humanoid","slime:blob"):List.of(AddonRaceAppearance.subtype(id)));
            EXTRAS.put(id,AddonRaceAppearance.extra(id));
        }
        cultivationVariants("ears_cultivation_monkey","ears","hair","compact","tall","wide","swept","droop");
        cultivationVariants("ears_cultivation_six","ears","hair","compact","tall","wide","swept","droop");
        cultivationVariants("tail_cultivation_monkey","tail","hair","compact","long","full","curled");
        cultivationVariants("cultivation_headband","crest","accent","thin","knotted","engraved");
        cultivationVariants("cultivation_circlet","crest","accent","thin","knotted","engraved");
        cultivationVariants("cultivation_shoulders","mantle","accent","compact","broad","layered");
    }
    private static void cultivationVariants(String id,String slot,String tint,String... variants){
        List<String> ids=new ArrayList<>();
        ids.add(id);for(String name:variants)ids.add(id+"__"+name);
        VARIANTS.put(id,List.copyOf(ids));
        for(String model:ids){SLOTS.put(model,slot);TINTS.put(model,tint);}
    }
    public static Set<String> raceIds(){return Collections.unmodifiableSet(RACES.keySet());}
    public static List<String> subtypes(String race){return RACES.getOrDefault(race,List.of("human:standard"));}
    public static String primary(String race,String requested,boolean humanoid){
        List<String> allowed=subtypes(race);
        if(!humanoid && allowed.contains("slime:blob"))return "slime:blob";
        if(requested!=null && allowed.contains(requested) && !requested.equals("slime:blob"))return requested;
        return allowed.get(0);
    }
    public static boolean validSecondary(String s){return s!=null && SUBTYPES.containsKey(s) && !s.equals("slime:blob");}
    public static String slot(String model){return SLOTS.getOrDefault(model,"");}
    public static String tint(String model){return TINTS.getOrDefault(model,"neutral");}
    public static List<String> variants(String model){return VARIANTS.getOrDefault(model,List.of(model));}
    private static List<String> extras(String race){
        var all=new LinkedHashSet<>(EXTRAS.getOrDefault(race,List.of()));
        all.addAll(BaseRaceStageAppearance.accents(race));
        return List.copyOf(all);
    }
    public static Map<String,List<String>> options(String race,String primary,String secondary,boolean humanoid,boolean adult){
        if(!AddonRaceAppearance.acceptsForm(race,humanoid))return Map.of();
        Map<String,LinkedHashSet<String>> o=new LinkedHashMap<>();
        for(String key:EDITABLE_SLOTS)if(CultivationAppearance.ids().contains(race)||AscensionAppearance.ids().contains(race)||AddonRaceAppearance.ids().contains(race)||BaseRaceStageAppearance.rank(race)>0||(!key.equals("crest")&&!key.equals("mantle")))o.put(key,new LinkedHashSet<>());
        primary=primary(race,primary,humanoid);
        if(primary.equals("slime:blob"))return Map.of();
        for(String sub:List.of(primary, validSecondary(secondary)?secondary:"")){
            for(String id:SUBTYPES.getOrDefault(sub,List.of())){
                String slot=slot(id);
                if(o.containsKey(slot)&&!slot.equals("beard"))o.get(slot).addAll(variants(id));
            }
        }
        for(String id:extras(race)){
            String slot=slot(id);
            if(o.containsKey(slot))o.get(slot).addAll(variants(id));
        }
        if(adult){
            o.get("beard").addAll(BEARDS);
            if(primary.startsWith("dwarf:"))o.get("beard").addAll(List.of("beard_dwarf_split_braid","beard_dwarf_forked","beard_dwarf_heavy_fan","beard_dwarf_royal_braid"));
        }
        if(primary.startsWith("lizardman:")||primary.startsWith("dragonewt:")){
            o.put("scale_pattern",new LinkedHashSet<>(List.of("scales_fine","scales_ridged","scales_diamond")));
            if(humanoid)o.put(ReptileEyePlacement.SLOT,new LinkedHashSet<>(ReptileEyePlacement.OPTIONS));
        }
        Map<String,List<String>> result=new LinkedHashMap<>();
        for(var e:o.entrySet())if(!e.getValue().isEmpty()){
            // Traits aren't gameplay capabilities: a visual absence doesn't remove race mechanics.
            if(!e.getKey().equals(ReptileEyePlacement.SLOT))e.getValue().add("none");
            result.put(e.getKey(),List.copyOf(e.getValue()));
        }
        return Collections.unmodifiableMap(result);
    }
    public static List<String> resolve(String race,String primary,String secondary,boolean humanoid,boolean adult,Map<String,String> selected,boolean useNativeHair,String nativeHair){
        primary=primary(race,primary,humanoid);
        if(!AddonRaceAppearance.acceptsForm(race,humanoid))return List.of();
        if(primary.equals("slime:blob"))return SUBTYPES.get(primary);
        Map<String,String> modelBySlot=new LinkedHashMap<>();
        for(String id:SUBTYPES.getOrDefault(primary,List.of()))modelBySlot.putIfAbsent(slot(id),id);
        for(String id:extras(race))modelBySlot.putIfAbsent(slot(id),id);
        if(validSecondary(secondary)){
            for(String id:SUBTYPES.get(secondary)){
                String s=slot(id);
                if(!Set.of("hair","gel","blob_core","blob_shell","nose","fangs","tail_detail","beard").contains(s))
                    modelBySlot.putIfAbsent(s,id);
            }
        }
        Map<String,List<String>> options=options(race,primary,secondary,humanoid,adult);
        for(String s:EDITABLE_SLOTS){
            if(s.equals("scale_pattern")||s.equals(ReptileEyePlacement.SLOT))continue; // anatomy/texture choices, not freestanding meshes
            List<String> allowed=options.getOrDefault(s,List.of());
            String choice=selected.get(s);
            if(choice!=null && allowed.contains(choice)){
                if(choice.equals("none"))modelBySlot.remove(s);else modelBySlot.put(s,choice);
            }else if(!adult&&s.equals("beard")) modelBySlot.remove(s);
        }
        // Tip always derives from selected tail, including the matching variant.
        modelBySlot.remove("tail_detail");
        String tail=modelBySlot.get("tail");
        if(tail!=null){
            String[] bits=tail.split("__",2);
            String detail=bits[0]+"_tip"+(bits.length==2?"__"+bits[1]:"");
            if(SLOTS.containsKey(detail))modelBySlot.put("tail_detail",detail);
        }
        // MCA layer stack is authoritative. Native custom hair is explicit opt-in.
        if(!useNativeHair){modelBySlot.remove("hair");modelBySlot.remove("gel");}
        else if(nativeHair!=null && "hair".equals(slot(nativeHair))){
            modelBySlot.put("hair",nativeHair);
            if(!nativeHair.equals("hair_slime_layered"))modelBySlot.remove("gel");
        }
        return List.copyOf(modelBySlot.values());
    }
}
