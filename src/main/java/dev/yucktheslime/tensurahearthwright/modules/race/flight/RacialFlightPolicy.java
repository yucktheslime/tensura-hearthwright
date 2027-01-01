package dev.yucktheslime.tensurahearthwright.modules.race.flight;

import java.util.Set;

/** Pure race and movement policy, deliberately independent of Minecraft client/server classes. */
public final class RacialFlightPolicy {
    private RacialFlightPolicy(){}
    private static final Set<String> BIRDS=Set.of("tensura:harpy","tensura:harpy_queen","tensura:spirit_bird","tensura:divine_bird");
    private static final Set<String> BEASTS=Set.of("tensura:beastfolk","tensura:beast_lord","tensura:spirit_beast","tensura:divine_beast");
    private static final Set<String> DRAGONS=Set.of("tensura:dragonewt","tensura:true_dragonewt","tensura:divine_dragon","ascension:corrupted_dragonkin","ascension:corrupted_dragon","ascension:cursed_dragon","ascension:demonic_dragon","ascension:demon_dragon_god","ascension:ender_dragonewt","ascension:void_dragonewt","ascension:abyssal_dragonewt","ascension:chaos_dragon");
    private static final Set<String> ANGELS=Set.of("ascension:angel","ascension:archangel","ascension:seraphim","ascension:divine_angel","ascension:fallen_angel","ascension:cosmic_deity","ascension:chaotic_deity");
    private static final Set<String> BATS=Set.of("tensura:vampire_lord","tensura:divine_vampire","tensura:arch_daemon","tensura:daemon_lord","tensura:devil_lord","ascension:blood_noble","ascension:elder_bloodfiend","ascension:progenitor_bloodfiend");
    public static boolean capable(String race,String subtype,boolean adult,boolean humanoid,boolean wings){
        if(race==null||subtype==null||!adult||!humanoid||!wings)return false;
        return dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.winged(race)||BIRDS.contains(race)||ANGELS.contains(race)||BATS.contains(race)
            ||BEASTS.contains(race)&&subtype.equals("beastfolk:bird")
            ||DRAGONS.contains(race)&&(subtype.equals("dragonewt:winged")||subtype.equals("dragonewt:humanoid"));
    }
    public static boolean mustTakeOff(double heightDifference,double distance,boolean grounded,boolean clearAbove){
        return grounded&&clearAbove&&Double.isFinite(heightDifference)&&Double.isFinite(distance)
            &&heightDifference>2.25&&distance<=24&&distance>=2;
    }
    public enum Pose{GROUND,TAKEOFF,FLAP,GLIDE,LANDING}
    public static Pose pose(boolean airborne,boolean noGravity,boolean vanillaGlide,double y,double horizontal){
        if(vanillaGlide)return Pose.GLIDE;
        if(!airborne||!noGravity)return Pose.GROUND;
        if(y>.16)return Pose.TAKEOFF;
        if(y<-.10)return Pose.LANDING;
        return horizontal>.22?Pose.GLIDE:Pose.FLAP;
    }
    public record Wing(float rootRoll,float rootYaw,float rootPitch,float outerRoll,float outerYaw){}
    public static Wing wing(Pose pose,float ticks){
        if(!Float.isFinite(ticks))ticks=0;
        float wave=(float)Math.sin(ticks*.42);
        return switch(pose){
            case GROUND -> new Wing(0,0,0,0,0);
            case TAKEOFF -> new Wing(.32f+.72f*wave,.35f,.10f,.38f*(float)Math.sin(ticks*.42-.8),.12f);
            case FLAP -> new Wing(.10f+.58f*wave,.30f,0,.26f*(float)Math.sin(ticks*.42-.8),.12f);
            case GLIDE -> new Wing(.12f,.30f,0,.12f,.05f);
            case LANDING -> new Wing(.36f+.27f*wave,.38f,-.22f,.19f*(float)Math.sin(ticks*.42-.6),.18f);
        };
    }
    /** Purposeful combat flight may approach a distant grounded hostile; a close grounded target stays melee-walk range.
     * Emergency retreat uses the same loaded/clear and cooldown gate, never initiates combat. */
    public static boolean mustTakeOff(double height,double distance,boolean grounded,boolean clearAbove,boolean combat,boolean retreat){
        if(mustTakeOff(height,distance,grounded,clearAbove))return true;
        return grounded&&clearAbove&&Double.isFinite(height)&&Double.isFinite(distance)&&distance<=24
            &&(retreat&&distance>=4||combat&&distance>=6&&height>=-2.5);
    }
    public static double combatHoverHeight(boolean groundedTarget,double horizontal){
        if(!groundedTarget)return .30;
        // Fly forward above the ground, then lower toward melee range instead of skimming blocks or landing remotely.
        return .30+1.70*Math.max(0,Math.min(1,(horizontal-2.2)/4.0));
    }
    /** A landing is committed. A suspended hostile is hovered beside, not repeatedly descended from and re-acquired. */
    public enum Phase {TAKEOFF,PURSUIT,HOVER,LANDING}
    public static Phase nextPhase(Phase old,int age,boolean validGoal,boolean forceLanding,boolean combat,boolean groundedGoal,double h,double dy,boolean supportNear){
        if(old==Phase.LANDING||!validGoal||forceLanding||!Double.isFinite(h)||!Double.isFinite(dy))return Phase.LANDING;
        if(age<=7)return Phase.TAKEOFF;
        if((!combat||groundedGoal)&&supportNear&&h<1.6&&Math.abs(dy)<1.1)return Phase.LANDING;
        if(old==Phase.HOVER){if(h<=2.35&&Math.abs(dy)<=1.45)return Phase.HOVER;}
        else if(h<=1.55&&Math.abs(dy)<=.85)return Phase.HOVER;
        return Phase.PURSUIT;
    }
    public record Motion(double x,double y,double z){}
    private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    /** Desired velocity for a fixed standoff, height hold, and soft touchdown. No teleport or target snapping. */
    public static Motion desired(Phase phase,int age,double dx,double dy,double dz,boolean combat,boolean supportNear){
        if(!Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz))return new Motion(0,-.12,0);
        if(phase==Phase.LANDING)return new Motion(0,supportNear?-.105:-.25,0);
        double h=Math.hypot(dx,dz), standoff=combat?1.12:.20;
        double speed=clamp((h-standoff)*.145,0,.34);
        double v=clamp(dy*.16,-.18,.27);
        if(phase==Phase.TAKEOFF){double t=clamp(age/7.0,0,1);speed=Math.min(speed,.05+.17*t);v=.13+.15*t;}
        else if(phase==Phase.HOVER){speed=clamp((h-standoff)*.10,0,.13);v=Math.abs(dy)<.10?0:clamp(dy*.14,-.13,.13);}
        return new Motion(h<.05?0:dx/h*speed,v,h<.05?0:dz/h*speed);
    }
    /** Limit change in vector magnitude per tick instead of snapping each axis independently. */
    public static Motion eased(Motion current,Motion wanted,Phase phase){
        double cx=Double.isFinite(current.x)?current.x:0,cy=Double.isFinite(current.y)?current.y:0,cz=Double.isFinite(current.z)?current.z:0;
        cx=clamp(cx,-.45,.45);cy=clamp(cy,-.45,.45);cz=clamp(cz,-.45,.45);
        double dx=wanted.x-cx,dz=wanted.z-cz,d=Math.hypot(dx,dz),max=phase==Phase.LANDING?.08:.065;
        double k=d>max?max/d:1;double vx=cx+dx*k,vz=cz+dz*k;
        double vy=cy+clamp(wanted.y-cy,-.065,.055);
        double h=Math.hypot(vx,vz);if(h>.36){vx*=.36/h;vz*=.36/h;}
        return new Motion(Math.abs(vx)<.003?0:vx,Math.abs(vy)<.003?0:vy,Math.abs(vz)<.003?0:vz);
    }

    public static Motion velocity(double dx,double dy,double dz,boolean landing){
        if(!Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz))return new Motion(0,-.12,0);
        if(landing)return new Motion(0,-.16,0);
        double h=Math.hypot(dx,dz);
        double speed=Math.min(.31,h*.12);
        return new Motion(h<.04?0:dx/h*speed,Math.max(-.19,Math.min(.32,dy*.18)),h<.04?0:dz/h*speed);
    }
}
