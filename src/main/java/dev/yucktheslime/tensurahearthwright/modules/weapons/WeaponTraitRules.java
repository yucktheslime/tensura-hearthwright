package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.*;

/** Small pure rules; progression never mutates vanilla or other mods' item data. */
public final class WeaponTraitRules {
    private WeaponTraitRules() {}
    public static final List<String> IDS=List.of("dragonbane","soul_drinker","guard_breaker","elemental_edge",
        "bloodrush","last_stand","oathbound","kingslayer");
    static int level(Map<String,Integer> values,String key){return Math.max(0,Math.min(5,values.getOrDefault(key,0)));}
    public static Map<String,Integer> advance(Map<String,Integer> old,UUID id,int kills,int threshold,boolean awakening,
                                                boolean dragon,boolean boss,int hostilityLevel,boolean allowNew) {
        return advanceReserved(old,id,kills,threshold,awakening,dragon,boss,hostilityLevel,allowNew,0);
    }
    public static Map<String,Integer> advanceReserved(Map<String,Integer> old,UUID id,int kills,int threshold,boolean awakening,
            boolean dragon,boolean boss,int hostilityLevel,boolean allowNew,int reservedMajorSlots) {
        Map<String,Integer> out=new TreeMap<>(old);
        int step=Math.max(5,threshold/4);
        if(!allowNew||(!awakening&&(kills-threshold<=0||(kills-threshold)%step!=0))) return Map.copyOf(out);
        List<String> picks=new ArrayList<>(IDS);
        Collections.rotate(picks,Math.floorMod(id.hashCode()+kills,picks.size()));
        if(dragon){picks.remove("dragonbane");picks.addFirst("dragonbane");}
        if(boss||hostilityLevel>=50){picks.remove("kingslayer");picks.addFirst("kingslayer");}
        // Reserve future major slots on new tiered legends; existing filled weapons keep every prior trait.
        int minorCount=(int)out.keySet().stream().filter(t->!LegacyWeaponRules.isMajor(t)).count();
        int minorLimit=6-Math.max(0,Math.min(3,reservedMajorSlots));
        for(String t:picks) if(!out.containsKey(t)&&out.size()<6&&minorCount<minorLimit){out.put(t,1);return Map.copyOf(out);}
        for(String t:picks) if(out.containsKey(t)&&level(out,t)<5){out.put(t,level(out,t)+1);break;}
        return Map.copyOf(out);
    }
    public static double damageBonus(Map<String,Integer> traits,boolean dragon,boolean boss,boolean namedAlly,
                                     double healthFraction,boolean charged,double cap) {
        double bonus=(dragon?.07*level(traits,"dragonbane"):0)+(boss?.06*level(traits,"kingslayer"):0)
            +(namedAlly?.04*level(traits,"oathbound"):0)
            +(1-Math.max(0,Math.min(1,Double.isFinite(healthFraction)?healthFraction:1)))*.06*level(traits,"last_stand")
            +(charged?.06*level(traits,"elemental_edge"):0);
        return Math.max(0,Math.min(Math.max(0,Math.min(1,cap)),bonus));
    }
    public static double capacity(int totalLevels){return Math.min(100_000,500.0+250*Math.max(0,totalLevels));}
    public static double chargeAmount(double stored,double capacity,double available,double maxTransfer){
        if(!Double.isFinite(stored)||!Double.isFinite(capacity)||!Double.isFinite(available)||!Double.isFinite(maxTransfer))return 0;
        return Math.max(0,Math.min(Math.min(capacity-stored,available),maxTransfer));
    }
}
