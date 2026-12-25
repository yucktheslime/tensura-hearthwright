package dev.yucktheslime.tensurahearthwright.modules.dragon;

import java.util.UUID;
import java.util.SplittableRandom;

/** Pure contract. No Minecraft or optional-mod linkage. */
public final class DragonHumanizationRules {
    private DragonHumanizationRules() {}
    public enum Aptitude { SELF_SHAPER, VESSEL_BOUND }
    public enum Ascension { UNROLLED, NOT_CHOSEN, CHOSEN, ASCENDED }
    public enum Species {
        FIRE("iceandfire:fire_dragon","Fire Wyvern","scorch"),
        ICE("iceandfire:ice_dragon","Frost Wyvern","frost"),
        LIGHTNING("iceandfire:lightning_dragon","Lightning Wyvern","storm");
        public final String id, wyvernTitle, affinity;
        Species(String id,String title,String affinity){this.id=id;this.wyvernTitle=title;this.affinity=affinity;}
    }
    public static Species species(String exactId) {
        for (Species s: Species.values()) if(s.id.equals(exactId)) return s;
        return null;
    }
    public static double roll(UUID uuid,long salt) {
        long seed=uuid.getMostSignificantBits() ^ Long.rotateLeft(uuid.getLeastSignificantBits(),29) ^ salt;
        return new SplittableRandom(seed).nextDouble();
    }
    public static Aptitude aptitude(double roll,int selfWeight,int vesselWeight) {
        long s=Math.max(0,selfWeight), v=Math.max(0,vesselWeight);
        if(s+v==0) return Aptitude.VESSEL_BOUND; // conservative invalid-config fallback
        return roll < s/(double)(s+v) ? Aptitude.SELF_SHAPER : Aptitude.VESSEL_BOUND;
    }
    public static Ascension evaluateRoll(Ascension prior, boolean eligibleId, int stage, double roll,double chance) {
        if(!eligibleId || prior!=Ascension.UNROLLED || stage<5) return prior;
        return roll < Math.max(0,Math.min(1,chance)) ? Ascension.CHOSEN : Ascension.NOT_CHOSEN;
    }
    public static Ascension commitAscension(Ascension prior, boolean eligibleId, int stage, boolean ready) {
        return eligibleId && stage>=5 && ready && prior==Ascension.CHOSEN ? Ascension.ASCENDED : prior;
    }
    public static boolean mayHumanize(Aptitude aptitude,boolean trustedPact,boolean ascensionEligible,
                                      boolean corridorBound,boolean vesselBound,boolean selfEnabled,boolean vesselEnabled) {
        if(!trustedPact || !ascensionEligible || aptitude==null) return false;
        return switch(aptitude) {
            case SELF_SHAPER -> selfEnabled;
            case VESSEL_BOUND -> vesselEnabled && corridorBound && vesselBound;
        };
    }
    public static float ascendedRenderSize(float original,float permanentSize) {
        return Math.max(original, Math.max(31f,Math.min(45f,permanentSize)));
    }
    public static float ascendedBodyScale(float original,float permanentSize) {
        return Math.max(original,Math.min(16f,ascendedRenderSize(0,permanentSize)*0.35f));
    }
}
