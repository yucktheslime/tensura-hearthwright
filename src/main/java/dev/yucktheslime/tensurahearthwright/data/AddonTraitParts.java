package dev.yucktheslime.tensurahearthwright.data;
import java.util.*;

/** Original family anatomy pieces used by exact optional race profiles. */
public final class AddonTraitParts {
    private AddonTraitParts(){}
    public record Part(String anchor,String tint,String slot,String pass){}
    private static final Map<String,Part> PARTS=new LinkedHashMap<>();
    static {
        put("addon_machine_temples","head","accent","ears","cutout");
        put("addon_machine_temples__compact","head","accent","ears","cutout");
        put("addon_machine_back","body","accent","mantle","cutout");
        put("addon_machine_back__compact","body","accent","mantle","cutout");
        put("addon_fairy_wings","body","accent","wings","translucent");
        put("addon_fairy_wings__compact","body","accent","wings","translucent");
        put("addon_fairy_wings__broad","body","accent","wings","translucent");
        put("addon_flugel_wings","body","accent","wings","cutout");
        put("addon_flugel_wings__compact","body","accent","wings","cutout");
        put("addon_flugel_wings__broad","body","accent","wings","cutout");
        put("addon_insect_antennae","head","accent","ears","cutout");
        put("addon_insect_antennae__compact","head","accent","ears","cutout");
        put("addon_insect_antennae__broad","head","accent","ears","cutout");
        put("addon_insect_carapace","body","accent","mantle","cutout");
        put("addon_insect_carapace__compact","body","accent","mantle","cutout");
        put("addon_insect_wings","body","accent","wings","translucent");
        put("addon_insect_wings__broad","body","accent","wings","translucent");
        put("addon_scorpion_tail","body","hair","tail","cutout");
        put("addon_scorpion_tail__compact","body","hair","tail","cutout");
        put("addon_elemental_crest","head","accent","crest","cutout");
        put("addon_elemental_crest__compact","head","accent","crest","cutout");
        put("addon_elemental_gem","body","accent","mantle","cutout");
        put("addon_elemental_gem__compact","body","accent","mantle","cutout");
        put("addon_aspect_crest","head","accent","crest","cutout");
        put("addon_aspect_crest__compact","head","accent","crest","cutout");
        put("addon_lithoid_crest","head","accent","crest","cutout");
        put("addon_lithoid_crest__compact","head","accent","crest","cutout");
    }
    private static void put(String id,String anchor,String tint,String slot,String pass){PARTS.put(id,new Part(anchor,tint,slot,pass));}
    public static Map<String,Part> parts(){return Collections.unmodifiableMap(PARTS);}
    public static List<String> variants(String key){return PARTS.keySet().stream().filter(id->id.equals(key)||id.startsWith(key+"__")).toList();}
    public static Map<String,List<String>> subtypes(){
        Map<String,List<String>> m=new LinkedHashMap<>();
        m.put("addon:machine",List.of("addon_machine_temples"));
        m.put("addon:fairy",List.of("ears_elf_tapered","addon_fairy_wings"));
        m.put("addon:flugel",List.of("addon_flugel_wings","halo_saint_radiance"));
        m.put("addon:angel",List.of("wings_bird_pinions"));
        m.put("addon:fallen",List.of("wings_bird_pinions"));
        m.put("addon:phantom",List.of("aura_wight_wisps"));
        m.put("addon:elemental",List.of("addon_elemental_crest"));
        m.put("addon:aspect",List.of("addon_aspect_crest"));
        m.put("addon:lithoid",List.of("addon_lithoid_crest"));
        for(String group:List.of("base","ant","beetle","mantis","centipede","scorpion","wasp")){
            var ids=new ArrayList<>(List.of("addon_insect_antennae","addon_insect_carapace"));
            if(group.equals("scorpion"))ids.add("addon_scorpion_tail");
            if(group.equals("wasp"))ids.add("addon_insect_wings");
            m.put("addon:insect_"+group,List.copyOf(ids));
        }
        // Native-only forms intentionally have no humanoid attachment mesh.
        m.put("addon:sculk",List.of());m.put("addon:insect",List.of());
        return Collections.unmodifiableMap(m);
    }
}
