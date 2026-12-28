package dev.yucktheslime.tensurahearthwright.client.models;

import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

/** Client-only. Call bakeAll once on client setup or model reload. Never load on dedicated server. */
public final class TraitModelRegistry {
    public record Spec(String id, String anchor, String tint, String slot, String pass, ResourceLocation texture, LayerDefinition definition) {
        public ModelPart bake() { return definition.bakeRoot(); }
    }
    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();
    private static final Map<String,List<String>> SUBTYPES = new LinkedHashMap<>();
    private static final Map<String,List<String>> EXTRAS = new LinkedHashMap<>();
    private static final Map<String,List<String>> RACES = new LinkedHashMap<>();
    private TraitModelRegistry() {}
    private static void add(String id, String anchor, String tint, String slot, String pass, String texture, LayerDefinition layer) {
        SPECS.put(id,new Spec(id,anchor,tint,slot,pass,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright",texture),layer));
    }
    public static Map<String,Spec> specs() { return Collections.unmodifiableMap(SPECS); }
    public static Map<String,ModelPart> bakeAll() {
        Map<String,ModelPart> baked = new LinkedHashMap<>();
        SPECS.forEach((key,spec) -> baked.put(key,spec.bake()));
        return baked;
    }
    public static List<String> allowedSubtypes(String race) { return RACES.getOrDefault(race,List.of("human:standard")); }
    public static List<Spec> resolve(String race, String primary, String secondary, boolean humanoid, String hairStyle) {
        if(!dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.acceptsForm(race,humanoid))return List.of();
        if (!humanoid && primary.startsWith("slime:")) return get(SUBTYPES.get("slime:blob"));
        Map<String,Spec> slots = new LinkedHashMap<>();
        for (String id: SUBTYPES.getOrDefault(primary,List.of())) { Spec s=SPECS.get(id); slots.putIfAbsent(s.slot(),s); }
        for (String id: EXTRAS.getOrDefault(race,List.of())) { Spec s=SPECS.get(id); slots.putIfAbsent(s.slot(),s); }
        // Never layer an entire second head or override an occupied anatomical slot.
        for (String id: SUBTYPES.getOrDefault(secondary,List.of())) {
            Spec s=SPECS.get(id);
            if(s.slot().equals("tail_detail") && (!slots.containsKey("tail") || !s.id().equals(slots.get("tail").id()+"_tip"))) continue;
            if (!Set.of("hair","gel","blob_core","blob_shell","nose","fangs").contains(s.slot())) slots.putIfAbsent(s.slot(),s);
        }
        Spec hair=SPECS.getOrDefault(hairStyle,SPECS.get("anime_layered_medium")); slots.putIfAbsent("hair",hair);
        return List.copyOf(slots.values());
    }
    private static List<Spec> get(List<String> ids) { return ids.stream().map(SPECS::get).toList(); }
    public static int tint(String field,int skin,int hair,int eye,int accent) {
        int rgb=switch(field){case "skin"->skin;case "hair"->hair;case "eye"->eye;case "accent"->accent;default->0xFFFFFF;};
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }
    public static void animate(Spec spec, ModelPart root,float ticks,boolean gliding) {
        animate(spec,root,ticks,gliding,gliding?dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GLIDE:dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GROUND);
    }
    public static void animate(Spec spec, ModelPart root,float ticks,boolean gliding,dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose flight) {
        root.getAllParts().forEach(ModelPart::resetPose);
        if(spec.slot().startsWith("tail")) {
            ModelPart p=root; for(int i=0;i<5;i++) {
                String key="tail_"+i; if(!p.hasChild(key)) break; p=p.getChild(key); p.yRot += (float)Math.sin(ticks*0.10-i*0.52)*0.22f;
            }
        }
        if(spec.slot().equals("wings") && flight!=dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GROUND) {
            var pose=dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.wing(flight,ticks);
            for(String side:List.of("r","l")) {
                String key="wing_"+side+"_0";if(!root.hasChild(key))continue;
                ModelPart w=root.getChild(key);float sign=side.equals("l")?1f:-1f;
                w.zRot=-sign*pose.rootRoll();w.yRot=-sign*pose.rootYaw();w.xRot=pose.rootPitch();
                for(int i=1;i<=2;i++){String k="wing_"+side+"_"+i;if(!w.hasChild(k))break;w=w.getChild(k);w.zRot=sign*pose.outerRoll();w.yRot+=sign*pose.outerYaw();}
            }
        }
        if(spec.slot().equals("ears")) {
            for(String side:List.of("r","l")){
               for(String key:List.of("ear_"+side,"ear_"+side+"_0")) if(root.hasChild(key)){
                  root.getChild(key).zRot+=(float)Math.sin(ticks*0.055+(side.equals("l")?0:1.3))*0.045f;
               }
            }
        }
    }
    static {
        add("face_ogre_fangs", "head", "neutral", "fangs", "cutout", "textures/entity/races/traits/face_ogre_fangs.png", face_ogre_fangs());
        add("feet_lizard_webbed", "limbs", "accent", "feet", "cutout", "textures/entity/races/traits/feet_lizard_webbed.png", feet_lizard_webbed());
        add("feet_harpy_talons", "limbs", "accent", "feet", "cutout", "textures/entity/races/traits/feet_harpy_talons.png", feet_harpy_talons());
        add("face_lizard_eyes", "head", "neutral", "fangs", "cutout", "textures/entity/races/traits/face_lizard_eyes.png", face_lizard_eyes());
        add("ears_wolf_pointed", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed.png", ears_wolf_pointed());
        add("ears_lion_rounded", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded.png", ears_lion_rounded());
        add("ears_tiger_rounded", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded.png", ears_tiger_rounded());
        add("ears_panther_sleek", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek.png", ears_panther_sleek());
        add("ears_fox_tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall.png", ears_fox_tall());
        add("ears_bear_rounded", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded.png", ears_bear_rounded());
        add("ears_rabbit_tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall.png", ears_rabbit_tall());
        add("ears_goblin_swept", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept.png", ears_goblin_swept());
        add("ears_elf_tapered", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered.png", ears_elf_tapered());
        add("ears_vampire_pointed", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed.png", ears_vampire_pointed());
        add("ears_orc_pointed", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed.png", ears_orc_pointed());
        add("ears_harpy_tufts", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts.png", ears_harpy_tufts());
        add("ears_merfolk_fins", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins.png", ears_merfolk_fins());
        add("horns_ogre_dual", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_dual.png", horns_ogre_dual());
        add("horns_ogre_single", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_single.png", horns_ogre_single());
        add("horns_daemon_curved", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_daemon_curved.png", horns_daemon_curved());
        add("horns_dragon_swept", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_dragon_swept.png", horns_dragon_swept());
        add("tail_wolf_bushy", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_wolf_bushy.png", tail_wolf_bushy());
        add("tail_lion_tufted", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_lion_tufted.png", tail_lion_tufted());
        add("tail_tiger_striped", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_tiger_striped.png", tail_tiger_striped());
        add("tail_panther_whip", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_panther_whip.png", tail_panther_whip());
        add("tail_fox_flared", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_fox_flared.png", tail_fox_flared());
        add("tail_snake_scaled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_snake_scaled.png", tail_snake_scaled());
        add("tail_bear_bobtail", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bear_bobtail.png", tail_bear_bobtail());
        add("tail_rabbit_cotton", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_rabbit_cotton.png", tail_rabbit_cotton());
        add("tail_dragon_scaled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_dragon_scaled.png", tail_dragon_scaled());
        add("tail_daemon_spade", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_daemon_spade.png", tail_daemon_spade());
        add("wings_harpy_feathered", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_harpy_feathered.png", wings_harpy_feathered());
        add("wings_dragon_leathery", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_dragon_leathery.png", wings_dragon_leathery());
        add("wings_daemon_bat", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_daemon_bat.png", wings_daemon_bat());
        add("wings_vampire_bat", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_vampire_bat.png", wings_vampire_bat());
        add("wings_bird_pinions", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_bird_pinions.png", wings_bird_pinions());
        add("tail_bird_fan", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bird_fan.png", tail_bird_fan());
        add("crest_bird_plumes", "head", "accent", "crest", "cutout", "textures/entity/races/traits/crest_bird_plumes.png", crest_bird_plumes());
        add("crest_snake_temple", "head", "accent", "crest", "cutout", "textures/entity/races/traits/crest_snake_temple.png", crest_snake_temple());
        add("mane_lion_layered", "head", "hair", "mane", "cutout", "textures/entity/races/traits/mane_lion_layered.png", mane_lion_layered());
        add("face_goblin_fangs_nose", "head", "skin", "nose", "cutout", "textures/entity/races/traits/face_goblin_fangs_nose.png", face_goblin_fangs_nose());
        add("face_vampire_fangs", "head", "neutral", "fangs", "cutout", "textures/entity/races/traits/face_vampire_fangs.png", face_vampire_fangs());
        add("face_orc_boar_snout", "head", "skin", "nose", "cutout", "textures/entity/races/traits/face_orc_boar_snout.png", face_orc_boar_snout());
        add("face_orc_tusks", "head", "neutral", "fangs", "cutout", "textures/entity/races/traits/face_orc_tusks.png", face_orc_tusks());
        add("face_goblin_fangs", "head", "neutral", "fangs", "cutout", "textures/entity/races/traits/face_goblin_fangs.png", face_goblin_fangs());
        add("shoulders_giant_wraps", "body", "accent", "shoulders", "cutout", "textures/entity/races/traits/shoulders_giant_wraps.png", shoulders_giant_wraps());
        add("limbs_merfolk_fin_ridges", "limbs", "accent", "limb_fin", "cutout", "textures/entity/races/traits/limbs_merfolk_fin_ridges.png", limbs_merfolk_fin_ridges());
        add("halo_saint_radiance", "head", "neutral", "halo", "cutout", "textures/entity/races/traits/halo_saint_radiance.png", halo_saint_radiance());
        add("beard_dwarf_split_braid","head","hair","beard","cutout","textures/entity/races/reptile/beard_grain.png",dwarfBeard(0));
        add("beard_dwarf_forked","head","hair","beard","cutout","textures/entity/races/reptile/beard_grain.png",dwarfBeard(1));
        add("beard_dwarf_heavy_fan","head","hair","beard","cutout","textures/entity/races/reptile/beard_grain.png",dwarfBeard(2));
        add("beard_dwarf_royal_braid","head","hair","beard","cutout","textures/entity/races/reptile/beard_grain.png",dwarfBeard(3));
        add("beard_dwarf_braided", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_dwarf_braided.png", beard_dwarf_braided());
        add("aura_wight_wisps", "body", "accent", "aura", "translucent", "textures/entity/races/traits/aura_wight_wisps.png", aura_wight_wisps());
        add("mantle_wight_ornamental", "body", "neutral", "mantle", "cutout", "textures/entity/races/traits/mantle_wight_ornamental.png", mantle_wight_ornamental());
        add("hair_slime_layered", "head", "hair", "hair", "cutout", "textures/entity/races/traits/hair_slime_layered.png", hair_slime_layered());
        add("hair_spiky_crown", "head", "hair", "hair", "cutout", "textures/entity/races/traits/hair_spiky_crown.png", hair_spiky_crown());
        add("anime_layered_medium", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_layered_medium.png", anime_layered_medium());
        add("anime_long_straight", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_long_straight.png", anime_long_straight());
        add("anime_spiky_wild", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_spiky_wild.png", anime_spiky_wild());
        add("anime_short_cropped", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_short_cropped.png", anime_short_cropped());
        add("anime_ponytail_high", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_ponytail_high.png", anime_ponytail_high());
        add("anime_twin_braids", "head", "hair", "hair", "cutout", "textures/entity/races/hair/anime_twin_braids.png", anime_twin_braids());
        add("slime_hair_gel_tips", "head", "hair", "gel", "translucent", "textures/entity/races/traits/slime_hair_gel_tips.png", slime_hair_gel_tips());
        add("slime_blob_core", "root", "accent", "blob_core", "cutout", "textures/entity/races/traits/slime_blob_core.png", slime_blob_core());
        add("slime_blob_outer", "root", "accent", "blob_shell", "translucent", "textures/entity/races/traits/slime_blob_outer.png", slime_blob_outer());
        add("tail_wolf_bushy_tip", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_wolf_bushy_tip.png", tail_wolf_bushy_tip());
        add("tail_lion_tufted_tip", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_lion_tufted_tip.png", tail_lion_tufted_tip());
        add("tail_fox_flared_tip", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_fox_flared_tip.png", tail_fox_flared_tip());
        add("face_tiger_stripes", "head", "neutral", "markings", "cutout", "textures/entity/races/traits/face_tiger_stripes.png", face_tiger_stripes());
        add("face_dragon_scales", "head", "accent", "markings", "cutout", "textures/entity/races/traits/face_dragon_scales.png", face_dragon_scales());
        add("crest_lizard_ridges", "head", "accent", "crest", "cutout", "textures/entity/races/traits/crest_lizard_ridges.png", crest_lizard_ridges());
        add("ears_wolf_pointed__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed__compact.png", ears_wolf_pointed__compact());
        add("ears_wolf_pointed__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed__tall.png", ears_wolf_pointed__tall());
        add("ears_wolf_pointed__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed__wide.png", ears_wolf_pointed__wide());
        add("ears_wolf_pointed__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed__swept.png", ears_wolf_pointed__swept());
        add("ears_wolf_pointed__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_wolf_pointed__droop.png", ears_wolf_pointed__droop());
        add("ears_lion_rounded__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded__compact.png", ears_lion_rounded__compact());
        add("ears_lion_rounded__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded__tall.png", ears_lion_rounded__tall());
        add("ears_lion_rounded__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded__wide.png", ears_lion_rounded__wide());
        add("ears_lion_rounded__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded__swept.png", ears_lion_rounded__swept());
        add("ears_lion_rounded__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_lion_rounded__droop.png", ears_lion_rounded__droop());
        add("ears_tiger_rounded__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded__compact.png", ears_tiger_rounded__compact());
        add("ears_tiger_rounded__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded__tall.png", ears_tiger_rounded__tall());
        add("ears_tiger_rounded__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded__wide.png", ears_tiger_rounded__wide());
        add("ears_tiger_rounded__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded__swept.png", ears_tiger_rounded__swept());
        add("ears_tiger_rounded__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_tiger_rounded__droop.png", ears_tiger_rounded__droop());
        add("ears_panther_sleek__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek__compact.png", ears_panther_sleek__compact());
        add("ears_panther_sleek__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek__tall.png", ears_panther_sleek__tall());
        add("ears_panther_sleek__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek__wide.png", ears_panther_sleek__wide());
        add("ears_panther_sleek__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek__swept.png", ears_panther_sleek__swept());
        add("ears_panther_sleek__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_panther_sleek__droop.png", ears_panther_sleek__droop());
        add("ears_fox_tall__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall__compact.png", ears_fox_tall__compact());
        add("ears_fox_tall__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall__tall.png", ears_fox_tall__tall());
        add("ears_fox_tall__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall__wide.png", ears_fox_tall__wide());
        add("ears_fox_tall__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall__swept.png", ears_fox_tall__swept());
        add("ears_fox_tall__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_fox_tall__droop.png", ears_fox_tall__droop());
        add("ears_bear_rounded__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded__compact.png", ears_bear_rounded__compact());
        add("ears_bear_rounded__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded__tall.png", ears_bear_rounded__tall());
        add("ears_bear_rounded__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded__wide.png", ears_bear_rounded__wide());
        add("ears_bear_rounded__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded__swept.png", ears_bear_rounded__swept());
        add("ears_bear_rounded__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_bear_rounded__droop.png", ears_bear_rounded__droop());
        add("ears_rabbit_tall__compact", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall__compact.png", ears_rabbit_tall__compact());
        add("ears_rabbit_tall__tall", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall__tall.png", ears_rabbit_tall__tall());
        add("ears_rabbit_tall__wide", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall__wide.png", ears_rabbit_tall__wide());
        add("ears_rabbit_tall__swept", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall__swept.png", ears_rabbit_tall__swept());
        add("ears_rabbit_tall__droop", "head", "hair", "ears", "cutout", "textures/entity/races/traits/ears_rabbit_tall__droop.png", ears_rabbit_tall__droop());
        add("ears_goblin_swept__compact", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept__compact.png", ears_goblin_swept__compact());
        add("ears_goblin_swept__tall", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept__tall.png", ears_goblin_swept__tall());
        add("ears_goblin_swept__wide", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept__wide.png", ears_goblin_swept__wide());
        add("ears_goblin_swept__swept", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept__swept.png", ears_goblin_swept__swept());
        add("ears_goblin_swept__droop", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_goblin_swept__droop.png", ears_goblin_swept__droop());
        add("ears_elf_tapered__compact", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered__compact.png", ears_elf_tapered__compact());
        add("ears_elf_tapered__tall", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered__tall.png", ears_elf_tapered__tall());
        add("ears_elf_tapered__wide", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered__wide.png", ears_elf_tapered__wide());
        add("ears_elf_tapered__swept", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered__swept.png", ears_elf_tapered__swept());
        add("ears_elf_tapered__droop", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_elf_tapered__droop.png", ears_elf_tapered__droop());
        add("ears_vampire_pointed__compact", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed__compact.png", ears_vampire_pointed__compact());
        add("ears_vampire_pointed__tall", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed__tall.png", ears_vampire_pointed__tall());
        add("ears_vampire_pointed__wide", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed__wide.png", ears_vampire_pointed__wide());
        add("ears_vampire_pointed__swept", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed__swept.png", ears_vampire_pointed__swept());
        add("ears_vampire_pointed__droop", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_vampire_pointed__droop.png", ears_vampire_pointed__droop());
        add("ears_orc_pointed__compact", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed__compact.png", ears_orc_pointed__compact());
        add("ears_orc_pointed__tall", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed__tall.png", ears_orc_pointed__tall());
        add("ears_orc_pointed__wide", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed__wide.png", ears_orc_pointed__wide());
        add("ears_orc_pointed__swept", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed__swept.png", ears_orc_pointed__swept());
        add("ears_orc_pointed__droop", "head", "skin", "ears", "cutout", "textures/entity/races/traits/ears_orc_pointed__droop.png", ears_orc_pointed__droop());
        add("ears_harpy_tufts__compact", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts__compact.png", ears_harpy_tufts__compact());
        add("ears_harpy_tufts__tall", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts__tall.png", ears_harpy_tufts__tall());
        add("ears_harpy_tufts__wide", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts__wide.png", ears_harpy_tufts__wide());
        add("ears_harpy_tufts__swept", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts__swept.png", ears_harpy_tufts__swept());
        add("ears_harpy_tufts__droop", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_harpy_tufts__droop.png", ears_harpy_tufts__droop());
        add("ears_merfolk_fins__compact", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins__compact.png", ears_merfolk_fins__compact());
        add("ears_merfolk_fins__tall", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins__tall.png", ears_merfolk_fins__tall());
        add("ears_merfolk_fins__wide", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins__wide.png", ears_merfolk_fins__wide());
        add("ears_merfolk_fins__swept", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins__swept.png", ears_merfolk_fins__swept());
        add("ears_merfolk_fins__droop", "head", "accent", "ears", "cutout", "textures/entity/races/traits/ears_merfolk_fins__droop.png", ears_merfolk_fins__droop());
        add("horns_ogre_dual__compact", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_dual__compact.png", horns_ogre_dual__compact());
        add("horns_ogre_dual__tall", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_dual__tall.png", horns_ogre_dual__tall());
        add("horns_ogre_dual__wide", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_dual__wide.png", horns_ogre_dual__wide());
        add("horns_ogre_single__compact", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_single__compact.png", horns_ogre_single__compact());
        add("horns_ogre_single__tall", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_single__tall.png", horns_ogre_single__tall());
        add("horns_ogre_single__wide", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_ogre_single__wide.png", horns_ogre_single__wide());
        add("horns_daemon_curved__compact", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_daemon_curved__compact.png", horns_daemon_curved__compact());
        add("horns_daemon_curved__tall", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_daemon_curved__tall.png", horns_daemon_curved__tall());
        add("horns_daemon_curved__wide", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_daemon_curved__wide.png", horns_daemon_curved__wide());
        add("horns_dragon_swept__compact", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_dragon_swept__compact.png", horns_dragon_swept__compact());
        add("horns_dragon_swept__tall", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_dragon_swept__tall.png", horns_dragon_swept__tall());
        add("horns_dragon_swept__wide", "head", "accent", "horns", "cutout", "textures/entity/races/traits/horns_dragon_swept__wide.png", horns_dragon_swept__wide());
        add("tail_wolf_bushy__compact", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_wolf_bushy__compact.png", tail_wolf_bushy__compact());
        add("tail_wolf_bushy__long", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_wolf_bushy__long.png", tail_wolf_bushy__long());
        add("tail_wolf_bushy__full", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_wolf_bushy__full.png", tail_wolf_bushy__full());
        add("tail_wolf_bushy__curled", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_wolf_bushy__curled.png", tail_wolf_bushy__curled());
        add("tail_lion_tufted__compact", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_lion_tufted__compact.png", tail_lion_tufted__compact());
        add("tail_lion_tufted__long", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_lion_tufted__long.png", tail_lion_tufted__long());
        add("tail_lion_tufted__full", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_lion_tufted__full.png", tail_lion_tufted__full());
        add("tail_lion_tufted__curled", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_lion_tufted__curled.png", tail_lion_tufted__curled());
        add("tail_tiger_striped__compact", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_tiger_striped__compact.png", tail_tiger_striped__compact());
        add("tail_tiger_striped__long", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_tiger_striped__long.png", tail_tiger_striped__long());
        add("tail_tiger_striped__full", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_tiger_striped__full.png", tail_tiger_striped__full());
        add("tail_tiger_striped__curled", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_tiger_striped__curled.png", tail_tiger_striped__curled());
        add("tail_panther_whip__compact", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_panther_whip__compact.png", tail_panther_whip__compact());
        add("tail_panther_whip__long", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_panther_whip__long.png", tail_panther_whip__long());
        add("tail_panther_whip__full", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_panther_whip__full.png", tail_panther_whip__full());
        add("tail_panther_whip__curled", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_panther_whip__curled.png", tail_panther_whip__curled());
        add("tail_fox_flared__compact", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_fox_flared__compact.png", tail_fox_flared__compact());
        add("tail_fox_flared__long", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_fox_flared__long.png", tail_fox_flared__long());
        add("tail_fox_flared__full", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_fox_flared__full.png", tail_fox_flared__full());
        add("tail_fox_flared__curled", "body", "hair", "tail", "cutout", "textures/entity/races/traits/tail_fox_flared__curled.png", tail_fox_flared__curled());
        add("tail_snake_scaled__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_snake_scaled__compact.png", tail_snake_scaled__compact());
        add("tail_snake_scaled__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_snake_scaled__long.png", tail_snake_scaled__long());
        add("tail_snake_scaled__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_snake_scaled__full.png", tail_snake_scaled__full());
        add("tail_snake_scaled__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_snake_scaled__curled.png", tail_snake_scaled__curled());
        add("tail_bear_bobtail__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bear_bobtail__compact.png", tail_bear_bobtail__compact());
        add("tail_bear_bobtail__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bear_bobtail__long.png", tail_bear_bobtail__long());
        add("tail_bear_bobtail__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bear_bobtail__full.png", tail_bear_bobtail__full());
        add("tail_bear_bobtail__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bear_bobtail__curled.png", tail_bear_bobtail__curled());
        add("tail_rabbit_cotton__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_rabbit_cotton__compact.png", tail_rabbit_cotton__compact());
        add("tail_rabbit_cotton__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_rabbit_cotton__long.png", tail_rabbit_cotton__long());
        add("tail_rabbit_cotton__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_rabbit_cotton__full.png", tail_rabbit_cotton__full());
        add("tail_rabbit_cotton__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_rabbit_cotton__curled.png", tail_rabbit_cotton__curled());
        add("tail_dragon_scaled__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_dragon_scaled__compact.png", tail_dragon_scaled__compact());
        add("tail_dragon_scaled__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_dragon_scaled__long.png", tail_dragon_scaled__long());
        add("tail_dragon_scaled__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_dragon_scaled__full.png", tail_dragon_scaled__full());
        add("tail_dragon_scaled__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_dragon_scaled__curled.png", tail_dragon_scaled__curled());
        add("tail_daemon_spade__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_daemon_spade__compact.png", tail_daemon_spade__compact());
        add("tail_daemon_spade__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_daemon_spade__long.png", tail_daemon_spade__long());
        add("tail_daemon_spade__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_daemon_spade__full.png", tail_daemon_spade__full());
        add("tail_daemon_spade__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_daemon_spade__curled.png", tail_daemon_spade__curled());
        add("wings_harpy_feathered__compact", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_harpy_feathered__compact.png", wings_harpy_feathered__compact());
        add("wings_harpy_feathered__long", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_harpy_feathered__long.png", wings_harpy_feathered__long());
        add("wings_harpy_feathered__broad", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_harpy_feathered__broad.png", wings_harpy_feathered__broad());
        add("wings_dragon_leathery__compact", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_dragon_leathery__compact.png", wings_dragon_leathery__compact());
        add("wings_dragon_leathery__long", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_dragon_leathery__long.png", wings_dragon_leathery__long());
        add("wings_dragon_leathery__broad", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_dragon_leathery__broad.png", wings_dragon_leathery__broad());
        add("wings_daemon_bat__compact", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_daemon_bat__compact.png", wings_daemon_bat__compact());
        add("wings_daemon_bat__long", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_daemon_bat__long.png", wings_daemon_bat__long());
        add("wings_daemon_bat__broad", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_daemon_bat__broad.png", wings_daemon_bat__broad());
        add("wings_vampire_bat__compact", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_vampire_bat__compact.png", wings_vampire_bat__compact());
        add("wings_vampire_bat__long", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_vampire_bat__long.png", wings_vampire_bat__long());
        add("wings_vampire_bat__broad", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_vampire_bat__broad.png", wings_vampire_bat__broad());
        add("wings_bird_pinions__compact", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_bird_pinions__compact.png", wings_bird_pinions__compact());
        add("wings_bird_pinions__long", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_bird_pinions__long.png", wings_bird_pinions__long());
        add("wings_bird_pinions__broad", "body", "accent", "wings", "cutout", "textures/entity/races/traits/wings_bird_pinions__broad.png", wings_bird_pinions__broad());
        add("tail_bird_fan__compact", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bird_fan__compact.png", tail_bird_fan__compact());
        add("tail_bird_fan__long", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bird_fan__long.png", tail_bird_fan__long());
        add("tail_bird_fan__full", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bird_fan__full.png", tail_bird_fan__full());
        add("tail_bird_fan__curled", "body", "accent", "tail", "cutout", "textures/entity/races/traits/tail_bird_fan__curled.png", tail_bird_fan__curled());
        add("tail_wolf_bushy_tip__compact", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_wolf_bushy_tip__compact.png", tail_wolf_bushy_tip__compact());
        add("tail_wolf_bushy_tip__long", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_wolf_bushy_tip__long.png", tail_wolf_bushy_tip__long());
        add("tail_wolf_bushy_tip__full", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_wolf_bushy_tip__full.png", tail_wolf_bushy_tip__full());
        add("tail_wolf_bushy_tip__curled", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_wolf_bushy_tip__curled.png", tail_wolf_bushy_tip__curled());
        add("tail_lion_tufted_tip__compact", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_lion_tufted_tip__compact.png", tail_lion_tufted_tip__compact());
        add("tail_lion_tufted_tip__long", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_lion_tufted_tip__long.png", tail_lion_tufted_tip__long());
        add("tail_lion_tufted_tip__full", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_lion_tufted_tip__full.png", tail_lion_tufted_tip__full());
        add("tail_lion_tufted_tip__curled", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_lion_tufted_tip__curled.png", tail_lion_tufted_tip__curled());
        add("tail_fox_flared_tip__compact", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_fox_flared_tip__compact.png", tail_fox_flared_tip__compact());
        add("tail_fox_flared_tip__long", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_fox_flared_tip__long.png", tail_fox_flared_tip__long());
        add("tail_fox_flared_tip__full", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_fox_flared_tip__full.png", tail_fox_flared_tip__full());
        add("tail_fox_flared_tip__curled", "body", "accent", "tail_detail", "cutout", "textures/entity/races/traits/tail_fox_flared_tip__curled.png", tail_fox_flared_tip__curled());
        add("beard_stubble", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_stubble.png", beard_stubble());
        add("beard_goatee", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_goatee.png", beard_goatee());
        add("beard_moustache", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_moustache.png", beard_moustache());
        add("beard_short_full", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_short_full.png", beard_short_full());
        add("beard_long_full", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_long_full.png", beard_long_full());
        add("beard_sideburns", "head", "hair", "beard", "cutout", "textures/entity/races/traits/beard_sideburns.png", beard_sideburns());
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
        SUBTYPES.put("harpy:feathered", List.of("wings_harpy_feathered", "feet_harpy_talons"));
        SUBTYPES.put("ogre:dual_horn", List.of("horns_ogre_dual", "face_ogre_fangs"));
        SUBTYPES.put("ogre:single_horn", List.of("horns_ogre_single", "face_ogre_fangs"));
        SUBTYPES.put("goblin:classic", List.of("ears_goblin_swept", "face_goblin_fangs_nose", "face_goblin_fangs", "hair_spiky_crown"));
        SUBTYPES.put("goblin:hobgoblin", List.of("ears_goblin_swept", "face_goblin_fangs", "hair_spiky_crown"));
        SUBTYPES.put("giant:titan_humanoid", List.of("shoulders_giant_wraps"));
        SUBTYPES.put("orc:boar_humanoid", List.of("ears_orc_pointed", "face_orc_boar_snout"));
        SUBTYPES.put("lizardman:scaled", List.of("crest_lizard_ridges", "face_lizard_eyes", "tail_dragon_scaled", "feet_lizard_webbed"));
        SUBTYPES.put("dragonewt:winged", List.of("horns_dragon_swept", "wings_dragon_leathery", "tail_dragon_scaled", "face_dragon_scales"));
        SUBTYPES.put("dragonewt:humanoid", List.of("horns_dragon_swept", "wings_dragon_leathery", "tail_dragon_scaled", "face_dragon_scales"));
        SUBTYPES.put("merfolk:fin_humanoid", List.of("ears_merfolk_fins", "limbs_merfolk_fin_ridges"));
        SUBTYPES.put("elf:high_humanoid", List.of("ears_elf_tapered"));
        SUBTYPES.put("human:standard", List.of());
        SUBTYPES.put("dwarf:stout_humanoid", List.of("beard_dwarf_braided"));
        SUBTYPES.put("vampire:noble_humanoid", List.of("face_vampire_fangs"));
        SUBTYPES.put("undead:wight_humanoid", List.of("mantle_wight_ornamental"));
        SUBTYPES.put("daemon:primordial_humanoid", List.of("horns_daemon_curved", "wings_daemon_bat", "tail_daemon_spade"));
        EXTRAS.put("tensura:human_saint", List.of("halo_saint_radiance"));
        EXTRAS.put("tensura:divine_human", List.of("halo_saint_radiance"));
        EXTRAS.put("tensura:vampire_lord", List.of("wings_vampire_bat"));
        EXTRAS.put("tensura:divine_vampire", List.of("wings_vampire_bat"));
        EXTRAS.put("tensura:spirit_skeleton", List.of("aura_wight_wisps"));
        EXTRAS.put("tensura:divine_skeleton", List.of("aura_wight_wisps"));
        EXTRAS.put("tensura:arch_daemon", List.of("wings_daemon_bat"));
        EXTRAS.put("tensura:daemon_lord", List.of("wings_daemon_bat"));
        EXTRAS.put("tensura:devil_lord", List.of("wings_daemon_bat"));
        RACES.put("tensura:slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:metal_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:demon_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:god_slime", List.of("slime:humanoid", "slime:blob"));
        RACES.put("tensura:beastfolk", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird"));
        RACES.put("tensura:beast_lord", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird"));
        RACES.put("tensura:spirit_beast", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird"));
        RACES.put("tensura:divine_beast", List.of("beastfolk:wolf", "beastfolk:lion", "beastfolk:tiger", "beastfolk:panther", "beastfolk:fox", "beastfolk:snake", "beastfolk:bear", "beastfolk:rabbit", "beastfolk:bird"));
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
    }
    public static LayerDefinition ears_wolf_pointed() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.95f, -1.15f, -0.85f, 3.9f, 1.5f, 1.7f)
            .texOffs(20, 9).addBox(-1.45f, -1.15f, -0.91f, 2.9f, 1.15f, 0.05f)
            .texOffs(0, 5).addBox(-1.521f, -2.2f, -0.765f, 3.042f, 1.3f, 1.53f)
            .texOffs(7, 13).addBox(-1.021f, -2.2f, -0.825f, 2.042f, 1.05f, 0.05f)
            .texOffs(22, 5).addBox(-1.053f, -3.2f, -0.68f, 2.106f, 1.25f, 1.36f)
            .texOffs(19, 13).addBox(-0.553f, -3.2f, -0.74f, 1.106f, 1.0f, 0.05f)
            .texOffs(8, 9).addBox(-0.546f, -4.1f, -0.595f, 1.092f, 1.15f, 1.19f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2443f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.95f, -1.15f, -0.85f, 3.9f, 1.5f, 1.7f)
            .texOffs(0, 13).addBox(-1.45f, -1.15f, -0.91f, 2.9f, 1.15f, 0.05f)
            .texOffs(11, 5).addBox(-1.521f, -2.2f, -0.765f, 3.042f, 1.3f, 1.53f)
            .texOffs(13, 13).addBox(-1.021f, -2.2f, -0.825f, 2.042f, 1.05f, 0.05f)
            .texOffs(0, 9).addBox(-1.053f, -3.2f, -0.68f, 2.106f, 1.25f, 1.36f)
            .texOffs(23, 13).addBox(-0.553f, -3.2f, -0.74f, 1.106f, 1.0f, 0.05f)
            .texOffs(14, 9).addBox(-0.546f, -4.1f, -0.595f, 1.092f, 1.15f, 1.19f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2443f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.75f, -1.5f, -0.85f, 3.5f, 1.85f, 1.7f)
            .texOffs(18, 5).addBox(-1.25f, -1.5f, -0.91f, 2.5f, 1.5f, 0.05f)
            .texOffs(0, 5).addBox(-1.19f, -2.4f, -0.765f, 2.38f, 1.15f, 1.53f)
            .texOffs(0, 9).addBox(-0.69f, -2.4f, -0.825f, 1.38f, 0.9f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4538f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.75f, -1.5f, -0.85f, 3.5f, 1.85f, 1.7f)
            .texOffs(25, 5).addBox(-1.25f, -1.5f, -0.91f, 2.5f, 1.5f, 0.05f)
            .texOffs(9, 5).addBox(-1.19f, -2.4f, -0.765f, 2.38f, 1.15f, 1.53f)
            .texOffs(4, 9).addBox(-0.69f, -2.4f, -0.825f, 1.38f, 0.9f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4538f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.65f, -1.6f, -0.85f, 3.3f, 1.95f, 1.7f)
            .texOffs(9, 5).addBox(-1.15f, -1.6f, -0.91f, 2.3f, 1.6f, 0.05f)
            .texOffs(22, 0).addBox(-1.023f, -2.5f, -0.765f, 2.046f, 1.15f, 1.53f)
            .texOffs(21, 5).addBox(-0.523f, -2.5f, -0.825f, 1.046f, 0.9f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.384f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.65f, -1.6f, -0.85f, 3.3f, 1.95f, 1.7f)
            .texOffs(15, 5).addBox(-1.15f, -1.6f, -0.91f, 2.3f, 1.6f, 0.05f)
            .texOffs(0, 5).addBox(-1.023f, -2.5f, -0.765f, 2.046f, 1.15f, 1.53f)
            .texOffs(25, 5).addBox(-0.523f, -2.5f, -0.825f, 1.046f, 0.9f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.384f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.0f, -0.7f, 3.4f, 1.35f, 1.4f)
            .texOffs(23, 4).addBox(-1.2f, -1.0f, -0.76f, 2.4f, 1.0f, 0.05f)
            .texOffs(22, 0).addBox(-1.258f, -1.95f, -0.63f, 2.516f, 1.2f, 1.26f)
            .texOffs(6, 8).addBox(-0.758f, -1.95f, -0.69f, 1.516f, 0.95f, 0.05f)
            .texOffs(9, 4).addBox(-0.714f, -2.8f, -0.56f, 1.428f, 1.1f, 1.12f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.3491f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.7f, -1.0f, -0.7f, 3.4f, 1.35f, 1.4f)
            .texOffs(0, 8).addBox(-1.2f, -1.0f, -0.76f, 2.4f, 1.0f, 0.05f)
            .texOffs(0, 4).addBox(-1.258f, -1.95f, -0.63f, 2.516f, 1.2f, 1.26f)
            .texOffs(11, 8).addBox(-0.758f, -1.95f, -0.69f, 1.516f, 0.95f, 0.05f)
            .texOffs(16, 4).addBox(-0.714f, -2.8f, -0.56f, 1.428f, 1.1f, 1.12f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.15f, -1.5f, -0.85f, 4.3f, 1.85f, 1.7f)
            .texOffs(18, 14).addBox(-1.65f, -1.5f, -0.91f, 3.3f, 1.5f, 0.05f)
            .texOffs(0, 5).addBox(-1.806f, -2.9f, -0.765f, 3.612f, 1.65f, 1.53f)
            .texOffs(8, 18).addBox(-1.306f, -2.9f, -0.825f, 2.612f, 1.4f, 0.05f)
            .texOffs(0, 10).addBox(-1.419f, -4.2f, -0.68f, 2.838f, 1.55f, 1.36f)
            .texOffs(22, 18).addBox(-0.919f, -4.2f, -0.74f, 1.838f, 1.3f, 0.05f)
            .texOffs(20, 10).addBox(-0.9675f, -5.4f, -0.595f, 1.935f, 1.45f, 1.19f)
            .texOffs(0, 21).addBox(-0.4675f, -5.4f, -0.655f, 0.935f, 1.2f, 0.05f)
            .texOffs(8, 14).addBox(-0.473f, -6.4f, -0.51f, 0.946f, 1.25f, 1.02f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2967f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-2.15f, -1.5f, -0.85f, 4.3f, 1.85f, 1.7f)
            .texOffs(0, 18).addBox(-1.65f, -1.5f, -0.91f, 3.3f, 1.5f, 0.05f)
            .texOffs(12, 5).addBox(-1.806f, -2.9f, -0.765f, 3.612f, 1.65f, 1.53f)
            .texOffs(15, 18).addBox(-1.306f, -2.9f, -0.825f, 2.612f, 1.4f, 0.05f)
            .texOffs(10, 10).addBox(-1.419f, -4.2f, -0.68f, 2.838f, 1.55f, 1.36f)
            .texOffs(27, 18).addBox(-0.919f, -4.2f, -0.74f, 1.838f, 1.3f, 0.05f)
            .texOffs(0, 14).addBox(-0.9675f, -5.4f, -0.595f, 1.935f, 1.45f, 1.19f)
            .texOffs(3, 21).addBox(-0.4675f, -5.4f, -0.655f, 0.935f, 1.2f, 0.05f)
            .texOffs(13, 14).addBox(-0.473f, -6.4f, -0.51f, 0.946f, 1.25f, 1.02f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2967f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.3f, -0.95f, 3.4f, 1.65f, 1.9f)
            .texOffs(20, 5).addBox(-1.2f, -1.3f, -1.01f, 2.4f, 1.3f, 0.05f)
            .texOffs(0, 5).addBox(-1.224f, -2.2f, -0.855f, 2.448f, 1.15f, 1.71f)
            .texOffs(0, 9).addBox(-0.724f, -2.2f, -0.915f, 1.448f, 0.9f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4189f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.7f, -1.3f, -0.95f, 3.4f, 1.65f, 1.9f)
            .texOffs(26, 5).addBox(-1.2f, -1.3f, -1.01f, 2.4f, 1.3f, 0.05f)
            .texOffs(10, 5).addBox(-1.224f, -2.2f, -0.855f, 2.448f, 1.15f, 1.71f)
            .texOffs(4, 9).addBox(-0.724f, -2.2f, -0.915f, 1.448f, 0.9f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4189f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.9775f, -2.6f, -0.55f, 1.955f, 2.75f, 1.1f)
            .texOffs(28, 6).addBox(-0.5275f, -2.6f, -0.62f, 1.055f, 2.6f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, -0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -2.8f, -0.55f, 2.3f, 2.95f, 1.1f)
            .texOffs(0, 11).addBox(-0.7f, -2.8f, -0.62f, 1.4f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.0925f, -2.6f, -0.55f, 2.185f, 2.75f, 1.1f)
            .texOffs(4, 11).addBox(-0.6425f, -2.6f, -0.62f, 1.285f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 6).addBox(-0.69f, -2.0f, -0.55f, 1.38f, 2.15f, 1.1f)
            .texOffs(20, 11).addBox(-0.24f, -1.5f, -0.62f, 0.48f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.9775f, -2.6f, -0.55f, 1.955f, 2.75f, 1.1f)
            .texOffs(8, 11).addBox(-0.5275f, -2.6f, -0.62f, 1.055f, 2.6f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, 0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.15f, -2.8f, -0.55f, 2.3f, 2.95f, 1.1f)
            .texOffs(12, 11).addBox(-0.7f, -2.8f, -0.62f, 1.4f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(8, 6).addBox(-1.0925f, -2.6f, -0.55f, 2.185f, 2.75f, 1.1f)
            .texOffs(16, 11).addBox(-0.6425f, -2.6f, -0.62f, 1.285f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(22, 6).addBox(-0.69f, -2.0f, -0.55f, 1.38f, 2.15f, 1.1f)
            .texOffs(23, 11).addBox(-0.24f, -1.5f, -0.62f, 0.48f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.8f, -1.9f, -0.5f, 2.9f, 3.8f, 1.0f)
            .texOffs(25, 6).addBox(-2.8f, -1.45f, -0.55f, 2.55f, 2.95f, 0.05f)
            .texOffs(21, 11).addBox(-1.3f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.5236f, 0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.9f, -1.45f, -0.425f, 3.0f, 2.9f, 0.85f)
            .texOffs(0, 11).addBox(-2.9f, -1.0f, -0.475f, 2.65f, 2.05f, 0.05f), PartPose.offsetAndRotation(-2.8f, -0.456f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(9, 6).addBox(-2.7f, -0.9f, -0.35f, 2.8f, 1.8f, 0.7f)
            .texOffs(20, 15).addBox(-2.7f, -0.45f, -0.4f, 2.45f, 0.95f, 0.05f), PartPose.offsetAndRotation(-2.9f, -0.348f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(6, 15).addBox(-2.0f, -0.4f, -0.25f, 2.1f, 0.8f, 0.5f), PartPose.offsetAndRotation(-2.7f, -0.216f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -1.9f, -0.5f, 2.9f, 3.8f, 1.0f)
            .texOffs(7, 11).addBox(0.25f, -1.45f, -0.55f, 2.55f, 2.95f, 0.05f)
            .texOffs(0, 15).addBox(0.0f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.5236f, -0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(0.0f, -1.45f, -0.425f, 3.0f, 2.9f, 0.85f)
            .texOffs(14, 11).addBox(0.25f, -1.0f, -0.475f, 2.65f, 2.05f, 0.05f), PartPose.offsetAndRotation(2.8f, -0.456f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(17, 6).addBox(0.0f, -0.9f, -0.35f, 2.8f, 1.8f, 0.7f)
            .texOffs(26, 15).addBox(0.25f, -0.45f, -0.4f, 2.45f, 0.95f, 0.05f), PartPose.offsetAndRotation(2.9f, -0.348f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(13, 15).addBox(0.0f, -0.4f, -0.25f, 2.1f, 0.8f, 0.5f), PartPose.offsetAndRotation(2.7f, -0.216f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, -1.25f, -0.5f, 2.5f, 2.5f, 1.0f)
            .texOffs(14, 5).addBox(-2.4f, -0.8f, -0.55f, 2.15f, 1.65f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.4538f, 0.3142f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-2.2f, -0.85f, -0.45f, 2.3f, 1.7f, 0.9f)
            .texOffs(26, 5).addBox(-2.2f, -0.4f, -0.5f, 1.95f, 0.85f, 0.05f), PartPose.offsetAndRotation(-2.4f, -0.3f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-2.0f, -0.45f, -0.4f, 2.1f, 0.9f, 0.8f), PartPose.offsetAndRotation(-2.2f, -0.204f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(8, 0).addBox(0.0f, -1.25f, -0.5f, 2.5f, 2.5f, 1.0f)
            .texOffs(20, 5).addBox(0.25f, -0.8f, -0.55f, 2.15f, 1.65f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.4538f, -0.3142f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(24, 0).addBox(0.0f, -0.85f, -0.45f, 2.3f, 1.7f, 0.9f)
            .texOffs(0, 8).addBox(0.25f, -0.4f, -0.5f, 1.95f, 0.85f, 0.05f), PartPose.offsetAndRotation(2.4f, -0.3f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(7, 5).addBox(0.0f, -0.45f, -0.4f, 2.1f, 0.9f, 0.8f), PartPose.offsetAndRotation(2.2f, -0.204f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.6f, -1.35f, -0.45f, 1.7f, 2.7f, 0.9f)
            .texOffs(5, 5).addBox(-1.6f, -0.9f, -0.5f, 1.35f, 1.85f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.3142f, 0.6283f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.6f, -0.9f, -0.375f, 1.7f, 1.8f, 0.75f)
            .texOffs(13, 5).addBox(-1.6f, -0.45f, -0.425f, 1.35f, 0.95f, 0.05f), PartPose.offsetAndRotation(-1.6f, -0.324f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(26, 0).addBox(-1.3f, -0.4f, -0.275f, 1.4f, 0.8f, 0.55f), PartPose.offsetAndRotation(-1.6f, -0.216f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.35f, -0.45f, 1.7f, 2.7f, 0.9f)
            .texOffs(9, 5).addBox(0.25f, -0.9f, -0.5f, 1.35f, 1.85f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.3142f, -0.6283f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(0.0f, -0.9f, -0.375f, 1.7f, 1.8f, 0.75f)
            .texOffs(17, 5).addBox(0.25f, -0.45f, -0.425f, 1.35f, 0.95f, 0.05f), PartPose.offsetAndRotation(1.6f, -0.324f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.4f, -0.275f, 1.4f, 0.8f, 0.55f), PartPose.offsetAndRotation(1.6f, -0.216f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, -0.6f, -1.4f, 2.4f, 1.0f, 2.8f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, -0.2094f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-1.9f, -0.4f, -1.12f, 1.9f, 0.9f, 2.24f), PartPose.offsetAndRotation(-2.2f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(0.0f, -0.6f, -1.4f, 2.4f, 1.0f, 2.8f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, 0.2094f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(10, 5).addBox(0.0f, -0.4f, -1.12f, 1.9f, 0.9f, 2.24f), PartPose.offsetAndRotation(2.2f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, 0.4887f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.2f, -1.0f, -0.0f, 6.2f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(0, 4).addBox(-5.0f, -0.95f, -0.05f, 5.0f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-3.8f, -0.85f, -0.1f, 3.8f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, -0.4887f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(14, 0).addBox(0.0f, -1.0f, -0.0f, 6.2f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(12, 4).addBox(0.0f, -0.95f, -0.05f, 5.0f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(9, 7).addBox(0.0f, -0.85f, -0.1f, 3.8f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_merfolk_fins() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.5f, -3.72f, 0.0f, 6.5f, 6.0f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.5236f, 0.2793f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-6.175f, -0.28f, -0.28f, 6.175f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-6.5f, -0.28f, -0.28f, 6.5f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-5.59f, -0.28f, -0.28f, 5.59f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(15, 0).addBox(0.0f, -3.72f, 0.0f, 6.5f, 6.0f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.5236f, -0.2793f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(15, 11).addBox(0.0f, -0.28f, -0.28f, 6.175f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(16, 8).addBox(0.0f, -0.28f, -0.28f, 6.5f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(14, 14).addBox(0.0f, -0.28f, -0.28f, 5.59f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_dual() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.85f, -1.35f, -0.85f, 1.7f, 1.53f, 1.7f), PartPose.offsetAndRotation(-2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, -0.1745f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.68f, -1.35f, -0.68f, 1.36f, 1.53f, 1.36f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(23, 0).addBox(-0.725f, -1.2906f, -0.725f, 1.45f, 1.4706f, 1.45f), PartPose.offsetAndRotation(0.0f, -1.35f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(14, 5).addBox(-0.58f, -1.2906f, -0.58f, 1.16f, 1.4706f, 1.16f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(20, 5).addBox(-0.6f, -1.2312f, -0.6f, 1.2f, 1.4112f, 1.2f), PartPose.offsetAndRotation(0.0f, -1.2906f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(6, 9).addBox(-0.48f, -1.2312f, -0.48f, 0.96f, 1.4112f, 0.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(11, 9).addBox(-0.475f, -1.1718f, -0.475f, 0.95f, 1.3518f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.2312f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(26, 9).addBox(-0.35f, -1.1124f, -0.35f, 0.7f, 1.2924f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.1718f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part8 = part7.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(4, 13).addBox(-0.225f, -1.053f, -0.225f, 0.45f, 1.233f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.1124f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part9 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-0.85f, -1.35f, -0.85f, 1.7f, 1.53f, 1.7f), PartPose.offsetAndRotation(2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, 0.1745f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.68f, -1.35f, -0.68f, 1.36f, 1.53f, 1.36f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part11 = part9.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(7, 5).addBox(-0.725f, -1.2906f, -0.725f, 1.45f, 1.4706f, 1.45f), PartPose.offsetAndRotation(0.0f, -1.35f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(26, 5).addBox(-0.58f, -1.2906f, -0.58f, 1.16f, 1.4706f, 1.16f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part13 = part11.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-0.6f, -1.2312f, -0.6f, 1.2f, 1.4112f, 1.2f), PartPose.offsetAndRotation(0.0f, -1.2906f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(16, 9).addBox(-0.48f, -1.2312f, -0.48f, 0.96f, 1.4112f, 0.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(21, 9).addBox(-0.475f, -1.1718f, -0.475f, 0.95f, 1.3518f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.2312f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-0.35f, -1.1124f, -0.35f, 0.7f, 1.2924f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.1718f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(7, 13).addBox(-0.225f, -1.053f, -0.225f, 0.45f, 1.233f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.1124f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_single() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_c_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.95f, -1.5f, -0.95f, 1.9f, 1.68f, 1.9f), PartPose.offsetAndRotation(0.0f, -7.0f, -3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_c_0r", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.76f, -1.5f, -0.76f, 1.52f, 1.68f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_c_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-0.825f, -1.445f, -0.825f, 1.65f, 1.625f, 1.65f), PartPose.offsetAndRotation(0.0f, -1.5f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_c_1r", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-0.66f, -1.445f, -0.66f, 1.32f, 1.625f, 1.32f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_c_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.7f, -1.39f, -0.7f, 1.4f, 1.57f, 1.4f), PartPose.offsetAndRotation(0.0f, -1.445f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_c_2r", CubeListBuilder.create()
            .texOffs(7, 5).addBox(-0.56f, -1.39f, -0.56f, 1.12f, 1.57f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_c_3", CubeListBuilder.create()
            .texOffs(13, 5).addBox(-0.575f, -1.335f, -0.575f, 1.15f, 1.515f, 1.15f), PartPose.offsetAndRotation(0.0f, -1.39f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_c_3r", CubeListBuilder.create()
            .texOffs(19, 5).addBox(-0.46f, -1.335f, -0.46f, 0.92f, 1.515f, 0.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_c_4", CubeListBuilder.create()
            .texOffs(24, 5).addBox(-0.45f, -1.28f, -0.45f, 0.9f, 1.46f, 0.9f), PartPose.offsetAndRotation(0.0f, -1.335f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_c_5", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-0.325f, -1.225f, -0.325f, 0.65f, 1.405f, 0.65f), PartPose.offsetAndRotation(0.0f, -1.28f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_c_6", CubeListBuilder.create()
            .texOffs(4, 9).addBox(-0.2f, -1.17f, -0.2f, 0.4f, 1.35f, 0.4f), PartPose.offsetAndRotation(0.0f, -1.225f, 0.0f, -0.1309f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_daemon_curved() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -1.6f, -1.15f, 2.3f, 1.78f, 2.3f), PartPose.offsetAndRotation(-3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, -1.0123f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-0.92f, -1.6f, -0.92f, 1.84f, 1.78f, 1.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.0375f, -1.556f, -1.0375f, 2.075f, 1.736f, 2.075f), PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(18, 6).addBox(-0.83f, -1.556f, -0.83f, 1.66f, 1.736f, 1.66f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(51, 0).addBox(-0.925f, -1.512f, -0.925f, 1.85f, 1.692f, 1.85f), PartPose.offsetAndRotation(0.0f, -1.556f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(50, 6).addBox(-0.74f, -1.512f, -0.74f, 1.48f, 1.692f, 1.48f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(26, 6).addBox(-0.8125f, -1.468f, -0.8125f, 1.625f, 1.648f, 1.625f), PartPose.offsetAndRotation(0.0f, -1.512f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(14, 11).addBox(-0.65f, -1.468f, -0.65f, 1.3f, 1.648f, 1.3f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(57, 6).addBox(-0.7f, -1.424f, -0.7f, 1.4f, 1.604f, 1.4f), PartPose.offsetAndRotation(0.0f, -1.468f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(28, 11).addBox(-0.56f, -1.424f, -0.56f, 1.12f, 1.604f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(34, 11).addBox(-0.5875f, -1.38f, -0.5875f, 1.175f, 1.56f, 1.175f), PartPose.offsetAndRotation(0.0f, -1.424f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_5r", CubeListBuilder.create()
            .texOffs(52, 11).addBox(-0.47f, -1.38f, -0.47f, 0.94f, 1.56f, 0.94f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(57, 11).addBox(-0.475f, -1.336f, -0.475f, 0.95f, 1.516f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.38f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(10, 16).addBox(-0.3625f, -1.292f, -0.3625f, 0.725f, 1.472f, 0.725f), PartPose.offsetAndRotation(0.0f, -1.336f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_r_8", CubeListBuilder.create()
            .texOffs(18, 16).addBox(-0.25f, -1.248f, -0.25f, 0.5f, 1.428f, 0.5f), PartPose.offsetAndRotation(0.0f, -1.292f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part15 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.15f, -1.6f, -1.15f, 2.3f, 1.78f, 2.3f), PartPose.offsetAndRotation(3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, 1.0123f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.92f, -1.6f, -0.92f, 1.84f, 1.78f, 1.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.0375f, -1.556f, -1.0375f, 2.075f, 1.736f, 2.075f), PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(34, 6).addBox(-0.83f, -1.556f, -0.83f, 1.66f, 1.736f, 1.66f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(9, 6).addBox(-0.925f, -1.512f, -0.925f, 1.85f, 1.692f, 1.85f), PartPose.offsetAndRotation(0.0f, -1.556f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-0.74f, -1.512f, -0.74f, 1.48f, 1.692f, 1.48f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(42, 6).addBox(-0.8125f, -1.468f, -0.8125f, 1.625f, 1.648f, 1.625f), PartPose.offsetAndRotation(0.0f, -1.512f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(21, 11).addBox(-0.65f, -1.468f, -0.65f, 1.3f, 1.648f, 1.3f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(7, 11).addBox(-0.7f, -1.424f, -0.7f, 1.4f, 1.604f, 1.4f), PartPose.offsetAndRotation(0.0f, -1.468f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(40, 11).addBox(-0.56f, -1.424f, -0.56f, 1.12f, 1.604f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part25 = part23.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(46, 11).addBox(-0.5875f, -1.38f, -0.5875f, 1.175f, 1.56f, 1.175f), PartPose.offsetAndRotation(0.0f, -1.424f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part26 = part25.addOrReplaceChild("horn_l_5r", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.47f, -1.38f, -0.47f, 0.94f, 1.56f, 0.94f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part27 = part25.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(5, 16).addBox(-0.475f, -1.336f, -0.475f, 0.95f, 1.516f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.38f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part28 = part27.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(14, 16).addBox(-0.3625f, -1.292f, -0.3625f, 0.725f, 1.472f, 0.725f), PartPose.offsetAndRotation(0.0f, -1.336f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part29 = part28.addOrReplaceChild("horn_l_8", CubeListBuilder.create()
            .texOffs(21, 16).addBox(-0.25f, -1.248f, -0.25f, 0.5f, 1.428f, 0.5f), PartPose.offsetAndRotation(0.0f, -1.292f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition horns_dragon_swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.0f, -1.7f, -1.0f, 2.0f, 1.88f, 2.0f), PartPose.offsetAndRotation(-2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, -0.3491f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(9, 5).addBox(-0.8f, -1.7f, -0.8f, 1.6f, 1.88f, 1.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.8893f, -1.6466f, -0.8893f, 1.7786f, 1.8266f, 1.7786f), PartPose.offsetAndRotation(0.0f, -1.7f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(16, 10).addBox(-0.7114f, -1.6466f, -0.7114f, 1.4229f, 1.8266f, 1.4229f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(17, 5).addBox(-0.7786f, -1.5931f, -0.7786f, 1.5571f, 1.7731f, 1.5571f), PartPose.offsetAndRotation(0.0f, -1.6466f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(14, 15).addBox(-0.6229f, -1.5931f, -0.6229f, 1.2457f, 1.7731f, 1.2457f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(23, 10).addBox(-0.6679f, -1.5397f, -0.6679f, 1.3357f, 1.7197f, 1.3357f), PartPose.offsetAndRotation(0.0f, -1.5931f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(26, 15).addBox(-0.5343f, -1.5397f, -0.5343f, 1.0686f, 1.7197f, 1.0686f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-0.5571f, -1.4863f, -0.5571f, 1.1143f, 1.6663f, 1.1143f), PartPose.offsetAndRotation(0.0f, -1.5397f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(18, 20).addBox(-0.4457f, -1.4863f, -0.4457f, 0.8914f, 1.6663f, 0.8914f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(23, 20).addBox(-0.4464f, -1.4329f, -0.4464f, 0.8929f, 1.6129f, 0.8929f), PartPose.offsetAndRotation(0.0f, -1.4863f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(10, 24).addBox(-0.3357f, -1.3794f, -0.3357f, 0.6714f, 1.5594f, 0.6714f), PartPose.offsetAndRotation(0.0f, -1.4329f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(18, 24).addBox(-0.225f, -1.326f, -0.225f, 0.45f, 1.506f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.3794f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part13 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.0f, -1.7f, -1.0f, 2.0f, 1.88f, 2.0f), PartPose.offsetAndRotation(2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, 0.3491f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-0.8f, -1.7f, -0.8f, 1.6f, 1.88f, 1.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.8893f, -1.6466f, -0.8893f, 1.7786f, 1.8266f, 1.7786f), PartPose.offsetAndRotation(0.0f, -1.7f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.7114f, -1.6466f, -0.7114f, 1.4229f, 1.8266f, 1.4229f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(8, 10).addBox(-0.7786f, -1.5931f, -0.7786f, 1.5571f, 1.7731f, 1.5571f), PartPose.offsetAndRotation(0.0f, -1.6466f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(20, 15).addBox(-0.6229f, -1.5931f, -0.6229f, 1.2457f, 1.7731f, 1.2457f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(7, 15).addBox(-0.6679f, -1.5397f, -0.6679f, 1.3357f, 1.7197f, 1.3357f), PartPose.offsetAndRotation(0.0f, -1.5931f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(6, 20).addBox(-0.5343f, -1.5397f, -0.5343f, 1.0686f, 1.7197f, 1.0686f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(12, 20).addBox(-0.5571f, -1.4863f, -0.5571f, 1.1143f, 1.6663f, 1.1143f), PartPose.offsetAndRotation(0.0f, -1.5397f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-0.4457f, -1.4863f, -0.4457f, 0.8914f, 1.6663f, 0.8914f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(5, 24).addBox(-0.4464f, -1.4329f, -0.4464f, 0.8929f, 1.6129f, 0.8929f), PartPose.offsetAndRotation(0.0f, -1.4863f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(14, 24).addBox(-0.3357f, -1.3794f, -0.3357f, 0.6714f, 1.5594f, 0.6714f), PartPose.offsetAndRotation(0.0f, -1.4329f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part25 = part24.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(21, 24).addBox(-0.225f, -1.326f, -0.225f, 0.45f, 1.506f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.3794f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_wolf_bushy() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(44, 10).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 2.95f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 18).addBox(-0.78f, -0.78f, 0.05f, 1.56f, 1.56f, 3.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 3.55f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.6f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(30, 10).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 3.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.2f, -2.2f, 0.0f, 4.4f, 4.4f, 3.95f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(35, 0).addBox(-1.716f, -1.716f, -0.05f, 3.432f, 3.432f, 4.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.05f, -2.05f, 0.0f, 4.1f, 4.1f, 3.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.6f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(15, 10).addBox(-1.599f, -1.599f, -0.05f, 3.198f, 3.198f, 3.72f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.3f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_lion_tufted() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.65f, -0.65f, 0.0f, 1.3f, 1.3f, 3.55f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-0.507f, -0.507f, 0.05f, 1.014f, 1.014f, 3.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(11, 6).addBox(-0.525f, -0.525f, 0.0f, 1.05f, 1.05f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.55f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, -0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_tiger_striped() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.9f, -0.9f, 0.0f, 1.8f, 1.8f, 3.55f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.702f, -0.702f, 0.05f, 1.404f, 1.404f, 3.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-0.875f, -0.875f, 0.0f, 1.75f, 1.75f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-0.6825f, -0.6825f, -0.05f, 1.365f, 1.365f, 3.82f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-0.85f, -0.85f, 0.0f, 1.7f, 1.7f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.4887f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.663f, -0.663f, -0.05f, 1.326f, 1.326f, 3.82f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-0.825f, -0.825f, 0.0f, 1.65f, 1.65f, 3.55f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.1745f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(24, 7).addBox(-0.6435f, -0.6435f, -0.05f, 1.287f, 1.287f, 3.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(35, 7).addBox(-0.7f, -0.7f, 0.0f, 1.4f, 1.4f, 3.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(46, 7).addBox(-0.546f, -0.546f, -0.05f, 1.092f, 1.092f, 3.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_panther_whip() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.675f, -0.675f, 0.0f, 1.35f, 1.35f, 3.85f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.5265f, -0.5265f, 0.05f, 1.053f, 1.053f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 4.05f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.5f, 0.1396f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.4875f, -0.4875f, -0.05f, 0.975f, 0.975f, 4.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 4.05f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.7f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(11, 14).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 3.85f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.7f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(22, 14).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.35f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.5f, -0.4538f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(50, 11).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 3.15f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.819f, -0.819f, 0.05f, 1.638f, 1.638f, 3.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(18, 11).addBox(-1.95f, -1.95f, 0.0f, 3.9f, 3.9f, 3.85f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.8f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(35, 11).addBox(-1.521f, -1.521f, -0.05f, 3.042f, 3.042f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.7f, -2.7f, 0.0f, 5.4f, 5.4f, 4.35f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(41, 0).addBox(-2.106f, -2.106f, -0.05f, 4.212f, 4.212f, 4.42f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-2.6f, -2.6f, 0.0f, 5.2f, 5.2f, 4.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-2.028f, -2.028f, -0.05f, 4.056f, 4.056f, 4.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_snake_scaled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8f, -1.8f, 0.0f, 3.6f, 3.6f, 3.75f), PartPose.offsetAndRotation(0.0f, 10.8f, 1.2f, 0.9076f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.404f, -1.404f, 0.05f, 2.808f, 2.808f, 3.82f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 4.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(47, 0).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 4.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.4f, -1.4f, 0.0f, 2.8f, 2.8f, 4.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(15, 9).addBox(-1.092f, -1.092f, -0.05f, 2.184f, 2.184f, 4.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(29, 9).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 3.95f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(43, 9).addBox(-0.819f, -0.819f, -0.05f, 1.638f, 1.638f, 4.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 3.55f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.6f, -0.2443f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_bear_bobtail() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 1.85f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.014f, -1.014f, 0.05f, 2.028f, 2.028f, 1.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-1.1f, -1.1f, 0.0f, 2.2f, 2.2f, 1.55f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.5f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.858f, -0.858f, -0.05f, 1.716f, 1.716f, 1.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_rabbit_cotton() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 2.05f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.17f, -1.17f, 0.05f, 2.34f, 2.34f, 2.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.2f, -1.2f, 0.0f, 2.4f, 2.4f, 1.45f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.7f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.936f, -0.936f, -0.05f, 1.872f, 1.872f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.1f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_dragon_scaled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.0f, -2.0f, 0.0f, 4.0f, 4.0f, 3.55f)
            .texOffs(11, 17).addBox(-0.35f, -3.35f, 0.32f, 0.7f, 1.5f, 1.024f)
            .texOffs(16, 17).addBox(-0.35f, -3.35f, 1.92f, 0.7f, 1.5f, 1.024f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.0f, 0.6981f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(33, 0).addBox(-1.56f, -1.56f, 0.05f, 3.12f, 3.12f, 3.62f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-1.7f, -1.7f, 0.0f, 3.4f, 3.4f, 3.95f)
            .texOffs(21, 17).addBox(-0.35f, -2.795f, 0.36f, 0.7f, 1.245f, 1.152f)
            .texOffs(26, 17).addBox(-0.35f, -2.795f, 2.16f, 0.7f, 1.245f, 1.152f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, -0.0349f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.326f, -1.326f, -0.05f, 2.652f, 2.652f, 4.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 4.15f)
            .texOffs(31, 17).addBox(-0.35f, -2.19f, 0.38f, 0.7f, 0.99f, 1.216f)
            .texOffs(36, 17).addBox(-0.35f, -2.19f, 2.28f, 0.7f, 0.99f, 1.216f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.6f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(15, 9).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 4.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(29, 9).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.95f)
            .texOffs(41, 17).addBox(-0.35f, -1.585f, 0.36f, 0.7f, 0.735f, 1.152f)
            .texOffs(46, 17).addBox(-0.35f, -1.585f, 2.16f, 0.7f, 0.735f, 1.152f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(42, 9).addBox(-0.78f, -0.78f, -0.05f, 1.56f, 1.56f, 4.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.6f, -0.1745f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_daemon_spade() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 3.75f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.5934f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(11, 7).addBox(-0.55f, -0.55f, 0.0f, 1.1f, 1.1f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(11, 13).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 3.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_tip", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-2.4f, -0.02f, 0.0f, 4.8f, 0.02f, 4.6f)
            .texOffs(22, 13).addBox(-0.4f, -0.4f, -0.2f, 0.8f, 0.8f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.3f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition wings_harpy_feathered() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(6, 28).addBox(-8.6f, -0.825f, -0.75f, 8.8f, 1.65f, 1.5f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(116, 0).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(-1.05f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(-3.15f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(7, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(-5.25f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(14, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(-7.35f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(10, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(-0.84f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(16, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(-2.52f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(22, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(-4.2f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(28, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(-5.88f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(34, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(-7.56f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(50, 28).addBox(-8.2f, -0.66f, -0.6f, 8.4f, 1.32f, 1.2f), PartPose.offsetAndRotation(-8.4f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(60, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(-1.0f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(67, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(-3.0f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(74, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(-5.0f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(81, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(-7.0f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(40, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(-0.8f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(46, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(-2.4f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(52, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(-4.0f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(58, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(-5.6f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(64, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(-7.2f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(92, 28).addBox(-9.2f, -0.495f, -0.45f, 9.4f, 0.99f, 0.9f), PartPose.offsetAndRotation(-8.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.78f, 0.02f), PartPose.offsetAndRotation(-0.9f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(6, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.584f, 0.02f), PartPose.offsetAndRotation(-2.7f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.388f, 0.02f), PartPose.offsetAndRotation(-4.5f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.192f, 0.02f), PartPose.offsetAndRotation(-6.3f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 9.996f, 0.02f), PartPose.offsetAndRotation(-8.1f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(49, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.929f, 0.02f), PartPose.offsetAndRotation(-0.9f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(55, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.8212f, 0.02f), PartPose.offsetAndRotation(-2.7f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(61, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.7134f, 0.02f), PartPose.offsetAndRotation(-4.5f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(67, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.6056f, 0.02f), PartPose.offsetAndRotation(-6.3f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(73, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.4978f, 0.02f), PartPose.offsetAndRotation(-8.1f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(109, 12).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(28, 28).addBox(-0.2f, -0.825f, -0.75f, 8.8f, 1.65f, 1.5f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(21, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(1.05f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(28, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(3.15f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(35, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(5.25f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(42, 12).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 8.6f, 0.02f), PartPose.offsetAndRotation(7.35f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(70, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(0.84f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(76, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(2.52f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(82, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(4.2f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(88, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(5.88f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(94, 22).addBox(-1.134f, 0.0f, 0.0f, 2.268f, 4.73f, 0.02f), PartPose.offsetAndRotation(7.56f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(71, 28).addBox(-0.2f, -0.66f, -0.6f, 8.4f, 1.32f, 1.2f), PartPose.offsetAndRotation(8.4f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(88, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(1.0f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(95, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(3.0f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(102, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(5.0f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(109, 0).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 9.0f, 0.02f), PartPose.offsetAndRotation(7.0f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(100, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(0.8f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(106, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(2.4f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(112, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(4.0f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(118, 22).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(5.6f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(0, 28).addBox(-1.08f, 0.0f, 0.0f, 2.16f, 4.95f, 0.02f), PartPose.offsetAndRotation(7.2f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 34).addBox(-0.2f, -0.495f, -0.45f, 9.4f, 0.99f, 0.9f), PartPose.offsetAndRotation(8.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.78f, 0.02f), PartPose.offsetAndRotation(0.9f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.584f, 0.02f), PartPose.offsetAndRotation(2.7f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.388f, 0.02f), PartPose.offsetAndRotation(4.5f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 10.192f, 0.02f), PartPose.offsetAndRotation(6.3f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(54, 0).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 9.996f, 0.02f), PartPose.offsetAndRotation(8.1f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(79, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.929f, 0.02f), PartPose.offsetAndRotation(0.9f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(85, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.8212f, 0.02f), PartPose.offsetAndRotation(2.7f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(91, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.7134f, 0.02f), PartPose.offsetAndRotation(4.5f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(97, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.6056f, 0.02f), PartPose.offsetAndRotation(6.3f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(103, 12).addBox(-1.215f, 0.0f, 0.0f, 2.43f, 5.4978f, 0.02f), PartPose.offsetAndRotation(8.1f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(0, 22).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
    public static LayerDefinition wings_dragon_leathery() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-8.75f, -0.75f, -0.75f, 8.9f, 1.5f, 1.5f)
            .texOffs(0, 0).addBox(-8.6f, 0.2f, 0.05f, 8.6f, 7.6f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(19, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.068f, 0.6f), PartPose.offsetAndRotation(-8.428f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 30).addBox(-8.65f, -0.6f, -0.6f, 8.8f, 1.2f, 1.2f)
            .texOffs(19, 0).addBox(-8.5f, 0.2f, 0.05f, 8.5f, 7.0f, 0.02f), PartPose.offsetAndRotation(-8.6f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(42, 30).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(23, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(-8.33f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 34).addBox(-9.15f, -0.45f, -0.45f, 9.3f, 0.9f, 0.9f)
            .texOffs(35, 9).addBox(-9.0f, 0.2f, 0.05f, 9.0f, 6.4f, 0.02f), PartPose.offsetAndRotation(-8.5f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(46, 30).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(20, 18).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(-8.82f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(28, 18).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(22, 26).addBox(-0.15f, -0.75f, -0.75f, 8.9f, 1.5f, 1.5f)
            .texOffs(38, 0).addBox(0.0f, 0.2f, 0.05f, 8.6f, 7.6f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(27, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.068f, 0.6f), PartPose.offsetAndRotation(8.428f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(21, 30).addBox(-0.15f, -0.6f, -0.6f, 8.8f, 1.2f, 1.2f)
            .texOffs(0, 9).addBox(0.0f, 0.2f, 0.05f, 8.5f, 7.0f, 0.02f), PartPose.offsetAndRotation(8.6f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(50, 30).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(31, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(8.33f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(22, 34).addBox(-0.15f, -0.45f, -0.45f, 9.3f, 0.9f, 0.9f)
            .texOffs(0, 18).addBox(0.0f, 0.2f, 0.05f, 9.0f, 6.4f, 0.02f), PartPose.offsetAndRotation(8.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(54, 30).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(24, 18).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(8.82f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(38, 18).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_daemon_bat() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(30, 17).addBox(-8.35f, -0.575f, -0.575f, 8.5f, 1.15f, 1.15f)
            .texOffs(0, 0).addBox(-8.2f, 0.2f, 0.05f, 8.2f, 7.0f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(-8.036f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(22, 29).addBox(-8.65f, -0.46f, -0.46f, 8.8f, 0.92f, 0.92f)
            .texOffs(20, 9).addBox(-8.5f, 0.2f, 0.05f, 8.5f, 6.8f, 0.02f), PartPose.offsetAndRotation(-8.2f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(21, 25).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(58, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.324f, 0.6f), PartPose.offsetAndRotation(-8.33f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(37, 25).addBox(-9.35f, -0.345f, -0.345f, 9.5f, 0.69f, 0.69f)
            .texOffs(44, 0).addBox(-9.2f, 0.2f, 0.05f, 9.2f, 6.6f, 0.02f), PartPose.offsetAndRotation(-8.5f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(25, 25).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.138f, 0.6f), PartPose.offsetAndRotation(-9.016f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(12, 17).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 25).addBox(-0.15f, -0.575f, -0.575f, 8.5f, 1.15f, 1.15f)
            .texOffs(18, 0).addBox(0.0f, 0.2f, 0.05f, 8.2f, 7.0f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(40, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(8.036f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(43, 29).addBox(-0.15f, -0.46f, -0.46f, 8.8f, 0.92f, 0.92f)
            .texOffs(39, 9).addBox(0.0f, 0.2f, 0.05f, 8.5f, 6.8f, 0.02f), PartPose.offsetAndRotation(8.2f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(29, 25).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(4, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.324f, 0.6f), PartPose.offsetAndRotation(8.33f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 29).addBox(-0.15f, -0.345f, -0.345f, 9.5f, 0.69f, 0.69f)
            .texOffs(0, 9).addBox(0.0f, 0.2f, 0.05f, 9.2f, 6.6f, 0.02f), PartPose.offsetAndRotation(8.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(33, 25).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(8, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.138f, 0.6f), PartPose.offsetAndRotation(9.016f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(21, 17).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_vampire_bat() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(34, 16).addBox(-7.35f, -0.475f, -0.475f, 7.5f, 0.95f, 0.95f)
            .texOffs(0, 0).addBox(-7.2f, 0.2f, 0.05f, 7.2f, 6.4f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(-7.056f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-7.15f, -0.38f, -0.38f, 7.3f, 0.76f, 0.76f)
            .texOffs(16, 0).addBox(-7.0f, 0.2f, 0.05f, 7.0f, 6.0f, 0.02f), PartPose.offsetAndRotation(-7.2f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(18, 16).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(4, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.58f, 0.6f), PartPose.offsetAndRotation(-6.86f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(18, 21).addBox(-7.65f, -0.285f, -0.285f, 7.8f, 0.57f, 0.57f)
            .texOffs(16, 8).addBox(-7.5f, 0.2f, 0.05f, 7.5f, 5.6f, 0.02f), PartPose.offsetAndRotation(-7.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(22, 16).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(50, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.208f, 0.6f), PartPose.offsetAndRotation(-7.35f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(36, 21).addBox(-0.15f, -0.475f, -0.475f, 7.5f, 0.95f, 0.95f)
            .texOffs(32, 0).addBox(0.0f, 0.2f, 0.05f, 7.2f, 6.4f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(8, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(7.056f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-0.15f, -0.38f, -0.38f, 7.3f, 0.76f, 0.76f)
            .texOffs(48, 0).addBox(0.0f, 0.2f, 0.05f, 7.0f, 6.0f, 0.02f), PartPose.offsetAndRotation(7.2f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(26, 16).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(12, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.58f, 0.6f), PartPose.offsetAndRotation(6.86f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(18, 24).addBox(-0.15f, -0.285f, -0.285f, 7.8f, 0.57f, 0.57f)
            .texOffs(33, 8).addBox(0.0f, 0.2f, 0.05f, 7.5f, 5.6f, 0.02f), PartPose.offsetAndRotation(7.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(30, 16).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(54, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.208f, 0.6f), PartPose.offsetAndRotation(7.35f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(9, 16).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_bird_pinions() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 46).addBox(-7.6f, -0.715f, -0.65f, 7.8f, 1.43f, 1.3f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(48, 11).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(-0.925f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(55, 11).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(-2.775f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(-4.625f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(7, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(-6.475f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(50, 35).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(-0.74f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(56, 35).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(-2.22f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(0, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(-3.7f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(6, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(-5.18f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(12, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(-6.66f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(40, 46).addBox(-6.7f, -0.572f, -0.52f, 6.9f, 1.144f, 1.04f), PartPose.offsetAndRotation(-7.4f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(-0.8125f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(6, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(-2.4375f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(12, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(-4.0625f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(18, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(-5.6875f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(0, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(-0.65f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(5, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(-1.95f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(10, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(-3.25f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(15, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(-4.55f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(20, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(-5.85f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(17, 50).addBox(-7.7f, -0.429f, -0.39f, 7.9f, 0.858f, 0.78f), PartPose.offsetAndRotation(-6.5f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 9.24f, 0.02f), PartPose.offsetAndRotation(-0.75f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(6, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 9.072f, 0.02f), PartPose.offsetAndRotation(-2.25f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.904f, 0.02f), PartPose.offsetAndRotation(-3.75f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.736f, 0.02f), PartPose.offsetAndRotation(-5.25f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.568f, 0.02f), PartPose.offsetAndRotation(-6.75f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(42, 20).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 5.082f, 0.02f), PartPose.offsetAndRotation(-0.75f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(48, 20).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.9896f, 0.02f), PartPose.offsetAndRotation(-2.25f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(26, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.8972f, 0.02f), PartPose.offsetAndRotation(-3.75f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(32, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.8048f, 0.02f), PartPose.offsetAndRotation(-5.25f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(38, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.7124f, 0.02f), PartPose.offsetAndRotation(-6.75f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(6, 28).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(20, 46).addBox(-0.2f, -0.715f, -0.65f, 7.8f, 1.43f, 1.3f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(14, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(0.925f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(21, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(2.775f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(28, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(4.625f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(35, 20).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 6.9f, 0.02f), PartPose.offsetAndRotation(6.475f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(18, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(0.74f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(24, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(2.22f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(30, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(3.7f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(36, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(5.18f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(42, 41).addBox(-0.999f, 0.0f, 0.0f, 1.998f, 3.795f, 0.02f), PartPose.offsetAndRotation(6.66f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 50).addBox(-0.2f, -0.572f, -0.52f, 6.9f, 1.144f, 1.04f), PartPose.offsetAndRotation(7.4f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(24, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(0.8125f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(30, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(2.4375f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(36, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(4.0625f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(42, 11).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 7.8f, 0.02f), PartPose.offsetAndRotation(5.6875f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(25, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(0.65f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(30, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(1.95f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(35, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(3.25f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(40, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(4.55f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(45, 35).addBox(-0.8775f, 0.0f, 0.0f, 1.755f, 4.29f, 0.02f), PartPose.offsetAndRotation(5.85f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(36, 50).addBox(-0.2f, -0.429f, -0.39f, 7.9f, 0.858f, 0.78f), PartPose.offsetAndRotation(6.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 9.24f, 0.02f), PartPose.offsetAndRotation(0.75f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 9.072f, 0.02f), PartPose.offsetAndRotation(2.25f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.904f, 0.02f), PartPose.offsetAndRotation(3.75f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.736f, 0.02f), PartPose.offsetAndRotation(5.25f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(54, 0).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 8.568f, 0.02f), PartPose.offsetAndRotation(6.75f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(54, 20).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 5.082f, 0.02f), PartPose.offsetAndRotation(0.75f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(0, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.9896f, 0.02f), PartPose.offsetAndRotation(2.25f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(44, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.8972f, 0.02f), PartPose.offsetAndRotation(3.75f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(50, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.8048f, 0.02f), PartPose.offsetAndRotation(5.25f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(56, 28).addBox(-1.0125f, 0.0f, 0.0f, 2.025f, 4.7124f, 0.02f), PartPose.offsetAndRotation(6.75f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(16, 28).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_bird_fan() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(40, 10).addBox(-1.5f, -0.7f, -0.3f, 3.0f, 1.4f, 2.2f), PartPose.offsetAndRotation(0.0f, 10.4f, 1.8f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("fan_0", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 6.72f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, -0.5934f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("fan_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 7.36f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, -0.2967f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("fan_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 8.0f), PartPose.offsetAndRotation(0.0f, -0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part0.addOrReplaceChild("fan_3", CubeListBuilder.create()
            .texOffs(43, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 7.36f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, 0.2967f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("fan_4", CubeListBuilder.create()
            .texOffs(20, 10).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 6.72f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, 0.5934f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition crest_bird_plumes() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("plume_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -7.6f, 0.0f, 2.3f, 7.6f, 0.02f), PartPose.offsetAndRotation(0.0f, -7.8f, -1.6f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("plume_1", CubeListBuilder.create()
            .texOffs(6, 0).addBox(-1.05f, -6.4f, 0.0f, 2.1f, 6.4f, 0.02f), PartPose.offsetAndRotation(-1.3f, -7.8f, -1.6f, -0.8029f, 0.0f, -0.2042f));
        PartDefinition part3 = part0.addOrReplaceChild("plume_2", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.05f, -6.4f, 0.0f, 2.1f, 6.4f, 0.02f), PartPose.offsetAndRotation(1.3f, -7.8f, -1.1f, -0.8029f, 0.0f, 0.2042f));
        PartDefinition part4 = part0.addOrReplaceChild("plume_3", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-0.95f, -5.2f, 0.0f, 1.9f, 5.2f, 0.02f), PartPose.offsetAndRotation(-2.4f, -7.8f, -1.1f, -1.0472f, 0.0f, -0.377f));
        PartDefinition part5 = part0.addOrReplaceChild("plume_4", CubeListBuilder.create()
            .texOffs(23, 0).addBox(-0.95f, -5.2f, 0.0f, 1.9f, 5.2f, 0.02f), PartPose.offsetAndRotation(2.4f, -7.8f, -0.6f, -1.0472f, 0.0f, 0.377f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition crest_snake_temple() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-0.9f, -8.35f, -3.2f, 1.8f, 0.45f, 1.5f)
            .texOffs(0, 10).addBox(-0.8f, -8.35f, -1.5f, 1.6f, 0.45f, 1.5f)
            .texOffs(8, 10).addBox(-0.7f, -8.35f, 0.2f, 1.4f, 0.45f, 1.5f)
            .texOffs(15, 10).addBox(-0.6f, -8.35f, 1.9f, 1.2f, 0.45f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("hood_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.6f, -4.4f, 0.0f, 3.6f, 8.2f, 0.02f), PartPose.offsetAndRotation(-3.6f, -3.4f, 1.6f, 0.0f, 0.4887f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("hood_l", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -4.4f, 0.0f, 3.6f, 8.2f, 0.02f), PartPose.offsetAndRotation(3.6f, -3.4f, 1.6f, 0.0f, -0.4887f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition mane_lion_layered() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.8f, -8.5f, 2.0f, 9.6f, 9.0f, 2.4f)
            .texOffs(25, 0).addBox(-4.2f, -8.9f, 3.4f, 8.4f, 9.8f, 1.6f)
            .texOffs(46, 0).addBox(-4.4f, -8.2f, 4.2f, 8.8f, 8.4f, 1.4f)
            .texOffs(68, 0).addBox(-3.6f, -7.5f, 5.4f, 7.2f, 7.0f, 1.1f)
            .texOffs(86, 0).addBox(-2.5f, -6.5f, 6.3f, 5.0f, 5.0f, 0.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("mane_0_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, -8.05f, -1.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("mane_0_0t", CubeListBuilder.create()
            .texOffs(50, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("mane_0_1", CubeListBuilder.create(), PartPose.offsetAndRotation(2.025f, -7.5074f, -1.0f, 0.0f, 0.0f, 0.5236f));
        PartDefinition part4 = part3.addOrReplaceChild("mane_0_1t", CubeListBuilder.create()
            .texOffs(59, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("mane_0_2", CubeListBuilder.create(), PartPose.offsetAndRotation(3.5074f, -6.025f, -1.0f, 0.0f, 0.0f, 1.0472f));
        PartDefinition part6 = part5.addOrReplaceChild("mane_0_2t", CubeListBuilder.create()
            .texOffs(68, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part7 = part0.addOrReplaceChild("mane_0_3", CubeListBuilder.create(), PartPose.offsetAndRotation(4.05f, -4.0f, -1.0f, 0.0f, 0.0f, 1.5708f));
        PartDefinition part8 = part7.addOrReplaceChild("mane_0_3t", CubeListBuilder.create()
            .texOffs(77, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part9 = part0.addOrReplaceChild("mane_0_4", CubeListBuilder.create(), PartPose.offsetAndRotation(3.5074f, -1.975f, -1.0f, 0.0f, 0.0f, 2.0944f));
        PartDefinition part10 = part9.addOrReplaceChild("mane_0_4t", CubeListBuilder.create()
            .texOffs(86, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part11 = part0.addOrReplaceChild("mane_0_5", CubeListBuilder.create(), PartPose.offsetAndRotation(2.025f, -0.4926f, -1.0f, 0.0f, 0.0f, 2.618f));
        PartDefinition part12 = part11.addOrReplaceChild("mane_0_5t", CubeListBuilder.create()
            .texOffs(95, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part13 = part0.addOrReplaceChild("mane_0_7", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.025f, -0.4926f, -1.0f, 0.0f, 0.0f, 3.6652f));
        PartDefinition part14 = part13.addOrReplaceChild("mane_0_7t", CubeListBuilder.create()
            .texOffs(104, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part15 = part0.addOrReplaceChild("mane_0_8", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.5074f, -1.975f, -1.0f, 0.0f, 0.0f, 4.1888f));
        PartDefinition part16 = part15.addOrReplaceChild("mane_0_8t", CubeListBuilder.create()
            .texOffs(113, 27).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part17 = part0.addOrReplaceChild("mane_0_9", CubeListBuilder.create(), PartPose.offsetAndRotation(-4.05f, -4.0f, -1.0f, 0.0f, 0.0f, 4.7124f));
        PartDefinition part18 = part17.addOrReplaceChild("mane_0_9t", CubeListBuilder.create()
            .texOffs(0, 33).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part19 = part0.addOrReplaceChild("mane_0_10", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.5074f, -6.025f, -1.0f, 0.0f, 0.0f, 5.236f));
        PartDefinition part20 = part19.addOrReplaceChild("mane_0_10t", CubeListBuilder.create()
            .texOffs(9, 33).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part21 = part0.addOrReplaceChild("mane_0_11", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.025f, -7.5074f, -1.0f, 0.0f, 0.0f, 5.7596f));
        PartDefinition part22 = part21.addOrReplaceChild("mane_0_11t", CubeListBuilder.create()
            .texOffs(18, 33).addBox(-1.45f, -3.2f, -0.5f, 2.9f, 3.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part23 = part0.addOrReplaceChild("mane_1_0", CubeListBuilder.create(), PartPose.offsetAndRotation(1.0612f, -7.9603f, 0.9f, 0.0f, 0.0f, 0.2618f));
        PartDefinition part24 = part23.addOrReplaceChild("mane_1_0t", CubeListBuilder.create()
            .texOffs(50, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part25 = part0.addOrReplaceChild("mane_1_1", CubeListBuilder.create(), PartPose.offsetAndRotation(2.8991f, -6.8991f, 0.9f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part26 = part25.addOrReplaceChild("mane_1_1t", CubeListBuilder.create()
            .texOffs(60, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part27 = part0.addOrReplaceChild("mane_1_2", CubeListBuilder.create(), PartPose.offsetAndRotation(3.9603f, -5.0612f, 0.9f, 0.0f, 0.0f, 1.309f));
        PartDefinition part28 = part27.addOrReplaceChild("mane_1_2t", CubeListBuilder.create()
            .texOffs(70, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part29 = part0.addOrReplaceChild("mane_1_3", CubeListBuilder.create(), PartPose.offsetAndRotation(3.9603f, -2.9388f, 0.9f, 0.0f, 0.0f, 1.8326f));
        PartDefinition part30 = part29.addOrReplaceChild("mane_1_3t", CubeListBuilder.create()
            .texOffs(80, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part31 = part0.addOrReplaceChild("mane_1_4", CubeListBuilder.create(), PartPose.offsetAndRotation(2.8991f, -1.1009f, 0.9f, 0.0f, 0.0f, 2.3562f));
        PartDefinition part32 = part31.addOrReplaceChild("mane_1_4t", CubeListBuilder.create()
            .texOffs(90, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part33 = part0.addOrReplaceChild("mane_1_5", CubeListBuilder.create(), PartPose.offsetAndRotation(1.0612f, -0.0397f, 0.9f, 0.0f, 0.0f, 2.8798f));
        PartDefinition part34 = part33.addOrReplaceChild("mane_1_5t", CubeListBuilder.create()
            .texOffs(100, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part35 = part0.addOrReplaceChild("mane_1_6", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.0612f, -0.0397f, 0.9f, 0.0f, 0.0f, 3.4034f));
        PartDefinition part36 = part35.addOrReplaceChild("mane_1_6t", CubeListBuilder.create()
            .texOffs(110, 20).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part37 = part0.addOrReplaceChild("mane_1_7", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.8991f, -1.1009f, 0.9f, 0.0f, 0.0f, 3.927f));
        PartDefinition part38 = part37.addOrReplaceChild("mane_1_7t", CubeListBuilder.create()
            .texOffs(0, 27).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part39 = part0.addOrReplaceChild("mane_1_8", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.9603f, -2.9388f, 0.9f, 0.0f, 0.0f, 4.4506f));
        PartDefinition part40 = part39.addOrReplaceChild("mane_1_8t", CubeListBuilder.create()
            .texOffs(10, 27).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part41 = part0.addOrReplaceChild("mane_1_9", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.9603f, -5.0612f, 0.9f, 0.0f, 0.0f, 4.9742f));
        PartDefinition part42 = part41.addOrReplaceChild("mane_1_9t", CubeListBuilder.create()
            .texOffs(20, 27).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part43 = part0.addOrReplaceChild("mane_1_10", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.8991f, -6.8991f, 0.9f, 0.0f, 0.0f, 5.4978f));
        PartDefinition part44 = part43.addOrReplaceChild("mane_1_10t", CubeListBuilder.create()
            .texOffs(30, 27).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part45 = part0.addOrReplaceChild("mane_1_11", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.0612f, -7.9603f, 0.9f, 0.0f, 0.0f, 6.0214f));
        PartDefinition part46 = part45.addOrReplaceChild("mane_1_11t", CubeListBuilder.create()
            .texOffs(40, 27).addBox(-1.6f, -3.7f, -0.5f, 3.2f, 3.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.6283f, 0.0f, 0.0f));
        PartDefinition part47 = part0.addOrReplaceChild("tuft_0_0", CubeListBuilder.create()
            .texOffs(99, 0).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-2.3f, -0.4f, 5.4451f, 0.0258f, -0.281f, 0.0883f));
        PartDefinition part48 = part47.addOrReplaceChild("tuft_0_0t", CubeListBuilder.create()
            .texOffs(27, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part49 = part0.addOrReplaceChild("tuft_0_1", CubeListBuilder.create()
            .texOffs(109, 0).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, 5.859f, 0.0258f, 0.0f, -0.0f));
        PartDefinition part50 = part49.addOrReplaceChild("tuft_0_1t", CubeListBuilder.create()
            .texOffs(34, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part51 = part0.addOrReplaceChild("tuft_0_2", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(2.3f, -0.4f, 5.4451f, 0.0258f, 0.281f, -0.0883f));
        PartDefinition part52 = part51.addOrReplaceChild("tuft_0_2t", CubeListBuilder.create()
            .texOffs(41, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part53 = part0.addOrReplaceChild("tuft_1_0", CubeListBuilder.create()
            .texOffs(10, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-3.45f, -2.4f, 6.0418f, 0.141f, -0.4215f, 0.1325f));
        PartDefinition part54 = part53.addOrReplaceChild("tuft_1_0t", CubeListBuilder.create()
            .texOffs(48, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part55 = part0.addOrReplaceChild("tuft_1_1", CubeListBuilder.create()
            .texOffs(20, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-1.15f, -2.4f, 6.6983f, 0.141f, -0.1405f, 0.0442f));
        PartDefinition part56 = part55.addOrReplaceChild("tuft_1_1t", CubeListBuilder.create()
            .texOffs(55, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part57 = part0.addOrReplaceChild("tuft_1_2", CubeListBuilder.create()
            .texOffs(30, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(1.15f, -2.4f, 6.6983f, 0.141f, 0.1405f, -0.0442f));
        PartDefinition part58 = part57.addOrReplaceChild("tuft_1_2t", CubeListBuilder.create()
            .texOffs(62, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part59 = part0.addOrReplaceChild("tuft_1_3", CubeListBuilder.create()
            .texOffs(40, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(3.45f, -2.4f, 6.0418f, 0.141f, 0.4215f, -0.1325f));
        PartDefinition part60 = part59.addOrReplaceChild("tuft_1_3t", CubeListBuilder.create()
            .texOffs(69, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part61 = part0.addOrReplaceChild("tuft_2_0", CubeListBuilder.create()
            .texOffs(50, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-4.6f, -4.4f, 5.8075f, 0.2562f, -0.562f, 0.1766f));
        PartDefinition part62 = part61.addOrReplaceChild("tuft_2_0t", CubeListBuilder.create()
            .texOffs(76, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part63 = part0.addOrReplaceChild("tuft_2_1", CubeListBuilder.create()
            .texOffs(60, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-2.3f, -4.4f, 6.81f, 0.2562f, -0.281f, 0.0883f));
        PartDefinition part64 = part63.addOrReplaceChild("tuft_2_1t", CubeListBuilder.create()
            .texOffs(83, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part65 = part0.addOrReplaceChild("tuft_2_2", CubeListBuilder.create()
            .texOffs(70, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(0.0f, -4.4f, 7.0912f, 0.2562f, 0.0f, -0.0f));
        PartDefinition part66 = part65.addOrReplaceChild("tuft_2_2t", CubeListBuilder.create()
            .texOffs(90, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part67 = part0.addOrReplaceChild("tuft_2_3", CubeListBuilder.create()
            .texOffs(80, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(2.3f, -4.4f, 6.81f, 0.2562f, 0.281f, -0.0883f));
        PartDefinition part68 = part67.addOrReplaceChild("tuft_2_3t", CubeListBuilder.create()
            .texOffs(97, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part69 = part0.addOrReplaceChild("tuft_2_4", CubeListBuilder.create()
            .texOffs(90, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(4.6f, -4.4f, 5.8075f, 0.2562f, 0.562f, -0.1766f));
        PartDefinition part70 = part69.addOrReplaceChild("tuft_2_4t", CubeListBuilder.create()
            .texOffs(104, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part71 = part0.addOrReplaceChild("tuft_3_0", CubeListBuilder.create()
            .texOffs(100, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-3.45f, -6.4f, 6.2674f, 0.3714f, -0.4215f, 0.1325f));
        PartDefinition part72 = part71.addOrReplaceChild("tuft_3_0t", CubeListBuilder.create()
            .texOffs(111, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part73 = part0.addOrReplaceChild("tuft_3_1", CubeListBuilder.create()
            .texOffs(110, 13).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-1.15f, -6.4f, 6.8869f, 0.3714f, -0.1405f, 0.0442f));
        PartDefinition part74 = part73.addOrReplaceChild("tuft_3_1t", CubeListBuilder.create()
            .texOffs(118, 33).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part75 = part0.addOrReplaceChild("tuft_3_2", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(1.15f, -6.4f, 6.8869f, 0.3714f, 0.1405f, -0.0442f));
        PartDefinition part76 = part75.addOrReplaceChild("tuft_3_2t", CubeListBuilder.create()
            .texOffs(0, 39).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part77 = part0.addOrReplaceChild("tuft_3_3", CubeListBuilder.create()
            .texOffs(10, 20).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(3.45f, -6.4f, 6.2674f, 0.3714f, 0.4215f, -0.1325f));
        PartDefinition part78 = part77.addOrReplaceChild("tuft_3_3t", CubeListBuilder.create()
            .texOffs(7, 39).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part79 = part0.addOrReplaceChild("tuft_4_0", CubeListBuilder.create()
            .texOffs(20, 20).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(-2.3f, -8.4f, 5.9683f, 0.4866f, -0.281f, 0.0883f));
        PartDefinition part80 = part79.addOrReplaceChild("tuft_4_0t", CubeListBuilder.create()
            .texOffs(14, 39).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part81 = part0.addOrReplaceChild("tuft_4_1", CubeListBuilder.create()
            .texOffs(30, 20).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(0.0f, -8.4f, 6.3195f, 0.4866f, 0.0f, -0.0f));
        PartDefinition part82 = part81.addOrReplaceChild("tuft_4_1t", CubeListBuilder.create()
            .texOffs(21, 39).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part83 = part0.addOrReplaceChild("tuft_4_2", CubeListBuilder.create()
            .texOffs(40, 20).addBox(-1.35f, -0.3f, -0.9f, 2.7f, 3.5f, 1.7f), PartPose.offsetAndRotation(2.3f, -8.4f, 5.9683f, 0.4866f, 0.281f, -0.0883f));
        PartDefinition part84 = part83.addOrReplaceChild("tuft_4_2t", CubeListBuilder.create()
            .texOffs(28, 39).addBox(-0.85f, 0.0f, -0.6f, 1.7f, 1.7f, 1.0f), PartPose.offsetAndRotation(0.0f, 2.9f, -0.25f, -0.2443f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
    public static LayerDefinition face_goblin_fangs_nose() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.8f, -3.2f, -5.0f, 1.6f, 1.2f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_vampire_fangs() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.325f, -1.6f, -4.35f, 0.45f, 1.0f, 0.4f)
            .texOffs(3, 0).addBox(0.875f, -1.6f, -4.35f, 0.45f, 1.0f, 0.4f)
            .texOffs(6, 0).addBox(-1.4f, -1.72f, -4.16f, 2.8f, 0.3f, 0.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_orc_boar_snout() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8f, -2.15f, -5.7f, 3.6f, 2.1f, 1.6f)
            .texOffs(12, 0).addBox(-2.0f, -2.3f, -6.0f, 4.0f, 2.4f, 0.5f)
            .texOffs(22, 0).addBox(-1.35f, -1.65f, -6.05f, 0.8f, 1.0f, 0.06f)
            .texOffs(25, 0).addBox(0.55f, -1.65f, -6.05f, 0.8f, 1.0f, 0.06f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_orc_tusks() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.75f, -1.9f, -5.3f, 0.7f, 1.7f, 0.7f)
            .texOffs(4, 0).addBox(2.05f, -1.9f, -5.3f, 0.7f, 1.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_goblin_fangs() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.475f, -2.5f, -4.35f, 0.55f, 1.0f, 0.4f)
            .texOffs(3, 0).addBox(0.925f, -2.5f, -4.35f, 0.55f, 1.0f, 0.4f)
            .texOffs(6, 0).addBox(-1.5f, -1.62f, -4.16f, 3.0f, 0.3f, 0.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition shoulders_giant_wraps() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.8f, 0.0f, -2.8f, 5.6f, 2.6f, 5.6f)
            .texOffs(24, 0).addBox(1.2f, 0.0f, -2.8f, 5.6f, 2.6f, 5.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition limbs_merfolk_fin_ridges() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.3f, 3.0f, 1.8f, 0.6f, 2.1f, 2.3f)
            .texOffs(7, 0).addBox(-0.3f, 4.5f, 1.8f, 0.6f, 2.1f, 1.9f)
            .texOffs(13, 0).addBox(-0.3f, 6.0f, 1.8f, 0.6f, 2.1f, 1.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition halo_saint_radiance() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ring_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(0.0f, -11.0f, 5.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = root.addOrReplaceChild("ring_1", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(3.53553f, -11.0f, 3.53553f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = root.addOrReplaceChild("ring_2", CubeListBuilder.create()
            .texOffs(0, 3).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(5.0f, -11.0f, 0f, 0.0f, 1.5708f, 0.0f));
        PartDefinition part3 = root.addOrReplaceChild("ring_3", CubeListBuilder.create()
            .texOffs(11, 3).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(3.53553f, -11.0f, -3.53553f, 0.0f, 2.35619f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ring_4", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(0f, -11.0f, -5.0f, 0.0f, 3.14159f, 0.0f));
        PartDefinition part5 = root.addOrReplaceChild("ring_5", CubeListBuilder.create()
            .texOffs(11, 6).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(-3.53553f, -11.0f, -3.53553f, 0.0f, 3.92699f, 0.0f));
        PartDefinition part6 = root.addOrReplaceChild("ring_6", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(-5.0f, -11.0f, -0f, 0.0f, 4.71239f, 0.0f));
        PartDefinition part7 = root.addOrReplaceChild("ring_7", CubeListBuilder.create()
            .texOffs(11, 9).addBox(-2.05f, -0.28f, -0.35f, 4.1f, 0.56f, 0.7f), PartPose.offsetAndRotation(-3.53553f, -11.0f, 3.53553f, 0.0f, 5.49779f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    /** Four real silhouettes in addition to the established braided mesh. */
    public static LayerDefinition dwarfBeard(int style) {
        MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
        // Start the front beard below the native MCA eye row; narrow sideburns frame
        // cheeks without covering eyes. Longer meshes remain distinct below the chin.
        CubeListBuilder b=CubeListBuilder.create()
                .texOffs(0,0).addBox(-4f,-2.2f,-3.9f,.65f,2.15f,1.2f)
                .texOffs(0,0).addBox(3.35f,-2.2f,-3.9f,.65f,2.15f,1.2f)
                .texOffs(0,0).addBox(-3.7f,-.8f,-4.3f,7.4f,.9f,1.4f)
                .texOffs(0,10).addBox(-3.7f,.1f,-4.8f,7.4f,1.5f,1.8f);
        if(style==0){ // split chunky braided strands
            for(int side:new int[]{-1,1})for(int j=0;j<4;j++){
                float x=side*(1.5f+j*.2f);
                b.texOffs(0,16).addBox(x-.9f,1.25f+j*1.55f,-4.65f,1.8f,1.6f,1.72f);
                b.texOffs(12,16).addBox(x-.52f,1.75f+j*1.55f,-4.95f,1.04f,.8f,.45f);
            }
        }else if(style==1){ // angular taper, divided points
            b.texOffs(0,20).addBox(-3.1f,1.3f,-4.6f,6.2f,2.8f,1.7f);
            b.texOffs(16,20).addBox(-2.75f,4.1f,-4.4f,2.05f,3.1f,1.6f);
            b.texOffs(16,20).addBox(.7f,4.1f,-4.4f,2.05f,3.1f,1.6f);
            b.texOffs(16,20).addBox(-2.3f,7.2f,-4.3f,1.2f,1.3f,1.4f);
            b.texOffs(16,20).addBox(1.1f,7.2f,-4.3f,1.2f,1.3f,1.4f);
        }else if(style==2){ // broad beard across chest, stepped wide sides
            b.texOffs(0,27).addBox(-4.25f,1f,-4.5f,8.5f,2.6f,2.0f)
             .texOffs(0,27).addBox(-3.8f,3.5f,-4.3f,7.6f,2.9f,1.85f)
             .texOffs(0,27).addBox(-2.9f,6.25f,-4.1f,5.8f,1.8f,1.6f);
        }else { // regal three long interwoven braids
            for(int k=-1;k<=1;k++)for(int j=0;j<(k==0?6:4);j++){
                float x=k*(2.15f+j*.07f)+(j%2==0?.14f:-.14f);
                b.texOffs(32,10).addBox(x-.8f,1.1f+j*1.3f,-4.65f,1.6f,1.45f,1.6f);
                b.texOffs(40,10).addBox(x-.5f,1.6f+j*1.3f,-4.94f,1f,.65f,.35f);
            }
        }
        root.addOrReplaceChild("main",b,PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64);
    }
    public static LayerDefinition beard_dwarf_braided() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-4.15f, -2.5f, -4.45f, 8.3f, 2.9f, 1.1f)
            .texOffs(0, 0).addBox(-4.35f, -4.6f, -3.9f, 0.9f, 3.2f, 2.6f)
            .texOffs(8, 0).addBox(3.45f, -4.6f, -3.9f, 0.9f, 3.2f, 2.6f)
            .texOffs(0, 7).addBox(-3.1f, 0.2f, -4.6f, 6.2f, 1.7f, 1.3f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("stache_r", CubeListBuilder.create()
            .texOffs(22, 19).addBox(-3.6f, -0.5f, -0.35f, 3.6f, 1.15f, 0.8f), PartPose.offsetAndRotation(-0.15f, -2.35f, -4.55f, 0.0f, 0.0f, -0.384f));
        PartDefinition part2 = part1.addOrReplaceChild("stache_r_1", CubeListBuilder.create()
            .texOffs(42, 19).addBox(-1.9f, -0.4f, -0.3f, 1.9f, 0.8f, 0.65f), PartPose.offsetAndRotation(-3.4f, 0.1f, 0.0f, 0.0f, 0.0f, -0.733f));
        PartDefinition part3 = part0.addOrReplaceChild("stache_l", CubeListBuilder.create()
            .texOffs(32, 19).addBox(0.0f, -0.5f, -0.35f, 3.6f, 1.15f, 0.8f), PartPose.offsetAndRotation(0.15f, -2.35f, -4.55f, 0.0f, 0.0f, 0.384f));
        PartDefinition part4 = part3.addOrReplaceChild("stache_l_1", CubeListBuilder.create()
            .texOffs(49, 19).addBox(0.0f, -0.4f, -0.3f, 1.9f, 0.8f, 0.65f), PartPose.offsetAndRotation(3.4f, 0.1f, 0.0f, 0.0f, 0.0f, 0.733f));
        PartDefinition part5 = part0.addOrReplaceChild("beard_0_0", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-1.05f, 0.0f, -0.882f, 2.1f, 1.35f, 1.764f), PartPose.offsetAndRotation(0.0f, 1.6f, -4.2f, -0.0873f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("beard_0_0k", CubeListBuilder.create()
            .texOffs(45, 0).addBox(-0.756f, -0.756f, -0.966f, 1.512f, 1.512f, 1.932f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part7 = part5.addOrReplaceChild("beard_0_1", CubeListBuilder.create()
            .texOffs(16, 7).addBox(-0.9555f, 0.0f, -0.8026f, 1.911f, 1.35f, 1.6052f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part8 = part7.addOrReplaceChild("beard_0_1k", CubeListBuilder.create()
            .texOffs(53, 0).addBox(-0.688f, -0.688f, -0.8791f, 1.3759f, 1.3759f, 1.7581f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part9 = part7.addOrReplaceChild("beard_0_2", CubeListBuilder.create()
            .texOffs(25, 7).addBox(-0.861f, 0.0f, -0.7232f, 1.722f, 1.35f, 1.4465f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part10 = part9.addOrReplaceChild("beard_0_2k", CubeListBuilder.create()
            .texOffs(57, 7).addBox(-0.6199f, -0.6199f, -0.7921f, 1.2398f, 1.2398f, 1.5842f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part11 = part9.addOrReplaceChild("beard_0_3", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-0.7665f, 0.0f, -0.6439f, 1.533f, 1.35f, 1.2877f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part12 = part11.addOrReplaceChild("beard_0_3k", CubeListBuilder.create()
            .texOffs(7, 11).addBox(-0.5519f, -0.5519f, -0.7052f, 1.1038f, 1.1038f, 1.4104f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part13 = part11.addOrReplaceChild("beard_0_4", CubeListBuilder.create()
            .texOffs(21, 15).addBox(-0.672f, 0.0f, -0.5645f, 1.344f, 1.35f, 1.129f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part14 = part13.addOrReplaceChild("beard_0_4k", CubeListBuilder.create()
            .texOffs(27, 15).addBox(-0.4838f, -0.4838f, -0.6182f, 0.9677f, 0.9677f, 1.2365f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part15 = part13.addOrReplaceChild("beard_0_bead", CubeListBuilder.create()
            .texOffs(33, 7).addBox(-0.882f, 0.0f, -0.798f, 1.764f, 0.8f, 1.596f)
            .texOffs(33, 15).addBox(-0.588f, 0.8f, -0.525f, 1.176f, 1.3f, 1.05f), PartPose.offsetAndRotation(0.0f, 1.45f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part16 = part0.addOrReplaceChild("beard_1_0", CubeListBuilder.create()
            .texOffs(41, 7).addBox(-0.85f, 0.0f, -0.714f, 1.7f, 1.35f, 1.428f), PartPose.offsetAndRotation(2.35f, 1.6f, -4.2f, -0.0873f, 0.0f, -0.0902f));
        PartDefinition part17 = part16.addOrReplaceChild("beard_1_0k", CubeListBuilder.create()
            .texOffs(14, 11).addBox(-0.612f, -0.612f, -0.782f, 1.224f, 1.224f, 1.564f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part18 = part16.addOrReplaceChild("beard_1_1", CubeListBuilder.create()
            .texOffs(21, 11).addBox(-0.7735f, 0.0f, -0.6497f, 1.547f, 1.35f, 1.2995f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part19 = part18.addOrReplaceChild("beard_1_1k", CubeListBuilder.create()
            .texOffs(28, 11).addBox(-0.5569f, -0.5569f, -0.7116f, 1.1138f, 1.1138f, 1.4232f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part20 = part18.addOrReplaceChild("beard_1_2", CubeListBuilder.create()
            .texOffs(35, 11).addBox(-0.697f, 0.0f, -0.5855f, 1.394f, 1.35f, 1.171f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part21 = part20.addOrReplaceChild("beard_1_2k", CubeListBuilder.create()
            .texOffs(39, 15).addBox(-0.5018f, -0.5018f, -0.6412f, 1.0037f, 1.0037f, 1.2825f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part22 = part20.addOrReplaceChild("beard_1_3", CubeListBuilder.create()
            .texOffs(45, 15).addBox(-0.6205f, 0.0f, -0.5212f, 1.241f, 1.35f, 1.0424f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part23 = part22.addOrReplaceChild("beard_1_3k", CubeListBuilder.create()
            .texOffs(51, 15).addBox(-0.4468f, -0.4468f, -0.5709f, 0.8935f, 0.8935f, 1.1417f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part24 = part22.addOrReplaceChild("beard_1_bead", CubeListBuilder.create()
            .texOffs(42, 11).addBox(-0.714f, 0.0f, -0.646f, 1.428f, 0.8f, 1.292f)
            .texOffs(12, 19).addBox(-0.476f, 0.8f, -0.425f, 0.952f, 1.3f, 0.85f), PartPose.offsetAndRotation(0.0f, 1.45f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part25 = part0.addOrReplaceChild("beard_2_0", CubeListBuilder.create()
            .texOffs(49, 7).addBox(-0.85f, 0.0f, -0.714f, 1.7f, 1.35f, 1.428f), PartPose.offsetAndRotation(-2.35f, 1.6f, -4.2f, -0.0873f, 0.0f, 0.0902f));
        PartDefinition part26 = part25.addOrReplaceChild("beard_2_0k", CubeListBuilder.create()
            .texOffs(49, 11).addBox(-0.612f, -0.612f, -0.782f, 1.224f, 1.224f, 1.564f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part27 = part25.addOrReplaceChild("beard_2_1", CubeListBuilder.create()
            .texOffs(56, 11).addBox(-0.7735f, 0.0f, -0.6497f, 1.547f, 1.35f, 1.2995f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part28 = part27.addOrReplaceChild("beard_2_1k", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.5569f, -0.5569f, -0.7116f, 1.1138f, 1.1138f, 1.4232f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part29 = part27.addOrReplaceChild("beard_2_2", CubeListBuilder.create()
            .texOffs(7, 15).addBox(-0.697f, 0.0f, -0.5855f, 1.394f, 1.35f, 1.171f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part30 = part29.addOrReplaceChild("beard_2_2k", CubeListBuilder.create()
            .texOffs(57, 15).addBox(-0.5018f, -0.5018f, -0.6412f, 1.0037f, 1.0037f, 1.2825f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part31 = part29.addOrReplaceChild("beard_2_3", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-0.6205f, 0.0f, -0.5212f, 1.241f, 1.35f, 1.0424f), PartPose.offsetAndRotation(0.0f, 1.55f, 0.0f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part32 = part31.addOrReplaceChild("beard_2_3k", CubeListBuilder.create()
            .texOffs(6, 19).addBox(-0.4468f, -0.4468f, -0.5709f, 0.8935f, 0.8935f, 1.1417f), PartPose.offsetAndRotation(0.0f, 0.75f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part33 = part31.addOrReplaceChild("beard_2_bead", CubeListBuilder.create()
            .texOffs(14, 15).addBox(-0.714f, 0.0f, -0.646f, 1.428f, 0.8f, 1.292f)
            .texOffs(17, 19).addBox(-0.476f, 0.8f, -0.425f, 0.952f, 1.3f, 0.85f), PartPose.offsetAndRotation(0.0f, 1.45f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition aura_wight_wisps() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wisp_-1_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.65f, -1.0f, -0.65f, 1.3f, 2.4f, 1.3f)
            .texOffs(28, 0).addBox(-0.35f, -2.0f, -0.35f, 0.7f, 1.0f, 0.7f), PartPose.offsetAndRotation(-5.0f, 3.0f, 2.7f, 0.0f, 0.0f, -0.34907f));
        PartDefinition part1 = root.addOrReplaceChild("wisp_-1_1", CubeListBuilder.create()
            .texOffs(7, 0).addBox(-0.65f, -1.0f, -0.65f, 1.3f, 2.4f, 1.3f)
            .texOffs(28, 3).addBox(-0.35f, -2.0f, -0.35f, 0.7f, 1.0f, 0.7f), PartPose.offsetAndRotation(-6.7f, 7.0f, 2.7f, 0.0f, 0.0f, -0.34907f));
        PartDefinition part2 = root.addOrReplaceChild("wisp_1_0", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-0.65f, -1.0f, -0.65f, 1.3f, 2.4f, 1.3f)
            .texOffs(0, 5).addBox(-0.35f, -2.0f, -0.35f, 0.7f, 1.0f, 0.7f), PartPose.offsetAndRotation(5.0f, 3.0f, 2.7f, 0.0f, 0.0f, 0.34907f));
        PartDefinition part3 = root.addOrReplaceChild("wisp_1_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-0.65f, -1.0f, -0.65f, 1.3f, 2.4f, 1.3f)
            .texOffs(4, 5).addBox(-0.35f, -2.0f, -0.35f, 0.7f, 1.0f, 0.7f), PartPose.offsetAndRotation(6.7f, 7.0f, 2.7f, 0.0f, 0.0f, 0.34907f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition mantle_wight_ornamental() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -0.4f, -2.7f, 9.0f, 1.2f, 5.4f)
            .texOffs(30, 0).addBox(-4.1f, 1.0f, 2.35f, 1.7f, 5.0f, 0.65f)
            .texOffs(42, 0).addBox(-2f, 1.0f, 2.35f, 1.7f, 3.8f, 0.65f)
            .texOffs(36, 0).addBox(0.1f, 1.0f, 2.35f, 1.7f, 5.0f, 0.65f)
            .texOffs(48, 0).addBox(2.2f, 1.0f, 2.35f, 1.7f, 3.8f, 0.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition hair_slime_layered() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(38, 14).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 10.0f, 1.8f)
            .texOffs(0, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(38, 0).addBox(-5.65f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(19, 0).addBox(4.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(46, 0).addBox(4.35f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(54, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(54, 10).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(54, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(43, 27).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(37, 27).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition hair_spiky_crown() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(19, 13).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 6.4f, 1.8f)
            .texOffs(37, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(0, 13).addBox(4.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(56, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(34, 23).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(56, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(40, 25).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(28, 23).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = root.addOrReplaceChild("spike0", CubeListBuilder.create()
            .texOffs(41, 13).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(-3.0f, -8.0f, -2.0f, -0.20944f, 0.0f, -0.43633f));
        PartDefinition part2 = root.addOrReplaceChild("spike1", CubeListBuilder.create()
            .texOffs(50, 13).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(0.0f, -8.0f, -2.0f, -0.20944f, 0.0f, 0.13963f));
        PartDefinition part3 = root.addOrReplaceChild("spike2", CubeListBuilder.create()
            .texOffs(41, 19).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(2.0f, -8.0f, -1.0f, -0.20944f, 0.0f, 0.41888f));
        PartDefinition part4 = root.addOrReplaceChild("spike3", CubeListBuilder.create()
            .texOffs(50, 19).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(-1.0f, -8.0f, 2.0f, -0.20944f, 0.0f, 0.22689f));
        PartDefinition part5 = root.addOrReplaceChild("spike4", CubeListBuilder.create()
            .texOffs(19, 23).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(2.0f, -8.0f, 2.0f, -0.20944f, 0.0f, 0.45379f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_layered_medium() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(19, 13).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 6.4f, 1.8f)
            .texOffs(37, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(0, 13).addBox(4.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(56, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(41, 13).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(56, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(47, 13).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(56, 10).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_long_straight() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(38, 14).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 10.0f, 1.8f)
            .texOffs(0, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(38, 0).addBox(-5.65f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(19, 0).addBox(4.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(46, 0).addBox(4.35f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(54, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(54, 10).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(54, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(43, 27).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(37, 27).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_spiky_wild() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(19, 13).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 6.4f, 1.8f)
            .texOffs(37, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(0, 13).addBox(4.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(56, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(34, 23).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(56, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(40, 25).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(28, 23).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = root.addOrReplaceChild("spike0", CubeListBuilder.create()
            .texOffs(41, 13).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(-3.0f, -8.0f, -2.0f, -0.20944f, 0.0f, -0.43633f));
        PartDefinition part2 = root.addOrReplaceChild("spike1", CubeListBuilder.create()
            .texOffs(50, 13).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(0.0f, -8.0f, -2.0f, -0.20944f, 0.0f, 0.13963f));
        PartDefinition part3 = root.addOrReplaceChild("spike2", CubeListBuilder.create()
            .texOffs(41, 19).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(2.0f, -8.0f, -1.0f, -0.20944f, 0.0f, 0.41888f));
        PartDefinition part4 = root.addOrReplaceChild("spike3", CubeListBuilder.create()
            .texOffs(50, 19).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(-1.0f, -8.0f, 2.0f, -0.20944f, 0.0f, 0.22689f));
        PartDefinition part5 = root.addOrReplaceChild("spike4", CubeListBuilder.create()
            .texOffs(19, 23).addBox(-1.0f, -2.6f, -1.0f, 2.0f, 2.8f, 2.0f), PartPose.offsetAndRotation(2.0f, -8.0f, 2.0f, -0.20944f, 0.0f, 0.45379f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_short_cropped() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(19, 13).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 4.0f, 1.8f)
            .texOffs(37, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(0, 13).addBox(4.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(56, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(41, 13).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(56, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(47, 13).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(56, 10).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_ponytail_high() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(32, 13).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 6.4f, 1.8f)
            .texOffs(37, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(0, 13).addBox(4.08f, -6.5f, -3.9f, 1.0f, 3.8f, 7.9f)
            .texOffs(56, 0).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(32, 23).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(56, 5).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(38, 23).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(54, 19).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = root.addOrReplaceChild("pony", CubeListBuilder.create()
            .texOffs(19, 13).addBox(-1.7f, 0.0f, 0.0f, 3.4f, 8.0f, 2.5f), PartPose.offsetAndRotation(0.0f, -7.0f, 4.4f, -0.34907f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("pony_tip", CubeListBuilder.create()
            .texOffs(54, 13).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 3.0f, 1.8f), PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, 0.2618f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition anime_twin_braids() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-4.5f, -8.55f, -4.5f, 9.0f, 2.4f, 9.0f)
            .texOffs(38, 14).addBox(-4.35f, -6.5f, 3.5f, 8.7f, 10.0f, 1.8f)
            .texOffs(0, 0).addBox(-5.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(38, 0).addBox(-5.65f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(19, 0).addBox(4.08f, -6.5f, -3.9f, 1.0f, 6.1f, 7.9f)
            .texOffs(46, 0).addBox(4.35f, -6.0f, -4.25f, 1.3f, 10.0f, 2.1f)
            .texOffs(8, 28).addBox(-4.45f, -7.3f, -4.65f, 2.1f, 2.9f, 0.7f)
            .texOffs(27, 28).addBox(-2.35f, -7.3f, -4.65f, 1.8f, 1.8f, 0.7f)
            .texOffs(15, 28).addBox(-0.55f, -7.3f, -4.65f, 1.7f, 2.5f, 0.7f)
            .texOffs(27, 32).addBox(1.15f, -7.3f, -4.65f, 1.6f, 1.6f, 0.7f)
            .texOffs(21, 28).addBox(2.75f, -7.3f, -4.65f, 1.7f, 2.7f, 0.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = root.addOrReplaceChild("braid_-1_0", CubeListBuilder.create()
            .texOffs(54, 0).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(-4.5f, -4.0f, 2.0f, 0.0f, 0.0f, -0.12217f));
        PartDefinition part2 = part1.addOrReplaceChild("braid_-1_1", CubeListBuilder.create()
            .texOffs(54, 6).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(0.0f, 3.0f, 0.0f, 0.0f, 0.0f, 0.08727f));
        PartDefinition part3 = part2.addOrReplaceChild("braid_-1_2", CubeListBuilder.create()
            .texOffs(37, 27).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(0.0f, 3.0f, 0.0f, 0.0f, 0.0f, 0.08727f));
        PartDefinition part4 = root.addOrReplaceChild("braid_1_0", CubeListBuilder.create()
            .texOffs(45, 27).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(4.5f, -4.0f, 2.0f, 0.0f, 0.0f, 0.12217f));
        PartDefinition part5 = part4.addOrReplaceChild("braid_1_1", CubeListBuilder.create()
            .texOffs(53, 27).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(0.0f, 3.0f, 0.0f, 0.0f, 0.0f, -0.08727f));
        PartDefinition part6 = part5.addOrReplaceChild("braid_1_2", CubeListBuilder.create()
            .texOffs(0, 28).addBox(-0.9f, 0.0f, -0.8f, 1.8f, 3.0f, 1.6f), PartPose.offsetAndRotation(0.0f, 3.0f, 0.0f, 0.0f, 0.0f, -0.08727f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition slime_hair_gel_tips() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-5.65f, 4.0f, -4.25f, 1.3f, 1.8f, 2.1f)
            .texOffs(8, 0).addBox(4.35f, 4.0f, -4.25f, 1.3f, 1.8f, 2.1f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition slime_blob_core() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.0f, 18.0f, -3.0f, 6.0f, 4.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition slime_blob_outer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-5.0f, 18.0f, -5.0f, 10.0f, 6.0f, 10.0f)
            .texOffs(0, 17).addBox(-4.0f, 16.0f, -4.0f, 8.0f, 2.0f, 8.0f)
            .texOffs(41, 0).addBox(-3.2f, 15.94f, -3.2f, 2.6f, 0.06f, 1.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_wolf_bushy_tip() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.6f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.6f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 3.25f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.3f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.014f, -1.014f, -0.05f, 2.028f, 2.028f, 3.32f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted_tip() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 3.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.2f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 3.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared_tip() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.8f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.55f, -1.55f, 0.0f, 3.1f, 3.1f, 3.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.209f, -1.209f, -0.05f, 2.418f, 2.418f, 3.72f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_tiger_stripes() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.9f, -2.8f, -4.04f, 1.1f, 0.35f, 0.04f)
            .texOffs(4, 0).addBox(-3.9f, -2f, -4.04f, 1.1f, 0.35f, 0.04f)
            .texOffs(8, 0).addBox(2.8f, -2.8f, -4.04f, 1.1f, 0.35f, 0.04f)
            .texOffs(12, 0).addBox(2.8f, -2f, -4.04f, 1.1f, 0.35f, 0.04f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_dragon_scales() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.85f, -2.9f, -4.07f, 0.8f, 0.65f, 0.07f)
            .texOffs(3, 0).addBox(-3.85f, -2.1f, -4.07f, 0.8f, 0.65f, 0.07f)
            .texOffs(6, 0).addBox(3.05f, -2.9f, -4.07f, 0.8f, 0.65f, 0.07f)
            .texOffs(9, 0).addBox(3.05f, -2.1f, -4.07f, 0.8f, 0.65f, 0.07f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition crest_lizard_ridges() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.6f, -8.5f, -4.6f, 9.2f, 8.8f, 9.0f)
            .texOffs(0, 19).addBox(-3.9f, -9.1f, -3.6f, 7.8f, 0.9f, 6.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("snout", CubeListBuilder.create()
            .texOffs(30, 19).addBox(-3.7f, -1.9f, -3.2f, 7.4f, 3.6f, 3.5f)
            .texOffs(22, 28).addBox(-3.0f, -1.5f, -5.9f, 6.0f, 2.9f, 2.9f)
            .texOffs(0, 35).addBox(-2.3f, -1.1f, -7.6f, 4.6f, 2.3f, 1.9f)
            .texOffs(56, 41).addBox(-1.4f, -1.3f, -7.7f, 0.7f, 0.5f, 0.2f)
            .texOffs(59, 41).addBox(0.7f, -1.3f, -7.7f, 0.7f, 0.5f, 0.2f), PartPose.offsetAndRotation(0.0f, -5.0f, -4.4f, 0.0873f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("jaw", CubeListBuilder.create()
            .texOffs(0, 28).addBox(-3.4f, -0.1f, -3.2f, 6.8f, 2.0f, 3.6f)
            .texOffs(41, 28).addBox(-2.6f, 0.0f, -6.6f, 5.2f, 1.5f, 3.5f), PartPose.offsetAndRotation(0.0f, -2.5f, -4.2f, 0.0524f, 0.0f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("brow_r", CubeListBuilder.create()
            .texOffs(14, 35).addBox(-1.6f, -0.5f, -0.7f, 3.2f, 0.9f, 2.6f), PartPose.offsetAndRotation(-3.1f, -7.4f, -4.7f, 0.1745f, 0.1745f, -0.2094f));
        PartDefinition part4 = part0.addOrReplaceChild("frill_r0", CubeListBuilder.create()
            .texOffs(24, 41).addBox(-2.6f, -0.45f, -0.35f, 2.6f, 0.9f, 0.7f), PartPose.offsetAndRotation(-4.4f, -6.9f, 1.6f, 0.0f, 0.9076f, 0.3142f));
        PartDefinition part5 = part0.addOrReplaceChild("frill_r1", CubeListBuilder.create()
            .texOffs(6, 41).addBox(-3.2f, -0.45f, -0.35f, 3.2f, 0.9f, 0.7f), PartPose.offsetAndRotation(-4.4f, -5.2f, 1.6f, 0.0f, 0.9076f, 0.0349f));
        PartDefinition part6 = part0.addOrReplaceChild("frill_r2", CubeListBuilder.create()
            .texOffs(32, 41).addBox(-2.5f, -0.45f, -0.35f, 2.5f, 0.9f, 0.7f), PartPose.offsetAndRotation(-4.4f, -3.4f, 1.6f, 0.0f, 0.9076f, -0.2443f));
        PartDefinition part7 = part0.addOrReplaceChild("brow_l", CubeListBuilder.create()
            .texOffs(27, 35).addBox(-1.6f, -0.5f, -0.7f, 3.2f, 0.9f, 2.6f), PartPose.offsetAndRotation(3.1f, -7.4f, -4.7f, 0.1745f, -0.1745f, 0.2094f));
        PartDefinition part8 = part0.addOrReplaceChild("frill_l0", CubeListBuilder.create()
            .texOffs(40, 41).addBox(0.0f, -0.45f, -0.35f, 2.6f, 0.9f, 0.7f), PartPose.offsetAndRotation(4.4f, -6.9f, 1.6f, 0.0f, -0.9076f, -0.3142f));
        PartDefinition part9 = part0.addOrReplaceChild("frill_l1", CubeListBuilder.create()
            .texOffs(15, 41).addBox(0.0f, -0.45f, -0.35f, 3.2f, 0.9f, 0.7f), PartPose.offsetAndRotation(4.4f, -5.2f, 1.6f, 0.0f, -0.9076f, -0.0349f));
        PartDefinition part10 = part0.addOrReplaceChild("frill_l2", CubeListBuilder.create()
            .texOffs(48, 41).addBox(0.0f, -0.45f, -0.35f, 2.5f, 0.9f, 0.7f), PartPose.offsetAndRotation(4.4f, -3.4f, 1.6f, 0.0f, -0.9076f, 0.2443f));
        PartDefinition part11 = part0.addOrReplaceChild("spine_0", CubeListBuilder.create()
            .texOffs(0, 41).addBox(-0.4f, -1.2f, 0.0f, 0.8f, 1.5f, 1.4f), PartPose.offsetAndRotation(0.0f, -8.8f, -3.2f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part12 = part0.addOrReplaceChild("spine_1", CubeListBuilder.create()
            .texOffs(40, 35).addBox(-0.4f, -1.9f, 0.0f, 0.8f, 2.2f, 1.4f), PartPose.offsetAndRotation(0.0f, -8.8f, -1.8f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part13 = part0.addOrReplaceChild("spine_2", CubeListBuilder.create()
            .texOffs(46, 35).addBox(-0.4f, -2.3f, 0.0f, 0.8f, 2.6f, 1.4f), PartPose.offsetAndRotation(0.0f, -8.8f, -0.3f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part14 = part0.addOrReplaceChild("spine_3", CubeListBuilder.create()
            .texOffs(52, 35).addBox(-0.4f, -2.2f, 0.0f, 0.8f, 2.5f, 1.4f), PartPose.offsetAndRotation(0.0f, -8.8f, 1.3f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part15 = part0.addOrReplaceChild("spine_4", CubeListBuilder.create()
            .texOffs(58, 35).addBox(-0.4f, -1.7f, 0.0f, 0.8f, 2.0f, 1.4f), PartPose.offsetAndRotation(0.0f, -8.8f, 2.9f, -0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition ears_wolf_pointed__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.599f, -0.828f, -0.8347f, 3.198f, 1.178f, 1.6694f)
            .texOffs(6, 8).addBox(-1.099f, -0.828f, -0.8947f, 2.198f, 0.828f, 0.05f)
            .texOffs(22, 0).addBox(-1.2472f, -1.584f, -0.7512f, 2.4944f, 1.006f, 1.5025f)
            .texOffs(18, 8).addBox(-0.7472f, -1.584f, -0.8112f, 1.4944f, 0.756f, 0.05f)
            .texOffs(9, 4).addBox(-0.8635f, -2.304f, -0.6678f, 1.7269f, 0.97f, 1.3355f)
            .texOffs(28, 8).addBox(-0.3635f, -2.304f, -0.7278f, 0.7269f, 0.72f, 0.05f)
            .texOffs(25, 4).addBox(-0.4477f, -2.952f, -0.5843f, 0.8954f, 0.898f, 1.1686f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2443f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.599f, -0.828f, -0.8347f, 3.198f, 1.178f, 1.6694f)
            .texOffs(12, 8).addBox(-1.099f, -0.828f, -0.8947f, 2.198f, 0.828f, 0.05f)
            .texOffs(0, 4).addBox(-1.2472f, -1.584f, -0.7512f, 2.4944f, 1.006f, 1.5025f)
            .texOffs(23, 8).addBox(-0.7472f, -1.584f, -0.8112f, 1.4944f, 0.756f, 0.05f)
            .texOffs(17, 4).addBox(-0.8635f, -2.304f, -0.6678f, 1.7269f, 0.97f, 1.3355f)
            .texOffs(0, 12).addBox(-0.3635f, -2.304f, -0.7278f, 0.7269f, 0.72f, 0.05f)
            .texOffs(0, 8).addBox(-0.4477f, -2.952f, -0.5843f, 0.8954f, 0.898f, 1.1686f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2443f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_wolf_pointed__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8525f, -1.5525f, -0.8458f, 3.705f, 1.9025f, 1.6915f)
            .texOffs(20, 10).addBox(-1.3525f, -1.5525f, -0.9058f, 2.705f, 1.5525f, 0.05f)
            .texOffs(0, 5).addBox(-1.4449f, -2.97f, -0.7612f, 2.8899f, 1.6675f, 1.5224f)
            .texOffs(7, 14).addBox(-0.9449f, -2.97f, -0.8212f, 1.8899f, 1.4175f, 0.05f)
            .texOffs(20, 5).addBox(-1.0004f, -4.32f, -0.6766f, 2.0007f, 1.6f, 1.3532f)
            .texOffs(17, 14).addBox(-0.5004f, -4.32f, -0.7366f, 1.0007f, 1.35f, 0.05f)
            .texOffs(8, 10).addBox(-0.5187f, -5.535f, -0.592f, 1.0374f, 1.465f, 1.184f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2443f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.8525f, -1.5525f, -0.8458f, 3.705f, 1.9025f, 1.6915f)
            .texOffs(0, 14).addBox(-1.3525f, -1.5525f, -0.9058f, 2.705f, 1.5525f, 0.05f)
            .texOffs(10, 5).addBox(-1.4449f, -2.97f, -0.7612f, 2.8899f, 1.6675f, 1.5224f)
            .texOffs(12, 14).addBox(-0.9449f, -2.97f, -0.8212f, 1.8899f, 1.4175f, 0.05f)
            .texOffs(0, 10).addBox(-1.0004f, -4.32f, -0.6766f, 2.0007f, 1.6f, 1.3532f)
            .texOffs(21, 14).addBox(-0.5004f, -4.32f, -0.7366f, 1.0007f, 1.35f, 0.05f)
            .texOffs(14, 10).addBox(-0.5187f, -5.535f, -0.592f, 1.0374f, 1.465f, 1.184f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2443f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_wolf_pointed__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.535f, -1.0925f, -0.8755f, 5.07f, 1.4425f, 1.751f)
            .texOffs(7, 13).addBox(-2.035f, -1.0925f, -0.9355f, 4.07f, 1.0925f, 0.05f)
            .texOffs(0, 5).addBox(-1.9773f, -2.09f, -0.7879f, 3.9546f, 1.2475f, 1.5759f)
            .texOffs(0, 17).addBox(-1.4773f, -2.09f, -0.8479f, 2.9546f, 0.9975f, 0.05f)
            .texOffs(0, 9).addBox(-1.3689f, -3.04f, -0.7004f, 2.7378f, 1.2f, 1.4008f)
            .texOffs(16, 17).addBox(-0.8689f, -3.04f, -0.7604f, 1.7378f, 0.95f, 0.05f)
            .texOffs(20, 9).addBox(-0.7098f, -3.895f, -0.6128f, 1.4196f, 1.105f, 1.2257f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2443f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-2.535f, -1.0925f, -0.8755f, 5.07f, 1.4425f, 1.751f)
            .texOffs(17, 13).addBox(-2.035f, -1.0925f, -0.9355f, 4.07f, 1.0925f, 0.05f)
            .texOffs(13, 5).addBox(-1.9773f, -2.09f, -0.7879f, 3.9546f, 1.2475f, 1.5759f)
            .texOffs(8, 17).addBox(-1.4773f, -2.09f, -0.8479f, 2.9546f, 0.9975f, 0.05f)
            .texOffs(10, 9).addBox(-1.3689f, -3.04f, -0.7004f, 2.7378f, 1.2f, 1.4008f)
            .texOffs(21, 17).addBox(-0.8689f, -3.04f, -0.7604f, 1.7378f, 0.95f, 0.05f)
            .texOffs(0, 13).addBox(-0.7098f, -3.895f, -0.6128f, 1.4196f, 1.105f, 1.2257f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2443f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_wolf_pointed__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.95f, -1.242f, -0.85f, 3.9f, 1.592f, 1.7f)
            .texOffs(20, 9).addBox(-1.45f, -1.242f, -0.91f, 2.9f, 1.242f, 0.05f)
            .texOffs(0, 5).addBox(-1.521f, -2.376f, -0.765f, 3.042f, 1.384f, 1.53f)
            .texOffs(7, 13).addBox(-1.021f, -2.376f, -0.825f, 2.042f, 1.134f, 0.05f)
            .texOffs(22, 5).addBox(-1.053f, -3.456f, -0.68f, 2.106f, 1.33f, 1.36f)
            .texOffs(19, 13).addBox(-0.553f, -3.456f, -0.74f, 1.106f, 1.08f, 0.05f)
            .texOffs(8, 9).addBox(-0.546f, -4.428f, -0.595f, 1.092f, 1.222f, 1.19f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.2443f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.95f, -1.242f, -0.85f, 3.9f, 1.592f, 1.7f)
            .texOffs(0, 13).addBox(-1.45f, -1.242f, -0.91f, 2.9f, 1.242f, 0.05f)
            .texOffs(11, 5).addBox(-1.521f, -2.376f, -0.765f, 3.042f, 1.384f, 1.53f)
            .texOffs(13, 13).addBox(-1.021f, -2.376f, -0.825f, 2.042f, 1.134f, 0.05f)
            .texOffs(0, 9).addBox(-1.053f, -3.456f, -0.68f, 2.106f, 1.33f, 1.36f)
            .texOffs(23, 13).addBox(-0.553f, -3.456f, -0.74f, 1.106f, 1.08f, 0.05f)
            .texOffs(14, 9).addBox(-0.546f, -4.428f, -0.595f, 1.092f, 1.222f, 1.19f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.2443f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_wolf_pointed__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.95f, -1.173f, -0.85f, 3.9f, 1.523f, 1.7f)
            .texOffs(20, 9).addBox(-1.45f, -1.173f, -0.91f, 2.9f, 1.173f, 0.05f)
            .texOffs(0, 5).addBox(-1.521f, -2.244f, -0.765f, 3.042f, 1.321f, 1.53f)
            .texOffs(7, 13).addBox(-1.021f, -2.244f, -0.825f, 2.042f, 1.071f, 0.05f)
            .texOffs(22, 5).addBox(-1.053f, -3.264f, -0.68f, 2.106f, 1.27f, 1.36f)
            .texOffs(19, 13).addBox(-0.553f, -3.264f, -0.74f, 1.106f, 1.02f, 0.05f)
            .texOffs(8, 9).addBox(-0.546f, -4.182f, -0.595f, 1.092f, 1.168f, 1.19f), PartPose.offsetAndRotation(-2.5f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.2566f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.95f, -1.173f, -0.85f, 3.9f, 1.523f, 1.7f)
            .texOffs(0, 13).addBox(-1.45f, -1.173f, -0.91f, 2.9f, 1.173f, 0.05f)
            .texOffs(11, 5).addBox(-1.521f, -2.244f, -0.765f, 3.042f, 1.321f, 1.53f)
            .texOffs(13, 13).addBox(-1.021f, -2.244f, -0.825f, 2.042f, 1.071f, 0.05f)
            .texOffs(0, 9).addBox(-1.053f, -3.264f, -0.68f, 2.106f, 1.27f, 1.36f)
            .texOffs(23, 13).addBox(-0.553f, -3.264f, -0.74f, 1.106f, 1.02f, 0.05f)
            .texOffs(14, 9).addBox(-0.546f, -4.182f, -0.595f, 1.092f, 1.168f, 1.19f), PartPose.offsetAndRotation(2.5f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.2566f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.435f, -1.08f, -0.8347f, 2.87f, 1.43f, 1.6694f)
            .texOffs(8, 5).addBox(-0.935f, -1.08f, -0.8947f, 1.87f, 1.08f, 0.05f)
            .texOffs(22, 0).addBox(-0.9758f, -1.728f, -0.7512f, 1.9516f, 0.898f, 1.5025f)
            .texOffs(18, 5).addBox(-0.4758f, -1.728f, -0.8112f, 0.9516f, 0.648f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4538f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.435f, -1.08f, -0.8347f, 2.87f, 1.43f, 1.6694f)
            .texOffs(13, 5).addBox(-0.935f, -1.08f, -0.8947f, 1.87f, 1.08f, 0.05f)
            .texOffs(0, 5).addBox(-0.9758f, -1.728f, -0.7512f, 1.9516f, 0.898f, 1.5025f)
            .texOffs(22, 5).addBox(-0.4758f, -1.728f, -0.8112f, 0.9516f, 0.648f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4538f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.6625f, -2.025f, -0.8458f, 3.325f, 2.375f, 1.6915f)
            .texOffs(18, 6).addBox(-1.1625f, -2.025f, -0.9058f, 2.325f, 2.025f, 0.05f)
            .texOffs(0, 6).addBox(-1.1305f, -3.24f, -0.7612f, 2.261f, 1.465f, 1.5224f)
            .texOffs(0, 10).addBox(-0.6305f, -3.24f, -0.8212f, 1.261f, 1.215f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4538f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.6625f, -2.025f, -0.8458f, 3.325f, 2.375f, 1.6915f)
            .texOffs(24, 6).addBox(-1.1625f, -2.025f, -0.9058f, 2.325f, 2.025f, 0.05f)
            .texOffs(9, 6).addBox(-1.1305f, -3.24f, -0.7612f, 2.261f, 1.465f, 1.5224f)
            .texOffs(4, 10).addBox(-0.6305f, -3.24f, -0.8212f, 1.261f, 1.215f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4538f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.275f, -1.425f, -0.8755f, 4.55f, 1.775f, 1.751f)
            .texOffs(22, 5).addBox(-1.775f, -1.425f, -0.9355f, 3.55f, 1.425f, 0.05f)
            .texOffs(0, 5).addBox(-1.547f, -2.28f, -0.7879f, 3.094f, 1.105f, 1.5759f)
            .texOffs(9, 9).addBox(-1.047f, -2.28f, -0.8479f, 2.094f, 0.855f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4538f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-2.275f, -1.425f, -0.8755f, 4.55f, 1.775f, 1.751f)
            .texOffs(0, 9).addBox(-1.775f, -1.425f, -0.9355f, 3.55f, 1.425f, 0.05f)
            .texOffs(11, 5).addBox(-1.547f, -2.28f, -0.7879f, 3.094f, 1.105f, 1.5759f)
            .texOffs(15, 9).addBox(-1.047f, -2.28f, -0.8479f, 2.094f, 0.855f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4538f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.75f, -1.62f, -0.85f, 3.5f, 1.97f, 1.7f)
            .texOffs(18, 5).addBox(-1.25f, -1.62f, -0.91f, 2.5f, 1.62f, 0.05f)
            .texOffs(0, 5).addBox(-1.19f, -2.592f, -0.765f, 2.38f, 1.222f, 1.53f)
            .texOffs(0, 9).addBox(-0.69f, -2.592f, -0.825f, 1.38f, 0.972f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.4538f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.75f, -1.62f, -0.85f, 3.5f, 1.97f, 1.7f)
            .texOffs(25, 5).addBox(-1.25f, -1.62f, -0.91f, 2.5f, 1.62f, 0.05f)
            .texOffs(9, 5).addBox(-1.19f, -2.592f, -0.765f, 2.38f, 1.222f, 1.53f)
            .texOffs(4, 9).addBox(-0.69f, -2.592f, -0.825f, 1.38f, 0.972f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.4538f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_lion_rounded__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.75f, -1.53f, -0.85f, 3.5f, 1.88f, 1.7f)
            .texOffs(18, 5).addBox(-1.25f, -1.53f, -0.91f, 2.5f, 1.53f, 0.05f)
            .texOffs(0, 5).addBox(-1.19f, -2.448f, -0.765f, 2.38f, 1.168f, 1.53f)
            .texOffs(0, 9).addBox(-0.69f, -2.448f, -0.825f, 1.38f, 0.918f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.4661f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.75f, -1.53f, -0.85f, 3.5f, 1.88f, 1.7f)
            .texOffs(25, 5).addBox(-1.25f, -1.53f, -0.91f, 2.5f, 1.53f, 0.05f)
            .texOffs(9, 5).addBox(-1.19f, -2.448f, -0.765f, 2.38f, 1.168f, 1.53f)
            .texOffs(4, 9).addBox(-0.69f, -2.448f, -0.825f, 1.38f, 0.918f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.4661f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.353f, -1.152f, -0.8347f, 2.706f, 1.502f, 1.6694f)
            .texOffs(8, 5).addBox(-0.853f, -1.152f, -0.8947f, 1.706f, 1.152f, 0.05f)
            .texOffs(20, 0).addBox(-0.8389f, -1.8f, -0.7512f, 1.6777f, 0.898f, 1.5025f)
            .texOffs(18, 5).addBox(-0.3389f, -1.8f, -0.8112f, 0.6777f, 0.648f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.384f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.353f, -1.152f, -0.8347f, 2.706f, 1.502f, 1.6694f)
            .texOffs(13, 5).addBox(-0.853f, -1.152f, -0.8947f, 1.706f, 1.152f, 0.05f)
            .texOffs(0, 5).addBox(-0.8389f, -1.8f, -0.7512f, 1.6777f, 0.898f, 1.5025f)
            .texOffs(21, 5).addBox(-0.3389f, -1.8f, -0.8112f, 0.6777f, 0.648f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.384f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.5675f, -2.16f, -0.8458f, 3.135f, 2.51f, 1.6915f)
            .texOffs(8, 6).addBox(-1.0675f, -2.16f, -0.9058f, 2.135f, 2.16f, 0.05f)
            .texOffs(22, 0).addBox(-0.9718f, -3.375f, -0.7612f, 1.9437f, 1.465f, 1.5224f)
            .texOffs(20, 6).addBox(-0.4718f, -3.375f, -0.8212f, 0.9437f, 1.215f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.384f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.5675f, -2.16f, -0.8458f, 3.135f, 2.51f, 1.6915f)
            .texOffs(14, 6).addBox(-1.0675f, -2.16f, -0.9058f, 2.135f, 2.16f, 0.05f)
            .texOffs(0, 6).addBox(-0.9718f, -3.375f, -0.7612f, 1.9437f, 1.465f, 1.5224f)
            .texOffs(23, 6).addBox(-0.4718f, -3.375f, -0.8212f, 0.9437f, 1.215f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.384f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.145f, -1.52f, -0.8755f, 4.29f, 1.87f, 1.751f)
            .texOffs(20, 5).addBox(-1.645f, -1.52f, -0.9355f, 3.29f, 1.52f, 0.05f)
            .texOffs(0, 5).addBox(-1.3299f, -2.375f, -0.7879f, 2.6598f, 1.105f, 1.5759f)
            .texOffs(8, 9).addBox(-0.8299f, -2.375f, -0.8479f, 1.6598f, 0.855f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.384f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-2.145f, -1.52f, -0.8755f, 4.29f, 1.87f, 1.751f)
            .texOffs(0, 9).addBox(-1.645f, -1.52f, -0.9355f, 3.29f, 1.52f, 0.05f)
            .texOffs(10, 5).addBox(-1.3299f, -2.375f, -0.7879f, 2.6598f, 1.105f, 1.5759f)
            .texOffs(13, 9).addBox(-0.8299f, -2.375f, -0.8479f, 1.6598f, 0.855f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.384f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.65f, -1.728f, -0.85f, 3.3f, 2.078f, 1.7f)
            .texOffs(9, 5).addBox(-1.15f, -1.728f, -0.91f, 2.3f, 1.728f, 0.05f)
            .texOffs(22, 0).addBox(-1.023f, -2.7f, -0.765f, 2.046f, 1.222f, 1.53f)
            .texOffs(21, 5).addBox(-0.523f, -2.7f, -0.825f, 1.046f, 0.972f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.384f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.65f, -1.728f, -0.85f, 3.3f, 2.078f, 1.7f)
            .texOffs(15, 5).addBox(-1.15f, -1.728f, -0.91f, 2.3f, 1.728f, 0.05f)
            .texOffs(0, 5).addBox(-1.023f, -2.7f, -0.765f, 2.046f, 1.222f, 1.53f)
            .texOffs(25, 5).addBox(-0.523f, -2.7f, -0.825f, 1.046f, 0.972f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.384f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_tiger_rounded__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.65f, -1.632f, -0.85f, 3.3f, 1.982f, 1.7f)
            .texOffs(9, 5).addBox(-1.15f, -1.632f, -0.91f, 2.3f, 1.632f, 0.05f)
            .texOffs(22, 0).addBox(-1.023f, -2.55f, -0.765f, 2.046f, 1.168f, 1.53f)
            .texOffs(21, 5).addBox(-0.523f, -2.55f, -0.825f, 1.046f, 0.918f, 0.05f), PartPose.offsetAndRotation(-2.8f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.3963f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.65f, -1.632f, -0.85f, 3.3f, 1.982f, 1.7f)
            .texOffs(15, 5).addBox(-1.15f, -1.632f, -0.91f, 2.3f, 1.632f, 0.05f)
            .texOffs(0, 5).addBox(-1.023f, -2.55f, -0.765f, 2.046f, 1.168f, 1.53f)
            .texOffs(25, 5).addBox(-0.523f, -2.55f, -0.825f, 1.046f, 0.918f, 0.05f), PartPose.offsetAndRotation(2.8f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.3963f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.394f, -0.72f, -0.6874f, 2.788f, 1.07f, 1.3748f)
            .texOffs(20, 4).addBox(-0.894f, -0.72f, -0.7474f, 1.788f, 0.72f, 0.05f)
            .texOffs(20, 0).addBox(-1.0316f, -1.404f, -0.6187f, 2.0631f, 0.934f, 1.2373f)
            .texOffs(0, 8).addBox(-0.5316f, -1.404f, -0.6787f, 1.0631f, 0.684f, 0.05f)
            .texOffs(8, 4).addBox(-0.5855f, -2.016f, -0.5499f, 1.171f, 0.862f, 1.0998f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.3491f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.394f, -0.72f, -0.6874f, 2.788f, 1.07f, 1.3748f)
            .texOffs(25, 4).addBox(-0.894f, -0.72f, -0.7474f, 1.788f, 0.72f, 0.05f)
            .texOffs(0, 4).addBox(-1.0316f, -1.404f, -0.6187f, 2.0631f, 0.934f, 1.2373f)
            .texOffs(4, 8).addBox(-0.5316f, -1.404f, -0.6787f, 1.0631f, 0.684f, 0.05f)
            .texOffs(14, 4).addBox(-0.5855f, -2.016f, -0.5499f, 1.171f, 0.862f, 1.0998f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.615f, -1.35f, -0.6965f, 3.23f, 1.7f, 1.393f)
            .texOffs(21, 5).addBox(-1.115f, -1.35f, -0.7565f, 2.23f, 1.35f, 0.05f)
            .texOffs(22, 0).addBox(-1.1951f, -2.6325f, -0.6269f, 2.3902f, 1.5325f, 1.2537f)
            .texOffs(6, 9).addBox(-0.6951f, -2.6325f, -0.6868f, 1.3902f, 1.2825f, 0.05f)
            .texOffs(9, 5).addBox(-0.6783f, -3.78f, -0.5572f, 1.3566f, 1.3975f, 1.1144f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.3491f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.615f, -1.35f, -0.6965f, 3.23f, 1.7f, 1.393f)
            .texOffs(0, 9).addBox(-1.115f, -1.35f, -0.7565f, 2.23f, 1.35f, 0.05f)
            .texOffs(0, 5).addBox(-1.1951f, -2.6325f, -0.6269f, 2.3902f, 1.5325f, 1.2537f)
            .texOffs(10, 9).addBox(-0.6951f, -2.6325f, -0.6868f, 1.3902f, 1.2825f, 0.05f)
            .texOffs(15, 5).addBox(-0.6783f, -3.78f, -0.5572f, 1.3566f, 1.3975f, 1.1144f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.21f, -0.95f, -0.721f, 4.42f, 1.3f, 1.442f)
            .texOffs(8, 8).addBox(-1.71f, -0.95f, -0.781f, 3.42f, 0.95f, 0.05f)
            .texOffs(0, 4).addBox(-1.6354f, -1.8525f, -0.6489f, 3.2708f, 1.1525f, 1.2978f)
            .texOffs(24, 8).addBox(-1.1354f, -1.8525f, -0.7089f, 2.2708f, 0.9025f, 0.05f)
            .texOffs(22, 4).addBox(-0.9282f, -2.66f, -0.5768f, 1.8564f, 1.0575f, 1.1536f)
            .texOffs(6, 12).addBox(-0.4282f, -2.66f, -0.6368f, 0.8564f, 0.8075f, 0.05f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.3491f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-2.21f, -0.95f, -0.721f, 4.42f, 1.3f, 1.442f)
            .texOffs(16, 8).addBox(-1.71f, -0.95f, -0.781f, 3.42f, 0.95f, 0.05f)
            .texOffs(11, 4).addBox(-1.6354f, -1.8525f, -0.6489f, 3.2708f, 1.1525f, 1.2978f)
            .texOffs(0, 12).addBox(-1.1354f, -1.8525f, -0.7089f, 2.2708f, 0.9025f, 0.05f)
            .texOffs(0, 8).addBox(-0.9282f, -2.66f, -0.5768f, 1.8564f, 1.0575f, 1.1536f)
            .texOffs(9, 12).addBox(-0.4282f, -2.66f, -0.6368f, 0.8564f, 0.8075f, 0.05f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.08f, -0.7f, 3.4f, 1.43f, 1.4f)
            .texOffs(23, 4).addBox(-1.2f, -1.08f, -0.76f, 2.4f, 1.08f, 0.05f)
            .texOffs(22, 0).addBox(-1.258f, -2.106f, -0.63f, 2.516f, 1.276f, 1.26f)
            .texOffs(6, 8).addBox(-0.758f, -2.106f, -0.69f, 1.516f, 1.026f, 0.05f)
            .texOffs(9, 4).addBox(-0.714f, -3.024f, -0.56f, 1.428f, 1.168f, 1.12f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.3491f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.7f, -1.08f, -0.7f, 3.4f, 1.43f, 1.4f)
            .texOffs(0, 8).addBox(-1.2f, -1.08f, -0.76f, 2.4f, 1.08f, 0.05f)
            .texOffs(0, 4).addBox(-1.258f, -2.106f, -0.63f, 2.516f, 1.276f, 1.26f)
            .texOffs(11, 8).addBox(-0.758f, -2.106f, -0.69f, 1.516f, 1.026f, 0.05f)
            .texOffs(16, 4).addBox(-0.714f, -3.024f, -0.56f, 1.428f, 1.168f, 1.12f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_panther_sleek__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.02f, -0.7f, 3.4f, 1.37f, 1.4f)
            .texOffs(23, 4).addBox(-1.2f, -1.02f, -0.76f, 2.4f, 1.02f, 0.05f)
            .texOffs(22, 0).addBox(-1.258f, -1.989f, -0.63f, 2.516f, 1.219f, 1.26f)
            .texOffs(6, 8).addBox(-0.758f, -1.989f, -0.69f, 1.516f, 0.969f, 0.05f)
            .texOffs(9, 4).addBox(-0.714f, -2.856f, -0.56f, 1.428f, 1.117f, 1.12f), PartPose.offsetAndRotation(-2.7f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.3614f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.7f, -1.02f, -0.7f, 3.4f, 1.37f, 1.4f)
            .texOffs(0, 8).addBox(-1.2f, -1.02f, -0.76f, 2.4f, 1.02f, 0.05f)
            .texOffs(0, 4).addBox(-1.258f, -1.989f, -0.63f, 2.516f, 1.219f, 1.26f)
            .texOffs(11, 8).addBox(-0.758f, -1.989f, -0.69f, 1.516f, 0.969f, 0.05f)
            .texOffs(16, 4).addBox(-0.714f, -2.856f, -0.56f, 1.428f, 1.117f, 1.12f), PartPose.offsetAndRotation(2.7f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.3614f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.763f, -1.08f, -0.8347f, 3.526f, 1.43f, 1.6694f)
            .texOffs(23, 9).addBox(-1.263f, -1.08f, -0.8947f, 2.526f, 1.08f, 0.05f)
            .texOffs(0, 5).addBox(-1.4809f, -2.088f, -0.7512f, 2.9618f, 1.258f, 1.5025f)
            .texOffs(7, 13).addBox(-0.9809f, -2.088f, -0.8112f, 1.9618f, 1.008f, 0.05f)
            .texOffs(20, 5).addBox(-1.1636f, -3.024f, -0.6678f, 2.3272f, 1.186f, 1.3355f)
            .texOffs(0, 16).addBox(-0.6636f, -3.024f, -0.7278f, 1.3272f, 0.936f, 0.05f)
            .texOffs(9, 9).addBox(-0.7933f, -3.888f, -0.5843f, 1.5867f, 1.114f, 1.1686f)
            .texOffs(8, 16).addBox(-0.2933f, -3.888f, -0.6443f, 0.5867f, 0.864f, 0.05f)
            .texOffs(19, 13).addBox(-0.3879f, -4.608f, -0.5008f, 0.7757f, 0.97f, 1.0016f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2967f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.763f, -1.08f, -0.8347f, 3.526f, 1.43f, 1.6694f)
            .texOffs(0, 13).addBox(-1.263f, -1.08f, -0.8947f, 2.526f, 1.08f, 0.05f)
            .texOffs(10, 5).addBox(-1.4809f, -2.088f, -0.7512f, 2.9618f, 1.258f, 1.5025f)
            .texOffs(13, 13).addBox(-0.9809f, -2.088f, -0.8112f, 1.9618f, 1.008f, 0.05f)
            .texOffs(0, 9).addBox(-1.1636f, -3.024f, -0.6678f, 2.3272f, 1.186f, 1.3355f)
            .texOffs(4, 16).addBox(-0.6636f, -3.024f, -0.7278f, 1.3272f, 0.936f, 0.05f)
            .texOffs(16, 9).addBox(-0.7933f, -3.888f, -0.5843f, 1.5867f, 1.114f, 1.1686f)
            .texOffs(11, 16).addBox(-0.2933f, -3.888f, -0.6443f, 0.5867f, 0.864f, 0.05f)
            .texOffs(24, 13).addBox(-0.3879f, -4.608f, -0.5008f, 0.7757f, 0.97f, 1.0016f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2967f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.0425f, -2.025f, -0.8458f, 4.085f, 2.375f, 1.6915f)
            .texOffs(0, 16).addBox(-1.5425f, -2.025f, -0.9058f, 3.085f, 2.025f, 0.05f)
            .texOffs(0, 6).addBox(-1.7157f, -3.915f, -0.7612f, 3.4314f, 2.14f, 1.5224f)
            .texOffs(26, 16).addBox(-1.2157f, -3.915f, -0.8212f, 2.4314f, 1.89f, 0.05f)
            .texOffs(22, 6).addBox(-1.348f, -5.67f, -0.6766f, 2.6961f, 2.005f, 1.3532f)
            .texOffs(6, 20).addBox(-0.848f, -5.67f, -0.7366f, 1.6961f, 1.755f, 0.05f)
            .texOffs(10, 11).addBox(-0.9191f, -7.29f, -0.592f, 1.8382f, 1.87f, 1.184f)
            .texOffs(16, 20).addBox(-0.4191f, -7.29f, -0.652f, 0.8382f, 1.62f, 0.05f)
            .texOffs(16, 16).addBox(-0.4493f, -8.64f, -0.5074f, 0.8987f, 1.6f, 1.0149f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2967f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-2.0425f, -2.025f, -0.8458f, 4.085f, 2.375f, 1.6915f)
            .texOffs(8, 16).addBox(-1.5425f, -2.025f, -0.9058f, 3.085f, 2.025f, 0.05f)
            .texOffs(11, 6).addBox(-1.7157f, -3.915f, -0.7612f, 3.4314f, 2.14f, 1.5224f)
            .texOffs(0, 20).addBox(-1.2157f, -3.915f, -0.8212f, 2.4314f, 1.89f, 0.05f)
            .texOffs(0, 11).addBox(-1.348f, -5.67f, -0.6766f, 2.6961f, 2.005f, 1.3532f)
            .texOffs(11, 20).addBox(-0.848f, -5.67f, -0.7366f, 1.6961f, 1.755f, 0.05f)
            .texOffs(18, 11).addBox(-0.9191f, -7.29f, -0.592f, 1.8382f, 1.87f, 1.184f)
            .texOffs(19, 20).addBox(-0.4191f, -7.29f, -0.652f, 0.8382f, 1.62f, 0.05f)
            .texOffs(21, 16).addBox(-0.4493f, -8.64f, -0.5074f, 0.8987f, 1.6f, 1.0149f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2967f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.795f, -1.425f, -0.8755f, 5.59f, 1.775f, 1.751f)
            .texOffs(0, 18).addBox(-2.295f, -1.425f, -0.9355f, 4.59f, 1.425f, 0.05f)
            .texOffs(0, 5).addBox(-2.3478f, -2.755f, -0.7879f, 4.6956f, 1.58f, 1.5759f)
            .texOffs(22, 18).addBox(-1.8478f, -2.755f, -0.8479f, 3.6956f, 1.33f, 0.05f)
            .texOffs(0, 10).addBox(-1.8447f, -3.99f, -0.7004f, 3.6894f, 1.485f, 1.4008f)
            .texOffs(9, 21).addBox(-1.3447f, -3.99f, -0.7604f, 2.6894f, 1.235f, 0.05f)
            .texOffs(0, 14).addBox(-1.2577f, -5.13f, -0.6128f, 2.5155f, 1.39f, 1.2257f)
            .texOffs(23, 21).addBox(-0.7577f, -5.13f, -0.6728f, 1.5155f, 1.14f, 0.05f)
            .texOffs(18, 14).addBox(-0.6149f, -6.08f, -0.5253f, 1.2298f, 1.2f, 1.0506f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.2967f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-2.795f, -1.425f, -0.8755f, 5.59f, 1.775f, 1.751f)
            .texOffs(11, 18).addBox(-2.295f, -1.425f, -0.9355f, 4.59f, 1.425f, 0.05f)
            .texOffs(14, 5).addBox(-2.3478f, -2.755f, -0.7879f, 4.6956f, 1.58f, 1.5759f)
            .texOffs(0, 21).addBox(-1.8478f, -2.755f, -0.8479f, 3.6956f, 1.33f, 0.05f)
            .texOffs(12, 10).addBox(-1.8447f, -3.99f, -0.7004f, 3.6894f, 1.485f, 1.4008f)
            .texOffs(16, 21).addBox(-1.3447f, -3.99f, -0.7604f, 2.6894f, 1.235f, 0.05f)
            .texOffs(9, 14).addBox(-1.2577f, -5.13f, -0.6128f, 2.5155f, 1.39f, 1.2257f)
            .texOffs(0, 24).addBox(-0.7577f, -5.13f, -0.6728f, 1.5155f, 1.14f, 0.05f)
            .texOffs(24, 14).addBox(-0.6149f, -6.08f, -0.5253f, 1.2298f, 1.2f, 1.0506f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.2967f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.15f, -1.62f, -0.85f, 4.3f, 1.97f, 1.7f)
            .texOffs(18, 15).addBox(-1.65f, -1.62f, -0.91f, 3.3f, 1.62f, 0.05f)
            .texOffs(0, 5).addBox(-1.806f, -3.132f, -0.765f, 3.612f, 1.762f, 1.53f)
            .texOffs(8, 19).addBox(-1.306f, -3.132f, -0.825f, 2.612f, 1.512f, 0.05f)
            .texOffs(0, 10).addBox(-1.419f, -4.536f, -0.68f, 2.838f, 1.654f, 1.36f)
            .texOffs(22, 19).addBox(-0.919f, -4.536f, -0.74f, 1.838f, 1.404f, 0.05f)
            .texOffs(20, 10).addBox(-0.9675f, -5.832f, -0.595f, 1.935f, 1.546f, 1.19f)
            .texOffs(0, 22).addBox(-0.4675f, -5.832f, -0.655f, 0.935f, 1.296f, 0.05f)
            .texOffs(8, 15).addBox(-0.473f, -6.912f, -0.51f, 0.946f, 1.33f, 1.02f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.2967f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-2.15f, -1.62f, -0.85f, 4.3f, 1.97f, 1.7f)
            .texOffs(0, 19).addBox(-1.65f, -1.62f, -0.91f, 3.3f, 1.62f, 0.05f)
            .texOffs(12, 5).addBox(-1.806f, -3.132f, -0.765f, 3.612f, 1.762f, 1.53f)
            .texOffs(15, 19).addBox(-1.306f, -3.132f, -0.825f, 2.612f, 1.512f, 0.05f)
            .texOffs(10, 10).addBox(-1.419f, -4.536f, -0.68f, 2.838f, 1.654f, 1.36f)
            .texOffs(27, 19).addBox(-0.919f, -4.536f, -0.74f, 1.838f, 1.404f, 0.05f)
            .texOffs(0, 15).addBox(-0.9675f, -5.832f, -0.595f, 1.935f, 1.546f, 1.19f)
            .texOffs(3, 22).addBox(-0.4675f, -5.832f, -0.655f, 0.935f, 1.296f, 0.05f)
            .texOffs(13, 15).addBox(-0.473f, -6.912f, -0.51f, 0.946f, 1.33f, 1.02f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.2967f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_fox_tall__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.15f, -1.53f, -0.85f, 4.3f, 1.88f, 1.7f)
            .texOffs(18, 14).addBox(-1.65f, -1.53f, -0.91f, 3.3f, 1.53f, 0.05f)
            .texOffs(0, 5).addBox(-1.806f, -2.958f, -0.765f, 3.612f, 1.678f, 1.53f)
            .texOffs(8, 18).addBox(-1.306f, -2.958f, -0.825f, 2.612f, 1.428f, 0.05f)
            .texOffs(0, 10).addBox(-1.419f, -4.284f, -0.68f, 2.838f, 1.576f, 1.36f)
            .texOffs(22, 18).addBox(-0.919f, -4.284f, -0.74f, 1.838f, 1.326f, 0.05f)
            .texOffs(20, 10).addBox(-0.9675f, -5.508f, -0.595f, 1.935f, 1.474f, 1.19f)
            .texOffs(0, 21).addBox(-0.4675f, -5.508f, -0.655f, 0.935f, 1.224f, 0.05f)
            .texOffs(8, 14).addBox(-0.473f, -6.528f, -0.51f, 0.946f, 1.27f, 1.02f), PartPose.offsetAndRotation(-2.6f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.309f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-2.15f, -1.53f, -0.85f, 4.3f, 1.88f, 1.7f)
            .texOffs(0, 18).addBox(-1.65f, -1.53f, -0.91f, 3.3f, 1.53f, 0.05f)
            .texOffs(12, 5).addBox(-1.806f, -2.958f, -0.765f, 3.612f, 1.678f, 1.53f)
            .texOffs(15, 18).addBox(-1.306f, -2.958f, -0.825f, 2.612f, 1.428f, 0.05f)
            .texOffs(10, 10).addBox(-1.419f, -4.284f, -0.68f, 2.838f, 1.576f, 1.36f)
            .texOffs(27, 18).addBox(-0.919f, -4.284f, -0.74f, 1.838f, 1.326f, 0.05f)
            .texOffs(0, 14).addBox(-0.9675f, -5.508f, -0.595f, 1.935f, 1.474f, 1.19f)
            .texOffs(3, 21).addBox(-0.4675f, -5.508f, -0.655f, 0.935f, 1.224f, 0.05f)
            .texOffs(13, 14).addBox(-0.473f, -6.528f, -0.51f, 0.946f, 1.27f, 1.02f), PartPose.offsetAndRotation(2.6f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.309f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.394f, -0.936f, -0.9329f, 2.788f, 1.286f, 1.8658f)
            .texOffs(9, 5).addBox(-0.894f, -0.936f, -0.9929f, 1.788f, 0.936f, 0.05f)
            .texOffs(22, 0).addBox(-1.0037f, -1.584f, -0.8396f, 2.0074f, 0.898f, 1.6792f)
            .texOffs(19, 5).addBox(-0.5037f, -1.584f, -0.8996f, 1.0074f, 0.648f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4189f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.394f, -0.936f, -0.9329f, 2.788f, 1.286f, 1.8658f)
            .texOffs(14, 5).addBox(-0.894f, -0.936f, -0.9929f, 1.788f, 0.936f, 0.05f)
            .texOffs(0, 5).addBox(-1.0037f, -1.584f, -0.8396f, 2.0074f, 0.898f, 1.6792f)
            .texOffs(23, 5).addBox(-0.5037f, -1.584f, -0.8996f, 1.0074f, 0.648f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4189f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.615f, -1.755f, -0.9452f, 3.23f, 2.105f, 1.8905f)
            .texOffs(20, 5).addBox(-1.115f, -1.755f, -1.0052f, 2.23f, 1.755f, 0.05f)
            .texOffs(0, 5).addBox(-1.1628f, -2.97f, -0.8507f, 2.3256f, 1.465f, 1.7014f)
            .texOffs(0, 10).addBox(-0.6628f, -2.97f, -0.9107f, 1.3256f, 1.215f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4189f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.615f, -1.755f, -0.9452f, 3.23f, 2.105f, 1.8905f)
            .texOffs(26, 5).addBox(-1.115f, -1.755f, -1.0052f, 2.23f, 1.755f, 0.05f)
            .texOffs(10, 5).addBox(-1.1628f, -2.97f, -0.8507f, 2.3256f, 1.465f, 1.7014f)
            .texOffs(4, 10).addBox(-0.6628f, -2.97f, -0.9107f, 1.3256f, 1.215f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4189f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.21f, -1.235f, -0.9785f, 4.42f, 1.585f, 1.957f)
            .texOffs(22, 5).addBox(-1.71f, -1.235f, -1.0385f, 3.42f, 1.235f, 0.05f)
            .texOffs(0, 5).addBox(-1.5912f, -2.09f, -0.8806f, 3.1824f, 1.105f, 1.7613f)
            .texOffs(8, 9).addBox(-1.0912f, -2.09f, -0.9406f, 2.1824f, 0.855f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.1047f, 0.1396f, -0.4189f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-2.21f, -1.235f, -0.9785f, 4.42f, 1.585f, 1.957f)
            .texOffs(0, 9).addBox(-1.71f, -1.235f, -1.0385f, 3.42f, 1.235f, 0.05f)
            .texOffs(11, 5).addBox(-1.5912f, -2.09f, -0.8806f, 3.1824f, 1.105f, 1.7613f)
            .texOffs(14, 9).addBox(-1.0912f, -2.09f, -0.9406f, 2.1824f, 0.855f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.1047f, -0.1396f, 0.4189f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.404f, -0.95f, 3.4f, 1.754f, 1.9f)
            .texOffs(20, 5).addBox(-1.2f, -1.404f, -1.01f, 2.4f, 1.404f, 0.05f)
            .texOffs(0, 5).addBox(-1.224f, -2.376f, -0.855f, 2.448f, 1.222f, 1.71f)
            .texOffs(0, 9).addBox(-0.724f, -2.376f, -0.915f, 1.448f, 0.972f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, -0.6981f, 0.384f, -0.4189f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.7f, -1.404f, -0.95f, 3.4f, 1.754f, 1.9f)
            .texOffs(26, 5).addBox(-1.2f, -1.404f, -1.01f, 2.4f, 1.404f, 0.05f)
            .texOffs(10, 5).addBox(-1.224f, -2.376f, -0.855f, 2.448f, 1.222f, 1.71f)
            .texOffs(4, 9).addBox(-0.724f, -2.376f, -0.915f, 1.448f, 0.972f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, -0.6981f, -0.384f, 0.4189f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_bear_rounded__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.7f, -1.326f, -0.95f, 3.4f, 1.676f, 1.9f)
            .texOffs(20, 5).addBox(-1.2f, -1.326f, -1.01f, 2.4f, 1.326f, 0.05f)
            .texOffs(0, 5).addBox(-1.224f, -2.244f, -0.855f, 2.448f, 1.168f, 1.71f)
            .texOffs(0, 9).addBox(-0.724f, -2.244f, -0.915f, 1.448f, 0.918f, 0.05f), PartPose.offsetAndRotation(-2.9f, -7.7f, -0.6f, 0.0349f, 0.1396f, -1.4312f));
        PartDefinition part1 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.7f, -1.326f, -0.95f, 3.4f, 1.676f, 1.9f)
            .texOffs(26, 5).addBox(-1.2f, -1.326f, -1.01f, 2.4f, 1.326f, 0.05f)
            .texOffs(10, 5).addBox(-1.224f, -2.244f, -0.855f, 2.448f, 1.168f, 1.71f)
            .texOffs(4, 9).addBox(-0.724f, -2.244f, -0.915f, 1.448f, 0.918f, 0.05f), PartPose.offsetAndRotation(2.9f, -7.7f, -0.6f, 0.0349f, -0.1396f, 1.4312f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.9775f, -1.872f, -0.55f, 1.955f, 2.022f, 1.1f)
            .texOffs(4, 10).addBox(-0.5275f, -1.872f, -0.62f, 1.055f, 1.872f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, -0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.15f, -2.016f, -0.55f, 2.3f, 2.166f, 1.1f)
            .texOffs(28, 5).addBox(-0.7f, -2.016f, -0.62f, 1.4f, 2.016f, 0.06f), PartPose.offsetAndRotation(0.0f, -1.872f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.0925f, -1.872f, -0.55f, 2.185f, 2.022f, 1.1f)
            .texOffs(8, 10).addBox(-0.6425f, -1.872f, -0.62f, 1.285f, 1.872f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.016f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 5).addBox(-0.69f, -1.44f, -0.55f, 1.38f, 1.59f, 1.1f)
            .texOffs(20, 10).addBox(-0.24f, -0.94f, -0.62f, 0.48f, 0.94f, 0.06f), PartPose.offsetAndRotation(0.0f, -1.872f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-0.9775f, -1.872f, -0.55f, 1.955f, 2.022f, 1.1f)
            .texOffs(12, 10).addBox(-0.5275f, -1.872f, -0.62f, 1.055f, 1.872f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, 0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-1.15f, -2.016f, -0.55f, 2.3f, 2.166f, 1.1f)
            .texOffs(0, 10).addBox(-0.7f, -2.016f, -0.62f, 1.4f, 2.016f, 0.06f), PartPose.offsetAndRotation(0.0f, -1.872f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(8, 5).addBox(-1.0925f, -1.872f, -0.55f, 2.185f, 2.022f, 1.1f)
            .texOffs(16, 10).addBox(-0.6425f, -1.872f, -0.62f, 1.285f, 1.872f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.016f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(22, 5).addBox(-0.69f, -1.44f, -0.55f, 1.38f, 1.59f, 1.1f)
            .texOffs(23, 10).addBox(-0.24f, -0.94f, -0.62f, 0.48f, 0.94f, 0.06f), PartPose.offsetAndRotation(0.0f, -1.872f, 0.0f, 0.0489f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.9775f, -3.25f, -0.55f, 1.955f, 3.4f, 1.1f)
            .texOffs(28, 6).addBox(-0.5275f, -3.25f, -0.62f, 1.055f, 3.25f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, -0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.15f, -3.5f, -0.55f, 2.3f, 3.65f, 1.1f)
            .texOffs(0, 12).addBox(-0.7f, -3.5f, -0.62f, 1.4f, 3.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.25f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.0925f, -3.25f, -0.55f, 2.185f, 3.4f, 1.1f)
            .texOffs(4, 12).addBox(-0.6425f, -3.25f, -0.62f, 1.285f, 3.25f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.5f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 6).addBox(-0.69f, -2.5f, -0.55f, 1.38f, 2.65f, 1.1f)
            .texOffs(20, 12).addBox(-0.24f, -2.0f, -0.62f, 0.48f, 2.0f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.25f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-0.9775f, -3.25f, -0.55f, 1.955f, 3.4f, 1.1f)
            .texOffs(8, 12).addBox(-0.5275f, -3.25f, -0.62f, 1.055f, 3.25f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, 0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.15f, -3.5f, -0.55f, 2.3f, 3.65f, 1.1f)
            .texOffs(12, 12).addBox(-0.7f, -3.5f, -0.62f, 1.4f, 3.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.25f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(8, 6).addBox(-1.0925f, -3.25f, -0.55f, 2.185f, 3.4f, 1.1f)
            .texOffs(16, 12).addBox(-0.6425f, -3.25f, -0.62f, 1.285f, 3.25f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.5f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(22, 6).addBox(-0.69f, -2.5f, -0.55f, 1.38f, 2.65f, 1.1f)
            .texOffs(23, 12).addBox(-0.24f, -2.0f, -0.62f, 0.48f, 2.0f, 0.06f), PartPose.offsetAndRotation(0.0f, -3.25f, 0.0f, 0.0489f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-1.3175f, -2.6f, -0.55f, 2.635f, 2.75f, 1.1f)
            .texOffs(6, 16).addBox(-0.8675f, -2.6f, -0.62f, 1.735f, 2.6f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, -0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.55f, -2.8f, -0.55f, 3.1f, 2.95f, 1.1f)
            .texOffs(14, 11).addBox(-1.1f, -2.8f, -0.62f, 2.2f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-1.4725f, -2.6f, -0.55f, 2.945f, 2.75f, 1.1f)
            .texOffs(20, 11).addBox(-1.0225f, -2.6f, -0.62f, 2.045f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-0.93f, -2.0f, -0.55f, 1.86f, 2.15f, 1.1f)
            .texOffs(16, 16).addBox(-0.48f, -1.5f, -0.62f, 0.96f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(19, 6).addBox(-1.3175f, -2.6f, -0.55f, 2.635f, 2.75f, 1.1f)
            .texOffs(11, 16).addBox(-0.8675f, -2.6f, -0.62f, 1.735f, 2.6f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, -0.0838f, 0.0f, 0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.55f, -2.8f, -0.55f, 3.1f, 2.95f, 1.1f)
            .texOffs(26, 11).addBox(-1.1f, -2.8f, -0.62f, 2.2f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.4725f, -2.6f, -0.55f, 2.945f, 2.75f, 1.1f)
            .texOffs(0, 16).addBox(-1.0225f, -2.6f, -0.62f, 2.045f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0489f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(7, 11).addBox(-0.93f, -2.0f, -0.55f, 1.86f, 2.15f, 1.1f)
            .texOffs(20, 16).addBox(-0.48f, -1.5f, -0.62f, 0.96f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0489f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.9775f, -2.73f, -0.55f, 1.955f, 2.88f, 1.1f)
            .texOffs(28, 6).addBox(-0.5275f, -2.73f, -0.62f, 1.055f, 2.73f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, 0.4817f, 0.0f, -0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -2.94f, -0.55f, 2.3f, 3.09f, 1.1f)
            .texOffs(0, 11).addBox(-0.7f, -2.94f, -0.62f, 1.4f, 2.94f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.73f, 0.0f, -0.281f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.0925f, -2.73f, -0.55f, 2.185f, 2.88f, 1.1f)
            .texOffs(4, 11).addBox(-0.6425f, -2.73f, -0.62f, 1.285f, 2.73f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.94f, 0.0f, -0.281f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 6).addBox(-0.69f, -2.1f, -0.55f, 1.38f, 2.25f, 1.1f)
            .texOffs(20, 11).addBox(-0.24f, -1.6f, -0.62f, 0.48f, 1.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.73f, 0.0f, -0.281f, 0.0f, 0.0f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.9775f, -2.73f, -0.55f, 1.955f, 2.88f, 1.1f)
            .texOffs(8, 11).addBox(-0.5275f, -2.73f, -0.62f, 1.055f, 2.73f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, 0.4817f, 0.0f, 0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.15f, -2.94f, -0.55f, 2.3f, 3.09f, 1.1f)
            .texOffs(12, 11).addBox(-0.7f, -2.94f, -0.62f, 1.4f, 2.94f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.73f, 0.0f, -0.281f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(8, 6).addBox(-1.0925f, -2.73f, -0.55f, 2.185f, 2.88f, 1.1f)
            .texOffs(16, 11).addBox(-0.6425f, -2.73f, -0.62f, 1.285f, 2.73f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.94f, 0.0f, -0.281f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(22, 6).addBox(-0.69f, -2.1f, -0.55f, 1.38f, 2.25f, 1.1f)
            .texOffs(23, 11).addBox(-0.24f, -1.6f, -0.62f, 0.48f, 1.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.73f, 0.0f, -0.281f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_rabbit_tall__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.02f, -2.6f, -0.55f, 2.04f, 2.75f, 1.1f)
            .texOffs(10, 11).addBox(-0.57f, -2.6f, -0.62f, 1.14f, 2.6f, 0.06f), PartPose.offsetAndRotation(-1.9f, -7.8f, -0.2f, 0.0f, 0.0f, -0.9564f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2f, -2.8f, -0.55f, 2.4f, 2.95f, 1.1f)
            .texOffs(0, 11).addBox(-0.75f, -2.8f, -0.62f, 1.5f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0f, 0.0f, -0.4869f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.14f, -2.6f, -0.55f, 2.28f, 2.75f, 1.1f)
            .texOffs(14, 11).addBox(-0.69f, -2.6f, -0.62f, 1.38f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0f, 0.0f, -0.4869f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 6).addBox(-0.72f, -2.0f, -0.55f, 1.44f, 2.15f, 1.1f)
            .texOffs(26, 11).addBox(-0.27f, -1.5f, -0.62f, 0.54f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0f, 0.0f, -0.4869f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.02f, -2.6f, -0.55f, 2.04f, 2.75f, 1.1f)
            .texOffs(18, 11).addBox(-0.57f, -2.6f, -0.62f, 1.14f, 2.6f, 0.06f), PartPose.offsetAndRotation(1.9f, -7.8f, -0.2f, 0.0f, 0.0f, 0.9564f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.2f, -2.8f, -0.55f, 2.4f, 2.95f, 1.1f)
            .texOffs(5, 11).addBox(-0.75f, -2.8f, -0.62f, 1.5f, 2.8f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0f, 0.0f, 0.4869f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(8, 6).addBox(-1.14f, -2.6f, -0.55f, 2.28f, 2.75f, 1.1f)
            .texOffs(22, 11).addBox(-0.69f, -2.6f, -0.62f, 1.38f, 2.6f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.8f, 0.0f, 0.0f, 0.0f, 0.4869f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(23, 6).addBox(-0.72f, -2.0f, -0.55f, 1.44f, 2.15f, 1.1f)
            .texOffs(29, 11).addBox(-0.27f, -1.5f, -0.62f, 0.54f, 1.5f, 0.06f), PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.0f, 0.0f, 0.4869f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.848f, -1.9f, -0.5f, 1.948f, 3.8f, 1.0f)
            .texOffs(26, 6).addBox(-1.848f, -1.45f, -0.55f, 1.598f, 2.95f, 0.05f)
            .texOffs(14, 6).addBox(-1.3f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.5236f, 0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.914f, -1.45f, -0.425f, 2.014f, 2.9f, 0.85f)
            .texOffs(0, 10).addBox(-1.914f, -1.0f, -0.475f, 1.664f, 2.05f, 0.05f), PartPose.offsetAndRotation(-1.848f, -0.456f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.782f, -0.9f, -0.35f, 1.882f, 1.8f, 0.7f)
            .texOffs(25, 10).addBox(-1.782f, -0.45f, -0.4f, 1.532f, 0.95f, 0.05f), PartPose.offsetAndRotation(-1.914f, -0.348f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(15, 10).addBox(-1.32f, -0.4f, -0.25f, 1.42f, 0.8f, 0.5f), PartPose.offsetAndRotation(-1.782f, -0.216f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.9f, -0.5f, 1.948f, 3.8f, 1.0f)
            .texOffs(5, 10).addBox(0.25f, -1.45f, -0.55f, 1.598f, 2.95f, 0.05f)
            .texOffs(20, 6).addBox(0.0f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.5236f, -0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(0.0f, -1.45f, -0.425f, 2.014f, 2.9f, 0.85f)
            .texOffs(10, 10).addBox(0.25f, -1.0f, -0.475f, 1.664f, 2.05f, 0.05f), PartPose.offsetAndRotation(1.848f, -0.456f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(7, 6).addBox(0.0f, -0.9f, -0.35f, 1.882f, 1.8f, 0.7f)
            .texOffs(0, 14).addBox(0.25f, -0.45f, -0.4f, 1.532f, 0.95f, 0.05f), PartPose.offsetAndRotation(1.914f, -0.348f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(20, 10).addBox(0.0f, -0.4f, -0.25f, 1.42f, 0.8f, 0.5f), PartPose.offsetAndRotation(1.782f, -0.216f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.94f, -1.995f, -0.5f, 3.04f, 3.99f, 1.0f)
            .texOffs(9, 6).addBox(-2.94f, -1.545f, -0.55f, 2.69f, 3.14f, 0.05f)
            .texOffs(23, 11).addBox(-1.3f, 1.895f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.5236f, 0.6632f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-3.045f, -1.5225f, -0.425f, 3.145f, 3.045f, 0.85f)
            .texOffs(9, 11).addBox(-3.045f, -1.0725f, -0.475f, 2.795f, 2.195f, 0.05f), PartPose.offsetAndRotation(-2.94f, -0.4788f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(23, 6).addBox(-2.835f, -0.945f, -0.35f, 2.935f, 1.89f, 0.7f)
            .texOffs(6, 15).addBox(-2.835f, -0.495f, -0.4f, 2.585f, 1.04f, 0.05f), PartPose.offsetAndRotation(-3.045f, -0.3654f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(13, 15).addBox(-2.1f, -0.42f, -0.25f, 2.2f, 0.84f, 0.5f), PartPose.offsetAndRotation(-2.835f, -0.2268f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(10, 0).addBox(0.0f, -1.995f, -0.5f, 3.04f, 3.99f, 1.0f)
            .texOffs(16, 6).addBox(0.25f, -1.545f, -0.55f, 2.69f, 3.14f, 0.05f)
            .texOffs(0, 15).addBox(0.0f, 1.895f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.5236f, -0.6632f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(0.0f, -1.5225f, -0.425f, 3.145f, 3.045f, 0.85f)
            .texOffs(16, 11).addBox(0.25f, -1.0725f, -0.475f, 2.795f, 2.195f, 0.05f), PartPose.offsetAndRotation(2.94f, -0.4788f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(0, 11).addBox(0.0f, -0.945f, -0.35f, 2.935f, 1.89f, 0.7f)
            .texOffs(20, 15).addBox(0.25f, -0.495f, -0.4f, 2.585f, 1.04f, 0.05f), PartPose.offsetAndRotation(3.045f, -0.3654f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(0, 19).addBox(0.0f, -0.42f, -0.25f, 2.2f, 0.84f, 0.5f), PartPose.offsetAndRotation(2.835f, -0.2268f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.8f, -2.565f, -0.5f, 2.9f, 5.13f, 1.0f)
            .texOffs(9, 8).addBox(-2.8f, -2.115f, -0.55f, 2.55f, 4.28f, 0.05f)
            .texOffs(22, 14).addBox(-1.3f, 2.465f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.5236f, 0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.9f, -1.9575f, -0.425f, 3.0f, 3.915f, 0.85f)
            .texOffs(8, 14).addBox(-2.9f, -1.5075f, -0.475f, 2.65f, 3.065f, 0.05f), PartPose.offsetAndRotation(-2.8f, -0.6156f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(23, 8).addBox(-2.7f, -1.215f, -0.35f, 2.8f, 2.43f, 0.7f)
            .texOffs(20, 19).addBox(-2.7f, -0.765f, -0.4f, 2.45f, 1.58f, 0.05f), PartPose.offsetAndRotation(-2.9f, -0.4698f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(6, 19).addBox(-2.0f, -0.54f, -0.25f, 2.1f, 1.08f, 0.5f), PartPose.offsetAndRotation(-2.7f, -0.2916f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -2.565f, -0.5f, 2.9f, 5.13f, 1.0f)
            .texOffs(16, 8).addBox(0.25f, -2.115f, -0.55f, 2.55f, 4.28f, 0.05f)
            .texOffs(0, 19).addBox(0.0f, 2.465f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.5236f, -0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 8).addBox(0.0f, -1.9575f, -0.425f, 3.0f, 3.915f, 0.85f)
            .texOffs(15, 14).addBox(0.25f, -1.5075f, -0.475f, 2.65f, 3.065f, 0.05f), PartPose.offsetAndRotation(2.8f, -0.6156f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(0, 14).addBox(0.0f, -1.215f, -0.35f, 2.8f, 2.43f, 0.7f)
            .texOffs(26, 19).addBox(0.25f, -0.765f, -0.4f, 2.45f, 1.58f, 0.05f), PartPose.offsetAndRotation(2.9f, -0.4698f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(13, 19).addBox(0.0f, -0.54f, -0.25f, 2.1f, 1.08f, 0.5f), PartPose.offsetAndRotation(2.7f, -0.2916f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.136f, -1.805f, -0.5f, 3.236f, 3.61f, 1.0f)
            .texOffs(0, 11).addBox(-3.136f, -1.355f, -0.55f, 2.886f, 2.76f, 0.05f)
            .texOffs(14, 11).addBox(-1.3f, 1.705f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.9076f, 0.1396f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-3.248f, -1.3775f, -0.425f, 3.348f, 2.755f, 0.85f)
            .texOffs(0, 15).addBox(-3.248f, -0.9275f, -0.475f, 2.998f, 1.905f, 0.05f), PartPose.offsetAndRotation(-3.136f, -0.4332f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-3.024f, -0.855f, -0.35f, 3.124f, 1.71f, 0.7f)
            .texOffs(0, 18).addBox(-3.024f, -0.405f, -0.4f, 2.774f, 0.86f, 0.05f), PartPose.offsetAndRotation(-3.248f, -0.3306f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(16, 15).addBox(-2.24f, -0.38f, -0.25f, 2.34f, 0.76f, 0.5f), PartPose.offsetAndRotation(-3.024f, -0.2052f, 0.0f, 0.0f, 0.0314f, 0.0524f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(10, 0).addBox(0.0f, -1.805f, -0.5f, 3.236f, 3.61f, 1.0f)
            .texOffs(7, 11).addBox(0.25f, -1.355f, -0.55f, 2.886f, 2.76f, 0.05f)
            .texOffs(20, 11).addBox(0.0f, 1.705f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.9076f, -0.1396f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(0.0f, -1.3775f, -0.425f, 3.348f, 2.755f, 0.85f)
            .texOffs(8, 15).addBox(0.25f, -0.9275f, -0.475f, 2.998f, 1.905f, 0.05f), PartPose.offsetAndRotation(3.136f, -0.4332f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(19, 6).addBox(0.0f, -0.855f, -0.35f, 3.124f, 1.71f, 0.7f)
            .texOffs(7, 18).addBox(0.25f, -0.405f, -0.4f, 2.774f, 0.86f, 0.05f), PartPose.offsetAndRotation(3.248f, -0.3306f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(23, 15).addBox(0.0f, -0.38f, -0.25f, 2.34f, 0.76f, 0.5f), PartPose.offsetAndRotation(3.024f, -0.2052f, 0.0f, 0.0f, -0.0314f, -0.0524f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_goblin_swept__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.024f, -1.9f, -0.5f, 3.124f, 3.8f, 1.0f)
            .texOffs(0, 11).addBox(-3.024f, -1.45f, -0.55f, 2.774f, 2.95f, 0.05f)
            .texOffs(0, 15).addBox(-1.3f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.5236f, -0.4189f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-3.132f, -1.45f, -0.425f, 3.232f, 2.9f, 0.85f)
            .texOffs(7, 11).addBox(-3.132f, -1.0f, -0.475f, 2.882f, 2.05f, 0.05f), PartPose.offsetAndRotation(-3.024f, -0.456f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-2.916f, -0.9f, -0.35f, 3.016f, 1.8f, 0.7f)
            .texOffs(0, 19).addBox(-2.916f, -0.45f, -0.4f, 2.666f, 0.95f, 0.05f), PartPose.offsetAndRotation(-3.132f, -0.348f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_r_3", CubeListBuilder.create()
            .texOffs(12, 15).addBox(-2.16f, -0.4f, -0.25f, 2.26f, 0.8f, 0.5f), PartPose.offsetAndRotation(-2.916f, -0.216f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(10, 0).addBox(0.0f, -1.9f, -0.5f, 3.124f, 3.8f, 1.0f)
            .texOffs(14, 11).addBox(0.25f, -1.45f, -0.55f, 2.774f, 2.95f, 0.05f)
            .texOffs(6, 15).addBox(0.0f, 1.8f, -0.45f, 1.3f, 1.17f, 0.9f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.5236f, 0.4189f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(0.0f, -1.45f, -0.425f, 3.232f, 2.9f, 0.85f)
            .texOffs(21, 11).addBox(0.25f, -1.0f, -0.475f, 2.882f, 2.05f, 0.05f), PartPose.offsetAndRotation(3.024f, -0.456f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        PartDefinition part6 = part5.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(19, 6).addBox(0.0f, -0.9f, -0.35f, 3.016f, 1.8f, 0.7f)
            .texOffs(7, 19).addBox(0.25f, -0.45f, -0.4f, 2.666f, 0.95f, 0.05f), PartPose.offsetAndRotation(3.132f, -0.348f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        PartDefinition part7 = part6.addOrReplaceChild("ear_l_3", CubeListBuilder.create()
            .texOffs(19, 15).addBox(0.0f, -0.4f, -0.25f, 2.26f, 0.8f, 0.5f), PartPose.offsetAndRotation(2.916f, -0.216f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.584f, -1.25f, -0.5f, 1.684f, 2.5f, 1.0f)
            .texOffs(6, 5).addBox(-1.584f, -0.8f, -0.55f, 1.334f, 1.65f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.4538f, 0.3142f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.452f, -0.85f, -0.45f, 1.552f, 1.7f, 0.9f)
            .texOffs(14, 5).addBox(-1.452f, -0.4f, -0.5f, 1.202f, 0.85f, 0.05f), PartPose.offsetAndRotation(-1.584f, -0.3f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(26, 0).addBox(-1.32f, -0.45f, -0.4f, 1.42f, 0.9f, 0.8f), PartPose.offsetAndRotation(-1.452f, -0.204f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.25f, -0.5f, 1.684f, 2.5f, 1.0f)
            .texOffs(10, 5).addBox(0.25f, -0.8f, -0.55f, 1.334f, 1.65f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.4538f, -0.3142f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(0.0f, -0.85f, -0.45f, 1.552f, 1.7f, 0.9f)
            .texOffs(18, 5).addBox(0.25f, -0.4f, -0.5f, 1.202f, 0.85f, 0.05f), PartPose.offsetAndRotation(1.584f, -0.3f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.45f, -0.4f, 1.42f, 0.9f, 0.8f), PartPose.offsetAndRotation(1.452f, -0.204f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.52f, -1.3125f, -0.5f, 2.62f, 2.625f, 1.0f)
            .texOffs(22, 5).addBox(-2.52f, -0.8625f, -0.55f, 2.27f, 1.775f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.4538f, 0.8378f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.31f, -0.8925f, -0.45f, 2.41f, 1.785f, 0.9f)
            .texOffs(6, 9).addBox(-2.31f, -0.4425f, -0.5f, 2.06f, 0.935f, 0.05f), PartPose.offsetAndRotation(-2.52f, -0.315f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(8, 5).addBox(-2.1f, -0.4725f, -0.4f, 2.2f, 0.945f, 0.8f), PartPose.offsetAndRotation(-2.31f, -0.2142f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -1.3125f, -0.5f, 2.62f, 2.625f, 1.0f)
            .texOffs(0, 9).addBox(0.25f, -0.8625f, -0.55f, 2.27f, 1.775f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.4538f, -0.8378f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.8925f, -0.45f, 2.41f, 1.785f, 0.9f)
            .texOffs(12, 9).addBox(0.25f, -0.4425f, -0.5f, 2.06f, 0.935f, 0.05f), PartPose.offsetAndRotation(2.52f, -0.315f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(15, 5).addBox(0.0f, -0.4725f, -0.4f, 2.2f, 0.945f, 0.8f), PartPose.offsetAndRotation(2.31f, -0.2142f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, -1.6875f, -0.5f, 2.5f, 3.375f, 1.0f)
            .texOffs(14, 6).addBox(-2.4f, -1.2375f, -0.55f, 2.15f, 2.525f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.4538f, 0.3142f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-2.2f, -1.1475f, -0.45f, 2.3f, 2.295f, 0.9f)
            .texOffs(26, 6).addBox(-2.2f, -0.6975f, -0.5f, 1.95f, 1.445f, 0.05f), PartPose.offsetAndRotation(-2.4f, -0.405f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-2.0f, -0.6075f, -0.4f, 2.1f, 1.215f, 0.8f), PartPose.offsetAndRotation(-2.2f, -0.2754f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(8, 0).addBox(0.0f, -1.6875f, -0.5f, 2.5f, 3.375f, 1.0f)
            .texOffs(20, 6).addBox(0.25f, -1.2375f, -0.55f, 2.15f, 2.525f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.4538f, -0.3142f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(24, 0).addBox(0.0f, -1.1475f, -0.45f, 2.3f, 2.295f, 0.9f)
            .texOffs(0, 10).addBox(0.25f, -0.6975f, -0.5f, 1.95f, 1.445f, 0.05f), PartPose.offsetAndRotation(2.4f, -0.405f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(7, 6).addBox(0.0f, -0.6075f, -0.4f, 2.1f, 1.215f, 0.8f), PartPose.offsetAndRotation(2.2f, -0.2754f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.688f, -1.1875f, -0.5f, 2.788f, 2.375f, 1.0f)
            .texOffs(24, 5).addBox(-2.688f, -0.7375f, -0.55f, 2.438f, 1.525f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.9076f, 0.3142f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.464f, -0.8075f, -0.45f, 2.564f, 1.615f, 0.9f)
            .texOffs(6, 9).addBox(-2.464f, -0.3575f, -0.5f, 2.214f, 0.765f, 0.05f), PartPose.offsetAndRotation(-2.688f, -0.285f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(8, 5).addBox(-2.24f, -0.4275f, -0.4f, 2.34f, 0.855f, 0.8f), PartPose.offsetAndRotation(-2.464f, -0.1938f, 0.0f, 0.0f, 0.0419f, 0.0698f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -1.1875f, -0.5f, 2.788f, 2.375f, 1.0f)
            .texOffs(0, 9).addBox(0.25f, -0.7375f, -0.55f, 2.438f, 1.525f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.9076f, -0.3142f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.8075f, -0.45f, 2.564f, 1.615f, 0.9f)
            .texOffs(12, 9).addBox(0.25f, -0.3575f, -0.5f, 2.214f, 0.765f, 0.05f), PartPose.offsetAndRotation(2.688f, -0.285f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(16, 5).addBox(0.0f, -0.4275f, -0.4f, 2.34f, 0.855f, 0.8f), PartPose.offsetAndRotation(2.464f, -0.1938f, 0.0f, 0.0f, -0.0419f, -0.0698f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_elf_tapered__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.592f, -1.25f, -0.5f, 2.692f, 2.5f, 1.0f)
            .texOffs(24, 5).addBox(-2.592f, -0.8f, -0.55f, 2.342f, 1.65f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.4538f, -0.4189f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.376f, -0.85f, -0.45f, 2.476f, 1.7f, 0.9f)
            .texOffs(6, 9).addBox(-2.376f, -0.4f, -0.5f, 2.126f, 0.85f, 0.05f), PartPose.offsetAndRotation(-2.592f, -0.3f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(8, 5).addBox(-2.16f, -0.45f, -0.4f, 2.26f, 0.9f, 0.8f), PartPose.offsetAndRotation(-2.376f, -0.204f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -1.25f, -0.5f, 2.692f, 2.5f, 1.0f)
            .texOffs(0, 9).addBox(0.25f, -0.8f, -0.55f, 2.342f, 1.65f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.4538f, 0.4189f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.85f, -0.45f, 2.476f, 1.7f, 0.9f)
            .texOffs(12, 9).addBox(0.25f, -0.4f, -0.5f, 2.126f, 0.85f, 0.05f), PartPose.offsetAndRotation(2.592f, -0.3f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(16, 5).addBox(0.0f, -0.45f, -0.4f, 2.26f, 0.9f, 0.8f), PartPose.offsetAndRotation(2.376f, -0.204f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.056f, -1.35f, -0.45f, 1.156f, 2.7f, 0.9f)
            .texOffs(0, 5).addBox(-1.056f, -0.9f, -0.5f, 0.806f, 1.85f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.3142f, 0.6283f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.056f, -0.9f, -0.375f, 1.156f, 1.8f, 0.75f)
            .texOffs(6, 5).addBox(-1.056f, -0.45f, -0.425f, 0.806f, 0.95f, 0.05f), PartPose.offsetAndRotation(-1.056f, -0.324f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-0.858f, -0.4f, -0.275f, 0.958f, 0.8f, 0.55f), PartPose.offsetAndRotation(-1.056f, -0.216f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(6, 0).addBox(0.0f, -1.35f, -0.45f, 1.156f, 2.7f, 0.9f)
            .texOffs(3, 5).addBox(0.25f, -0.9f, -0.5f, 0.806f, 1.85f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.3142f, -0.6283f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(0.0f, -0.9f, -0.375f, 1.156f, 1.8f, 0.75f)
            .texOffs(9, 5).addBox(0.25f, -0.45f, -0.425f, 0.806f, 0.95f, 0.05f), PartPose.offsetAndRotation(1.056f, -0.324f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(27, 0).addBox(0.0f, -0.4f, -0.275f, 0.958f, 0.8f, 0.55f), PartPose.offsetAndRotation(1.056f, -0.216f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.68f, -1.4175f, -0.45f, 1.78f, 2.835f, 0.9f)
            .texOffs(28, 0).addBox(-1.68f, -0.9675f, -0.5f, 1.43f, 1.985f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.3142f, 1.1519f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.68f, -0.945f, -0.375f, 1.78f, 1.89f, 0.75f)
            .texOffs(16, 5).addBox(-1.68f, -0.495f, -0.425f, 1.43f, 1.04f, 0.05f), PartPose.offsetAndRotation(-1.68f, -0.3402f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(4, 5).addBox(-1.365f, -0.42f, -0.275f, 1.465f, 0.84f, 0.55f), PartPose.offsetAndRotation(-1.68f, -0.2268f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.4175f, -0.45f, 1.78f, 2.835f, 0.9f)
            .texOffs(0, 5).addBox(0.25f, -0.9675f, -0.5f, 1.43f, 1.985f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.3142f, -1.1519f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(0.0f, -0.945f, -0.375f, 1.78f, 1.89f, 0.75f)
            .texOffs(20, 5).addBox(0.25f, -0.495f, -0.425f, 1.43f, 1.04f, 0.05f), PartPose.offsetAndRotation(1.68f, -0.3402f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(10, 5).addBox(0.0f, -0.42f, -0.275f, 1.465f, 0.84f, 0.55f), PartPose.offsetAndRotation(1.68f, -0.2268f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.6f, -1.8225f, -0.45f, 1.7f, 3.645f, 0.9f)
            .texOffs(26, 0).addBox(-1.6f, -1.3725f, -0.5f, 1.35f, 2.795f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.3142f, 0.6283f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.6f, -1.215f, -0.375f, 1.7f, 2.43f, 0.75f)
            .texOffs(14, 6).addBox(-1.6f, -0.765f, -0.425f, 1.35f, 1.58f, 0.05f), PartPose.offsetAndRotation(-1.6f, -0.4374f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(4, 6).addBox(-1.3f, -0.54f, -0.275f, 1.4f, 1.08f, 0.55f), PartPose.offsetAndRotation(-1.6f, -0.2916f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.8225f, -0.45f, 1.7f, 3.645f, 0.9f)
            .texOffs(0, 6).addBox(0.25f, -1.3725f, -0.5f, 1.35f, 2.795f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.3142f, -0.6283f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(0.0f, -1.215f, -0.375f, 1.7f, 2.43f, 0.75f)
            .texOffs(18, 6).addBox(0.25f, -0.765f, -0.425f, 1.35f, 1.58f, 0.05f), PartPose.offsetAndRotation(1.6f, -0.4374f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(9, 6).addBox(0.0f, -0.54f, -0.275f, 1.4f, 1.08f, 0.55f), PartPose.offsetAndRotation(1.6f, -0.2916f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.792f, -1.2825f, -0.45f, 1.892f, 2.565f, 0.9f)
            .texOffs(12, 5).addBox(-1.792f, -0.8325f, -0.5f, 1.542f, 1.715f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.9076f, 0.6283f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.792f, -0.855f, -0.375f, 1.892f, 1.71f, 0.75f)
            .texOffs(22, 5).addBox(-1.792f, -0.405f, -0.425f, 1.542f, 0.86f, 0.05f), PartPose.offsetAndRotation(-1.792f, -0.3078f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-1.456f, -0.38f, -0.275f, 1.556f, 0.76f, 0.55f), PartPose.offsetAndRotation(-1.792f, -0.2052f, 0.0f, 0.0f, 0.0628f, 0.1047f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.2825f, -0.45f, 1.892f, 2.565f, 0.9f)
            .texOffs(17, 5).addBox(0.25f, -0.8325f, -0.5f, 1.542f, 1.715f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.9076f, -0.6283f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(0.0f, -0.855f, -0.375f, 1.892f, 1.71f, 0.75f)
            .texOffs(27, 5).addBox(0.25f, -0.405f, -0.425f, 1.542f, 0.86f, 0.05f), PartPose.offsetAndRotation(1.792f, -0.3078f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(6, 5).addBox(0.0f, -0.38f, -0.275f, 1.556f, 0.76f, 0.55f), PartPose.offsetAndRotation(1.792f, -0.2052f, 0.0f, 0.0f, -0.0628f, -0.1047f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_vampire_pointed__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.728f, -1.35f, -0.45f, 1.828f, 2.7f, 0.9f)
            .texOffs(12, 5).addBox(-1.728f, -0.9f, -0.5f, 1.478f, 1.85f, 0.05f), PartPose.offsetAndRotation(-3.9f, -4.2f, -0.2f, 0.0f, 0.3142f, -0.4189f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.728f, -0.9f, -0.375f, 1.828f, 1.8f, 0.75f)
            .texOffs(22, 5).addBox(-1.728f, -0.45f, -0.425f, 1.478f, 0.95f, 0.05f), PartPose.offsetAndRotation(-1.728f, -0.324f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part2 = part1.addOrReplaceChild("ear_r_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-1.404f, -0.4f, -0.275f, 1.504f, 0.8f, 0.55f), PartPose.offsetAndRotation(-1.728f, -0.216f, 0.0f, 0.0f, -0.0733f, -0.1222f));
        PartDefinition part3 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(7, 0).addBox(0.0f, -1.35f, -0.45f, 1.828f, 2.7f, 0.9f)
            .texOffs(17, 5).addBox(0.25f, -0.9f, -0.5f, 1.478f, 1.85f, 0.05f), PartPose.offsetAndRotation(3.9f, -4.2f, -0.2f, 0.0f, -0.3142f, 0.4189f));
        PartDefinition part4 = part3.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(0.0f, -0.9f, -0.375f, 1.828f, 1.8f, 0.75f)
            .texOffs(27, 5).addBox(0.25f, -0.45f, -0.425f, 1.478f, 0.95f, 0.05f), PartPose.offsetAndRotation(1.728f, -0.324f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_2", CubeListBuilder.create()
            .texOffs(6, 5).addBox(0.0f, -0.4f, -0.275f, 1.504f, 0.8f, 0.55f), PartPose.offsetAndRotation(1.728f, -0.216f, 0.0f, 0.0f, 0.0733f, 0.1222f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8f, -0.6f, -1.1f, 1.8f, 1.0f, 2.2f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, -0.2094f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.425f, -0.4f, -0.88f, 1.425f, 0.9f, 1.76f), PartPose.offsetAndRotation(-1.65f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(9, 0).addBox(0.0f, -0.6f, -1.1f, 1.8f, 1.0f, 2.2f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, 0.2094f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(0.0f, -0.4f, -0.88f, 1.425f, 0.9f, 1.76f), PartPose.offsetAndRotation(1.65f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.64f, -0.6f, -1.4f, 2.64f, 1.0f, 2.8f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, 0.384f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-2.09f, -0.4f, -1.12f, 2.09f, 0.9f, 2.24f), PartPose.offsetAndRotation(-2.42f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(0.0f, -0.6f, -1.4f, 2.64f, 1.0f, 2.8f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, -0.384f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(10, 5).addBox(0.0f, -0.4f, -1.12f, 2.09f, 0.9f, 2.24f), PartPose.offsetAndRotation(2.42f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, -0.6f, -1.85f, 2.4f, 1.0f, 3.7f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, -0.2094f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.9f, -0.4f, -1.48f, 1.9f, 0.9f, 2.96f), PartPose.offsetAndRotation(-2.2f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(14, 0).addBox(0.0f, -0.6f, -1.85f, 2.4f, 1.0f, 3.7f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, 0.2094f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(11, 6).addBox(0.0f, -0.4f, -1.48f, 1.9f, 0.9f, 2.96f), PartPose.offsetAndRotation(2.2f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.88f, -0.6f, -1.3f, 2.88f, 1.0f, 2.6f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, 0.0698f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-2.28f, -0.4f, -1.04f, 2.28f, 0.9f, 2.08f), PartPose.offsetAndRotation(-2.64f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(12, 0).addBox(0.0f, -0.6f, -1.3f, 2.88f, 1.0f, 2.6f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, -0.0698f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(10, 5).addBox(0.0f, -0.4f, -1.04f, 2.28f, 0.9f, 2.08f), PartPose.offsetAndRotation(2.64f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_orc_pointed__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.88f, -0.6f, -1.4f, 2.88f, 1.0f, 2.8f), PartPose.offsetAndRotation(-4.5f, -7.6f, -1.4f, 0.0f, 0.2094f, -0.5585f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-2.28f, -0.4f, -1.12f, 2.28f, 0.9f, 2.24f), PartPose.offsetAndRotation(-2.64f, -0.2f, 0.0f, 0.0f, 0.0f, -1.0123f));
        PartDefinition part2 = root.addOrReplaceChild("ear_l", CubeListBuilder.create()
            .texOffs(13, 0).addBox(0.0f, -0.6f, -1.4f, 2.88f, 1.0f, 2.8f), PartPose.offsetAndRotation(4.5f, -7.6f, -1.4f, 0.0f, -0.2094f, 0.5585f));
        PartDefinition part3 = part2.addOrReplaceChild("ear_l_1", CubeListBuilder.create()
            .texOffs(11, 5).addBox(0.0f, -0.4f, -1.12f, 2.28f, 0.9f, 2.24f), PartPose.offsetAndRotation(2.64f, -0.2f, 0.0f, 0.0f, 0.0f, 1.0123f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, 0.4887f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.34f, -1.0f, -0.0f, 4.34f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-3.5f, -0.95f, -0.05f, 3.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(9, 4).addBox(-2.66f, -0.85f, -0.1f, 2.66f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, -0.4887f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(10, 0).addBox(0.0f, -1.0f, -0.0f, 4.34f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(0, 4).addBox(0.0f, -0.95f, -0.05f, 3.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(16, 4).addBox(0.0f, -0.85f, -0.1f, 2.66f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, 0.9425f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.82f, -1.0f, -0.0f, 6.82f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(0, 4).addBox(-5.5f, -0.95f, -0.05f, 5.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-4.18f, -0.85f, -0.1f, 4.18f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, -0.9425f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(15, 0).addBox(0.0f, -1.0f, -0.0f, 6.82f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(13, 4).addBox(0.0f, -0.95f, -0.05f, 5.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(10, 7).addBox(0.0f, -0.85f, -0.1f, 4.18f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, 0.4887f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-8.06f, -1.0f, -0.0f, 8.06f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-6.5f, -0.95f, -0.05f, 6.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-4.94f, -0.85f, -0.1f, 4.94f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, -0.4887f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(0, 4).addBox(0.0f, -1.0f, -0.0f, 8.06f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(15, 8).addBox(0.0f, -0.95f, -0.05f, 6.5f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(11, 11).addBox(0.0f, -0.85f, -0.1f, 4.94f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, 0.3142f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-7.13f, -1.0f, -0.0f, 7.13f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(0, 4).addBox(-5.75f, -0.95f, -0.05f, 5.75f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-4.37f, -0.85f, -0.1f, 4.37f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, -0.3142f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(16, 0).addBox(0.0f, -1.0f, -0.0f, 7.13f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(13, 4).addBox(0.0f, -0.95f, -0.05f, 5.75f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(10, 7).addBox(0.0f, -0.85f, -0.1f, 4.37f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_harpy_tufts__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7f, -5.6f, 0.2f, 0.0f, 0.5934f, -0.4189f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_f0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.51f, -1.0f, -0.0f, 6.51f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_f1", CubeListBuilder.create()
            .texOffs(0, 4).addBox(-5.25f, -0.95f, -0.05f, 5.25f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_f2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-3.99f, -0.85f, -0.1f, 3.99f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, -0.6981f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l", CubeListBuilder.create(), PartPose.offsetAndRotation(3.7f, -5.6f, 0.2f, 0.0f, -0.5934f, 0.4189f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_f0", CubeListBuilder.create()
            .texOffs(15, 0).addBox(0.0f, -1.0f, -0.0f, 6.51f, 2.0f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_f1", CubeListBuilder.create()
            .texOffs(12, 4).addBox(0.0f, -0.95f, -0.05f, 5.25f, 1.9f, 0.02f), PartPose.offsetAndRotation(0.0f, 0.7f, 0.1f, 0.0f, 0.0f, 0.3491f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_f2", CubeListBuilder.create()
            .texOffs(10, 7).addBox(0.0f, -0.85f, -0.1f, 3.99f, 1.7f, 0.02f), PartPose.offsetAndRotation(0.0f, 1.4f, 0.2f, 0.0f, 0.0f, 0.6981f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_merfolk_fins__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.8f, -2.852f, 0.0f, 4.8f, 4.6f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.5236f, 0.2793f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-4.56f, -0.28f, -0.28f, 4.56f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(12, 6).addBox(-4.8f, -0.28f, -0.28f, 4.8f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-4.128f, -0.28f, -0.28f, 4.128f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(11, 0).addBox(0.0f, -2.852f, 0.0f, 4.8f, 4.6f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.5236f, -0.2793f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(0, 9).addBox(0.0f, -0.28f, -0.28f, 4.56f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(12, 9).addBox(0.0f, -0.28f, -0.28f, 4.8f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(11, 12).addBox(0.0f, -0.28f, -0.28f, 4.128f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_merfolk_fins__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.6f, -4.836f, 0.0f, 6.6f, 7.8f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.5236f, 0.5934f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-6.27f, -0.28f, -0.28f, 6.27f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-6.6f, -0.28f, -0.28f, 6.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-5.676f, -0.28f, -0.28f, 5.676f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(15, 0).addBox(0.0f, -4.836f, 0.0f, 6.6f, 7.8f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.5236f, -0.5934f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(15, 12).addBox(0.0f, -0.28f, -0.28f, 6.27f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(16, 9).addBox(0.0f, -0.28f, -0.28f, 6.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(14, 15).addBox(0.0f, -0.28f, -0.28f, 5.676f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_merfolk_fins__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-8.0f, -4.34f, 0.0f, 8.0f, 7.0f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.5236f, 0.2793f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(19, 9).addBox(-7.6f, -0.28f, -0.28f, 7.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-8.0f, -0.28f, -0.28f, 8.0f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-6.88f, -0.28f, -0.28f, 6.88f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(18, 0).addBox(0.0f, -4.34f, 0.0f, 8.0f, 7.0f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.5236f, -0.2793f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(37, 9).addBox(0.0f, -0.28f, -0.28f, 7.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(0, 9).addBox(0.0f, -0.28f, -0.28f, 8.0f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(16, 12).addBox(0.0f, -0.28f, -0.28f, 6.88f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition ears_merfolk_fins__swept() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-7.0f, -3.72f, 0.0f, 7.0f, 6.0f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.9774f, 0.2443f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-6.65f, -0.28f, -0.28f, 6.65f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-7.0f, -0.28f, -0.28f, 7.0f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-6.02f, -0.28f, -0.28f, 6.02f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(16, 0).addBox(0.0f, -3.72f, 0.0f, 7.0f, 6.0f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.9774f, -0.2443f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(16, 14).addBox(0.0f, -0.28f, -0.28f, 6.65f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(0, 11).addBox(0.0f, -0.28f, -0.28f, 7.0f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(15, 17).addBox(0.0f, -0.28f, -0.28f, 6.02f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition ears_merfolk_fins__droop() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("ear_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.6f, -3.72f, 0.0f, 6.6f, 6.0f, 0.02f), PartPose.offsetAndRotation(-3.9f, -4.2f, 0.0f, 0.0f, 0.5236f, -0.384f));
        PartDefinition part1 = part0.addOrReplaceChild("ear_r_ray6", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-6.27f, -0.28f, -0.28f, 6.27f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5934f));
        PartDefinition part2 = part0.addOrReplaceChild("ear_r_ray32", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-6.6f, -0.28f, -0.28f, 6.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("ear_r_ray60", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-5.676f, -0.28f, -0.28f, 5.676f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3491f));
        PartDefinition part4 = root.addOrReplaceChild("ear_l_0", CubeListBuilder.create()
            .texOffs(15, 0).addBox(0.0f, -3.72f, 0.0f, 6.6f, 6.0f, 0.02f), PartPose.offsetAndRotation(3.9f, -4.2f, 0.0f, 0.0f, -0.5236f, 0.384f));
        PartDefinition part5 = part4.addOrReplaceChild("ear_l_ray6", CubeListBuilder.create()
            .texOffs(15, 11).addBox(0.0f, -0.28f, -0.28f, 6.27f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.5934f));
        PartDefinition part6 = part4.addOrReplaceChild("ear_l_ray32", CubeListBuilder.create()
            .texOffs(16, 8).addBox(0.0f, -0.28f, -0.28f, 6.6f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part7 = part4.addOrReplaceChild("ear_l_ray60", CubeListBuilder.create()
            .texOffs(14, 14).addBox(0.0f, -0.28f, -0.28f, 5.676f, 0.56f, 0.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3491f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_dual__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.8075f, -0.8775f, -0.8075f, 1.615f, 1.0575f, 1.615f), PartPose.offsetAndRotation(-2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, -0.1745f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.646f, -0.8775f, -0.646f, 1.292f, 1.0575f, 1.292f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(23, 0).addBox(-0.6887f, -0.8389f, -0.6887f, 1.3775f, 1.0189f, 1.3775f), PartPose.offsetAndRotation(0.0f, -0.8775f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(14, 4).addBox(-0.551f, -0.8389f, -0.551f, 1.102f, 1.0189f, 1.102f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(20, 4).addBox(-0.57f, -0.8003f, -0.57f, 1.14f, 0.9803f, 1.14f), PartPose.offsetAndRotation(0.0f, -0.8389f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(6, 8).addBox(-0.456f, -0.8003f, -0.456f, 0.912f, 0.9803f, 0.912f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(11, 8).addBox(-0.4513f, -0.7617f, -0.4513f, 0.9025f, 0.9417f, 0.9025f), PartPose.offsetAndRotation(0.0f, -0.8003f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(26, 8).addBox(-0.3325f, -0.7231f, -0.3325f, 0.665f, 0.9031f, 0.665f), PartPose.offsetAndRotation(0.0f, -0.7617f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part8 = part7.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(4, 12).addBox(-0.2137f, -0.6845f, -0.2137f, 0.4275f, 0.8645f, 0.4275f), PartPose.offsetAndRotation(0.0f, -0.7231f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part9 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-0.8075f, -0.8775f, -0.8075f, 1.615f, 1.0575f, 1.615f), PartPose.offsetAndRotation(2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, 0.1745f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 4).addBox(-0.646f, -0.8775f, -0.646f, 1.292f, 1.0575f, 1.292f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part11 = part9.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(7, 4).addBox(-0.6887f, -0.8389f, -0.6887f, 1.3775f, 1.0189f, 1.3775f), PartPose.offsetAndRotation(0.0f, -0.8775f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(26, 4).addBox(-0.551f, -0.8389f, -0.551f, 1.102f, 1.0189f, 1.102f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part13 = part11.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.57f, -0.8003f, -0.57f, 1.14f, 0.9803f, 1.14f), PartPose.offsetAndRotation(0.0f, -0.8389f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(16, 8).addBox(-0.456f, -0.8003f, -0.456f, 0.912f, 0.9803f, 0.912f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(21, 8).addBox(-0.4513f, -0.7617f, -0.4513f, 0.9025f, 0.9417f, 0.9025f), PartPose.offsetAndRotation(0.0f, -0.8003f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.3325f, -0.7231f, -0.3325f, 0.665f, 0.9031f, 0.665f), PartPose.offsetAndRotation(0.0f, -0.7617f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(7, 12).addBox(-0.2137f, -0.6845f, -0.2137f, 0.4275f, 0.8645f, 0.4275f), PartPose.offsetAndRotation(0.0f, -0.7231f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_dual__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.85f, -1.89f, -0.85f, 1.7f, 2.07f, 1.7f), PartPose.offsetAndRotation(-2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, -0.1745f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.68f, -1.89f, -0.68f, 1.36f, 2.07f, 1.36f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(23, 0).addBox(-0.725f, -1.8068f, -0.725f, 1.45f, 1.9868f, 1.45f), PartPose.offsetAndRotation(0.0f, -1.89f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(14, 5).addBox(-0.58f, -1.8068f, -0.58f, 1.16f, 1.9868f, 1.16f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(20, 5).addBox(-0.6f, -1.7237f, -0.6f, 1.2f, 1.9037f, 1.2f), PartPose.offsetAndRotation(0.0f, -1.8068f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(6, 10).addBox(-0.48f, -1.7237f, -0.48f, 0.96f, 1.9037f, 0.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(11, 10).addBox(-0.475f, -1.6405f, -0.475f, 0.95f, 1.8205f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.7237f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(26, 10).addBox(-0.35f, -1.5574f, -0.35f, 0.7f, 1.7374f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.6405f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part8 = part7.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(4, 15).addBox(-0.225f, -1.4742f, -0.225f, 0.45f, 1.6542f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.5574f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part9 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-0.85f, -1.89f, -0.85f, 1.7f, 2.07f, 1.7f), PartPose.offsetAndRotation(2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, 0.1745f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.68f, -1.89f, -0.68f, 1.36f, 2.07f, 1.36f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part11 = part9.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(7, 5).addBox(-0.725f, -1.8068f, -0.725f, 1.45f, 1.9868f, 1.45f), PartPose.offsetAndRotation(0.0f, -1.89f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(26, 5).addBox(-0.58f, -1.8068f, -0.58f, 1.16f, 1.9868f, 1.16f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part13 = part11.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-0.6f, -1.7237f, -0.6f, 1.2f, 1.9037f, 1.2f), PartPose.offsetAndRotation(0.0f, -1.8068f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(16, 10).addBox(-0.48f, -1.7237f, -0.48f, 0.96f, 1.9037f, 0.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(21, 10).addBox(-0.475f, -1.6405f, -0.475f, 0.95f, 1.8205f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.7237f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.35f, -1.5574f, -0.35f, 0.7f, 1.7374f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.6405f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(7, 15).addBox(-0.225f, -1.4742f, -0.225f, 0.45f, 1.6542f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.5574f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_dual__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.19f, -1.377f, -1.19f, 2.38f, 1.557f, 2.38f), PartPose.offsetAndRotation(-2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, -0.1745f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(10, 5).addBox(-0.952f, -1.377f, -0.952f, 1.904f, 1.557f, 1.904f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.015f, -1.3164f, -1.015f, 2.03f, 1.4964f, 2.03f), PartPose.offsetAndRotation(0.0f, -1.377f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-0.812f, -1.3164f, -0.812f, 1.624f, 1.4964f, 1.624f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(8, 10).addBox(-0.84f, -1.2558f, -0.84f, 1.68f, 1.4358f, 1.68f), PartPose.offsetAndRotation(0.0f, -1.3164f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.672f, -1.2558f, -0.672f, 1.344f, 1.4358f, 1.344f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(7, 15).addBox(-0.665f, -1.1952f, -0.665f, 1.33f, 1.3752f, 1.33f), PartPose.offsetAndRotation(0.0f, -1.2558f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-0.532f, -1.1952f, -0.532f, 1.064f, 1.3752f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(12, 19).addBox(-0.49f, -1.1346f, -0.49f, 0.98f, 1.3146f, 0.98f), PartPose.offsetAndRotation(0.0f, -1.1952f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(22, 19).addBox(-0.315f, -1.0741f, -0.315f, 0.63f, 1.2541f, 0.63f), PartPose.offsetAndRotation(0.0f, -1.1346f, 0.0f, -0.2269f, 0.0f, 0.0611f));
        PartDefinition part10 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.19f, -1.377f, -1.19f, 2.38f, 1.557f, 2.38f), PartPose.offsetAndRotation(2.2f, -7.2f, -3.3f, 0.4189f, 0.0f, 0.1745f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(19, 5).addBox(-0.952f, -1.377f, -0.952f, 1.904f, 1.557f, 1.904f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-1.015f, -1.3164f, -1.015f, 2.03f, 1.4964f, 2.03f), PartPose.offsetAndRotation(0.0f, -1.377f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(16, 10).addBox(-0.812f, -1.3164f, -0.812f, 1.624f, 1.4964f, 1.624f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part14 = part12.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(24, 10).addBox(-0.84f, -1.2558f, -0.84f, 1.68f, 1.4358f, 1.68f), PartPose.offsetAndRotation(0.0f, -1.3164f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part15 = part14.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(14, 15).addBox(-0.672f, -1.2558f, -0.672f, 1.344f, 1.4358f, 1.344f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part16 = part14.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(21, 15).addBox(-0.665f, -1.1952f, -0.665f, 1.33f, 1.3752f, 1.33f), PartPose.offsetAndRotation(0.0f, -1.2558f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(6, 19).addBox(-0.532f, -1.1952f, -0.532f, 1.064f, 1.3752f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part18 = part16.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(17, 19).addBox(-0.49f, -1.1346f, -0.49f, 0.98f, 1.3146f, 0.98f), PartPose.offsetAndRotation(0.0f, -1.1952f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        PartDefinition part19 = part18.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(26, 19).addBox(-0.315f, -1.0741f, -0.315f, 0.63f, 1.2541f, 0.63f), PartPose.offsetAndRotation(0.0f, -1.1346f, 0.0f, -0.2269f, 0.0f, -0.0611f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_single__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_c_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.95f, -0.93f, -0.95f, 1.9f, 1.11f, 1.9f), PartPose.offsetAndRotation(0.0f, -7.0f, -3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_c_0r", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.76f, -0.93f, -0.76f, 1.52f, 1.11f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_c_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-0.825f, -0.8959f, -0.825f, 1.65f, 1.0759f, 1.65f), PartPose.offsetAndRotation(0.0f, -0.93f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_c_1r", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-0.66f, -0.8959f, -0.66f, 1.32f, 1.0759f, 1.32f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_c_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.7f, -0.8618f, -0.7f, 1.4f, 1.0418f, 1.4f), PartPose.offsetAndRotation(0.0f, -0.8959f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_c_2r", CubeListBuilder.create()
            .texOffs(7, 5).addBox(-0.56f, -0.8618f, -0.56f, 1.12f, 1.0418f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_c_3", CubeListBuilder.create()
            .texOffs(13, 5).addBox(-0.575f, -0.8277f, -0.575f, 1.15f, 1.0077f, 1.15f), PartPose.offsetAndRotation(0.0f, -0.8618f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_c_3r", CubeListBuilder.create()
            .texOffs(19, 5).addBox(-0.46f, -0.8277f, -0.46f, 0.92f, 1.0077f, 0.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_c_4", CubeListBuilder.create()
            .texOffs(24, 5).addBox(-0.45f, -0.7936f, -0.45f, 0.9f, 0.9736f, 0.9f), PartPose.offsetAndRotation(0.0f, -0.8277f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_c_5", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-0.325f, -0.7595f, -0.325f, 0.65f, 0.9395f, 0.65f), PartPose.offsetAndRotation(0.0f, -0.7936f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_c_6", CubeListBuilder.create()
            .texOffs(4, 9).addBox(-0.2f, -0.7254f, -0.2f, 0.4f, 0.9054f, 0.4f), PartPose.offsetAndRotation(0.0f, -0.7595f, 0.0f, -0.1309f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_single__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_c_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.95f, -2.1f, -0.95f, 1.9f, 2.28f, 1.9f), PartPose.offsetAndRotation(0.0f, -7.0f, -3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_c_0r", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.76f, -2.1f, -0.76f, 1.52f, 2.28f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_c_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-0.825f, -2.023f, -0.825f, 1.65f, 2.203f, 1.65f), PartPose.offsetAndRotation(0.0f, -2.1f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_c_1r", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-0.66f, -2.023f, -0.66f, 1.32f, 2.203f, 1.32f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_c_2", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.7f, -1.946f, -0.7f, 1.4f, 2.126f, 1.4f), PartPose.offsetAndRotation(0.0f, -2.023f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_c_2r", CubeListBuilder.create()
            .texOffs(7, 6).addBox(-0.56f, -1.946f, -0.56f, 1.12f, 2.126f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_c_3", CubeListBuilder.create()
            .texOffs(13, 6).addBox(-0.575f, -1.869f, -0.575f, 1.15f, 2.049f, 1.15f), PartPose.offsetAndRotation(0.0f, -1.946f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_c_3r", CubeListBuilder.create()
            .texOffs(19, 6).addBox(-0.46f, -1.869f, -0.46f, 0.92f, 2.049f, 0.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_c_4", CubeListBuilder.create()
            .texOffs(24, 6).addBox(-0.45f, -1.792f, -0.45f, 0.9f, 1.972f, 0.9f), PartPose.offsetAndRotation(0.0f, -1.869f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_c_5", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-0.325f, -1.715f, -0.325f, 0.65f, 1.895f, 0.65f), PartPose.offsetAndRotation(0.0f, -1.792f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part10 = part9.addOrReplaceChild("horn_c_6", CubeListBuilder.create()
            .texOffs(4, 11).addBox(-0.2f, -1.638f, -0.2f, 0.4f, 1.818f, 0.4f), PartPose.offsetAndRotation(0.0f, -1.715f, 0.0f, -0.1309f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_ogre_single__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_c_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2825f, -1.5f, -1.2825f, 2.565f, 1.68f, 2.565f), PartPose.offsetAndRotation(0.0f, -7.0f, -3.5f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_c_0r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.026f, -1.5f, -1.026f, 2.052f, 1.68f, 2.052f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_c_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.1138f, -1.445f, -1.1138f, 2.2275f, 1.625f, 2.2275f), PartPose.offsetAndRotation(0.0f, -1.5f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_c_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.891f, -1.445f, -0.891f, 1.782f, 1.625f, 1.782f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_c_2", CubeListBuilder.create()
            .texOffs(9, 6).addBox(-0.945f, -1.39f, -0.945f, 1.89f, 1.57f, 1.89f), PartPose.offsetAndRotation(0.0f, -1.445f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_c_2r", CubeListBuilder.create()
            .texOffs(18, 6).addBox(-0.756f, -1.39f, -0.756f, 1.512f, 1.57f, 1.512f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_c_3", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-0.7762f, -1.335f, -0.7762f, 1.5525f, 1.515f, 1.5525f), PartPose.offsetAndRotation(0.0f, -1.39f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_c_3r", CubeListBuilder.create()
            .texOffs(8, 11).addBox(-0.621f, -1.335f, -0.621f, 1.242f, 1.515f, 1.242f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_c_4", CubeListBuilder.create()
            .texOffs(14, 11).addBox(-0.6075f, -1.28f, -0.6075f, 1.215f, 1.46f, 1.215f), PartPose.offsetAndRotation(0.0f, -1.335f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_c_4r", CubeListBuilder.create()
            .texOffs(20, 11).addBox(-0.486f, -1.28f, -0.486f, 0.972f, 1.46f, 0.972f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_c_5", CubeListBuilder.create()
            .texOffs(25, 11).addBox(-0.4387f, -1.225f, -0.4387f, 0.8775f, 1.405f, 0.8775f), PartPose.offsetAndRotation(0.0f, -1.28f, 0.0f, -0.1309f, 0.0f, 0.0f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_c_6", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.27f, -1.17f, -0.27f, 0.54f, 1.35f, 0.54f), PartPose.offsetAndRotation(0.0f, -1.225f, 0.0f, -0.1309f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_daemon_curved__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.0925f, -1.04f, -1.0925f, 2.185f, 1.22f, 2.185f), PartPose.offsetAndRotation(-3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, -1.0123f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-0.874f, -1.04f, -0.874f, 1.748f, 1.22f, 1.748f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-0.9856f, -1.0114f, -0.9856f, 1.9712f, 1.1914f, 1.9712f), PartPose.offsetAndRotation(0.0f, -1.04f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(8, 10).addBox(-0.7885f, -1.0114f, -0.7885f, 1.577f, 1.1914f, 1.577f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(9, 5).addBox(-0.8787f, -0.9828f, -0.8787f, 1.7575f, 1.1628f, 1.7575f), PartPose.offsetAndRotation(0.0f, -1.0114f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(16, 14).addBox(-0.703f, -0.9828f, -0.703f, 1.406f, 1.1628f, 1.406f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(16, 10).addBox(-0.7719f, -0.9542f, -0.7719f, 1.5437f, 1.1342f, 1.5437f), PartPose.offsetAndRotation(0.0f, -0.9828f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(14, 18).addBox(-0.6175f, -0.9542f, -0.6175f, 1.235f, 1.1342f, 1.235f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(23, 14).addBox(-0.665f, -0.9256f, -0.665f, 1.33f, 1.1056f, 1.33f), PartPose.offsetAndRotation(0.0f, -0.9542f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(20, 18).addBox(-0.532f, -0.9256f, -0.532f, 1.064f, 1.1056f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(26, 18).addBox(-0.5581f, -0.897f, -0.5581f, 1.1162f, 1.077f, 1.1162f), PartPose.offsetAndRotation(0.0f, -0.9256f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_5r", CubeListBuilder.create()
            .texOffs(18, 22).addBox(-0.4465f, -0.897f, -0.4465f, 0.893f, 1.077f, 0.893f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(23, 22).addBox(-0.4512f, -0.8684f, -0.4512f, 0.9025f, 1.0484f, 0.9025f), PartPose.offsetAndRotation(0.0f, -0.897f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(10, 26).addBox(-0.3444f, -0.8398f, -0.3444f, 0.6887f, 1.0198f, 0.6887f), PartPose.offsetAndRotation(0.0f, -0.8684f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_r_8", CubeListBuilder.create()
            .texOffs(18, 26).addBox(-0.2375f, -0.8112f, -0.2375f, 0.475f, 0.9912f, 0.475f), PartPose.offsetAndRotation(0.0f, -0.8398f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part15 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.0925f, -1.04f, -1.0925f, 2.185f, 1.22f, 2.185f), PartPose.offsetAndRotation(3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, 1.0123f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(24, 10).addBox(-0.874f, -1.04f, -0.874f, 1.748f, 1.22f, 1.748f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.9856f, -1.0114f, -0.9856f, 1.9712f, 1.1914f, 1.9712f), PartPose.offsetAndRotation(0.0f, -1.04f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.7885f, -1.0114f, -0.7885f, 1.577f, 1.1914f, 1.577f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(18, 5).addBox(-0.8787f, -0.9828f, -0.8787f, 1.7575f, 1.1628f, 1.7575f), PartPose.offsetAndRotation(0.0f, -1.0114f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(0, 18).addBox(-0.703f, -0.9828f, -0.703f, 1.406f, 1.1628f, 1.406f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(8, 14).addBox(-0.7719f, -0.9542f, -0.7719f, 1.5437f, 1.1342f, 1.5437f), PartPose.offsetAndRotation(0.0f, -0.9828f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(0, 22).addBox(-0.6175f, -0.9542f, -0.6175f, 1.235f, 1.1342f, 1.235f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(7, 18).addBox(-0.665f, -0.9256f, -0.665f, 1.33f, 1.1056f, 1.33f), PartPose.offsetAndRotation(0.0f, -0.9542f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(6, 22).addBox(-0.532f, -0.9256f, -0.532f, 1.064f, 1.1056f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part25 = part23.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(12, 22).addBox(-0.5581f, -0.897f, -0.5581f, 1.1162f, 1.077f, 1.1162f), PartPose.offsetAndRotation(0.0f, -0.9256f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part26 = part25.addOrReplaceChild("horn_l_5r", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-0.4465f, -0.897f, -0.4465f, 0.893f, 1.077f, 0.893f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part27 = part25.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(5, 26).addBox(-0.4512f, -0.8684f, -0.4512f, 0.9025f, 1.0484f, 0.9025f), PartPose.offsetAndRotation(0.0f, -0.897f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part28 = part27.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(14, 26).addBox(-0.3444f, -0.8398f, -0.3444f, 0.6887f, 1.0198f, 0.6887f), PartPose.offsetAndRotation(0.0f, -0.8684f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part29 = part28.addOrReplaceChild("horn_l_8", CubeListBuilder.create()
            .texOffs(21, 26).addBox(-0.2375f, -0.8112f, -0.2375f, 0.475f, 0.9912f, 0.475f), PartPose.offsetAndRotation(0.0f, -0.8398f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_daemon_curved__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -2.24f, -1.15f, 2.3f, 2.42f, 2.3f), PartPose.offsetAndRotation(-3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, -1.0123f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-0.92f, -2.24f, -0.92f, 1.84f, 2.42f, 1.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.0375f, -2.1784f, -1.0375f, 2.075f, 2.3584f, 2.075f), PartPose.offsetAndRotation(0.0f, -2.24f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(18, 6).addBox(-0.83f, -2.1784f, -0.83f, 1.66f, 2.3584f, 1.66f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(51, 0).addBox(-0.925f, -2.1168f, -0.925f, 1.85f, 2.2968f, 1.85f), PartPose.offsetAndRotation(0.0f, -2.1784f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(50, 6).addBox(-0.74f, -2.1168f, -0.74f, 1.48f, 2.2968f, 1.48f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(34, 6).addBox(-0.8125f, -2.0552f, -0.8125f, 1.625f, 2.2352f, 1.625f), PartPose.offsetAndRotation(0.0f, -2.1168f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(57, 6).addBox(-0.65f, -2.0552f, -0.65f, 1.3f, 2.2352f, 1.3f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.7f, -1.9936f, -0.7f, 1.4f, 2.1736f, 1.4f), PartPose.offsetAndRotation(0.0f, -2.0552f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(28, 12).addBox(-0.56f, -1.9936f, -0.56f, 1.12f, 2.1736f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(34, 12).addBox(-0.5875f, -1.932f, -0.5875f, 1.175f, 2.112f, 1.175f), PartPose.offsetAndRotation(0.0f, -1.9936f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_5r", CubeListBuilder.create()
            .texOffs(52, 12).addBox(-0.47f, -1.932f, -0.47f, 0.94f, 2.112f, 0.94f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(57, 12).addBox(-0.475f, -1.8704f, -0.475f, 0.95f, 2.0504f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.932f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(10, 17).addBox(-0.3625f, -1.8088f, -0.3625f, 0.725f, 1.9888f, 0.725f), PartPose.offsetAndRotation(0.0f, -1.8704f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_r_8", CubeListBuilder.create()
            .texOffs(18, 17).addBox(-0.25f, -1.7472f, -0.25f, 0.5f, 1.9272f, 0.5f), PartPose.offsetAndRotation(0.0f, -1.8088f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part15 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.15f, -2.24f, -1.15f, 2.3f, 2.42f, 2.3f), PartPose.offsetAndRotation(3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, 1.0123f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.92f, -2.24f, -0.92f, 1.84f, 2.42f, 1.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.0375f, -2.1784f, -1.0375f, 2.075f, 2.3584f, 2.075f), PartPose.offsetAndRotation(0.0f, -2.24f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(26, 6).addBox(-0.83f, -2.1784f, -0.83f, 1.66f, 2.3584f, 1.66f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(9, 6).addBox(-0.925f, -2.1168f, -0.925f, 1.85f, 2.2968f, 1.85f), PartPose.offsetAndRotation(0.0f, -2.1784f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(7, 12).addBox(-0.74f, -2.1168f, -0.74f, 1.48f, 2.2968f, 1.48f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(42, 6).addBox(-0.8125f, -2.0552f, -0.8125f, 1.625f, 2.2352f, 1.625f), PartPose.offsetAndRotation(0.0f, -2.1168f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(14, 12).addBox(-0.65f, -2.0552f, -0.65f, 1.3f, 2.2352f, 1.3f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(21, 12).addBox(-0.7f, -1.9936f, -0.7f, 1.4f, 2.1736f, 1.4f), PartPose.offsetAndRotation(0.0f, -2.0552f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(40, 12).addBox(-0.56f, -1.9936f, -0.56f, 1.12f, 2.1736f, 1.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part25 = part23.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(46, 12).addBox(-0.5875f, -1.932f, -0.5875f, 1.175f, 2.112f, 1.175f), PartPose.offsetAndRotation(0.0f, -1.9936f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part26 = part25.addOrReplaceChild("horn_l_5r", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.47f, -1.932f, -0.47f, 0.94f, 2.112f, 0.94f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part27 = part25.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(5, 17).addBox(-0.475f, -1.8704f, -0.475f, 0.95f, 2.0504f, 0.95f), PartPose.offsetAndRotation(0.0f, -1.932f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part28 = part27.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(14, 17).addBox(-0.3625f, -1.8088f, -0.3625f, 0.725f, 1.9888f, 0.725f), PartPose.offsetAndRotation(0.0f, -1.8704f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part29 = part28.addOrReplaceChild("horn_l_8", CubeListBuilder.create()
            .texOffs(21, 17).addBox(-0.25f, -1.7472f, -0.25f, 0.5f, 1.9272f, 0.5f), PartPose.offsetAndRotation(0.0f, -1.8088f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition horns_daemon_curved__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.61f, -1.632f, -1.61f, 3.22f, 1.812f, 3.22f), PartPose.offsetAndRotation(-3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, -1.0123f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-1.288f, -1.632f, -1.288f, 2.576f, 1.812f, 2.576f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-1.4525f, -1.5871f, -1.4525f, 2.905f, 1.7671f, 2.905f), PartPose.offsetAndRotation(0.0f, -1.632f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(48, 7).addBox(-1.162f, -1.5871f, -1.162f, 2.324f, 1.7671f, 2.324f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-1.295f, -1.5422f, -1.295f, 2.59f, 1.7222f, 2.59f), PartPose.offsetAndRotation(0.0f, -1.5871f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(33, 13).addBox(-1.036f, -1.5422f, -1.036f, 2.072f, 1.7222f, 2.072f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(11, 13).addBox(-1.1375f, -1.4974f, -1.1375f, 2.275f, 1.6774f, 2.275f), PartPose.offsetAndRotation(0.0f, -1.5422f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(53, 13).addBox(-0.91f, -1.4974f, -0.91f, 1.82f, 1.6774f, 1.82f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-0.98f, -1.4525f, -0.98f, 1.96f, 1.6325f, 1.96f), PartPose.offsetAndRotation(0.0f, -1.4974f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(27, 19).addBox(-0.784f, -1.4525f, -0.784f, 1.568f, 1.6325f, 1.568f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(35, 19).addBox(-0.8225f, -1.4076f, -0.8225f, 1.645f, 1.5876f, 1.645f), PartPose.offsetAndRotation(0.0f, -1.4525f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_5r", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-0.658f, -1.4076f, -0.658f, 1.316f, 1.5876f, 1.316f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(7, 24).addBox(-0.665f, -1.3627f, -0.665f, 1.33f, 1.5427f, 1.33f), PartPose.offsetAndRotation(0.0f, -1.4076f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_r_6r", CubeListBuilder.create()
            .texOffs(28, 24).addBox(-0.532f, -1.3627f, -0.532f, 1.064f, 1.5427f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part14 = part12.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(34, 24).addBox(-0.5075f, -1.3178f, -0.5075f, 1.015f, 1.4978f, 1.015f), PartPose.offsetAndRotation(0.0f, -1.3627f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part15 = part14.addOrReplaceChild("horn_r_8", CubeListBuilder.create()
            .texOffs(52, 24).addBox(-0.35f, -1.273f, -0.35f, 0.7f, 1.453f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.3178f, 0.0f, 0.2967f, 0.0f, 0.1222f));
        PartDefinition part16 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.61f, -1.632f, -1.61f, 3.22f, 1.812f, 3.22f), PartPose.offsetAndRotation(3.3f, -6.9f, -1.6f, -0.5236f, 0.0f, 1.0123f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(24, 7).addBox(-1.288f, -1.632f, -1.288f, 2.576f, 1.812f, 2.576f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part18 = part16.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(41, 0).addBox(-1.4525f, -1.5871f, -1.4525f, 2.905f, 1.7671f, 2.905f), PartPose.offsetAndRotation(0.0f, -1.632f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part19 = part18.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-1.162f, -1.5871f, -1.162f, 2.324f, 1.7671f, 2.324f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part20 = part18.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(36, 7).addBox(-1.295f, -1.5422f, -1.295f, 2.59f, 1.7222f, 2.59f), PartPose.offsetAndRotation(0.0f, -1.5871f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part21 = part20.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(43, 13).addBox(-1.036f, -1.5422f, -1.036f, 2.072f, 1.7222f, 2.072f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part22 = part20.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(22, 13).addBox(-1.1375f, -1.4974f, -1.1375f, 2.275f, 1.6774f, 2.275f), PartPose.offsetAndRotation(0.0f, -1.5422f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part23 = part22.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(9, 19).addBox(-0.91f, -1.4974f, -0.91f, 1.82f, 1.6774f, 1.82f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part24 = part22.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(18, 19).addBox(-0.98f, -1.4525f, -0.98f, 1.96f, 1.6325f, 1.96f), PartPose.offsetAndRotation(0.0f, -1.4974f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part25 = part24.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(43, 19).addBox(-0.784f, -1.4525f, -0.784f, 1.568f, 1.6325f, 1.568f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part26 = part24.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(51, 19).addBox(-0.8225f, -1.4076f, -0.8225f, 1.645f, 1.5876f, 1.645f), PartPose.offsetAndRotation(0.0f, -1.4525f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part27 = part26.addOrReplaceChild("horn_l_5r", CubeListBuilder.create()
            .texOffs(14, 24).addBox(-0.658f, -1.4076f, -0.658f, 1.316f, 1.5876f, 1.316f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part28 = part26.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(21, 24).addBox(-0.665f, -1.3627f, -0.665f, 1.33f, 1.5427f, 1.33f), PartPose.offsetAndRotation(0.0f, -1.4076f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part29 = part28.addOrReplaceChild("horn_l_6r", CubeListBuilder.create()
            .texOffs(40, 24).addBox(-0.532f, -1.3627f, -0.532f, 1.064f, 1.5427f, 1.064f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part30 = part28.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(46, 24).addBox(-0.5075f, -1.3178f, -0.5075f, 1.015f, 1.4978f, 1.015f), PartPose.offsetAndRotation(0.0f, -1.3627f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        PartDefinition part31 = part30.addOrReplaceChild("horn_l_8", CubeListBuilder.create()
            .texOffs(56, 24).addBox(-0.35f, -1.273f, -0.35f, 0.7f, 1.453f, 0.7f), PartPose.offsetAndRotation(0.0f, -1.3178f, 0.0f, 0.2967f, 0.0f, -0.1222f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition horns_dragon_swept__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.95f, -1.105f, -0.95f, 1.9f, 1.285f, 1.9f), PartPose.offsetAndRotation(-2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, -0.3491f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-0.76f, -1.105f, -0.76f, 1.52f, 1.285f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.8448f, -1.0703f, -0.8448f, 1.6896f, 1.2503f, 1.6896f), PartPose.offsetAndRotation(0.0f, -1.105f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(24, 5).addBox(-0.6759f, -1.0703f, -0.6759f, 1.3517f, 1.2503f, 1.3517f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-0.7396f, -1.0355f, -0.7396f, 1.4793f, 1.2155f, 1.4793f), PartPose.offsetAndRotation(0.0f, -1.0703f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(7, 13).addBox(-0.5917f, -1.0355f, -0.5917f, 1.1834f, 1.2155f, 1.1834f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(7, 9).addBox(-0.6345f, -1.0008f, -0.6345f, 1.2689f, 1.1808f, 1.2689f), PartPose.offsetAndRotation(0.0f, -1.0355f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(13, 13).addBox(-0.5076f, -1.0008f, -0.5076f, 1.0151f, 1.1808f, 1.0151f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(19, 13).addBox(-0.5293f, -0.9661f, -0.5293f, 1.0586f, 1.1461f, 1.0586f), PartPose.offsetAndRotation(0.0f, -1.0008f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(12, 17).addBox(-0.4234f, -0.9661f, -0.4234f, 0.8469f, 1.1461f, 0.8469f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(17, 17).addBox(-0.4241f, -0.9314f, -0.4241f, 0.8482f, 1.1114f, 0.8482f), PartPose.offsetAndRotation(0.0f, -0.9661f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.3189f, -0.8966f, -0.3189f, 0.6379f, 1.0766f, 0.6379f), PartPose.offsetAndRotation(0.0f, -0.9314f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(8, 21).addBox(-0.2137f, -0.8619f, -0.2137f, 0.4275f, 1.0419f, 0.4275f), PartPose.offsetAndRotation(0.0f, -0.8966f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part13 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.95f, -1.105f, -0.95f, 1.9f, 1.285f, 1.9f), PartPose.offsetAndRotation(2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, 0.3491f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(8, 5).addBox(-0.76f, -1.105f, -0.76f, 1.52f, 1.285f, 1.52f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(16, 5).addBox(-0.8448f, -1.0703f, -0.8448f, 1.6896f, 1.2503f, 1.6896f), PartPose.offsetAndRotation(0.0f, -1.105f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(14, 9).addBox(-0.6759f, -1.0703f, -0.6759f, 1.3517f, 1.2503f, 1.3517f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(21, 9).addBox(-0.7396f, -1.0355f, -0.7396f, 1.4793f, 1.2155f, 1.4793f), PartPose.offsetAndRotation(0.0f, -1.0703f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(25, 13).addBox(-0.5917f, -1.0355f, -0.5917f, 1.1834f, 1.2155f, 1.1834f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-0.6345f, -1.0008f, -0.6345f, 1.2689f, 1.1808f, 1.2689f), PartPose.offsetAndRotation(0.0f, -1.0355f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.5076f, -1.0008f, -0.5076f, 1.0151f, 1.1808f, 1.0151f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(6, 17).addBox(-0.5293f, -0.9661f, -0.5293f, 1.0586f, 1.1461f, 1.0586f), PartPose.offsetAndRotation(0.0f, -1.0008f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(22, 17).addBox(-0.4234f, -0.9661f, -0.4234f, 0.8469f, 1.1461f, 0.8469f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(27, 17).addBox(-0.4241f, -0.9314f, -0.4241f, 0.8482f, 1.1114f, 0.8482f), PartPose.offsetAndRotation(0.0f, -0.9661f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(4, 21).addBox(-0.3189f, -0.8966f, -0.3189f, 0.6379f, 1.0766f, 0.6379f), PartPose.offsetAndRotation(0.0f, -0.9314f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part25 = part24.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(11, 21).addBox(-0.2137f, -0.8619f, -0.2137f, 0.4275f, 1.0419f, 0.4275f), PartPose.offsetAndRotation(0.0f, -0.8966f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_dragon_swept__tall() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.0f, -2.38f, -1.0f, 2.0f, 2.56f, 2.0f), PartPose.offsetAndRotation(-2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, -0.3491f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(9, 6).addBox(-0.8f, -2.38f, -0.8f, 1.6f, 2.56f, 1.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.8893f, -2.3052f, -0.8893f, 1.7786f, 2.4852f, 1.7786f), PartPose.offsetAndRotation(0.0f, -2.38f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(16, 12).addBox(-0.7114f, -2.3052f, -0.7114f, 1.4229f, 2.4852f, 1.4229f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.7786f, -2.2304f, -0.7786f, 1.5571f, 2.4104f, 1.5571f), PartPose.offsetAndRotation(0.0f, -2.3052f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(14, 17).addBox(-0.6229f, -2.2304f, -0.6229f, 1.2457f, 2.4104f, 1.2457f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(23, 12).addBox(-0.6679f, -2.1556f, -0.6679f, 1.3357f, 2.3356f, 1.3357f), PartPose.offsetAndRotation(0.0f, -2.2304f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(20, 17).addBox(-0.5343f, -2.1556f, -0.5343f, 1.0686f, 2.3356f, 1.0686f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(26, 17).addBox(-0.5571f, -2.0808f, -0.5571f, 1.1143f, 2.2608f, 1.1143f), PartPose.offsetAndRotation(0.0f, -2.1556f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(18, 22).addBox(-0.4457f, -2.0808f, -0.4457f, 0.8914f, 2.2608f, 0.8914f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(23, 22).addBox(-0.4464f, -2.006f, -0.4464f, 0.8929f, 2.186f, 0.8929f), PartPose.offsetAndRotation(0.0f, -2.0808f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(10, 27).addBox(-0.3357f, -1.9312f, -0.3357f, 0.6714f, 2.1112f, 0.6714f), PartPose.offsetAndRotation(0.0f, -2.006f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part12 = part11.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(18, 27).addBox(-0.225f, -1.8564f, -0.225f, 0.45f, 2.0364f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.9312f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part13 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.0f, -2.38f, -1.0f, 2.0f, 2.56f, 2.0f), PartPose.offsetAndRotation(2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, 0.3491f));
        PartDefinition part14 = part13.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(17, 6).addBox(-0.8f, -2.38f, -0.8f, 1.6f, 2.56f, 1.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part15 = part13.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.8893f, -2.3052f, -0.8893f, 1.7786f, 2.4852f, 1.7786f), PartPose.offsetAndRotation(0.0f, -2.38f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part16 = part15.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.7114f, -2.3052f, -0.7114f, 1.4229f, 2.4852f, 1.4229f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part17 = part15.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(8, 12).addBox(-0.7786f, -2.2304f, -0.7786f, 1.5571f, 2.4104f, 1.5571f), PartPose.offsetAndRotation(0.0f, -2.3052f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part18 = part17.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(0, 22).addBox(-0.6229f, -2.2304f, -0.6229f, 1.2457f, 2.4104f, 1.2457f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part19 = part17.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(7, 17).addBox(-0.6679f, -2.1556f, -0.6679f, 1.3357f, 2.3356f, 1.3357f), PartPose.offsetAndRotation(0.0f, -2.2304f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part20 = part19.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(6, 22).addBox(-0.5343f, -2.1556f, -0.5343f, 1.0686f, 2.3356f, 1.0686f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part21 = part19.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(12, 22).addBox(-0.5571f, -2.0808f, -0.5571f, 1.1143f, 2.2608f, 1.1143f), PartPose.offsetAndRotation(0.0f, -2.1556f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part22 = part21.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(0, 27).addBox(-0.4457f, -2.0808f, -0.4457f, 0.8914f, 2.2608f, 0.8914f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part23 = part21.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(5, 27).addBox(-0.4464f, -2.006f, -0.4464f, 0.8929f, 2.186f, 0.8929f), PartPose.offsetAndRotation(0.0f, -2.0808f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part24 = part23.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(14, 27).addBox(-0.3357f, -1.9312f, -0.3357f, 0.6714f, 2.1112f, 0.6714f), PartPose.offsetAndRotation(0.0f, -2.006f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part25 = part24.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(21, 27).addBox(-0.225f, -1.8564f, -0.225f, 0.45f, 2.0364f, 0.45f), PartPose.offsetAndRotation(0.0f, -1.9312f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition horns_dragon_swept__wide() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("horn_r_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.4f, -1.734f, -1.4f, 2.8f, 1.914f, 2.8f), PartPose.offsetAndRotation(-2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, -0.3491f));
        PartDefinition part1 = part0.addOrReplaceChild("horn_r_0r", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.12f, -1.734f, -1.12f, 2.24f, 1.914f, 2.24f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("horn_r_1", CubeListBuilder.create()
            .texOffs(26, 0).addBox(-1.245f, -1.6795f, -1.245f, 2.49f, 1.8595f, 2.49f), PartPose.offsetAndRotation(0.0f, -1.734f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part3 = part2.addOrReplaceChild("horn_r_1r", CubeListBuilder.create()
            .texOffs(30, 6).addBox(-0.996f, -1.6795f, -0.996f, 1.992f, 1.8595f, 1.992f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part4 = part2.addOrReplaceChild("horn_r_2", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-1.09f, -1.625f, -1.09f, 2.18f, 1.805f, 2.18f), PartPose.offsetAndRotation(0.0f, -1.6795f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part5 = part4.addOrReplaceChild("horn_r_2r", CubeListBuilder.create()
            .texOffs(9, 12).addBox(-0.872f, -1.625f, -0.872f, 1.744f, 1.805f, 1.744f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part6 = part4.addOrReplaceChild("horn_r_3", CubeListBuilder.create()
            .texOffs(39, 6).addBox(-0.935f, -1.5705f, -0.935f, 1.87f, 1.7505f, 1.87f), PartPose.offsetAndRotation(0.0f, -1.625f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part7 = part6.addOrReplaceChild("horn_r_3r", CubeListBuilder.create()
            .texOffs(41, 12).addBox(-0.748f, -1.5705f, -0.748f, 1.496f, 1.7505f, 1.496f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part8 = part6.addOrReplaceChild("horn_r_4", CubeListBuilder.create()
            .texOffs(17, 12).addBox(-0.78f, -1.516f, -0.78f, 1.56f, 1.696f, 1.56f), PartPose.offsetAndRotation(0.0f, -1.5705f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part9 = part8.addOrReplaceChild("horn_r_4r", CubeListBuilder.create()
            .texOffs(55, 12).addBox(-0.624f, -1.516f, -0.624f, 1.248f, 1.696f, 1.248f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part10 = part8.addOrReplaceChild("horn_r_5", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.625f, -1.4615f, -0.625f, 1.25f, 1.6415f, 1.25f), PartPose.offsetAndRotation(0.0f, -1.516f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part11 = part10.addOrReplaceChild("horn_r_5r", CubeListBuilder.create()
            .texOffs(18, 17).addBox(-0.5f, -1.4615f, -0.5f, 1.0f, 1.6415f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part12 = part10.addOrReplaceChild("horn_r_6", CubeListBuilder.create()
            .texOffs(23, 17).addBox(-0.47f, -1.407f, -0.47f, 0.94f, 1.587f, 0.94f), PartPose.offsetAndRotation(0.0f, -1.4615f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part13 = part12.addOrReplaceChild("horn_r_7", CubeListBuilder.create()
            .texOffs(38, 17).addBox(-0.315f, -1.3525f, -0.315f, 0.63f, 1.5325f, 0.63f), PartPose.offsetAndRotation(0.0f, -1.407f, 0.0f, 0.1134f, 0.0f, 0.0349f));
        PartDefinition part14 = root.addOrReplaceChild("horn_l_0", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.4f, -1.734f, -1.4f, 2.8f, 1.914f, 2.8f), PartPose.offsetAndRotation(2.6f, -7.1f, -1.4f, -0.9076f, 0.0f, 0.3491f));
        PartDefinition part15 = part14.addOrReplaceChild("horn_l_0r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-1.12f, -1.734f, -1.12f, 2.24f, 1.914f, 2.24f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part16 = part14.addOrReplaceChild("horn_l_1", CubeListBuilder.create()
            .texOffs(37, 0).addBox(-1.245f, -1.6795f, -1.245f, 2.49f, 1.8595f, 2.49f), PartPose.offsetAndRotation(0.0f, -1.734f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part17 = part16.addOrReplaceChild("horn_l_1r", CubeListBuilder.create()
            .texOffs(48, 6).addBox(-0.996f, -1.6795f, -0.996f, 1.992f, 1.8595f, 1.992f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part18 = part16.addOrReplaceChild("horn_l_2", CubeListBuilder.create()
            .texOffs(20, 6).addBox(-1.09f, -1.625f, -1.09f, 2.18f, 1.805f, 2.18f), PartPose.offsetAndRotation(0.0f, -1.6795f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part19 = part18.addOrReplaceChild("horn_l_2r", CubeListBuilder.create()
            .texOffs(25, 12).addBox(-0.872f, -1.625f, -0.872f, 1.744f, 1.805f, 1.744f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part20 = part18.addOrReplaceChild("horn_l_3", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.935f, -1.5705f, -0.935f, 1.87f, 1.7505f, 1.87f), PartPose.offsetAndRotation(0.0f, -1.625f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part21 = part20.addOrReplaceChild("horn_l_3r", CubeListBuilder.create()
            .texOffs(48, 12).addBox(-0.748f, -1.5705f, -0.748f, 1.496f, 1.7505f, 1.496f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part22 = part20.addOrReplaceChild("horn_l_4", CubeListBuilder.create()
            .texOffs(33, 12).addBox(-0.78f, -1.516f, -0.78f, 1.56f, 1.696f, 1.56f), PartPose.offsetAndRotation(0.0f, -1.5705f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part23 = part22.addOrReplaceChild("horn_l_4r", CubeListBuilder.create()
            .texOffs(6, 17).addBox(-0.624f, -1.516f, -0.624f, 1.248f, 1.696f, 1.248f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part24 = part22.addOrReplaceChild("horn_l_5", CubeListBuilder.create()
            .texOffs(12, 17).addBox(-0.625f, -1.4615f, -0.625f, 1.25f, 1.6415f, 1.25f), PartPose.offsetAndRotation(0.0f, -1.516f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part25 = part24.addOrReplaceChild("horn_l_5r", CubeListBuilder.create()
            .texOffs(28, 17).addBox(-0.5f, -1.4615f, -0.5f, 1.0f, 1.6415f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7854f, 0.0f));
        PartDefinition part26 = part24.addOrReplaceChild("horn_l_6", CubeListBuilder.create()
            .texOffs(33, 17).addBox(-0.47f, -1.407f, -0.47f, 0.94f, 1.587f, 0.94f), PartPose.offsetAndRotation(0.0f, -1.4615f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        PartDefinition part27 = part26.addOrReplaceChild("horn_l_7", CubeListBuilder.create()
            .texOffs(42, 17).addBox(-0.315f, -1.3525f, -0.315f, 0.63f, 1.5325f, 0.63f), PartPose.offsetAndRotation(0.0f, -1.407f, 0.0f, 0.1134f, 0.0f, -0.0349f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_wolf_bushy__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(23, 15).addBox(-0.9f, -0.9f, 0.0f, 1.8f, 1.8f, 2.118f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 22).addBox(-0.702f, -0.702f, 0.05f, 1.404f, 1.404f, 2.188f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-1.485f, -1.485f, 0.0f, 2.97f, 2.97f, 2.526f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.768f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(12, 15).addBox(-1.1583f, -1.1583f, -0.05f, 2.3166f, 2.3166f, 2.596f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.98f, -1.98f, 0.0f, 3.96f, 3.96f, 2.798f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-1.5444f, -1.5444f, -0.05f, 3.0888f, 3.0888f, 2.868f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.845f, -1.845f, 0.0f, 3.69f, 3.69f, 2.594f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.448f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(13, 8).addBox(-1.4391f, -1.4391f, -0.05f, 2.8782f, 2.8782f, 2.664f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.244f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_wolf_bushy__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(50, 11).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.782f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-0.78f, -0.78f, 0.05f, 1.56f, 1.56f, 3.852f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 4.574f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.432f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(34, 11).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 4.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.2f, -2.2f, 0.0f, 4.4f, 4.4f, 5.102f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-1.716f, -1.716f, -0.05f, 3.432f, 3.432f, 5.172f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(40, 0).addBox(-2.05f, -2.05f, 0.0f, 4.1f, 4.1f, 4.706f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.752f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(17, 11).addBox(-1.599f, -1.599f, -0.05f, 3.198f, 3.198f, 4.776f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.356f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_wolf_bushy__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(51, 11).addBox(-1.32f, -1.32f, 0.0f, 2.64f, 2.64f, 3.002f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-1.0296f, -1.0296f, 0.05f, 2.0592f, 2.0592f, 3.072f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(18, 11).addBox(-2.178f, -2.178f, 0.0f, 4.356f, 4.356f, 3.614f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.652f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(35, 11).addBox(-1.6988f, -1.6988f, -0.05f, 3.3977f, 3.3977f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.904f, -2.904f, 0.0f, 5.808f, 5.808f, 4.022f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(41, 0).addBox(-2.2651f, -2.2651f, -0.05f, 4.5302f, 4.5302f, 4.092f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-2.706f, -2.706f, 0.0f, 5.412f, 5.412f, 3.716f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.672f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-2.1107f, -2.1107f, -0.05f, 4.2214f, 4.2214f, 3.786f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.366f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_wolf_bushy__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(44, 10).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 2.82f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 18).addBox(-0.78f, -0.78f, 0.05f, 1.56f, 1.56f, 2.89f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 3.39f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.47f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(30, 10).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 3.46f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.2f, -2.2f, 0.0f, 4.4f, 4.4f, 3.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, 0.1571f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(35, 0).addBox(-1.716f, -1.716f, -0.05f, 3.432f, 3.432f, 3.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.05f, -2.05f, 0.0f, 4.1f, 4.1f, 3.485f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.42f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(15, 10).addBox(-1.599f, -1.599f, -0.05f, 3.198f, 3.198f, 3.555f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.135f, -0.0175f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_lion_tufted__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.585f, -0.585f, 0.0f, 1.17f, 1.17f, 2.526f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.5175f, -0.5175f, 0.0f, 1.035f, 1.035f, 2.662f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-0.4725f, -0.4725f, 0.0f, 0.945f, 0.945f, 2.662f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 2.526f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, -0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.65f, -0.65f, 0.0f, 1.3f, 1.3f, 4.574f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-0.507f, -0.507f, 0.05f, 1.014f, 1.014f, 4.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 4.838f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(13, 7).addBox(-0.525f, -0.525f, 0.0f, 1.05f, 1.05f, 4.838f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 4.574f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, -0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.858f, -0.858f, 0.0f, 1.716f, 1.716f, 3.614f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.6692f, -0.6692f, 0.05f, 1.3385f, 1.3385f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.759f, -0.759f, 0.0f, 1.518f, 1.518f, 3.818f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-0.592f, -0.592f, -0.05f, 1.184f, 1.184f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.693f, -0.693f, 0.0f, 1.386f, 1.386f, 3.818f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(12, 14).addBox(-0.5405f, -0.5405f, -0.05f, 1.0811f, 1.0811f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.66f, -0.66f, 0.0f, 1.32f, 1.32f, 3.614f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(11, 21).addBox(-0.5148f, -0.5148f, -0.05f, 1.0296f, 1.0296f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, -0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.65f, -0.65f, 0.0f, 1.3f, 1.3f, 3.39f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(11, 6).addBox(-0.507f, -0.507f, 0.05f, 1.014f, 1.014f, 3.46f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.0524f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.525f, -0.525f, 0.0f, 1.05f, 1.05f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, 0.1222f, 0.2077f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(21, 6).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.39f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.192f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.7156f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_tiger_striped__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.81f, -0.81f, 0.0f, 1.62f, 1.62f, 2.526f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-0.6318f, -0.6318f, 0.05f, 1.2636f, 1.2636f, 2.596f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-0.7875f, -0.7875f, 0.0f, 1.575f, 1.575f, 2.662f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(19, 6).addBox(-0.6142f, -0.6142f, -0.05f, 1.2285f, 1.2285f, 2.732f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-0.765f, -0.765f, 0.0f, 1.53f, 1.53f, 2.662f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.4887f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.5967f, -0.5967f, -0.05f, 1.1934f, 1.1934f, 2.732f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.7425f, -0.7425f, 0.0f, 1.485f, 1.485f, 2.526f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.1745f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(9, 12).addBox(-0.5791f, -0.5791f, -0.05f, 1.1583f, 1.1583f, 2.596f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(18, 12).addBox(-0.63f, -0.63f, 0.0f, 1.26f, 1.26f, 2.254f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.4914f, -0.4914f, -0.05f, 0.9828f, 0.9828f, 2.324f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_tiger_striped__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-0.9f, -0.9f, 0.0f, 1.8f, 1.8f, 4.574f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(44, 0).addBox(-0.702f, -0.702f, 0.05f, 1.404f, 1.404f, 4.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.875f, -0.875f, 0.0f, 1.75f, 1.75f, 4.838f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.6825f, -0.6825f, -0.05f, 1.365f, 1.365f, 4.908f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-0.85f, -0.85f, 0.0f, 1.7f, 1.7f, 4.838f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.4887f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(14, 8).addBox(-0.663f, -0.663f, -0.05f, 1.326f, 1.326f, 4.908f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(28, 8).addBox(-0.825f, -0.825f, 0.0f, 1.65f, 1.65f, 4.574f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.1745f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(42, 8).addBox(-0.6435f, -0.6435f, -0.05f, 1.287f, 1.287f, 4.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.7f, -0.7f, 0.0f, 1.4f, 1.4f, 4.046f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(12, 16).addBox(-0.546f, -0.546f, -0.05f, 1.092f, 1.092f, 4.116f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_tiger_striped__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-1.188f, -1.188f, 0.0f, 2.376f, 2.376f, 3.614f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(41, 0).addBox(-0.9266f, -0.9266f, 0.05f, 1.8533f, 1.8533f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.155f, -1.155f, 0.0f, 2.31f, 2.31f, 3.818f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.9009f, -0.9009f, -0.05f, 1.8018f, 1.8018f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.122f, -1.122f, 0.0f, 2.244f, 2.244f, 3.818f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.4887f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(13, 8).addBox(-0.8752f, -0.8752f, -0.05f, 1.7503f, 1.7503f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(26, 8).addBox(-1.089f, -1.089f, 0.0f, 2.178f, 2.178f, 3.614f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.1745f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(39, 8).addBox(-0.8494f, -0.8494f, -0.05f, 1.6988f, 1.6988f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(51, 8).addBox(-0.924f, -0.924f, 0.0f, 1.848f, 1.848f, 3.206f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.7207f, -0.7207f, -0.05f, 1.4414f, 1.4414f, 3.276f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_tiger_striped__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.9f, -0.9f, 0.0f, 1.8f, 1.8f, 3.39f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.702f, -0.702f, 0.05f, 1.404f, 1.404f, 3.46f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.875f, -0.875f, 0.0f, 1.75f, 1.75f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.0524f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-0.6825f, -0.6825f, -0.05f, 1.365f, 1.365f, 3.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-0.85f, -0.85f, 0.0f, 1.7f, 1.7f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, 0.192f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(11, 7).addBox(-0.663f, -0.663f, -0.05f, 1.326f, 1.326f, 3.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-0.825f, -0.825f, 0.0f, 1.65f, 1.65f, 3.39f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.1222f, 0.2077f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(22, 7).addBox(-0.6435f, -0.6435f, -0.05f, 1.287f, 1.287f, 3.46f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(33, 7).addBox(-0.7f, -0.7f, 0.0f, 1.4f, 1.4f, 3.01f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.6109f, 0.2077f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(43, 7).addBox(-0.546f, -0.546f, -0.05f, 1.092f, 1.092f, 3.08f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_panther_whip__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.6075f, -0.6075f, 0.0f, 1.215f, 1.215f, 2.73f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.4739f, -0.4739f, 0.05f, 0.9477f, 0.9477f, 2.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-0.5625f, -0.5625f, 0.0f, 1.125f, 1.125f, 2.866f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, 0.1396f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 5).addBox(-0.54f, -0.54f, 0.0f, 1.08f, 1.08f, 2.866f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.516f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(9, 5).addBox(-0.5175f, -0.5175f, 0.0f, 1.035f, 1.035f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.516f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(18, 5).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 2.39f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, -0.4538f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_panther_whip__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.675f, -0.675f, 0.0f, 1.35f, 1.35f, 4.97f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-0.5265f, -0.5265f, 0.05f, 1.053f, 1.053f, 5.04f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 5.234f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.62f, 0.1396f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(14, 8).addBox(-0.4875f, -0.4875f, -0.05f, 0.975f, 0.975f, 5.304f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 5.234f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.884f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(14, 16).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 4.97f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.884f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 4.31f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.62f, -0.4538f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_panther_whip__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.891f, -0.891f, 0.0f, 1.782f, 1.782f, 3.92f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(39, 0).addBox(-0.695f, -0.695f, 0.05f, 1.39f, 1.39f, 3.99f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-0.825f, -0.825f, 0.0f, 1.65f, 1.65f, 4.124f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, 0.1396f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(51, 0).addBox(-0.6435f, -0.6435f, -0.05f, 1.287f, 1.287f, 4.194f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(26, 0).addBox(-0.792f, -0.792f, 0.0f, 1.584f, 1.584f, 4.124f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.774f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.6178f, -0.6178f, -0.05f, 1.2355f, 1.2355f, 4.194f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-0.759f, -0.759f, 0.0f, 1.518f, 1.518f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.774f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(24, 7).addBox(-0.592f, -0.592f, -0.05f, 1.184f, 1.184f, 3.99f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(36, 7).addBox(-0.66f, -0.66f, 0.0f, 1.32f, 1.32f, 3.41f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, -0.4538f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(47, 7).addBox(-0.5148f, -0.5148f, -0.05f, 1.0296f, 1.0296f, 3.48f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_panther_whip__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.675f, -0.675f, 0.0f, 1.35f, 1.35f, 3.675f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-0.5265f, -0.5265f, 0.05f, 1.053f, 1.053f, 3.745f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 3.865f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.325f, -0.1571f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.4875f, -0.4875f, -0.05f, 0.975f, 0.975f, 3.935f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 3.865f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.515f, 0.2269f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(11, 14).addBox(-0.575f, -0.575f, 0.0f, 1.15f, 1.15f, 3.675f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.515f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(22, 14).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.2f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.325f, -0.7505f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(27, 9).addBox(-0.945f, -0.945f, 0.0f, 1.89f, 1.89f, 2.254f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(37, 9).addBox(-0.7371f, -0.7371f, 0.05f, 1.4742f, 1.4742f, 2.324f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.755f, -1.755f, 0.0f, 3.51f, 3.51f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.904f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(14, 9).addBox(-1.3689f, -1.3689f, -0.05f, 2.7378f, 2.7378f, 2.8f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.43f, -2.43f, 0.0f, 4.86f, 4.86f, 3.07f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(34, 0).addBox(-1.8954f, -1.8954f, -0.05f, 3.7908f, 3.7908f, 3.14f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-2.34f, -2.34f, 0.0f, 4.68f, 4.68f, 2.934f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.72f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(49, 0).addBox(-1.8252f, -1.8252f, -0.05f, 3.6504f, 3.6504f, 3.004f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.584f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_fox_flared__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(18, 24).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 4.046f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(32, 24).addBox(-0.819f, -0.819f, 0.05f, 1.638f, 1.638f, 4.116f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(41, 13).addBox(-1.95f, -1.95f, 0.0f, 3.9f, 3.9f, 4.97f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.696f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-1.521f, -1.521f, -0.05f, 3.042f, 3.042f, 5.04f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.7f, -2.7f, 0.0f, 5.4f, 5.4f, 5.63f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.62f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-2.106f, -2.106f, -0.05f, 4.212f, 4.212f, 5.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-2.6f, -2.6f, 0.0f, 5.2f, 5.2f, 5.366f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.28f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(21, 13).addBox(-2.028f, -2.028f, -0.05f, 4.056f, 4.056f, 5.436f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 5.016f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_fox_flared__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(18, 25).addBox(-1.386f, -1.386f, 0.0f, 2.772f, 2.772f, 3.206f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(31, 25).addBox(-1.0811f, -1.0811f, 0.05f, 2.1622f, 2.1622f, 3.276f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(43, 13).addBox(-2.574f, -2.574f, 0.0f, 5.148f, 5.148f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.856f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 25).addBox(-2.0077f, -2.0077f, -0.05f, 4.0154f, 4.0154f, 3.99f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.564f, -3.564f, 0.0f, 7.128f, 7.128f, 4.43f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-2.7799f, -2.7799f, -0.05f, 5.5598f, 5.5598f, 4.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-3.432f, -3.432f, 0.0f, 6.864f, 6.864f, 4.226f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.08f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(22, 13).addBox(-2.677f, -2.677f, -0.05f, 5.3539f, 5.3539f, 4.296f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.876f, 0.2793f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_fox_flared__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(50, 11).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 3.01f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.819f, -0.819f, 0.05f, 1.638f, 1.638f, 3.08f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(18, 11).addBox(-1.95f, -1.95f, 0.0f, 3.9f, 3.9f, 3.675f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.66f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(35, 11).addBox(-1.521f, -1.521f, -0.05f, 3.042f, 3.042f, 3.745f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.7f, -2.7f, 0.0f, 5.4f, 5.4f, 4.15f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.325f, 0.1571f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(41, 0).addBox(-2.106f, -2.106f, -0.05f, 4.212f, 4.212f, 4.22f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-2.6f, -2.6f, 0.0f, 5.2f, 5.2f, 3.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-2.028f, -2.028f, -0.05f, 4.056f, 4.056f, 4.03f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.61f, -0.0175f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_snake_scaled__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.62f, -1.62f, 0.0f, 3.24f, 3.24f, 2.662f), PartPose.offsetAndRotation(0.0f, 10.8f, 1.2f, 0.9076f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-1.2636f, -1.2636f, 0.05f, 2.5272f, 2.5272f, 2.732f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.485f, -1.485f, 0.0f, 2.97f, 2.97f, 2.934f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-1.1583f, -1.1583f, -0.05f, 2.3166f, 2.3166f, 3.004f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-1.26f, -1.26f, 0.0f, 2.52f, 2.52f, 2.934f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.584f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(12, 14).addBox(-0.9828f, -0.9828f, -0.05f, 1.9656f, 1.9656f, 3.004f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.945f, -0.945f, 0.0f, 1.89f, 1.89f, 2.798f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.584f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(11, 21).addBox(-0.7371f, -0.7371f, -0.05f, 1.4742f, 1.4742f, 2.868f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(21, 21).addBox(-0.54f, -0.54f, 0.0f, 1.08f, 1.08f, 2.526f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.448f, -0.2443f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_snake_scaled__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-1.8f, -1.8f, 0.0f, 3.6f, 3.6f, 4.838f), PartPose.offsetAndRotation(0.0f, 10.8f, 1.2f, 0.9076f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(18, 10).addBox(-1.404f, -1.404f, 0.05f, 2.808f, 2.808f, 4.908f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 5.366f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(37, 0).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 5.436f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.4f, -1.4f, 0.0f, 2.8f, 2.8f, 5.366f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.016f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(35, 10).addBox(-1.092f, -1.092f, -0.05f, 2.184f, 2.184f, 5.436f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 5.102f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.016f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(16, 20).addBox(-0.819f, -0.819f, -0.05f, 1.638f, 1.638f, 5.172f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(31, 20).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 4.574f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.752f, -0.2443f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_snake_scaled__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.376f, -2.376f, 0.0f, 4.752f, 4.752f, 3.818f), PartPose.offsetAndRotation(0.0f, 10.8f, 1.2f, 0.9076f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-1.8533f, -1.8533f, 0.05f, 3.7066f, 3.7066f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-2.178f, -2.178f, 0.0f, 4.356f, 4.356f, 4.226f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.6988f, -1.6988f, -0.05f, 3.3977f, 3.3977f, 4.296f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(17, 10).addBox(-1.848f, -1.848f, 0.0f, 3.696f, 3.696f, 4.226f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.876f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(34, 10).addBox(-1.4414f, -1.4414f, -0.05f, 2.8829f, 2.8829f, 4.296f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-1.386f, -1.386f, 0.0f, 2.772f, 2.772f, 4.022f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.876f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(15, 19).addBox(-1.0811f, -1.0811f, -0.05f, 2.1622f, 2.1622f, 4.092f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(29, 19).addBox(-0.792f, -0.792f, 0.0f, 1.584f, 1.584f, 3.614f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.672f, -0.2443f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(41, 19).addBox(-0.6178f, -0.6178f, -0.05f, 1.2355f, 1.2355f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_snake_scaled__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8f, -1.8f, 0.0f, 3.6f, 3.6f, 3.58f), PartPose.offsetAndRotation(0.0f, 10.8f, 1.2f, 0.9076f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.404f, -1.404f, 0.05f, 2.808f, 2.808f, 3.65f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.65f, -1.65f, 0.0f, 3.3f, 3.3f, 3.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.192f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.287f, -1.287f, -0.05f, 2.574f, 2.574f, 4.03f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(47, 0).addBox(-1.4f, -1.4f, 0.0f, 2.8f, 2.8f, 3.96f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.61f, -0.7156f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(14, 9).addBox(-1.092f, -1.092f, -0.05f, 2.184f, 2.184f, 4.03f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(28, 9).addBox(-1.05f, -1.05f, 0.0f, 2.1f, 2.1f, 3.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.61f, -0.7156f, 0.2077f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(41, 9).addBox(-0.819f, -0.819f, -0.05f, 1.638f, 1.638f, 3.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(53, 9).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 3.39f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.42f, -0.5411f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_bear_bobtail__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.17f, -1.17f, 0.0f, 2.34f, 2.34f, 1.37f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(9, 0).addBox(-0.9126f, -0.9126f, 0.05f, 1.8252f, 1.8252f, 1.44f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-0.99f, -0.99f, 0.0f, 1.98f, 1.98f, 1.166f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.02f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-0.7722f, -0.7722f, -0.05f, 1.5444f, 1.5444f, 1.236f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.816f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.68f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.68f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_bear_bobtail__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 2.33f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.014f, -1.014f, 0.05f, 2.028f, 2.028f, 2.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-1.1f, -1.1f, 0.0f, 2.2f, 2.2f, 1.934f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.98f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.858f, -0.858f, -0.05f, 1.716f, 1.716f, 2.004f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.584f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.32f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.32f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_bear_bobtail__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.716f, -1.716f, 0.0f, 3.432f, 3.432f, 1.88f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.3385f, -1.3385f, 0.05f, 2.677f, 2.677f, 1.95f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-1.452f, -1.452f, 0.0f, 2.904f, 2.904f, 1.574f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.53f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(10, 7).addBox(-1.1326f, -1.1326f, -0.05f, 2.2651f, 2.2651f, 1.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.224f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.02f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.02f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_bear_bobtail__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 1.775f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.014f, -1.014f, 0.05f, 2.028f, 2.028f, 1.845f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-1.1f, -1.1f, 0.0f, 2.2f, 2.2f, 1.49f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.425f, -0.6458f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.858f, -0.858f, -0.05f, 1.716f, 1.716f, 1.56f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.14f, -0.2967f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.95f, -0.2967f, 0.2077f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.95f, -0.2967f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_rabbit_cotton__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 1.506f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-1.053f, -1.053f, 0.05f, 2.106f, 2.106f, 1.576f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-1.08f, -1.08f, 0.0f, 2.16f, 2.16f, 1.098f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.156f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.8424f, -0.8424f, -0.05f, 1.6848f, 1.6848f, 1.168f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.748f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.68f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.68f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_rabbit_cotton__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 2.594f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.17f, -1.17f, 0.05f, 2.34f, 2.34f, 2.664f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-1.2f, -1.2f, 0.0f, 2.4f, 2.4f, 1.802f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.244f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(10, 7).addBox(-0.936f, -0.936f, -0.05f, 1.872f, 1.872f, 1.872f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.452f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.32f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.32f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_rabbit_cotton__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.98f, -1.98f, 0.0f, 3.96f, 3.96f, 2.084f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.5444f, -1.5444f, 0.05f, 3.0888f, 3.0888f, 2.154f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-1.584f, -1.584f, 0.0f, 3.168f, 3.168f, 1.472f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.734f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(11, 8).addBox(-1.2355f, -1.2355f, -0.05f, 2.471f, 2.471f, 1.542f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.122f, 0.0f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.02f, 0.0f, 0.0f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.02f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_rabbit_cotton__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 1.965f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.3142f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-1.17f, -1.17f, 0.05f, 2.34f, 2.34f, 2.035f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-1.2f, -1.2f, 0.0f, 2.4f, 2.4f, 1.395f), PartPose.offsetAndRotation(0.0f, 0.0f, 1.615f, -0.576f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 6).addBox(-0.936f, -0.936f, -0.05f, 1.872f, 1.872f, 1.465f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.045f, -0.2967f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.95f, -0.2967f, 0.2077f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("tail_4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 0.95f, -0.2967f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_dragon_scaled__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.8f, -1.8f, 0.0f, 3.6f, 3.6f, 2.526f)
            .texOffs(41, 8).addBox(-0.35f, -3.15f, 0.2176f, 0.7f, 1.5f, 0.6963f)
            .texOffs(45, 8).addBox(-0.35f, -3.15f, 1.3056f, 0.7f, 1.5f, 0.6963f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.0f, 0.6981f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(27, 0).addBox(-1.404f, -1.404f, 0.05f, 2.808f, 2.808f, 2.596f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.53f, -1.53f, 0.0f, 3.06f, 3.06f, 2.798f)
            .texOffs(49, 8).addBox(-0.35f, -2.625f, 0.2448f, 0.7f, 1.245f, 0.7834f)
            .texOffs(53, 8).addBox(-0.35f, -2.625f, 1.4688f, 0.7f, 1.245f, 0.7834f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, -0.0349f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(39, 0).addBox(-1.1934f, -1.1934f, -0.05f, 2.3868f, 2.3868f, 2.868f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(51, 0).addBox(-1.215f, -1.215f, 0.0f, 2.43f, 2.43f, 2.934f)
            .texOffs(57, 8).addBox(-0.35f, -2.055f, 0.2584f, 0.7f, 0.99f, 0.8269f)
            .texOffs(0, 14).addBox(-0.35f, -2.055f, 1.5504f, 0.7f, 0.99f, 0.8269f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.448f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.9477f, -0.9477f, -0.05f, 1.8954f, 1.8954f, 3.004f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(11, 8).addBox(-0.9f, -0.9f, 0.0f, 1.8f, 1.8f, 2.798f)
            .texOffs(5, 14).addBox(-0.35f, -1.485f, 0.2448f, 0.7f, 0.735f, 0.7834f)
            .texOffs(9, 14).addBox(-0.35f, -1.485f, 1.4688f, 0.7f, 0.735f, 0.7834f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.584f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(22, 8).addBox(-0.702f, -0.702f, -0.05f, 1.404f, 1.404f, 2.868f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(32, 8).addBox(-0.54f, -0.54f, 0.0f, 1.08f, 1.08f, 2.662f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.448f, -0.1745f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_dragon_scaled__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.0f, -2.0f, 0.0f, 4.0f, 4.0f, 4.574f)
            .texOffs(45, 19).addBox(-0.35f, -3.35f, 0.4224f, 0.7f, 1.5f, 1.3517f)
            .texOffs(51, 19).addBox(-0.35f, -3.35f, 2.5344f, 0.7f, 1.5f, 1.3517f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.0f, 0.6981f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.56f, -1.56f, 0.05f, 3.12f, 3.12f, 4.644f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-1.7f, -1.7f, 0.0f, 3.4f, 3.4f, 5.102f)
            .texOffs(57, 19).addBox(-0.35f, -2.795f, 0.4752f, 0.7f, 1.245f, 1.5206f)
            .texOffs(0, 28).addBox(-0.35f, -2.795f, 2.8512f, 0.7f, 1.245f, 1.5206f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, -0.0349f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(17, 10).addBox(-1.326f, -1.326f, -0.05f, 2.652f, 2.652f, 5.172f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 5.366f)
            .texOffs(6, 28).addBox(-0.35f, -2.19f, 0.5016f, 0.7f, 0.99f, 1.6051f)
            .texOffs(12, 28).addBox(-0.35f, -2.19f, 3.0096f, 0.7f, 0.99f, 1.6051f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.752f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(34, 10).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 5.436f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 5.102f)
            .texOffs(18, 28).addBox(-0.35f, -1.585f, 0.4752f, 0.7f, 0.735f, 1.5206f)
            .texOffs(24, 28).addBox(-0.35f, -1.585f, 2.8512f, 0.7f, 0.735f, 1.5206f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.016f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(16, 19).addBox(-0.78f, -0.78f, -0.05f, 1.56f, 1.56f, 5.172f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(31, 19).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 4.838f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.752f, -0.1745f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_dragon_scaled__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.64f, -2.64f, 0.0f, 5.28f, 5.28f, 3.614f)
            .texOffs(53, 19).addBox(-0.35f, -3.99f, 0.3264f, 0.7f, 1.5f, 1.0445f)
            .texOffs(58, 19).addBox(-0.35f, -3.99f, 1.9584f, 0.7f, 1.5f, 1.0445f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.0f, 0.6981f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-2.0592f, -2.0592f, 0.05f, 4.1184f, 4.1184f, 3.684f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(19, 0).addBox(-2.244f, -2.244f, 0.0f, 4.488f, 4.488f, 4.022f)
            .texOffs(0, 27).addBox(-0.35f, -3.339f, 0.3672f, 0.7f, 1.245f, 1.175f)
            .texOffs(5, 27).addBox(-0.35f, -3.339f, 2.2032f, 0.7f, 1.245f, 1.175f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, -0.0349f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.7503f, -1.7503f, -0.05f, 3.5006f, 3.5006f, 4.092f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(17, 10).addBox(-1.782f, -1.782f, 0.0f, 3.564f, 3.564f, 4.226f)
            .texOffs(10, 27).addBox(-0.35f, -2.622f, 0.3876f, 0.7f, 0.99f, 1.2403f)
            .texOffs(15, 27).addBox(-0.35f, -2.622f, 2.3256f, 0.7f, 0.99f, 1.2403f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.672f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(34, 10).addBox(-1.39f, -1.39f, -0.05f, 2.7799f, 2.7799f, 4.296f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-1.32f, -1.32f, 0.0f, 2.64f, 2.64f, 4.022f)
            .texOffs(20, 27).addBox(-0.35f, -1.905f, 0.3672f, 0.7f, 0.735f, 1.175f)
            .texOffs(25, 27).addBox(-0.35f, -1.905f, 2.2032f, 0.7f, 0.735f, 1.175f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.876f, -0.2793f, 0.0f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(15, 19).addBox(-1.0296f, -1.0296f, -0.05f, 2.0592f, 2.0592f, 4.092f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(29, 19).addBox(-0.792f, -0.792f, 0.0f, 1.584f, 1.584f, 3.818f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.672f, -0.1745f, 0.0f, 0.0f));
        PartDefinition part9 = part8.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(41, 19).addBox(-0.6178f, -0.6178f, -0.05f, 1.2355f, 1.2355f, 3.888f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_dragon_scaled__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.0f, -2.0f, 0.0f, 4.0f, 4.0f, 3.39f)
            .texOffs(0, 17).addBox(-0.35f, -3.35f, 0.304f, 0.7f, 1.5f, 0.9728f)
            .texOffs(5, 17).addBox(-0.35f, -3.35f, 1.824f, 0.7f, 1.5f, 0.9728f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.0f, 0.6981f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_0r", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.56f, -1.56f, 0.05f, 3.12f, 3.12f, 3.46f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part2 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.7f, -1.7f, 0.0f, 3.4f, 3.4f, 3.77f)
            .texOffs(10, 17).addBox(-0.35f, -2.795f, 0.342f, 0.7f, 1.245f, 1.0944f)
            .texOffs(15, 17).addBox(-0.35f, -2.795f, 2.052f, 0.7f, 1.245f, 1.0944f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.3316f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_1r", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.326f, -1.326f, -0.05f, 2.652f, 2.652f, 3.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part4 = part2.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(47, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 3.96f)
            .texOffs(20, 17).addBox(-0.35f, -2.19f, 0.361f, 0.7f, 0.99f, 1.1552f)
            .texOffs(25, 17).addBox(-0.35f, -2.19f, 2.166f, 0.7f, 0.99f, 1.1552f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.42f, -0.576f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_2r", CubeListBuilder.create()
            .texOffs(14, 9).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 4.03f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part6 = part4.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(28, 9).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.77f)
            .texOffs(30, 17).addBox(-0.35f, -1.585f, 0.342f, 0.7f, 0.735f, 1.0944f)
            .texOffs(35, 17).addBox(-0.35f, -1.585f, 2.052f, 0.7f, 0.735f, 1.0944f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.61f, -0.576f, 0.2077f, 0.0f));
        PartDefinition part7 = part6.addOrReplaceChild("tail_3r", CubeListBuilder.create()
            .texOffs(41, 9).addBox(-0.78f, -0.78f, -0.05f, 1.56f, 1.56f, 3.84f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        PartDefinition part8 = part6.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(53, 9).addBox(-0.6f, -0.6f, 0.0f, 1.2f, 1.2f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.42f, -0.4712f, 0.2077f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_daemon_spade__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 2.73f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(10, 6).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, 0.5934f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(19, 6).addBox(-0.55f, -0.55f, 0.0f, 1.1f, 1.1f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(9, 12).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 2.73f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_tip", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, -0.02f, 0.0f, 4.8f, 0.02f, 4.6f)
            .texOffs(0, 6).addBox(-0.4f, -0.4f, -0.2f, 0.8f, 0.8f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.31f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_daemon_spade__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 4.77f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 4.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.42f, 0.5934f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.55f, -0.55f, 0.0f, 1.1f, 1.1f, 4.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.42f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(13, 8).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 4.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.42f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 4.77f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.42f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_tip", CubeListBuilder.create()
            .texOffs(0, 22).addBox(-2.4f, -0.02f, 0.0f, 4.8f, 0.02f, 4.6f)
            .texOffs(20, 22).addBox(-0.4f, -0.4f, -0.2f, 0.8f, 0.8f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.29f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_daemon_spade__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 3.92f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, 0.5934f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.55f, -0.55f, 0.0f, 1.1f, 1.1f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, 0.5236f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, -0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(11, 14).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 3.92f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_tip", CubeListBuilder.create()
            .texOffs(12, 7).addBox(-2.4f, -0.02f, 0.0f, 4.8f, 0.02f, 4.6f)
            .texOffs(22, 14).addBox(-0.4f, -0.4f, -0.2f, 0.8f, 0.8f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.465f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_daemon_spade__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 3.58f), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5236f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.625f, -0.625f, 0.0f, 1.25f, 1.25f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, 0.2793f, 0.2199f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create()
            .texOffs(11, 7).addBox(-0.55f, -0.55f, 0.0f, 1.1f, 1.1f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, 0.2094f, 0.2199f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.6632f, 0.2199f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(11, 13).addBox(-0.45f, -0.45f, 0.0f, 0.9f, 0.9f, 3.58f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.8378f, 0.2199f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_tip", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-2.4f, -0.02f, 0.0f, 4.8f, 0.02f, 4.6f)
            .texOffs(21, 13).addBox(-0.4f, -0.4f, -0.2f, 0.8f, 0.8f, 3.6f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.135f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition wings_harpy_feathered__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(10, 25).addBox(-5.912f, -0.825f, -0.75f, 6.112f, 1.65f, 1.5f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(50, 0).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(-0.714f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(55, 0).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(-2.142f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(-3.57f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(5, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(-4.998f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(44, 25).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(-0.5712f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(49, 25).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(-1.7136f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(54, 25).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(-2.856f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(59, 25).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(-3.9984f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(-5.1408f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(16, 36).addBox(-5.64f, -0.66f, -0.6f, 5.84f, 1.32f, 1.2f), PartPose.offsetAndRotation(-5.712f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(10, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(-0.68f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(15, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(-2.04f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(20, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(-3.4f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(25, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(-4.76f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(40, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(-0.544f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(44, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(-1.632f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(48, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(-2.72f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(52, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(-3.808f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(56, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(-4.896f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(48, 36).addBox(-6.32f, -0.495f, -0.45f, 6.52f, 0.99f, 0.9f), PartPose.offsetAndRotation(-5.44f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.7616f, 0.02f), PartPose.offsetAndRotation(-0.612f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(5, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.6205f, 0.02f), PartPose.offsetAndRotation(-1.836f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.4794f, 0.02f), PartPose.offsetAndRotation(-3.06f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.3382f, 0.02f), PartPose.offsetAndRotation(-4.284f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.1971f, 0.02f), PartPose.offsetAndRotation(-5.508f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(30, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.2689f, 0.02f), PartPose.offsetAndRotation(-0.612f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(35, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.1913f, 0.02f), PartPose.offsetAndRotation(-1.836f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(40, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.1136f, 0.02f), PartPose.offsetAndRotation(-3.06f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(45, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.036f, 0.02f), PartPose.offsetAndRotation(-4.284f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(5, 31).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 3.9584f, 0.02f), PartPose.offsetAndRotation(-5.508f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(10, 17).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(27, 25).addBox(-0.2f, -0.825f, -0.75f, 6.112f, 1.65f, 1.5f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(30, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(0.714f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(35, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(2.142f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(40, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(3.57f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(45, 9).addBox(-0.9639f, 0.0f, 0.0f, 1.9278f, 6.192f, 0.02f), PartPose.offsetAndRotation(4.998f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(10, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(0.5712f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(15, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(1.7136f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(20, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(2.856f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(25, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(3.9984f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(30, 31).addBox(-0.7711f, 0.0f, 0.0f, 1.5422f, 3.4056f, 0.02f), PartPose.offsetAndRotation(5.1408f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(32, 36).addBox(-0.2f, -0.66f, -0.6f, 5.84f, 1.32f, 1.2f), PartPose.offsetAndRotation(5.712f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(50, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(0.68f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(55, 9).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(2.04f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(3.4f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(5, 17).addBox(-0.918f, 0.0f, 0.0f, 1.836f, 6.48f, 0.02f), PartPose.offsetAndRotation(4.76f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(60, 31).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(0.544f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(0, 36).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(1.632f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(4, 36).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(2.72f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(8, 36).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(3.808f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(12, 36).addBox(-0.7344f, 0.0f, 0.0f, 1.4688f, 3.564f, 0.02f), PartPose.offsetAndRotation(4.896f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 41).addBox(-0.2f, -0.495f, -0.45f, 6.52f, 0.99f, 0.9f), PartPose.offsetAndRotation(5.44f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.7616f, 0.02f), PartPose.offsetAndRotation(0.612f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.6205f, 0.02f), PartPose.offsetAndRotation(1.836f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(35, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.4794f, 0.02f), PartPose.offsetAndRotation(3.06f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(40, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.3382f, 0.02f), PartPose.offsetAndRotation(4.284f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(45, 0).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 7.1971f, 0.02f), PartPose.offsetAndRotation(5.508f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(50, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.2689f, 0.02f), PartPose.offsetAndRotation(0.612f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(55, 17).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.1913f, 0.02f), PartPose.offsetAndRotation(1.836f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(0, 25).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.1136f, 0.02f), PartPose.offsetAndRotation(3.06f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(5, 25).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 4.036f, 0.02f), PartPose.offsetAndRotation(4.284f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(35, 31).addBox(-0.8262f, 0.0f, 0.0f, 1.6524f, 3.9584f, 0.02f), PartPose.offsetAndRotation(5.508f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(20, 17).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_harpy_feathered__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(77, 30).addBox(-10.7f, -0.825f, -0.75f, 10.9f, 1.65f, 1.5f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(16, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(-1.3125f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(25, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(-3.9375f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(34, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(-6.5625f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(43, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(-9.1875f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(60, 23).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(-1.05f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(67, 23).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(-3.15f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(74, 23).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(-5.25f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(81, 23).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(-7.35f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(88, 23).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(-9.45f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(26, 36).addBox(-10.2f, -0.66f, -0.6f, 10.4f, 1.32f, 1.2f), PartPose.offsetAndRotation(-10.5f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(80, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(-1.25f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(88, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(-3.75f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(96, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(-6.25f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(104, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(-8.75f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(95, 23).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(-1.0f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(102, 23).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(-3.0f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(109, 23).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(-5.0f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(116, 23).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(-7.0f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(0, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(-9.0f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(76, 36).addBox(-11.45f, -0.495f, -0.45f, 11.65f, 0.99f, 0.9f), PartPose.offsetAndRotation(-10.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.78f, 0.02f), PartPose.offsetAndRotation(-1.125f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.584f, 0.02f), PartPose.offsetAndRotation(-3.375f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.388f, 0.02f), PartPose.offsetAndRotation(-5.625f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.192f, 0.02f), PartPose.offsetAndRotation(-7.875f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 9.996f, 0.02f), PartPose.offsetAndRotation(-10.125f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(88, 12).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.929f, 0.02f), PartPose.offsetAndRotation(-1.125f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(96, 12).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.8212f, 0.02f), PartPose.offsetAndRotation(-3.375f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(104, 12).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.7134f, 0.02f), PartPose.offsetAndRotation(-5.625f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(112, 12).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.6056f, 0.02f), PartPose.offsetAndRotation(-7.875f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(120, 12).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.4978f, 0.02f), PartPose.offsetAndRotation(-10.125f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(40, 23).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 36).addBox(-0.2f, -0.825f, -0.75f, 10.9f, 1.65f, 1.5f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(52, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(1.3125f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(61, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(3.9375f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(70, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(6.5625f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(79, 12).addBox(-1.7719f, 0.0f, 0.0f, 3.5438f, 8.6f, 0.02f), PartPose.offsetAndRotation(9.1875f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(7, 30).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(1.05f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(14, 30).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(3.15f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(21, 30).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(5.25f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(28, 30).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(7.35f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(35, 30).addBox(-1.4175f, 0.0f, 0.0f, 2.835f, 4.73f, 0.02f), PartPose.offsetAndRotation(9.45f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(51, 36).addBox(-0.2f, -0.66f, -0.6f, 10.4f, 1.32f, 1.2f), PartPose.offsetAndRotation(10.5f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(112, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(1.25f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(120, 0).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(3.75f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(6.25f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(8, 12).addBox(-1.6875f, 0.0f, 0.0f, 3.375f, 9.0f, 0.02f), PartPose.offsetAndRotation(8.75f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(42, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(1.0f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(49, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(3.0f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(56, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(5.0f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(63, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(7.0f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(70, 30).addBox(-1.35f, 0.0f, 0.0f, 2.7f, 4.95f, 0.02f), PartPose.offsetAndRotation(9.0f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 41).addBox(-0.2f, -0.495f, -0.45f, 11.65f, 0.99f, 0.9f), PartPose.offsetAndRotation(10.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(40, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.78f, 0.02f), PartPose.offsetAndRotation(1.125f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.584f, 0.02f), PartPose.offsetAndRotation(3.375f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(56, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.388f, 0.02f), PartPose.offsetAndRotation(5.625f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(64, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 10.192f, 0.02f), PartPose.offsetAndRotation(7.875f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(72, 0).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 9.996f, 0.02f), PartPose.offsetAndRotation(10.125f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(0, 23).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.929f, 0.02f), PartPose.offsetAndRotation(1.125f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(8, 23).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.8212f, 0.02f), PartPose.offsetAndRotation(3.375f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(16, 23).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.7134f, 0.02f), PartPose.offsetAndRotation(5.625f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(24, 23).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.6056f, 0.02f), PartPose.offsetAndRotation(7.875f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(32, 23).addBox(-1.5188f, 0.0f, 0.0f, 3.0375f, 5.4978f, 0.02f), PartPose.offsetAndRotation(10.125f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(50, 23).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
    public static LayerDefinition wings_harpy_feathered__broad() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(20, 38).addBox(-9.272f, -0.825f, -0.75f, 9.472f, 1.65f, 1.5f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(70, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(-1.134f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(78, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(-3.402f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(86, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(-5.67f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(94, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(-7.938f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(7, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(-0.9072f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(13, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(-2.7216f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(19, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(-4.536f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(25, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(-6.3504f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(31, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(-8.1648f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(66, 38).addBox(-8.84f, -0.66f, -0.6f, 9.04f, 1.32f, 1.2f), PartPose.offsetAndRotation(-9.072f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(8, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(-1.08f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(15, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(-3.24f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(22, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(-5.4f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(29, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(-7.56f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(37, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(-0.864f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(43, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(-2.592f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(49, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(-4.32f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(55, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(-6.048f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(61, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(-7.776f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 44).addBox(-9.92f, -0.495f, -0.45f, 10.12f, 0.99f, 0.9f), PartPose.offsetAndRotation(-8.64f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 14.014f, 0.02f), PartPose.offsetAndRotation(-0.972f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.7592f, 0.02f), PartPose.offsetAndRotation(-2.916f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.5044f, 0.02f), PartPose.offsetAndRotation(-4.86f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.2496f, 0.02f), PartPose.offsetAndRotation(-6.804f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(35, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 12.9948f, 0.02f), PartPose.offsetAndRotation(-8.748f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(64, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.7077f, 0.02f), PartPose.offsetAndRotation(-0.972f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(71, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.5676f, 0.02f), PartPose.offsetAndRotation(-2.916f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(78, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.4274f, 0.02f), PartPose.offsetAndRotation(-4.86f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(85, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.2873f, 0.02f), PartPose.offsetAndRotation(-6.804f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(92, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.1471f, 0.02f), PartPose.offsetAndRotation(-8.748f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(0, 38).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(43, 38).addBox(-0.2f, -0.825f, -0.75f, 9.472f, 1.65f, 1.5f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(102, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(1.134f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(110, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(3.402f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(118, 0).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(5.67f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-1.5309f, 0.0f, 0.0f, 3.0618f, 11.18f, 0.02f), PartPose.offsetAndRotation(7.938f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(67, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(0.9072f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(73, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(2.7216f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(79, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(4.536f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(85, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(6.3504f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(91, 29).addBox(-1.2247f, 0.0f, 0.0f, 2.4494f, 6.149f, 0.02f), PartPose.offsetAndRotation(8.1648f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(88, 38).addBox(-0.2f, -0.66f, -0.6f, 9.04f, 1.32f, 1.2f), PartPose.offsetAndRotation(9.072f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(36, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(1.08f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(43, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(3.24f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(50, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(5.4f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(57, 16).addBox(-1.458f, 0.0f, 0.0f, 2.916f, 11.7f, 0.02f), PartPose.offsetAndRotation(7.56f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(97, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(0.864f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(103, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(2.592f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(109, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(4.32f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(115, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(6.048f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(121, 29).addBox(-1.1664f, 0.0f, 0.0f, 2.3328f, 6.435f, 0.02f), PartPose.offsetAndRotation(7.776f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(24, 44).addBox(-0.2f, -0.495f, -0.45f, 10.12f, 0.99f, 0.9f), PartPose.offsetAndRotation(8.64f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(7, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 14.014f, 0.02f), PartPose.offsetAndRotation(0.972f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.7592f, 0.02f), PartPose.offsetAndRotation(2.916f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(49, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.5044f, 0.02f), PartPose.offsetAndRotation(4.86f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(56, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 13.2496f, 0.02f), PartPose.offsetAndRotation(6.804f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(63, 0).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 12.9948f, 0.02f), PartPose.offsetAndRotation(8.748f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(99, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.7077f, 0.02f), PartPose.offsetAndRotation(0.972f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(106, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.5676f, 0.02f), PartPose.offsetAndRotation(2.916f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(113, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.4274f, 0.02f), PartPose.offsetAndRotation(4.86f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(120, 16).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.2873f, 0.02f), PartPose.offsetAndRotation(6.804f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(0, 29).addBox(-1.3122f, 0.0f, 0.0f, 2.6244f, 7.1471f, 0.02f), PartPose.offsetAndRotation(8.748f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(10, 38).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
    public static LayerDefinition wings_dragon_leathery__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-5.998f, -0.75f, -0.75f, 6.148f, 1.5f, 1.5f)
            .texOffs(0, 0).addBox(-5.848f, 0.2f, 0.05f, 5.848f, 5.472f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(52, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.089f, 0.6f), PartPose.offsetAndRotation(-5.731f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(34, 14).addBox(-5.93f, -0.6f, -0.6f, 6.08f, 1.2f, 1.2f)
            .texOffs(13, 0).addBox(-5.78f, 0.2f, 0.05f, 5.78f, 5.04f, 0.02f), PartPose.offsetAndRotation(-5.848f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(16, 18).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(56, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.6872f, 0.6f), PartPose.offsetAndRotation(-5.6644f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(32, 18).addBox(-6.27f, -0.45f, -0.45f, 6.42f, 0.9f, 0.9f)
            .texOffs(4, 7).addBox(-6.12f, 0.2f, 0.05f, 6.12f, 4.608f, 0.02f), PartPose.offsetAndRotation(-5.78f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(20, 18).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(52, 7).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.2854f, 0.6f), PartPose.offsetAndRotation(-5.9976f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(32, 7).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(17, 14).addBox(-0.15f, -0.75f, -0.75f, 6.148f, 1.5f, 1.5f)
            .texOffs(26, 0).addBox(0.0f, 0.2f, 0.05f, 5.848f, 5.472f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(60, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.089f, 0.6f), PartPose.offsetAndRotation(5.731f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 18).addBox(-0.15f, -0.6f, -0.6f, 6.08f, 1.2f, 1.2f)
            .texOffs(39, 0).addBox(0.0f, 0.2f, 0.05f, 5.78f, 5.04f, 0.02f), PartPose.offsetAndRotation(5.848f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(24, 18).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.6872f, 0.6f), PartPose.offsetAndRotation(5.6644f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(48, 18).addBox(-0.15f, -0.45f, -0.45f, 6.42f, 0.9f, 0.9f)
            .texOffs(18, 7).addBox(0.0f, 0.2f, 0.05f, 6.12f, 4.608f, 0.02f), PartPose.offsetAndRotation(5.78f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(28, 18).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(56, 7).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.2854f, 0.6f), PartPose.offsetAndRotation(5.9976f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(42, 7).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_dragon_leathery__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(20, 26).addBox(-10.9f, -0.75f, -0.75f, 11.05f, 1.5f, 1.5f)
            .texOffs(0, 0).addBox(-10.75f, 0.2f, 0.05f, 10.75f, 7.6f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(46, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.068f, 0.6f), PartPose.offsetAndRotation(-10.535f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(27, 32).addBox(-10.775f, -0.6f, -0.6f, 10.925f, 1.2f, 1.2f)
            .texOffs(23, 0).addBox(-10.625f, 0.2f, 0.05f, 10.625f, 7.0f, 0.02f), PartPose.offsetAndRotation(-10.75f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(26, 36).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(50, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(-10.4125f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 40).addBox(-11.4f, -0.45f, -0.45f, 11.55f, 0.9f, 0.9f)
            .texOffs(0, 18).addBox(-11.25f, 0.2f, 0.05f, 11.25f, 6.4f, 0.02f), PartPose.offsetAndRotation(-10.625f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(30, 36).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(48, 18).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(-11.025f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 32).addBox(-0.15f, -0.75f, -0.75f, 11.05f, 1.5f, 1.5f)
            .texOffs(0, 9).addBox(0.0f, 0.2f, 0.05f, 10.75f, 7.6f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(54, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.068f, 0.6f), PartPose.offsetAndRotation(10.535f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 36).addBox(-0.15f, -0.6f, -0.6f, 10.925f, 1.2f, 1.2f)
            .texOffs(23, 9).addBox(0.0f, 0.2f, 0.05f, 10.625f, 7.0f, 0.02f), PartPose.offsetAndRotation(10.75f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(34, 36).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(58, 9).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(10.4125f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(26, 40).addBox(-0.15f, -0.45f, -0.45f, 11.55f, 0.9f, 0.9f)
            .texOffs(24, 18).addBox(0.0f, 0.2f, 0.05f, 11.25f, 6.4f, 0.02f), PartPose.offsetAndRotation(10.625f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(38, 36).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(52, 18).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(11.025f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(10, 26).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_dragon_leathery__broad() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 32).addBox(-9.438f, -0.75f, -0.75f, 9.588f, 1.5f, 1.5f)
            .texOffs(0, 0).addBox(-9.288f, 0.2f, 0.05f, 9.288f, 9.88f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(20, 11).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 9.1884f, 0.6f), PartPose.offsetAndRotation(-9.1022f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 36).addBox(-9.33f, -0.6f, -0.6f, 9.48f, 1.2f, 1.2f)
            .texOffs(20, 0).addBox(-9.18f, 0.2f, 0.05f, 9.18f, 9.1f, 0.02f), PartPose.offsetAndRotation(-9.288f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(46, 36).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(24, 11).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.463f, 0.6f), PartPose.offsetAndRotation(-8.9964f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 40).addBox(-9.87f, -0.45f, -0.45f, 10.02f, 0.9f, 0.9f)
            .texOffs(36, 11).addBox(-9.72f, 0.2f, 0.05f, 9.72f, 8.32f, 0.02f), PartPose.offsetAndRotation(-9.18f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(50, 36).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(21, 22).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.7376f, 0.6f), PartPose.offsetAndRotation(-9.5256f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(29, 22).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(24, 32).addBox(-0.15f, -0.75f, -0.75f, 9.588f, 1.5f, 1.5f)
            .texOffs(40, 0).addBox(0.0f, 0.2f, 0.05f, 9.288f, 9.88f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(28, 11).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 9.1884f, 0.6f), PartPose.offsetAndRotation(9.1022f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(23, 36).addBox(-0.15f, -0.6f, -0.6f, 9.48f, 1.2f, 1.2f)
            .texOffs(0, 11).addBox(0.0f, 0.2f, 0.05f, 9.18f, 9.1f, 0.02f), PartPose.offsetAndRotation(9.288f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(54, 36).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(32, 11).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.463f, 0.6f), PartPose.offsetAndRotation(8.9964f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(23, 40).addBox(-0.15f, -0.45f, -0.45f, 10.02f, 0.9f, 0.9f)
            .texOffs(0, 22).addBox(0.0f, 0.2f, 0.05f, 9.72f, 8.32f, 0.02f), PartPose.offsetAndRotation(9.18f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(58, 36).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(25, 22).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.7376f, 0.6f), PartPose.offsetAndRotation(9.5256f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(39, 22).addBox(-0.975f, -0.975f, 0.0f, 1.95f, 1.95f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_daemon_bat__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-5.726f, -0.575f, -0.575f, 5.876f, 1.15f, 1.15f)
            .texOffs(0, 0).addBox(-5.576f, 0.2f, 0.05f, 5.576f, 5.04f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(26, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.6872f, 0.6f), PartPose.offsetAndRotation(-5.4645f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(16, 17).addBox(-5.93f, -0.46f, -0.46f, 6.08f, 0.92f, 0.92f)
            .texOffs(14, 7).addBox(-5.78f, 0.2f, 0.05f, 5.78f, 4.896f, 0.02f), PartPose.offsetAndRotation(-5.576f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(32, 13).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.5533f, 0.6f), PartPose.offsetAndRotation(-5.6644f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(48, 13).addBox(-6.406f, -0.345f, -0.345f, 6.556f, 0.69f, 0.69f)
            .texOffs(50, 0).addBox(-6.256f, 0.2f, 0.05f, 6.256f, 4.752f, 0.02f), PartPose.offsetAndRotation(-5.78f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(36, 13).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(34, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.4194f, 0.6f), PartPose.offsetAndRotation(-6.1309f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(40, 7).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(16, 13).addBox(-0.15f, -0.575f, -0.575f, 5.876f, 1.15f, 1.15f)
            .texOffs(13, 0).addBox(0.0f, 0.2f, 0.05f, 5.576f, 5.04f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.6872f, 0.6f), PartPose.offsetAndRotation(5.4645f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(31, 17).addBox(-0.15f, -0.46f, -0.46f, 6.08f, 0.92f, 0.92f)
            .texOffs(27, 7).addBox(0.0f, 0.2f, 0.05f, 5.78f, 4.896f, 0.02f), PartPose.offsetAndRotation(5.576f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(40, 13).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.5533f, 0.6f), PartPose.offsetAndRotation(5.6644f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 17).addBox(-0.15f, -0.345f, -0.345f, 6.556f, 0.69f, 0.69f)
            .texOffs(0, 7).addBox(0.0f, 0.2f, 0.05f, 6.256f, 4.752f, 0.02f), PartPose.offsetAndRotation(5.78f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(44, 13).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(46, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.4194f, 0.6f), PartPose.offsetAndRotation(6.1309f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(49, 7).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_daemon_bat__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(18, 25).addBox(-10.4f, -0.575f, -0.575f, 10.55f, 1.15f, 1.15f)
            .texOffs(0, 0).addBox(-10.25f, 0.2f, 0.05f, 10.25f, 7.0f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(44, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(-10.045f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 37).addBox(-10.775f, -0.46f, -0.46f, 10.925f, 0.92f, 0.92f)
            .texOffs(0, 17).addBox(-10.625f, 0.2f, 0.05f, 10.625f, 6.8f, 0.02f), PartPose.offsetAndRotation(-10.25f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(25, 30).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(46, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.324f, 0.6f), PartPose.offsetAndRotation(-10.4125f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 34).addBox(-11.65f, -0.345f, -0.345f, 11.8f, 0.69f, 0.69f)
            .texOffs(0, 9).addBox(-11.5f, 0.2f, 0.05f, 11.5f, 6.6f, 0.02f), PartPose.offsetAndRotation(-10.625f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(29, 30).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(50, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.138f, 0.6f), PartPose.offsetAndRotation(-11.27f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(0, 25).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 30).addBox(-0.15f, -0.575f, -0.575f, 10.55f, 1.15f, 1.15f)
            .texOffs(22, 0).addBox(0.0f, 0.2f, 0.05f, 10.25f, 7.0f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.51f, 0.6f), PartPose.offsetAndRotation(10.045f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(25, 37).addBox(-0.15f, -0.46f, -0.46f, 10.925f, 0.92f, 0.92f)
            .texOffs(23, 17).addBox(0.0f, 0.2f, 0.05f, 10.625f, 6.8f, 0.02f), PartPose.offsetAndRotation(10.25f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(33, 30).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(54, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.324f, 0.6f), PartPose.offsetAndRotation(10.4125f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(26, 34).addBox(-0.15f, -0.345f, -0.345f, 11.8f, 0.69f, 0.69f)
            .texOffs(25, 9).addBox(0.0f, 0.2f, 0.05f, 11.5f, 6.6f, 0.02f), PartPose.offsetAndRotation(10.625f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(37, 30).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(58, 17).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.138f, 0.6f), PartPose.offsetAndRotation(11.27f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(9, 25).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_daemon_bat__broad() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-9.006f, -0.575f, -0.575f, 9.156f, 1.15f, 1.15f)
            .texOffs(0, 0).addBox(-8.856f, 0.2f, 0.05f, 8.856f, 9.1f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.463f, 0.6f), PartPose.offsetAndRotation(-8.6789f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 38).addBox(-9.33f, -0.46f, -0.46f, 9.48f, 0.92f, 0.92f)
            .texOffs(42, 11).addBox(-9.18f, 0.2f, 0.05f, 9.18f, 8.84f, 0.02f), PartPose.offsetAndRotation(-8.856f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(44, 31).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(20, 21).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.2212f, 0.6f), PartPose.offsetAndRotation(-8.9964f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(0, 35).addBox(-10.086f, -0.345f, -0.345f, 10.236f, 0.69f, 0.69f)
            .texOffs(0, 11).addBox(-9.936f, 0.2f, 0.05f, 9.936f, 8.58f, 0.02f), PartPose.offsetAndRotation(-9.18f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(48, 31).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(24, 21).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.9794f, 0.6f), PartPose.offsetAndRotation(-9.7373f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(36, 21).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(22, 31).addBox(-0.15f, -0.575f, -0.575f, 9.156f, 1.15f, 1.15f)
            .texOffs(19, 0).addBox(0.0f, 0.2f, 0.05f, 8.856f, 9.1f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.463f, 0.6f), PartPose.offsetAndRotation(8.6789f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(22, 38).addBox(-0.15f, -0.46f, -0.46f, 9.48f, 0.92f, 0.92f)
            .texOffs(0, 21).addBox(0.0f, 0.2f, 0.05f, 9.18f, 8.84f, 0.02f), PartPose.offsetAndRotation(8.856f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(52, 31).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(28, 21).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 8.2212f, 0.6f), PartPose.offsetAndRotation(8.9964f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(23, 35).addBox(-0.15f, -0.345f, -0.345f, 10.236f, 0.69f, 0.69f)
            .texOffs(21, 11).addBox(0.0f, 0.2f, 0.05f, 9.936f, 8.58f, 0.02f), PartPose.offsetAndRotation(9.18f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(56, 31).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(32, 21).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.9794f, 0.6f), PartPose.offsetAndRotation(9.7373f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(45, 21).addBox(-0.7475f, -0.7475f, 0.0f, 1.495f, 1.495f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_vampire_bat__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(8, 12).addBox(-5.046f, -0.475f, -0.475f, 5.196f, 0.95f, 0.95f)
            .texOffs(24, 0).addBox(-4.896f, 0.2f, 0.05f, 4.896f, 4.608f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(11, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.2854f, 0.6f), PartPose.offsetAndRotation(-4.7981f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(36, 12).addBox(-4.91f, -0.38f, -0.38f, 5.06f, 0.76f, 0.76f)
            .texOffs(35, 0).addBox(-4.76f, 0.2f, 0.05f, 4.76f, 4.32f, 0.02f), PartPose.offsetAndRotation(-4.896f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(53, 6).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(15, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.0176f, 0.6f), PartPose.offsetAndRotation(-4.6648f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(49, 12).addBox(-5.25f, -0.285f, -0.285f, 5.4f, 0.57f, 0.57f)
            .texOffs(0, 0).addBox(-5.1f, 0.2f, 0.05f, 5.1f, 4.032f, 0.02f), PartPose.offsetAndRotation(-4.76f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(57, 6).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(19, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 3.7498f, 0.6f), PartPose.offsetAndRotation(-4.998f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(35, 6).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(22, 12).addBox(-0.15f, -0.475f, -0.475f, 5.196f, 0.95f, 0.95f)
            .texOffs(46, 0).addBox(0.0f, 0.2f, 0.05f, 4.896f, 4.608f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(23, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.2854f, 0.6f), PartPose.offsetAndRotation(4.7981f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-0.15f, -0.38f, -0.38f, 5.06f, 0.76f, 0.76f)
            .texOffs(0, 6).addBox(0.0f, 0.2f, 0.05f, 4.76f, 4.32f, 0.02f), PartPose.offsetAndRotation(4.896f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(27, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 4.0176f, 0.6f), PartPose.offsetAndRotation(4.6648f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(13, 16).addBox(-0.15f, -0.285f, -0.285f, 5.4f, 0.57f, 0.57f)
            .texOffs(12, 0).addBox(0.0f, 0.2f, 0.05f, 5.1f, 4.032f, 0.02f), PartPose.offsetAndRotation(4.76f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(4, 12).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(31, 6).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 3.7498f, 0.6f), PartPose.offsetAndRotation(4.998f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(44, 6).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_vampire_bat__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(0, 23).addBox(-9.15f, -0.475f, -0.475f, 9.3f, 0.95f, 0.95f)
            .texOffs(0, 0).addBox(-9.0f, 0.2f, 0.05f, 9.0f, 6.4f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(19, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(-8.82f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(0, 29).addBox(-8.9f, -0.38f, -0.38f, 9.05f, 0.76f, 0.76f)
            .texOffs(40, 0).addBox(-8.75f, 0.2f, 0.05f, 8.75f, 6.0f, 0.02f), PartPose.offsetAndRotation(-9.0f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(46, 16).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(23, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.58f, 0.6f), PartPose.offsetAndRotation(-8.575f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(22, 23).addBox(-9.525f, -0.285f, -0.285f, 9.675f, 0.57f, 0.57f)
            .texOffs(35, 8).addBox(-9.375f, 0.2f, 0.05f, 9.375f, 5.6f, 0.02f), PartPose.offsetAndRotation(-8.75f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(50, 16).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(20, 16).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.208f, 0.6f), PartPose.offsetAndRotation(-9.1875f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(28, 16).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-0.15f, -0.475f, -0.475f, 9.3f, 0.95f, 0.95f)
            .texOffs(20, 0).addBox(0.0f, 0.2f, 0.05f, 9.0f, 6.4f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(27, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.952f, 0.6f), PartPose.offsetAndRotation(8.82f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(21, 29).addBox(-0.15f, -0.38f, -0.38f, 9.05f, 0.76f, 0.76f)
            .texOffs(0, 8).addBox(0.0f, 0.2f, 0.05f, 8.75f, 6.0f, 0.02f), PartPose.offsetAndRotation(9.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(54, 16).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(31, 8).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.58f, 0.6f), PartPose.offsetAndRotation(8.575f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(22, 26).addBox(-0.15f, -0.285f, -0.285f, 9.675f, 0.57f, 0.57f)
            .texOffs(0, 16).addBox(0.0f, 0.2f, 0.05f, 9.375f, 5.6f, 0.02f), PartPose.offsetAndRotation(8.75f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(58, 16).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(24, 16).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 5.208f, 0.6f), PartPose.offsetAndRotation(9.1875f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(37, 16).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_vampire_bat__broad() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(38, 19).addBox(-7.926f, -0.475f, -0.475f, 8.076f, 0.95f, 0.95f)
            .texOffs(0, 0).addBox(-7.776f, 0.2f, 0.05f, 7.776f, 8.32f, 0.02f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_rib", CubeListBuilder.create()
            .texOffs(34, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.7376f, 0.6f), PartPose.offsetAndRotation(-7.6205f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(20, 28).addBox(-7.71f, -0.38f, -0.38f, 7.86f, 0.76f, 0.76f)
            .texOffs(18, 10).addBox(-7.56f, 0.2f, 0.05f, 7.56f, 7.8f, 0.02f), PartPose.offsetAndRotation(-7.776f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part3 = part2.addOrReplaceChild("wing_r_1_claw", CubeListBuilder.create()
            .texOffs(22, 19).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.3491f));
        PartDefinition part4 = part2.addOrReplaceChild("wing_r_1_rib", CubeListBuilder.create()
            .texOffs(52, 10).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.254f, 0.6f), PartPose.offsetAndRotation(-7.4088f, 0.0f, 0.05f, 0.0f, 0.0f, -0.1745f));
        PartDefinition part5 = part2.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(39, 28).addBox(-8.25f, -0.285f, -0.285f, 8.4f, 0.57f, 0.57f)
            .texOffs(42, 0).addBox(-8.1f, 0.2f, 0.05f, 8.1f, 7.28f, 0.02f), PartPose.offsetAndRotation(-7.56f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part6 = part5.addOrReplaceChild("wing_r_2_claw", CubeListBuilder.create()
            .texOffs(26, 19).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, 0.5236f));
        PartDefinition part7 = part5.addOrReplaceChild("wing_r_2_rib", CubeListBuilder.create()
            .texOffs(56, 10).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.7704f, 0.6f), PartPose.offsetAndRotation(-7.938f, 0.0f, 0.05f, 0.0f, 0.0f, -0.0698f));
        PartDefinition part8 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(4, 19).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part9 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 28).addBox(-0.15f, -0.475f, -0.475f, 8.076f, 0.95f, 0.95f)
            .texOffs(17, 0).addBox(0.0f, 0.2f, 0.05f, 7.776f, 8.32f, 0.02f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part10 = part9.addOrReplaceChild("wing_l_0_rib", CubeListBuilder.create()
            .texOffs(38, 0).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.7376f, 0.6f), PartPose.offsetAndRotation(7.6205f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part11 = part9.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-0.15f, -0.38f, -0.38f, 7.86f, 0.76f, 0.76f)
            .texOffs(35, 10).addBox(0.0f, 0.2f, 0.05f, 7.56f, 7.8f, 0.02f), PartPose.offsetAndRotation(7.776f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part12 = part11.addOrReplaceChild("wing_l_1_claw", CubeListBuilder.create()
            .texOffs(30, 19).addBox(-0.35f, -2.2f, -0.35f, 0.7f, 2.2f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.3491f));
        PartDefinition part13 = part11.addOrReplaceChild("wing_l_1_rib", CubeListBuilder.create()
            .texOffs(60, 10).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 7.254f, 0.6f), PartPose.offsetAndRotation(7.4088f, 0.0f, 0.05f, 0.0f, 0.0f, 0.1745f));
        PartDefinition part14 = part11.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(19, 31).addBox(-0.15f, -0.285f, -0.285f, 8.4f, 0.57f, 0.57f)
            .texOffs(0, 10).addBox(0.0f, 0.2f, 0.05f, 8.1f, 7.28f, 0.02f), PartPose.offsetAndRotation(7.56f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part15 = part14.addOrReplaceChild("wing_l_2_claw", CubeListBuilder.create()
            .texOffs(34, 19).addBox(-0.35f, -1.6f, -0.35f, 0.7f, 1.6f, 0.7f), PartPose.offsetAndRotation(0.0f, -0.3f, 0.0f, -0.2443f, 0.0f, -0.5236f));
        PartDefinition part16 = part14.addOrReplaceChild("wing_l_2_rib", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-0.3f, 0.0f, -0.3f, 0.6f, 6.7704f, 0.6f), PartPose.offsetAndRotation(7.938f, 0.0f, 0.05f, 0.0f, 0.0f, 0.0698f));
        PartDefinition part17 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(13, 19).addBox(-0.6175f, -0.6175f, 0.0f, 1.235f, 1.235f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_bird_pinions__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(36, 21).addBox(-5.232f, -0.715f, -0.65f, 5.432f, 1.43f, 1.3f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(40, 8).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(-0.629f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(45, 8).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(-1.887f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(50, 8).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(-3.145f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(55, 8).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(-4.403f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(41, 26).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(-0.5032f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(45, 26).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(-1.5096f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(49, 26).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(-2.516f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(53, 26).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(-3.5224f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(57, 26).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(-4.5288f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(15, 26).addBox(-4.62f, -0.572f, -0.52f, 4.82f, 1.144f, 1.04f), PartPose.offsetAndRotation(-5.032f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(40, 0).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(-0.5525f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(45, 0).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(-1.6575f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(50, 0).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(-2.7625f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(55, 0).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(-3.8675f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(20, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(-0.442f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(24, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(-1.326f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(28, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(-2.21f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(32, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(-3.094f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(36, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(-3.978f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(20, 30).addBox(-5.3f, -0.429f, -0.39f, 5.5f, 0.858f, 0.78f), PartPose.offsetAndRotation(-4.42f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.6528f, 0.02f), PartPose.offsetAndRotation(-0.51f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(4, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.5318f, 0.02f), PartPose.offsetAndRotation(-1.53f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(8, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.4109f, 0.02f), PartPose.offsetAndRotation(-2.55f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.2899f, 0.02f), PartPose.offsetAndRotation(-3.57f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.169f, 0.02f), PartPose.offsetAndRotation(-4.59f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(40, 15).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.659f, 0.02f), PartPose.offsetAndRotation(-0.51f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(44, 15).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.5925f, 0.02f), PartPose.offsetAndRotation(-1.53f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(48, 15).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.526f, 0.02f), PartPose.offsetAndRotation(-2.55f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(52, 15).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.4595f, 0.02f), PartPose.offsetAndRotation(-3.57f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(56, 15).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.3929f, 0.02f), PartPose.offsetAndRotation(-4.59f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(20, 8).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-0.2f, -0.715f, -0.65f, 5.432f, 1.43f, 1.3f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(0, 15).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(0.629f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(5, 15).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(1.887f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(10, 15).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(3.145f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(15, 15).addBox(-0.8492f, 0.0f, 0.0f, 1.6983f, 4.968f, 0.02f), PartPose.offsetAndRotation(4.403f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(0, 30).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(0.5032f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(4, 30).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(1.5096f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(8, 30).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(2.516f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(12, 30).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(3.5224f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(16, 30).addBox(-0.6793f, 0.0f, 0.0f, 1.3586f, 2.7324f, 0.02f), PartPose.offsetAndRotation(4.5288f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(28, 26).addBox(-0.2f, -0.572f, -0.52f, 4.82f, 1.144f, 1.04f), PartPose.offsetAndRotation(5.032f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(0.5525f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(5, 8).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(1.6575f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(10, 8).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(2.7625f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(15, 8).addBox(-0.7459f, 0.0f, 0.0f, 1.4918f, 5.616f, 0.02f), PartPose.offsetAndRotation(3.8675f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(60, 15).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(0.442f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(1.326f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(4, 21).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(2.21f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(8, 21).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(3.094f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(12, 21).addBox(-0.5967f, 0.0f, 0.0f, 1.1934f, 3.0888f, 0.02f), PartPose.offsetAndRotation(3.978f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(34, 30).addBox(-0.2f, -0.429f, -0.39f, 5.5f, 0.858f, 0.78f), PartPose.offsetAndRotation(4.42f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(20, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.6528f, 0.02f), PartPose.offsetAndRotation(0.51f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.5318f, 0.02f), PartPose.offsetAndRotation(1.53f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.4109f, 0.02f), PartPose.offsetAndRotation(2.55f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.2899f, 0.02f), PartPose.offsetAndRotation(3.57f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 6.169f, 0.02f), PartPose.offsetAndRotation(4.59f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(16, 21).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.659f, 0.02f), PartPose.offsetAndRotation(0.51f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(20, 21).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.5925f, 0.02f), PartPose.offsetAndRotation(1.53f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(24, 21).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.526f, 0.02f), PartPose.offsetAndRotation(2.55f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(28, 21).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.4595f, 0.02f), PartPose.offsetAndRotation(3.57f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(32, 21).addBox(-0.6885f, 0.0f, 0.0f, 1.377f, 3.3929f, 0.02f), PartPose.offsetAndRotation(4.59f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(30, 8).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_bird_pinions__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(35, 48).addBox(-9.45f, -0.715f, -0.65f, 9.65f, 1.43f, 1.3f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(-1.1562f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(8, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(-3.4688f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(16, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(-5.7812f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(24, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(-8.0938f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(24, 42).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(-0.925f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(31, 42).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(-2.775f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(38, 42).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(-4.625f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(45, 42).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(-6.475f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(52, 42).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(-8.325f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(23, 53).addBox(-8.325f, -0.572f, -0.52f, 8.525f, 1.144f, 1.04f), PartPose.offsetAndRotation(-9.25f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(7, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(-1.0156f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(14, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(-3.0469f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(21, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(-5.0781f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(28, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(-7.1094f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(28, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(-0.8125f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(34, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(-2.4375f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(40, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(-4.0625f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(46, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(-5.6875f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(52, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(-7.3125f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(21, 57).addBox(-9.575f, -0.429f, -0.39f, 9.775f, 0.858f, 0.78f), PartPose.offsetAndRotation(-8.125f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 9.24f, 0.02f), PartPose.offsetAndRotation(-0.9375f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(7, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 9.072f, 0.02f), PartPose.offsetAndRotation(-2.8125f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.904f, 0.02f), PartPose.offsetAndRotation(-4.6875f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(35, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.736f, 0.02f), PartPose.offsetAndRotation(-6.5625f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.568f, 0.02f), PartPose.offsetAndRotation(-8.4375f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(0, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 5.082f, 0.02f), PartPose.offsetAndRotation(-0.9375f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(7, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.9896f, 0.02f), PartPose.offsetAndRotation(-2.8125f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(48, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.8972f, 0.02f), PartPose.offsetAndRotation(-4.6875f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(55, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.8048f, 0.02f), PartPose.offsetAndRotation(-6.5625f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(0, 36).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.7124f, 0.02f), PartPose.offsetAndRotation(-8.4375f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(28, 29).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 53).addBox(-0.2f, -0.715f, -0.65f, 9.65f, 1.43f, 1.3f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(32, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(1.1562f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(40, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(3.4688f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(48, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(5.7812f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(56, 21).addBox(-1.5609f, 0.0f, 0.0f, 3.1219f, 6.9f, 0.02f), PartPose.offsetAndRotation(8.0938f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(0, 48).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(0.925f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(7, 48).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(2.775f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(14, 48).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(4.625f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(21, 48).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(6.475f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(28, 48).addBox(-1.2488f, 0.0f, 0.0f, 2.4975f, 3.795f, 0.02f), PartPose.offsetAndRotation(8.325f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(0, 57).addBox(-0.2f, -0.572f, -0.52f, 8.525f, 1.144f, 1.04f), PartPose.offsetAndRotation(9.25f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(35, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(1.0156f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(42, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(3.0469f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(49, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(5.0781f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(56, 11).addBox(-1.3711f, 0.0f, 0.0f, 2.7422f, 7.8f, 0.02f), PartPose.offsetAndRotation(7.1094f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(58, 36).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(0.8125f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(0, 42).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(2.4375f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(6, 42).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(4.0625f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(12, 42).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(5.6875f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(18, 42).addBox(-1.0969f, 0.0f, 0.0f, 2.1938f, 4.29f, 0.02f), PartPose.offsetAndRotation(7.3125f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(0, 61).addBox(-0.2f, -0.429f, -0.39f, 9.775f, 0.858f, 0.78f), PartPose.offsetAndRotation(8.125f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(14, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 9.24f, 0.02f), PartPose.offsetAndRotation(0.9375f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 9.072f, 0.02f), PartPose.offsetAndRotation(2.8125f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(49, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.904f, 0.02f), PartPose.offsetAndRotation(4.6875f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(56, 0).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.736f, 0.02f), PartPose.offsetAndRotation(6.5625f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(0, 11).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 8.568f, 0.02f), PartPose.offsetAndRotation(8.4375f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(14, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 5.082f, 0.02f), PartPose.offsetAndRotation(0.9375f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(21, 29).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.9896f, 0.02f), PartPose.offsetAndRotation(2.8125f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(7, 36).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.8972f, 0.02f), PartPose.offsetAndRotation(4.6875f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(14, 36).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.8048f, 0.02f), PartPose.offsetAndRotation(6.5625f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(21, 36).addBox(-1.2656f, 0.0f, 0.0f, 2.5312f, 4.7124f, 0.02f), PartPose.offsetAndRotation(8.4375f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(38, 29).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition wings_bird_pinions__broad() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("wing_r_0", CubeListBuilder.create()
            .texOffs(105, 24).addBox(-8.192f, -0.715f, -0.65f, 8.392f, 1.43f, 1.3f), PartPose.offsetAndRotation(-1.7f, 2.9f, 3.8f, 0.6184f, 0.045f, 0.6105f));
        PartDefinition part1 = part0.addOrReplaceChild("wing_r_0_q00", CubeListBuilder.create()
            .texOffs(108, 0).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(-0.999f, 0.2f, 0.1f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part2 = part0.addOrReplaceChild("wing_r_0_q01", CubeListBuilder.create()
            .texOffs(115, 0).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(-2.997f, 0.2f, 0.07f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part3 = part0.addOrReplaceChild("wing_r_0_q02", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(-4.995f, 0.2f, 0.04f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part4 = part0.addOrReplaceChild("wing_r_0_q03", CubeListBuilder.create()
            .texOffs(7, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(-6.993f, 0.2f, 0.01f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part5 = part0.addOrReplaceChild("wing_r_0_q10", CubeListBuilder.create()
            .texOffs(45, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(-0.7992f, 0.2f, 0.2f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part6 = part0.addOrReplaceChild("wing_r_0_q11", CubeListBuilder.create()
            .texOffs(51, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(-2.3976f, 0.2f, 0.17f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part7 = part0.addOrReplaceChild("wing_r_0_q12", CubeListBuilder.create()
            .texOffs(57, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(-3.996f, 0.2f, 0.14f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part8 = part0.addOrReplaceChild("wing_r_0_q13", CubeListBuilder.create()
            .texOffs(63, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(-5.5944f, 0.2f, 0.11f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part9 = part0.addOrReplaceChild("wing_r_0_q14", CubeListBuilder.create()
            .texOffs(69, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(-7.1928f, 0.2f, 0.08f, 0.0f, 0.0f, 0.1396f));
        PartDefinition part10 = part0.addOrReplaceChild("wing_r_1", CubeListBuilder.create()
            .texOffs(21, 31).addBox(-7.22f, -0.572f, -0.52f, 7.42f, 1.144f, 1.04f), PartPose.offsetAndRotation(-7.992f, 0.0f, 0.0f, 0.0f, 0.0f, -1.885f));
        PartDefinition part11 = part10.addOrReplaceChild("wing_r_1_q00", CubeListBuilder.create()
            .texOffs(60, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(-0.8775f, 0.2f, 0.1f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part12 = part10.addOrReplaceChild("wing_r_1_q01", CubeListBuilder.create()
            .texOffs(66, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(-2.6325f, 0.2f, 0.07f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part13 = part10.addOrReplaceChild("wing_r_1_q02", CubeListBuilder.create()
            .texOffs(72, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(-4.3875f, 0.2f, 0.04f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part14 = part10.addOrReplaceChild("wing_r_1_q03", CubeListBuilder.create()
            .texOffs(78, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(-6.1425f, 0.2f, 0.01f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part15 = part10.addOrReplaceChild("wing_r_1_q10", CubeListBuilder.create()
            .texOffs(102, 14).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(-0.702f, 0.2f, 0.2f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part16 = part10.addOrReplaceChild("wing_r_1_q11", CubeListBuilder.create()
            .texOffs(107, 14).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(-2.106f, 0.2f, 0.17f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part17 = part10.addOrReplaceChild("wing_r_1_q12", CubeListBuilder.create()
            .texOffs(112, 14).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(-3.51f, 0.2f, 0.14f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part18 = part10.addOrReplaceChild("wing_r_1_q13", CubeListBuilder.create()
            .texOffs(117, 14).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(-4.914f, 0.2f, 0.11f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part19 = part10.addOrReplaceChild("wing_r_1_q14", CubeListBuilder.create()
            .texOffs(122, 14).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(-6.318f, 0.2f, 0.08f, 0.0f, 0.0f, 0.2967f));
        PartDefinition part20 = part10.addOrReplaceChild("wing_r_2", CubeListBuilder.create()
            .texOffs(57, 31).addBox(-8.3f, -0.429f, -0.39f, 8.5f, 0.858f, 0.78f), PartPose.offsetAndRotation(-7.02f, 0.0f, 0.0f, 0.0f, 0.0f, -0.3142f));
        PartDefinition part21 = part20.addOrReplaceChild("wing_r_2_q00", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 12.012f, 0.02f), PartPose.offsetAndRotation(-0.81f, 0.2f, 0.1f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part22 = part20.addOrReplaceChild("wing_r_2_q01", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.7936f, 0.02f), PartPose.offsetAndRotation(-2.43f, 0.2f, 0.07f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part23 = part20.addOrReplaceChild("wing_r_2_q02", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.5752f, 0.02f), PartPose.offsetAndRotation(-4.05f, 0.2f, 0.04f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part24 = part20.addOrReplaceChild("wing_r_2_q03", CubeListBuilder.create()
            .texOffs(24, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.3568f, 0.02f), PartPose.offsetAndRotation(-5.67f, 0.2f, 0.01f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part25 = part20.addOrReplaceChild("wing_r_2_q04", CubeListBuilder.create()
            .texOffs(30, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.1384f, 0.02f), PartPose.offsetAndRotation(-7.29f, 0.2f, -0.02f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part26 = part20.addOrReplaceChild("wing_r_2_q10", CubeListBuilder.create()
            .texOffs(42, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.6066f, 0.02f), PartPose.offsetAndRotation(-0.81f, 0.2f, 0.2f, 0.0f, 0.0f, 0.4538f));
        PartDefinition part27 = part20.addOrReplaceChild("wing_r_2_q11", CubeListBuilder.create()
            .texOffs(48, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.4865f, 0.02f), PartPose.offsetAndRotation(-2.43f, 0.2f, 0.17f, 0.0f, 0.0f, 0.5411f));
        PartDefinition part28 = part20.addOrReplaceChild("wing_r_2_q12", CubeListBuilder.create()
            .texOffs(54, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.3664f, 0.02f), PartPose.offsetAndRotation(-4.05f, 0.2f, 0.14f, 0.0f, 0.0f, 0.6283f));
        PartDefinition part29 = part20.addOrReplaceChild("wing_r_2_q13", CubeListBuilder.create()
            .texOffs(60, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.2462f, 0.02f), PartPose.offsetAndRotation(-5.67f, 0.2f, 0.11f, 0.0f, 0.0f, 0.7156f));
        PartDefinition part30 = part20.addOrReplaceChild("wing_r_2_q14", CubeListBuilder.create()
            .texOffs(66, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.1261f, 0.02f), PartPose.offsetAndRotation(-7.29f, 0.2f, 0.08f, 0.0f, 0.0f, 0.8029f));
        PartDefinition part31 = root.addOrReplaceChild("wing_r_joint", CubeListBuilder.create()
            .texOffs(25, 24).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(-1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part32 = root.addOrReplaceChild("wing_l_0", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-0.2f, -0.715f, -0.65f, 8.392f, 1.43f, 1.3f), PartPose.offsetAndRotation(1.7f, 2.9f, 3.8f, 0.6184f, -0.045f, -0.6105f));
        PartDefinition part33 = part32.addOrReplaceChild("wing_l_0_q00", CubeListBuilder.create()
            .texOffs(14, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(0.999f, 0.2f, 0.1f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part34 = part32.addOrReplaceChild("wing_l_0_q01", CubeListBuilder.create()
            .texOffs(21, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(2.997f, 0.2f, 0.07f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part35 = part32.addOrReplaceChild("wing_l_0_q02", CubeListBuilder.create()
            .texOffs(28, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(4.995f, 0.2f, 0.04f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part36 = part32.addOrReplaceChild("wing_l_0_q03", CubeListBuilder.create()
            .texOffs(35, 14).addBox(-1.3487f, 0.0f, 0.0f, 2.6973f, 8.97f, 0.02f), PartPose.offsetAndRotation(6.993f, 0.2f, 0.01f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part37 = part32.addOrReplaceChild("wing_l_0_q10", CubeListBuilder.create()
            .texOffs(75, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(0.7992f, 0.2f, 0.2f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part38 = part32.addOrReplaceChild("wing_l_0_q11", CubeListBuilder.create()
            .texOffs(81, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(2.3976f, 0.2f, 0.17f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part39 = part32.addOrReplaceChild("wing_l_0_q12", CubeListBuilder.create()
            .texOffs(87, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(3.996f, 0.2f, 0.14f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part40 = part32.addOrReplaceChild("wing_l_0_q13", CubeListBuilder.create()
            .texOffs(93, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(5.5944f, 0.2f, 0.11f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part41 = part32.addOrReplaceChild("wing_l_0_q14", CubeListBuilder.create()
            .texOffs(99, 24).addBox(-1.0789f, 0.0f, 0.0f, 2.1578f, 4.9335f, 0.02f), PartPose.offsetAndRotation(7.1928f, 0.2f, 0.08f, 0.0f, 0.0f, -0.1396f));
        PartDefinition part42 = part32.addOrReplaceChild("wing_l_1", CubeListBuilder.create()
            .texOffs(39, 31).addBox(-0.2f, -0.572f, -0.52f, 7.42f, 1.144f, 1.04f), PartPose.offsetAndRotation(7.992f, 0.0f, 0.0f, 0.0f, 0.0f, 1.885f));
        PartDefinition part43 = part42.addOrReplaceChild("wing_l_1_q00", CubeListBuilder.create()
            .texOffs(84, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(0.8775f, 0.2f, 0.1f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part44 = part42.addOrReplaceChild("wing_l_1_q01", CubeListBuilder.create()
            .texOffs(90, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(2.6325f, 0.2f, 0.07f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part45 = part42.addOrReplaceChild("wing_l_1_q02", CubeListBuilder.create()
            .texOffs(96, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(4.3875f, 0.2f, 0.04f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part46 = part42.addOrReplaceChild("wing_l_1_q03", CubeListBuilder.create()
            .texOffs(102, 0).addBox(-1.1846f, 0.0f, 0.0f, 2.3693f, 10.14f, 0.02f), PartPose.offsetAndRotation(6.1425f, 0.2f, 0.01f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part47 = part42.addOrReplaceChild("wing_l_1_q10", CubeListBuilder.create()
            .texOffs(0, 24).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(0.702f, 0.2f, 0.2f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part48 = part42.addOrReplaceChild("wing_l_1_q11", CubeListBuilder.create()
            .texOffs(5, 24).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(2.106f, 0.2f, 0.17f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part49 = part42.addOrReplaceChild("wing_l_1_q12", CubeListBuilder.create()
            .texOffs(10, 24).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(3.51f, 0.2f, 0.14f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part50 = part42.addOrReplaceChild("wing_l_1_q13", CubeListBuilder.create()
            .texOffs(15, 24).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(4.914f, 0.2f, 0.11f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part51 = part42.addOrReplaceChild("wing_l_1_q14", CubeListBuilder.create()
            .texOffs(20, 24).addBox(-0.9477f, 0.0f, 0.0f, 1.8954f, 5.577f, 0.02f), PartPose.offsetAndRotation(6.318f, 0.2f, 0.08f, 0.0f, 0.0f, -0.2967f));
        PartDefinition part52 = part42.addOrReplaceChild("wing_l_2", CubeListBuilder.create()
            .texOffs(77, 31).addBox(-0.2f, -0.429f, -0.39f, 8.5f, 0.858f, 0.78f), PartPose.offsetAndRotation(7.02f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3142f));
        PartDefinition part53 = part52.addOrReplaceChild("wing_l_2_q00", CubeListBuilder.create()
            .texOffs(6, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 12.012f, 0.02f), PartPose.offsetAndRotation(0.81f, 0.2f, 0.1f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part54 = part52.addOrReplaceChild("wing_l_2_q01", CubeListBuilder.create()
            .texOffs(36, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.7936f, 0.02f), PartPose.offsetAndRotation(2.43f, 0.2f, 0.07f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part55 = part52.addOrReplaceChild("wing_l_2_q02", CubeListBuilder.create()
            .texOffs(42, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.5752f, 0.02f), PartPose.offsetAndRotation(4.05f, 0.2f, 0.04f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part56 = part52.addOrReplaceChild("wing_l_2_q03", CubeListBuilder.create()
            .texOffs(48, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.3568f, 0.02f), PartPose.offsetAndRotation(5.67f, 0.2f, 0.01f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part57 = part52.addOrReplaceChild("wing_l_2_q04", CubeListBuilder.create()
            .texOffs(54, 0).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 11.1384f, 0.02f), PartPose.offsetAndRotation(7.29f, 0.2f, -0.02f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part58 = part52.addOrReplaceChild("wing_l_2_q10", CubeListBuilder.create()
            .texOffs(72, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.6066f, 0.02f), PartPose.offsetAndRotation(0.81f, 0.2f, 0.2f, 0.0f, 0.0f, -0.4538f));
        PartDefinition part59 = part52.addOrReplaceChild("wing_l_2_q11", CubeListBuilder.create()
            .texOffs(78, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.4865f, 0.02f), PartPose.offsetAndRotation(2.43f, 0.2f, 0.17f, 0.0f, 0.0f, -0.5411f));
        PartDefinition part60 = part52.addOrReplaceChild("wing_l_2_q12", CubeListBuilder.create()
            .texOffs(84, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.3664f, 0.02f), PartPose.offsetAndRotation(4.05f, 0.2f, 0.14f, 0.0f, 0.0f, -0.6283f));
        PartDefinition part61 = part52.addOrReplaceChild("wing_l_2_q13", CubeListBuilder.create()
            .texOffs(90, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.2462f, 0.02f), PartPose.offsetAndRotation(5.67f, 0.2f, 0.11f, 0.0f, 0.0f, -0.7156f));
        PartDefinition part62 = part52.addOrReplaceChild("wing_l_2_q14", CubeListBuilder.create()
            .texOffs(96, 14).addBox(-1.0935f, 0.0f, 0.0f, 2.187f, 6.1261f, 0.02f), PartPose.offsetAndRotation(7.29f, 0.2f, 0.08f, 0.0f, 0.0f, -0.8029f));
        PartDefinition part63 = root.addOrReplaceChild("wing_l_joint", CubeListBuilder.create()
            .texOffs(35, 24).addBox(-0.845f, -0.845f, 0.0f, 1.69f, 1.69f, 2.4f), PartPose.offsetAndRotation(1.7f, 2.9f, 2.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
    public static LayerDefinition tail_bird_fan__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(0, 27).addBox(-1.5f, -0.7f, -0.3f, 3.0f, 1.4f, 2.2f), PartPose.offsetAndRotation(0.0f, 10.4f, 1.8f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("fan_0", CubeListBuilder.create()
            .texOffs(0, 21).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 4.704f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, -0.5934f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("fan_1", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 5.152f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, -0.2967f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("fan_2", CubeListBuilder.create()
            .texOffs(0, 7).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 5.6f), PartPose.offsetAndRotation(0.0f, -0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part0.addOrReplaceChild("fan_3", CubeListBuilder.create()
            .texOffs(0, 14).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 5.152f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, 0.2967f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("fan_4", CubeListBuilder.create()
            .texOffs(16, 21).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 4.704f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, 0.5934f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_bird_fan__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(25, 25).addBox(-1.5f, -0.7f, -0.3f, 3.0f, 1.4f, 2.2f), PartPose.offsetAndRotation(0.0f, 10.4f, 1.8f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("fan_0", CubeListBuilder.create()
            .texOffs(27, 13).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 9.24f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, -0.4189f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("fan_1", CubeListBuilder.create()
            .texOffs(28, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 10.12f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, -0.2094f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("fan_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 11.0f), PartPose.offsetAndRotation(0.0f, -0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part0.addOrReplaceChild("fan_3", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 10.12f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, 0.2094f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("fan_4", CubeListBuilder.create()
            .texOffs(0, 25).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 9.24f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, 0.4189f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_bird_fan__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(22, 19).addBox(-1.5f, -0.7f, -0.3f, 3.0f, 1.4f, 2.2f), PartPose.offsetAndRotation(0.0f, 10.4f, 1.8f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("fan_0", CubeListBuilder.create()
            .texOffs(24, 10).addBox(-1.6f, 0.0f, 0.0f, 3.2f, 0.02f, 7.14f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, -0.733f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("fan_1", CubeListBuilder.create()
            .texOffs(25, 0).addBox(-1.6f, 0.0f, 0.0f, 3.2f, 0.02f, 7.82f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, -0.3665f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("fan_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.6f, 0.0f, 0.0f, 3.2f, 0.02f, 8.5f), PartPose.offsetAndRotation(0.0f, -0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part0.addOrReplaceChild("fan_3", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.6f, 0.0f, 0.0f, 3.2f, 0.02f, 7.82f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, 0.3665f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("fan_4", CubeListBuilder.create()
            .texOffs(0, 19).addBox(-1.6f, 0.0f, 0.0f, 3.2f, 0.02f, 7.14f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, 0.733f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_bird_fan__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create()
            .texOffs(40, 10).addBox(-1.5f, -0.7f, -0.3f, 3.0f, 1.4f, 2.2f), PartPose.offsetAndRotation(0.0f, 10.4f, 1.8f, -0.0698f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("fan_0", CubeListBuilder.create()
            .texOffs(0, 10).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 6.72f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, -0.5934f, 0.0f));
        PartDefinition part2 = part0.addOrReplaceChild("fan_1", CubeListBuilder.create()
            .texOffs(22, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 7.36f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, -0.2967f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("fan_2", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 8.0f), PartPose.offsetAndRotation(0.0f, -0.0f, 1.2f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part0.addOrReplaceChild("fan_3", CubeListBuilder.create()
            .texOffs(43, 0).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 7.36f), PartPose.offsetAndRotation(0.0f, -0.1f, 1.2f, 0.0f, 0.2967f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("fan_4", CubeListBuilder.create()
            .texOffs(20, 10).addBox(-1.2f, 0.0f, 0.0f, 2.4f, 0.02f, 6.72f), PartPose.offsetAndRotation(0.0f, -0.2f, 1.2f, 0.0f, 0.5934f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition tail_wolf_bushy_tip__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.768f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.448f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.17f, -1.17f, 0.0f, 2.34f, 2.34f, 2.322f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.244f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-0.9126f, -0.9126f, -0.05f, 1.8252f, 1.8252f, 2.392f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_wolf_bushy_tip__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.432f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.752f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 4.178f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.356f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.014f, -1.014f, -0.05f, 2.028f, 2.028f, 4.248f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_wolf_bushy_tip__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.652f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.672f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.716f, -1.716f, 0.0f, 3.432f, 3.432f, 3.308f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.366f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.3385f, -1.3385f, -0.05f, 2.677f, 2.677f, 3.378f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_wolf_bushy_tip__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.47f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, 0.1571f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.42f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.3f, -1.3f, 0.0f, 2.6f, 2.6f, 3.105f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.135f, -0.0175f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.014f, -1.014f, -0.05f, 2.028f, 2.028f, 3.175f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted_tip__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.312f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.215f, -1.215f, 0.0f, 2.43f, 2.43f, 2.254f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.176f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(11, 0).addBox(-0.9477f, -0.9477f, -0.05f, 1.8954f, 1.8954f, 2.324f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted_tip__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.488f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 4.046f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.224f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 4.116f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted_tip__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, 0.2443f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.468f, 0.1047f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.782f, -1.782f, 0.0f, 3.564f, 3.564f, 3.206f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.264f, -0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.39f, -1.39f, -0.05f, 2.7799f, 2.7799f, 3.276f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_lion_tufted_tip__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.5934f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.0524f, 0.2077f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, 0.1222f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.23f, -0.192f, 0.2077f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.35f, -1.35f, 0.0f, 2.7f, 2.7f, 3.01f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.04f, -0.7156f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(13, 0).addBox(-1.053f, -1.053f, -0.05f, 2.106f, 2.106f, 3.08f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared_tip__compact() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 1.904f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.38f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.72f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.395f, -1.395f, 0.0f, 2.79f, 2.79f, 2.594f), PartPose.offsetAndRotation(0.0f, 0.0f, 2.584f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(12, 0).addBox(-1.0881f, -1.0881f, -0.05f, 2.1762f, 2.1762f, 2.664f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared_tip__long() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.696f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.62f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 5.28f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.55f, -1.55f, 0.0f, 3.1f, 3.1f, 4.706f), PartPose.offsetAndRotation(0.0f, 0.0f, 5.016f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(0, 9).addBox(-1.209f, -1.209f, -0.05f, 2.418f, 2.418f, 4.776f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared_tip__full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.856f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.57f, 0.4538f, 0.0f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 4.08f, 0.3491f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.046f, -2.046f, 0.0f, 4.092f, 4.092f, 3.716f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.876f, 0.2793f, 0.0f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(17, 0).addBox(-1.5959f, -1.5959f, -0.05f, 3.1918f, 3.1918f, 3.786f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition tail_fox_flared_tip__curled() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("tail_0", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 10.6f, 1.9f, -0.6632f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("tail_1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 2.66f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("tail_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.325f, 0.1571f, 0.2077f, 0.0f));
        PartDefinition part3 = part2.addOrReplaceChild("tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 0.0f, 3.8f, 0.0524f, 0.2077f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("tail_4", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.55f, -1.55f, 0.0f, 3.1f, 3.1f, 3.485f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.61f, -0.0175f, 0.2077f, 0.0f));
        PartDefinition part5 = part4.addOrReplaceChild("tail_4r", CubeListBuilder.create()
            .texOffs(15, 0).addBox(-1.209f, -1.209f, -0.05f, 2.418f, 2.418f, 3.555f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.7854f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_stubble() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-2.8f, -1.0f, -4.12f, 5.6f, 1.0f, 0.32f)
            .texOffs(0, 0).addBox(-3.55f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f)
            .texOffs(5, 0).addBox(2.45f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_goatee() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.15f, -0.25f, -4.46f, 2.3f, 1.8f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_moustache() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.2f, -2.0f, -4.18f, 2.05f, 0.68f, 0.54f)
            .texOffs(7, 0).addBox(0.15f, -2.0f, -4.18f, 2.05f, 0.68f, 0.54f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_short_full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(10, 0).addBox(-2.8f, -1.0f, -4.12f, 5.6f, 1.0f, 0.65f)
            .texOffs(0, 0).addBox(-3.55f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f)
            .texOffs(5, 0).addBox(2.45f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f)
            .texOffs(24, 0).addBox(-1.15f, -0.25f, -4.46f, 2.3f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_long_full() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(18, 0).addBox(-2.8f, -1.0f, -4.12f, 5.6f, 1.0f, 0.65f)
            .texOffs(8, 0).addBox(-3.55f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f)
            .texOffs(13, 0).addBox(2.45f, -2.5f, -4.1f, 1.1f, 2.3f, 0.42f)
            .texOffs(0, 0).addBox(-1.15f, -0.25f, -4.46f, 2.3f, 3.1f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition beard_sideburns() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.07f, -3.6f, -3.98f, 0.84f, 3.2f, 0.75f)
            .texOffs(5, 0).addBox(3.23f, -3.6f, -3.98f, 0.84f, 3.2f, 0.75f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_lizard_eyes() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(16, 0).addBox(-4.25f, -6.75f, -4.68f, 2.2f, 1.6f, 0.02f)
            .texOffs(28, 0).addBox(-3.4085f, -6.75f, -4.71f, 1.21f, 1.6f, 0.02f)
            .texOffs(3, 8).addBox(-3.0092f, -6.75f, -4.74f, 0.4114f, 1.6f, 0.02f)
            .texOffs(0, 0).addBox(-4.65f, -6.75f, -4.4f, 0.02f, 1.6f, 1.8f)
            .texOffs(10, 0).addBox(-4.67f, -6.75f, -3.8f, 0.02f, 1.6f, 0.6f)
            .texOffs(4, 5).addBox(-3.57f, -3.5f, -5.6f, 0.44f, 0.95f, 0.5f)
            .texOffs(7, 5).addBox(-3.25f, -3.38f, -6.75f, 0.44f, 0.95f, 0.5f)
            .texOffs(10, 5).addBox(-2.93f, -3.26f, -7.9f, 0.44f, 0.95f, 0.5f)
            .texOffs(13, 5).addBox(-2.61f, -3.14f, -9.05f, 0.44f, 0.95f, 0.5f)
            .texOffs(16, 5).addBox(-2.29f, -3.02f, -10.2f, 0.44f, 0.95f, 0.5f)
            .texOffs(22, 0).addBox(2.05f, -6.75f, -4.68f, 2.2f, 1.6f, 0.02f)
            .texOffs(0, 5).addBox(2.1985f, -6.75f, -4.71f, 1.21f, 1.6f, 0.02f)
            .texOffs(5, 8).addBox(2.5978f, -6.75f, -4.74f, 0.4114f, 1.6f, 0.02f)
            .texOffs(5, 0).addBox(4.63f, -6.75f, -4.4f, 0.02f, 1.6f, 1.8f)
            .texOffs(13, 0).addBox(4.65f, -6.75f, -3.8f, 0.02f, 1.6f, 0.6f)
            .texOffs(19, 5).addBox(3.13f, -3.5f, -5.6f, 0.44f, 0.95f, 0.5f)
            .texOffs(22, 5).addBox(2.81f, -3.38f, -6.75f, 0.44f, 0.95f, 0.5f)
            .texOffs(25, 5).addBox(2.49f, -3.26f, -7.9f, 0.44f, 0.95f, 0.5f)
            .texOffs(28, 5).addBox(2.17f, -3.14f, -9.05f, 0.44f, 0.95f, 0.5f)
            .texOffs(0, 8).addBox(1.85f, -3.02f, -10.2f, 0.44f, 0.95f, 0.5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition feet_harpy_talons() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.55f, 4.4f, -2.55f, 5.1f, 3.2f, 5.1f)
            .texOffs(0, 10).addBox(-2.35f, 7.2f, -2.35f, 4.7f, 3.6f, 4.7f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("toe_74_81", CubeListBuilder.create()
            .texOffs(20, 10).addBox(-0.65f, -1.1f, -3.0f, 1.3f, 1.2f, 3.4f), PartPose.offsetAndRotation(-1.6f, 12.0f, -1.8f, 0.0f, 0.3491f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("toe_74_81c", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.0f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("toe_90_81", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-0.65f, -1.1f, -3.0f, 1.3f, 1.2f, 3.4f), PartPose.offsetAndRotation(0.0f, 12.0f, -1.8f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("toe_90_81c", CubeListBuilder.create()
            .texOffs(6, 26).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.0f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("toe_106_81", CubeListBuilder.create()
            .texOffs(11, 20).addBox(-0.65f, -1.1f, -3.0f, 1.3f, 1.2f, 3.4f), PartPose.offsetAndRotation(1.6f, 12.0f, -1.8f, 0.0f, -0.3491f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("toe_106_81c", CubeListBuilder.create()
            .texOffs(12, 26).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.0f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part7 = part0.addOrReplaceChild("toe_90_117", CubeListBuilder.create()
            .texOffs(22, 20).addBox(-0.65f, -1.1f, -2.0f, 1.3f, 1.2f, 2.4f), PartPose.offsetAndRotation(0.0f, 12.0f, 1.8f, 0.0f, 3.1416f, 0.0f));
        PartDefinition part8 = part7.addOrReplaceChild("toe_90_117c", CubeListBuilder.create()
            .texOffs(18, 26).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -2.0f, 0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition feet_lizard_webbed() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.4f, 6.6f, -2.4f, 4.8f, 5.3f, 4.8f)
            .texOffs(0, 18).addBox(-3.0f, 11.5f, -5.4f, 6.0f, 0.5f, 3.4f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part1 = part0.addOrReplaceChild("toe_70_79", CubeListBuilder.create()
            .texOffs(21, 0).addBox(-0.6f, -1.1f, -3.2f, 1.2f, 1.2f, 3.6f), PartPose.offsetAndRotation(-2.0f, 12.0f, -2.0f, 0.0f, 0.2793f, 0.0f));
        PartDefinition part2 = part1.addOrReplaceChild("toe_70_79c", CubeListBuilder.create()
            .texOffs(20, 18).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.2f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part3 = part0.addOrReplaceChild("toe_90_79", CubeListBuilder.create()
            .texOffs(0, 12).addBox(-0.6f, -1.1f, -3.2f, 1.2f, 1.2f, 3.6f), PartPose.offsetAndRotation(0.0f, 12.0f, -2.0f, 0.0f, 0.0f, 0.0f));
        PartDefinition part4 = part3.addOrReplaceChild("toe_90_79c", CubeListBuilder.create()
            .texOffs(26, 18).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.2f, 0.4189f, 0.0f, 0.0f));
        PartDefinition part5 = part0.addOrReplaceChild("toe_110_79", CubeListBuilder.create()
            .texOffs(11, 12).addBox(-0.6f, -1.1f, -3.2f, 1.2f, 1.2f, 3.6f), PartPose.offsetAndRotation(2.0f, 12.0f, -2.0f, 0.0f, -0.2793f, 0.0f));
        PartDefinition part6 = part5.addOrReplaceChild("toe_110_79c", CubeListBuilder.create()
            .texOffs(0, 23).addBox(-0.35f, -0.3f, -1.5f, 0.7f, 0.75f, 1.7f), PartPose.offsetAndRotation(0.0f, -0.4f, -3.2f, 0.4189f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }
    public static LayerDefinition face_ogre_fangs() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition part0 = root.addOrReplaceChild("main", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-1.75f, -2.85f, -4.35f, 0.7f, 1.35f, 0.4f)
            .texOffs(4, 0).addBox(1.05f, -2.85f, -4.35f, 0.7f, 1.35f, 0.4f)
            .texOffs(8, 0).addBox(-1.7f, -1.62f, -4.16f, 3.4f, 0.3f, 0.12f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }

    static {
        String texture="textures/entity/races/traits/cultivation_parts.png";
        for(String id:List.of("ears_cultivation_monkey","ears_cultivation_six")){
            for(String v:List.of("","compact","tall","wide","swept","droop"))
                add(cv(id,v),"head","hair","ears","cutout",texture,cultivationEars(id.endsWith("six"),v));
        }
        for(String v:List.of("","compact","long","full","curled"))
            add(cv("tail_cultivation_monkey",v),"body","hair","tail","cutout",texture,cultivationTail(v));
        for(String id:List.of("cultivation_headband","cultivation_circlet"))
            for(String v:List.of("","thin","knotted","engraved"))
                add(cv(id,v),"head","accent","crest","cutout",texture,cultivationBand(id.endsWith("circlet"),v));
        for(String v:List.of("","compact","broad","layered"))
            add(cv("cultivation_shoulders",v),"body","accent","mantle","cutout",texture,cultivationShoulders(v));
        SUBTYPES.putAll(dev.yucktheslime.tensurahearthwright.data.AddonTraitParts.subtypes());
        dev.yucktheslime.tensurahearthwright.data.AddonTraitParts.parts().forEach((id,part)->add(id,part.anchor(),part.tint(),part.slot(),part.pass(),
            "textures/entity/races/traits/"+(part.pass().equals("translucent")?"addon_membrane.png":"addon_anatomy.png"),AddonTraitMeshes.bake(id)));
        for(String id:dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.ids()){
            RACES.put(id,id.equals("trorigins:ultimate_slime")?List.of("slime:humanoid","slime:blob"):List.of(dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.subtype(id)));
            EXTRAS.put(id,dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.extra(id));
        }
        SUBTYPES.put("cultivation:monkey",List.of("ears_cultivation_monkey","tail_cultivation_monkey"));
        SUBTYPES.put("cultivation:six_eared",List.of("ears_cultivation_six","tail_cultivation_monkey"));
        SUBTYPES.put("cultivation:human",List.of());
        for(String id:dev.yucktheslime.tensurahearthwright.data.CultivationAppearance.ids()){
            RACES.put(id,List.of(dev.yucktheslime.tensurahearthwright.data.CultivationAppearance.subtype(id)));
            EXTRAS.put(id,dev.yucktheslime.tensurahearthwright.data.CultivationAppearance.extra(id));
        }
    }
    private static String cv(String id,String v){return v.isEmpty()?id:id+"__"+v;}
    private static LayerDefinition cultivationEars(boolean six,String v){
        MeshDefinition m=new MeshDefinition();PartDefinition root=m.getRoot();
        float w=v.equals("wide")?1.27f:v.equals("compact")?.80f:1f;
        float h=v.equals("tall")?1.32f:v.equals("compact")?.80f:1f;
        for(int side:new int[]{-1,1}){
            String k=side<0?"ear_r":"ear_l";
            for(int i=0;i<(six?3:1);i++){
                float scale=i==0?1f:.82f-i*.06f;
                float a=w*scale,b=h*scale;
                float y=-4.0f-i*1.75f,z=-.55f+i*.85f;
                // Stepped outer rim, inset inner panel, like Claude's cuboid ears.
                CubeListBuilder box=CubeListBuilder.create().texOffs(0,0)
                    .addBox(-1.25f*a,-1.05f*b,-.7f,2.5f*a,2.15f*b,1.4f)
                    .texOffs(0,6).addBox(-.9f*a,-1.43f*b,-.61f,1.8f*a,.55f*b,1.22f)
                    .texOffs(12,0).addBox(-.74f*a,-.85f*b,-.76f,1.48f*a,1.65f*b,.08f);
                root.addOrReplaceChild(i==0?k:k+"_"+i,box,PartPose.offsetAndRotation(
                    side*(4.95f+i*.42f),y,z,0,side*(v.equals("swept")?.65f:.20f),side*(v.equals("droop")?-.55f:.12f)));
            }
        }
        return LayerDefinition.create(m,32,32);
    }
    private static LayerDefinition cultivationTail(String v){
        MeshDefinition m=new MeshDefinition();PartDefinition parent=m.getRoot();
        float length=v.equals("compact")?.70f:v.equals("long")?1.28f:1f;
        float thickness=v.equals("full")?1.35f:1f;
        for(int i=0;i<5;i++){
            float wide=(1.5f-i*.16f)*thickness;
            float pitch=i==0?-.18f:v.equals("curled")?.62f:.12f+i*.08f;
            parent=parent.addOrReplaceChild("tail_"+i,CubeListBuilder.create().texOffs(0,12)
                .addBox(-wide/2,-wide/2,0,wide,wide,3.3f*length),
                PartPose.offsetAndRotation(0,i==0?10.6f:0,i==0?1.9f:3.06f*length,pitch,0,0));
        }
        return LayerDefinition.create(m,32,32);
    }
    private static LayerDefinition cultivationBand(boolean crown,String v){
        MeshDefinition m=new MeshDefinition();float h=v.equals("thin")?.62f:1f;
        CubeListBuilder b=CubeListBuilder.create()
            .texOffs(0,20).addBox(-5.05f,-7.25f,-5.1f,10.1f,h,.55f)
            .texOffs(0,22).addBox(-5.05f,-7.25f,4.55f,10.1f,h,.55f)
            .texOffs(0,18).addBox(-5.1f,-7.25f,-4.55f,.5f,h,9.1f)
            .texOffs(0,18).addBox(4.6f,-7.25f,-4.55f,.5f,h,9.1f);
        if(crown)b.texOffs(20,0).addBox(-.5f,-8.55f,-5.4f,1,1.3f,.55f);
        if(v.equals("engraved"))b.texOffs(20,4).addBox(-1.6f,-7.2f,-5.18f,3.2f,.4f,.08f);
        if(v.equals("knotted"))b.texOffs(20,8).addBox(3.6f,-7.5f,5.05f,1.3f,1.4f,1f);
        m.getRoot().addOrReplaceChild("main",b,PartPose.ZERO);return LayerDefinition.create(m,32,32);
    }
    private static LayerDefinition cultivationShoulders(String v){
        MeshDefinition m=new MeshDefinition();
        float w=v.equals("compact")?1.6f:v.equals("broad")?3.1f:2.4f;
        CubeListBuilder b=CubeListBuilder.create().texOffs(12,12).addBox(-3.6f-w,-.6f,-2.7f,w,1.2f,5.4f)
            .texOffs(12,12).addBox(3.6f,-.6f,-2.7f,w,1.2f,5.4f);
        if(v.equals("layered"))b.texOffs(12,12).addBox(-6.25f,.4f,-2.4f,2.2f,.85f,4.8f)
            .texOffs(12,12).addBox(4.05f,.4f,-2.4f,2.2f,.85f,4.8f);
        m.getRoot().addOrReplaceChild("main",b,PartPose.ZERO);return LayerDefinition.create(m,32,32);
    }
}
