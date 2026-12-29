package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Bounded combat choreography, not a claim of exact canon numerical scale.
 * The original Page IDs, tiers, costs and cooldowns remain stable. */
public final class CrossReverieAttackProfiles {
    private CrossReverieAttackProfiles() {}
    public enum Motion { GUIDED, ARROW, LIGHT_LANCE, DARK_LANCE, FIELD, WAVE, WHITE_DESCENT, FOCUSED_DESCENT, INFINITY_CHARGE, COMPRESSION, DARK_PRISON, RUNE_FIELD, STRAIGHT_BULLET, STONE_BARRAGE, LIGHTNING_RUSH }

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
            case DARK_BULLET -> new Profile(Motion.STRAIGHT_BULLET,26,0,8,0,0,1,false);
            case HEAVENS_FALL -> new Profile(Motion.STONE_BARRAGE,24,0,8,2,0,1,false);
            case MATOI_IZUNA -> new Profile(Motion.LIGHTNING_RUSH,32,5,0,MATOI_FINAL_TICKS,0,4,true);
            case BLACK_HOLE_ARROW -> new Profile(Motion.ARROW,28,4,2.35,15,0,48,true);
            case ABSOLUTE_ZERO -> new Profile(Motion.WAVE,8,3,0,0,12,48,false);
            case FLARE_BURST -> new Profile(Motion.WAVE,28,7,0,0,8,48,false);
            case GRAVITY_ABYSS -> new Profile(Motion.FIELD,28,10,0,24,0,48,false);
            case WHITE_NOVA -> new Profile(Motion.WHITE_DESCENT,64,64,0,64,24,128,false);
            case SHINING_LANCE -> new Profile(Motion.LIGHT_LANCE,28,0,8,0,0,1,true);
            case DARKNESS_LANCE -> new Profile(Motion.DARK_LANCE,28,0,3.4,0,0,1,true);
            case ANNIHILATION_SPHERE -> new Profile(Motion.FOCUSED_DESCENT,48,0,0,24,0,1,true);
            case INFINITY_DETONATION -> new Profile(Motion.INFINITY_CHARGE,28,16,0,18,24,48,false);
            case DARK_PRESS -> new Profile(Motion.COMPRESSION,28,1.6,0,18,0,1,true);
            case NARAKU -> new Profile(Motion.FIELD,28,12,0,72,0,64,false);
            case APOCALYPSE_ABYSS -> new Profile(Motion.RUNE_FIELD,40,10,0,90,0,24,true);
            default -> null;
        };
    }
    public static final int MATOI_WRAP_TICKS=14,MATOI_FINAL_TICKS=58;
    public static double matoiPulseFraction(int elapsed){return elapsed==MATOI_WRAP_TICKS?.35:elapsed==MATOI_FINAL_TICKS?.65:0;}
    public static final int FREEZIA_HOLD_TICKS=65;
    public static final double FREEZIA_RADIUS=16;
    private static final Profile FREEZIA=new Profile(Motion.WAVE,8,FREEZIA_RADIUS,0,18,32,64,false);
    public static boolean freezia(Page page,long held){return page==Page.ABSOLUTE_ZERO&&held>=FREEZIA_HOLD_TICKS;}
    public static final int DARK_PRESS_GREATER_HOLD=55;
    public static final double NARAKU_RADIUS=12;
    private static final Profile GREATER_PRESS=new Profile(Motion.COMPRESSION,28,3,0,30,0,1,true);
        public static Profile forCast(Page page,long held){
        if(freezia(page,held))return FREEZIA;
        if(page==Page.DARK_PRESS&&held>=DARK_PRESS_GREATER_HOLD)return GREATER_PRESS;
        return of(page);
    }
    public static double castCost(Page page,long held,double maxMagicules){
        double base=CrossReverieRules.magiculeCost(page,maxMagicules);
        return freezia(page,held)?base*1.6:page==Page.DARK_PRESS&&held>=DARK_PRESS_GREATER_HOLD?base*1.5:base;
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
        return waveRadius(page,of(page),elapsed);
    }
    public static double waveRadius(Page page,Profile profile,int elapsed){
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
        return wavePulse(page,of(page),elapsed);
    }
    public static boolean wavePulse(Page page,Profile profile,int elapsed){
        if(profile==null||elapsed<1||elapsed>profile.waveTicks())return false;
        if(page==Page.INFINITY_DETONATION)return elapsed==1||elapsed==9||elapsed==17||elapsed==24;
        return elapsed%4==0||elapsed==profile.waveTicks();
    }
    public static final int APOCALYPSE_DURATION=90;
    public static final int APOCALYPSE_PULSE_0=24, APOCALYPSE_PULSE_1=38, APOCALYPSE_PULSE_2=52, APOCALYPSE_PULSE_3=66;
    public static int apocalypsePulse(int tick){return switch(tick){case 24->0;case 38->1;case 52->2;case 66->3;case 90->4;default->-1;};}
    public static double apocalypseFraction(int phase){return phase>=0&&phase<4?.13:phase==4?.48:0;}
    public static int apocalypsePulseTick(int phase){return switch(phase){case 0->24;case 1->38;case 2->52;case 3->66;case 4->90;default->-1;};}
    /** Four distinct cardinal rune markers, staggered across the pre-impact window. */
    public static int runeMarkers(int elapsed){
        return Math.max(0,Math.min(4,elapsed/8));
    }
    public static double falloff(double distance,double radius){
        if(!Double.isFinite(distance)||!Double.isFinite(radius)||radius<=0||distance<0||distance>radius)return 0;
        return 1-.45*distance/radius;
    }
}
