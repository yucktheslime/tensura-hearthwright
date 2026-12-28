package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Bounded combat choreography, not a claim of exact canon numerical scale.
 * The original Page IDs, tiers, costs and cooldowns remain stable. */
public final class CrossReverieAttackProfiles {
    private CrossReverieAttackProfiles() {}
    public enum Motion { GUIDED, ARROW, LIGHT_LANCE, DARK_LANCE, FIELD, WAVE, WHITE_DESCENT, FOCUSED_DESCENT, INFINITY_CHARGE, COMPRESSION, DARK_PRISON, RUNE_FIELD }

    public record Profile(Motion motion, double range, double radius, double speed,
                          int delayTicks, int waveTicks, int targetBudget, boolean focused) {
        public int flightTicks() { return speed>0 ? (int)Math.ceil(range/speed)+1 : 0; }
        public boolean projectile(){return speed>0;}
        public int cueImpactTicks(){return Math.max(16, waveTicks+12);}
    }
    public static Profile of(Page page){
        if(page==null||page==Page.FLIGHT)return null;
        return switch(page){
            case DARK_ARC_SEEK -> new Profile(Motion.GUIDED,28,0,1.55,0,0,1,true);
            case BLACK_HOLE_ARROW -> new Profile(Motion.ARROW,28,4,2.35,15,0,48,true);
            case ABSOLUTE_ZERO -> new Profile(Motion.WAVE,28,7,0,0,12,48,false);
            case FLARE_BURST -> new Profile(Motion.WAVE,28,7,0,0,8,48,false);
            case GRAVITY_ABYSS -> new Profile(Motion.FIELD,28,10,0,24,0,48,false);
            case WHITE_NOVA -> new Profile(Motion.WHITE_DESCENT,64,64,0,64,24,128,false);
            case SHINING_LANCE -> new Profile(Motion.LIGHT_LANCE,28,0,8,0,0,1,true);
            case DARKNESS_LANCE -> new Profile(Motion.DARK_LANCE,28,0,3.4,0,0,1,true);
            case ANNIHILATION_SPHERE -> new Profile(Motion.FOCUSED_DESCENT,48,0,0,24,0,1,true);
            case INFINITY_DETONATION -> new Profile(Motion.INFINITY_CHARGE,28,16,0,18,24,48,false);
            case DARK_PRESS -> new Profile(Motion.COMPRESSION,28,3,0,14,0,1,true);
            case NARAKU -> new Profile(Motion.DARK_PRISON,28,4,0,26,0,1,true);
            case APOCALYPSE_ABYSS -> new Profile(Motion.RUNE_FIELD,40,10,0,44,0,1,true);
            default -> null;
        };
    }
    /** Hand-height launch, low floating approach and slow final drop. Shared pure path
     * for the rendered star, the camera and the release sound. No effect before impact. */
    public static double[] whiteNovaPath(double age,double duration,double sx,double sy,double sz,double tx,double ty,double tz){
        double f=!Double.isFinite(age)||!Double.isFinite(duration)||duration<=0?0:Math.max(0,Math.min(1,age/duration));
        double hover=Math.max(ty+2.4,sy+.6);
        if(f<=.55){
            double q=f/.55,blend=q*q*(3-2*q);
            return new double[]{sx+(tx-sx)*blend,sy+(hover-sy)*blend+.35*Math.sin(Math.PI*q),sz+(tz-sz)*blend};
        }
        double q=(f-.55)/.45,blend=q*q*(3-2*q);
        return new double[]{tx,hover+(ty+.12-hover)*blend,tz};
    }
    public static double whiteNovaAltitude(double age,double duration){
        return whiteNovaPath(age,duration,0,1.4,0,0,0,0)[1];
    }
    public static double waveRadius(Page page,int elapsed){
        Profile profile=of(page);
        if(profile==null||profile.waveTicks()==0||elapsed<=0)return 0;
        // Infinity has three discrete, expanding detonations. The damage ledger still permits
        // only one native damage attempt per eligible target for the whole cast.
        if(page==Page.INFINITY_DETONATION){
            int stage=elapsed<=8?1:elapsed<=16?2:3;
            return profile.radius()*stage/3.0;
        }
        return profile.radius()*Math.min(1,elapsed/(double)profile.waveTicks());
    }
    public static boolean wavePulse(Page page,int elapsed){
        Profile profile=of(page);
        if(profile==null||elapsed<1||elapsed>profile.waveTicks())return false;
        if(page==Page.INFINITY_DETONATION)return elapsed==1||elapsed==9||elapsed==17||elapsed==24;
        return elapsed%4==0||elapsed==profile.waveTicks();
    }
    /** Four distinct cardinal rune markers, staggered across the pre-impact window. */
    public static int runeMarkers(int elapsed){
        return Math.max(0,Math.min(4,elapsed/8));
    }
    public static double falloff(double distance,double radius){
        if(!Double.isFinite(distance)||!Double.isFinite(radius)||radius<=0||distance<0||distance>radius)return 0;
        return 1-.45*distance/radius;
    }
}
