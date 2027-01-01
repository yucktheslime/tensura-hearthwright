package dev.yucktheslime.tensurahearthwright.modules.reputation;

import java.util.UUID;

/** Optional lore flavor in reaction evaluation only, not a change to real MCA hearts.
 * Individual NPC temperament is stable, never universally hostile, and earned trust overrides it.
 */
public final class LineageAttitude {
    private LineageAttitude(){}
    public static int firstImpression(UUID observer,String observerRace,String subjectRace,int hearts) {
        if(observer==null||observerRace==null||subjectRace==null||hearts>=60||hearts<=-40)return hearts;
        String a=observerRace.isBlank()?"tensura:human":observerRace, b=subjectRace.isBlank()?"tensura:human":subjectRace;
        if(family(a).equals(family(b)))return hearts;
        int disposition=Math.floorMod(observer.hashCode(),100);
        int bias=0;
        if(family(a).equals("human")&&(family(b).equals("beastfolk")||family(b).equals("dwarf"))){
            if(disposition<35)bias=-12;else if(disposition>=85)bias=4;
        }else if(family(a).equals("elf")){
            if(disposition<18)bias=-10;else if(disposition>=75)bias=4;
        }
        // Disagreement influences first impressions only; it cannot itself cause cowering
        // and cannot change someone's actual relationship, permissions, or employment.
        return Math.max(-39,hearts+bias);
    }
    static String family(String race){
        if(race.contains("elf"))return "elf";
        if(race.contains("dwarf"))return "dwarf";
        if(race.contains("beastfolk")||race.contains("beast_lord")||race.contains("spirit_beast")||race.contains("divine_beast"))return "beastfolk";
        if(race.contains("human"))return "human";
        return race;
    }
}
