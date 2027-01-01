package dev.yucktheslime.tensurahearthwright.data;

import java.util.List;
import java.util.Map;

/**
 * Visual directory for the exact Mortal Cultivation 1.0.6.4 human cultivation race IDs.
 * It is deliberately not an evolution graph, skill, item, or change to entity data.
 * Zero Minecraft or optional-mod class references, safe for shared appearance code.
 */
public final class DemonicCultivationMarkings {
    private DemonicCultivationMarkings() {}

    private static final String MOD = "mortal_cultivation:";
    public static final List<String> DEMONIC = List.of(
            MOD + "demonic_foundation_race",
            MOD + "demonic_golden_core_race",
            MOD + "demonic_nascent_soul_race",
            MOD + "demonic_spirit_transformation_race",
            MOD + "demonic_void_refinement_race",
            MOD + "demonic_unity_race",
            MOD + "demonic_great_ascension_race",
            MOD + "demonic_tribulation_transcendence_race",
            MOD + "demonic_true_immortal_race",
            MOD + "demonic_void_return_race");

    public enum Path { DEMONIC, SIGIL, TALISMAN, IMMORTAL }

    /**
     * Reference to an original small atlas, number of visible paper charms, and opacity of the
     * full-bright core at rest. Zero face atlas means the actor keeps the unmarked default face.
     */
    public record Look(Path path, String faceAtlas, int charmCount, int restGlow) {}

    private static final List<Look> DEMONIC_LOOKS = List.of(
            new Look(Path.DEMONIC,"demonic_01_foundation",0,84),
            new Look(Path.DEMONIC,"demonic_02_core",0,90),
            new Look(Path.DEMONIC,"demonic_03_soul",0,96),
            new Look(Path.DEMONIC,"demonic_04_spirit",0,102),
            new Look(Path.DEMONIC,"demonic_05_void",0,108),
            new Look(Path.DEMONIC,"demonic_06_unity",0,114),
            new Look(Path.DEMONIC,"demonic_07_ascension",0,120),
            new Look(Path.DEMONIC,"demonic_08_tribulation",0,126),
            new Look(Path.DEMONIC,"demonic_09_immortal",0,132),
            new Look(Path.DEMONIC,"demonic_10_return",0,138));

    private static final Map<String,Look> OTHER = Map.of(
            MOD+"talisman_apprentice_race",new Look(Path.TALISMAN,"",1,0),
            MOD+"talisman_master_race",new Look(Path.TALISMAN,"",2,0),
            MOD+"sigil_master_race",new Look(Path.SIGIL,"sigil_01_master",1,88),
            MOD+"sigil_saint_race",new Look(Path.SIGIL,"sigil_02_saint",1,104),
            MOD+"sigil_immortal_realm_race",new Look(Path.SIGIL,"sigil_03_immortal",1,118),
            MOD+"true_immortal_race",new Look(Path.IMMORTAL,"immortal_01_true",0,78),
            MOD+"heavenly_dao_race",new Look(Path.IMMORTAL,"immortal_02_heavenly",0,88),
            MOD+"dao_breaking_race",new Look(Path.IMMORTAL,"immortal_03_breaking",0,98)
    );

    /** Exact 0-based demonic-human stage number; -1 for every other race (including demon monkey). */
    public static int stageOf(String id) { return id == null ? -1 : DEMONIC.indexOf(id); }

    /** Null means no added skin decal or charm; native wardrobe and face remain untouched. */
    public static Look look(String id) {
        int stage = stageOf(id);
        return stage >= 0 ? DEMONIC_LOOKS.get(stage) : id == null ? null : OTHER.get(id);
    }

    private static int rgb(int r,int g,int b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }
    private static int clamp(int v) { return Math.max(0,Math.min(255,v)); }

    /** Tattoo ink remains a deep, colored pigment rather than a neon stripe when not emitting. */
    public static int inkRgb(int color) {
        return rgb(9+(color >> 16 & 255)*30/100, 7+(color >> 8 & 255)*25/100, 11+(color & 255)*30/100);
    }

    /** A restrained emissive inner line preserves the supplied hue and never becomes pure white. */
    public static int glowRgb(int color) {
        int r=color >> 16 & 255,g=color >> 8 & 255,b=color & 255;
        int max=Math.max(r,Math.max(g,b));
        if(max<12) return 0x72677E;
        float scale = 0.76f + 62f / max;
        return rgb(Math.round(8+r*scale),Math.round(8+g*scale),Math.round(8+b*scale));
    }

    /** Very slow, bounded breathing of the inner energy; no flicker or particle clouds. */
    public static int pulseAlpha(Look look,float ticks) {
        if(look==null || look.restGlow()==0) return 0;
        if(!Float.isFinite(ticks)) ticks=0;
        return clamp(look.restGlow()+(int)Math.round(Math.sin(ticks*0.035)*9));
    }
}
