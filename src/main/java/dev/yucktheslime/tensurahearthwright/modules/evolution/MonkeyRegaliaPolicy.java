package dev.yucktheslime.tensurahearthwright.modules.evolution;

import java.util.Set;

/** Explicitly authorized, NPC-only alternate equipment ritual. Never rewrites player requirements,
 * crosses addon lineages, or downgrades higher Wukong/six-eared forms. */
public final class MonkeyRegaliaPolicy {
    private MonkeyRegaliaPolicy(){}
    private static final String CULT="mortal_cultivation:";
    private static final String ASC="ascension:";
    private static final Set<String> CULT_PRE=Set.of("monkey_race","spirit_monkey_race","demon_monkey_race","red_buttocked_horse_monkey_race","immortal_ape_race","enlightened_stone_monkey_race");
    private static final Set<String> CULT_FINAL=Set.of("sun_wukong_race","sun_wukong_heavenly_equal_race","sun_wukong_victorious_buddha_race","six_eared_macaque_race","soundwave_immortal_ape_race","cosmic_mind_ape_race");
    private static final Set<String> ASC_PRE=Set.of("monkey","monkey_warrior","monkey_martial_artist","monkey_king","divine_king");
    private static final Set<String> ASC_FINAL=Set.of("sun_wukong");

    public static boolean monkey(String id){
        if(id==null)return false;
        if(id.startsWith(CULT)){String n=id.substring(CULT.length());return CULT_PRE.contains(n)||CULT_FINAL.contains(n);}
        if(id.startsWith(ASC)){String n=id.substring(ASC.length());return ASC_PRE.contains(n)||ASC_FINAL.contains(n);}
        return false;
    }
    public static String ritualTarget(String id){
        if(id==null)return "";
        if(id.startsWith(CULT)&&CULT_PRE.contains(id.substring(CULT.length())))return CULT+"sun_wukong_race";
        if(id.startsWith(ASC)&&ASC_PRE.contains(id.substring(ASC.length())))return ASC+"sun_wukong";
        return "";
    }
}
