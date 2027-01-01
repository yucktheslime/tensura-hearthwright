package dev.yucktheslime.tensurahearthwright.data;
import java.util.*;
/** Exact registered race IDs for Mortal Cultivation 1.0.6.4; appearances only, not an evolution graph. */
public final class CultivationAppearance {
    private CultivationAppearance(){}
    private static final List<String> MONKEY=List.of("mortal_cultivation:monkey_race", "mortal_cultivation:spirit_monkey_race", "mortal_cultivation:demon_monkey_race", "mortal_cultivation:red_buttocked_horse_monkey_race", "mortal_cultivation:immortal_ape_race", "mortal_cultivation:enlightened_stone_monkey_race", "mortal_cultivation:sun_wukong_race", "mortal_cultivation:sun_wukong_heavenly_equal_race", "mortal_cultivation:sun_wukong_victorious_buddha_race", "mortal_cultivation:six_eared_macaque_race", "mortal_cultivation:soundwave_immortal_ape_race", "mortal_cultivation:cosmic_mind_ape_race");
    private static final List<String> HUMAN=List.of("mortal_cultivation:wastelander_race", "mortal_cultivation:foundation_establishment_race", "mortal_cultivation:golden_core_race", "mortal_cultivation:nascent_soul_race", "mortal_cultivation:spirit_transformation_race", "mortal_cultivation:void_refinement_race", "mortal_cultivation:unity_race", "mortal_cultivation:great_ascension_race", "mortal_cultivation:tribulation_transcendence_race", "mortal_cultivation:true_immortal_race", "mortal_cultivation:heavenly_dao_race", "mortal_cultivation:dao_breaking_race", "mortal_cultivation:talisman_apprentice_race", "mortal_cultivation:talisman_master_race", "mortal_cultivation:sigil_master_race", "mortal_cultivation:sigil_saint_race", "mortal_cultivation:sigil_immortal_realm_race", "mortal_cultivation:demonic_foundation_race", "mortal_cultivation:demonic_golden_core_race", "mortal_cultivation:demonic_nascent_soul_race", "mortal_cultivation:demonic_spirit_transformation_race", "mortal_cultivation:demonic_void_refinement_race", "mortal_cultivation:demonic_unity_race", "mortal_cultivation:demonic_great_ascension_race", "mortal_cultivation:demonic_tribulation_transcendence_race", "mortal_cultivation:demonic_true_immortal_race", "mortal_cultivation:demonic_void_return_race");
    private static final Set<String> IDS=Collections.unmodifiableSet(new LinkedHashSet<>(java.util.stream.Stream.concat(HUMAN.stream(),MONKEY.stream()).toList()));
    public static Set<String> ids(){return IDS;}
    public static boolean monkey(String id){return MONKEY.contains(id);}
    public static String subtype(String id){
        if(monkey(id))return id.contains("macaque")||id.contains("soundwave")||id.contains("cosmic_mind")?"cultivation:six_eared":"cultivation:monkey";
        return "cultivation:human";
    }
    /** Regalia is real equipment. Monkey, demonic and ordinary cultivator forms have no baked crown. */
    public static List<String> extra(String id){
        if(id==null||monkey(id)||id.contains("demonic"))return List.of();
        if(id.contains("sigil_saint")||id.contains("sigil_immortal")||id.contains("true_immortal")||id.contains("heavenly_dao")||id.contains("dao_breaking"))
            return List.of("cultivation_shoulders");
        if(id.contains("talisman")||id.contains("sigil_master"))return List.of("cultivation_headband");
        return List.of();
    }
    public static float height(String id){return monkey(id)?Math.min(1.19f,.9f+MONKEY.indexOf(id)*.025f):1f;}
    public static RaceColorLock.Palette palette(String id){
        boolean demon=id.contains("demonic")||id.contains("demon_monkey");
        boolean enlightened=id.contains("immortal")||id.contains("stone")||id.contains("wukong")||id.contains("buddha")||id.contains("dao");
        int[] monkeyHair={0x956742,0x9F774A,0xA77D48,0xB18A50,0xC29A59,0x9DA29A,0xCFAB65,0xDFBE77,0xF0D89C,0x6C6B72,0x89849B,0xB7AEE4};
        int hair=monkey(id)?monkeyHair[MONKEY.indexOf(id)]:demon?0x24212B:enlightened?0xD1C7BA:0x352F26;
        int accent=demon?0x9C304B:monkey(id)?monkeyHair[(MONKEY.indexOf(id)+3)%monkeyHair.length]:id.contains("sigil")||id.contains("talisman")?0x387E95:0xBF9B53;
        int eye=demon?0xC5414C:enlightened?0xEAC36C:0x8B6C44;
        return new RaceColorLock.Palette(id,new int[]{0xD6AF8A,0xEBC8A5,0xBC8C69,0x8E5E44},new int[]{hair,0x362821,0x6D4830,0xD8C8AA,0x17171D},new int[]{eye,0x795139,0xBC9C58},DemonicCultivationMarkings.stageOf(id)>=0?new int[]{accent,0xA53C56,0x663E8C,0x344B9C,0x326A60,0x7A303B,0x29262F}:new int[]{accent,0x6D4830,0xDBB96C,0xD9D3C9,0x474053});
    }
    public static AppearanceGenetics appearance(String id,String style){
        if(!IDS.contains(id))return null;
        var p=palette(id);
        return new AppearanceGenetics(id,subtype(id),"",true,p.skin()[0],p.hair()[0],p.eye()[0],p.accent()[0],style,height(id));
    }
}
