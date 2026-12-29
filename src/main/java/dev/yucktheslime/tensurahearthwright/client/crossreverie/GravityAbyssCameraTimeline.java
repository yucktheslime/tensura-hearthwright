package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

/** Where the Gravity Abyss cutscene is seen from. Hard cuts between shots and slow drifts
 * inside them, like the Atomic cinema. No Minecraft in here. */
public final class GravityAbyssCameraTimeline {
    private GravityAbyssCameraTimeline(){}
    public static final double ARROW=CrossReverieAttackProfiles.ABYSS_ARROW, REAR=CrossReverieAttackProfiles.ABYSS_REAR,
        COMET=CrossReverieAttackProfiles.ABYSS_COMET, STAMP=CrossReverieAttackProfiles.MULTIPLEX_BEAM,
        WOUND_START=STAMP+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY,
        END=CrossReverieAttackProfiles.MULTIPLEX_END+CrossReverieAttackProfiles.ABYSS_AFTERMATH-4;
    private static final double SPAN=CrossReverieAttackProfiles.MULTIPLEX_END+CrossReverieAttackProfiles.ABYSS_AFTERMATH-WOUND_START;
    public static final double FIZZLE=CrossReverieAttackProfiles.CHAIN_PAUSE,
        TENDRILS=WOUND_START+SPAN*.1, CRUSH=WOUND_START+SPAN*.4;

    public record Point(double x,double y,double z){
        public Point plus(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        public Point plus(double a,double b,double c){return new Point(x+a,y+b,z+c);}
        public Point minus(Point p){return plus(p.scale(-1));}
        public Point scale(double a){return new Point(x*a,y*a,z*a);}
        public Point mix(Point p,double t){return plus(p.minus(this).scale(t));}
        public double length(){return Math.sqrt(x*x+y*y+z*z);}
    }
    public static final double FIRE=CrossReverieAttackProfiles.COMBO_ARROW_START;
    public enum Stage { GATE, ARROW, ORB, BLACK_WELL, BEAM, FIZZLE, CRACK, TENDRILS, CRUSH }
    public record Frame(Point camera,Point focus,Stage stage){}

    private static double ease(double v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    public static boolean restoreOriginal(boolean cameraForced,boolean stillForcedType,boolean hasOriginal){return cameraForced&&stillForcedType&&hasOriginal;}
    public static Stage stage(double age){
        if(age<ARROW)return Stage.GATE;
        if(age<REAR)return Stage.ARROW;
        if(age<COMET)return Stage.ORB;
        if(age<STAMP)return Stage.BLACK_WELL;
        if(age<FIZZLE)return Stage.BEAM;
        if(age<WOUND_START)return Stage.FIZZLE;
        if(age<TENDRILS)return Stage.CRACK;
        if(age<CRUSH)return Stage.TENDRILS;
        return Stage.CRUSH;
    }
    /** Black bars as a share of the screen height. */
    public static double bars(double age){return .095*ease(age/9)*(1-ease((age-(END-14))/14));}

    public static Frame frame(double age,Point actor,Point target){return frame(age,actor,target,.5);}
    public static Frame frame(double age,Point actor,Point target,double body){
        double dx=target.x()-actor.x(),dz=target.z()-actor.z(),d=Math.hypot(dx,dz);
        Point f=d<1e-4?new Point(0,0,1):new Point(dx/d,0,dz/d),s=new Point(-f.z(),0,f.x());
        double[] g0=CrossReverieAttackProfiles.chainGate(actor.x(),actor.y(),actor.z(),target.x(),target.z());
        double[] w0=CrossReverieAttackProfiles.chainWell(actor.x(),actor.y(),actor.z(),target.x(),target.y(),target.z());
        Point gate=new Point(g0[0],g0[1],g0[2]),well=new Point(w0[0],w0[1]+CrossReverieAttackProfiles.CHAIN_WELL_LIFT,w0[2]);
        Point face=target.plus(f.scale(-body));
        Stage st=stage(age);
        Point cam,look;
        switch(st){
            case GATE->{ // low angle up at the gate opening over the caster
                double k=ease(age/ARROW);
                look=actor.plus(0,1,0).mix(gate,.5);
                cam=actor.plus(f.scale(7.6-.6*k)).plus(s.scale(5.2-.4*k)).plus(0,.5,0);
            }
            case ARROW->{ // side view of the raised hand firing straight up
                double k=ease((age-ARROW)/(REAR-ARROW));
                look=actor.plus(0,1.2,0).mix(gate,.45+.08*k);
                cam=actor.plus(f.scale(2)).plus(s.scale(8.5-.4*k)).plus(0,1,0);
            }
            case ORB->{ // the orb forms at the gate, then the camera tracks it
                double u=Math.max(0,Math.min(1,(age-FIRE)/(COMET-FIRE)));
                look=gate.plus(f.scale(CrossReverieAttackProfiles.CHAIN_LAUNCH)).mix(well,u*u*.5+u*.5);
                cam=look.plus(s.scale(10)).plus(f.scale(4-2*u)).plus(0,-2.5+3*u,0);
            }
            case BLACK_WELL->{ // slow push in on the opening Black Well
                double k=ease((age-COMET)/(STAMP-COMET));
                look=well;
                cam=well.plus(f.scale(-8.5+1.2*k)).plus(s.scale(-3.5+7*k)).plus(0,1.2,0);
            }
            case BEAM->{ // wide side view of the beam leaving the back of the well
                double k=ease((age-STAMP)/(FIZZLE-STAMP));
                look=target.plus(f.scale(4)).plus(0,1.5,0);
                cam=look.plus(s.scale(13+1.5*k)).plus(f.scale(-20)).plus(0,4,0);
            }
            case FIZZLE->{ // the quiet: nothing happens
                double k=ease((age-FIZZLE)/(WOUND_START-FIZZLE));
                look=face;
                cam=face.plus(f.scale(-5+1.5*k)).plus(s.scale(2.2-.6*k)).plus(0,.4,0);
            }
            case CRACK->{ // extreme close-up on the red crack
                double k=ease((age-WOUND_START)/(TENDRILS-WOUND_START));
                look=face;
                cam=face.plus(f.scale(-5.5+.5*k)).plus(s.scale(2.5)).plus(0,.8,0);
            }
            case TENDRILS->{ // wide as the tendrils wrap
                double k=ease((age-TENDRILS)/(CRUSH-TENDRILS));
                look=target.plus(0,1,0);
                cam=target.plus(f.scale(-11-2*k)).plus(s.scale(9)).plus(0,2.5,0);
            }
            default->{ // wide on the crushing vortex
                double k=ease((age-CRUSH)/(END-CRUSH));
                look=target.plus(0,9,0);
                cam=target.plus(f.scale(-32-3*k)).plus(s.scale(20-3*k)).plus(0,6+2*k,0);
            }
        }
        double floor=Math.min(actor.y(),target.y()-1)+.35;
        if(cam.y()<floor)cam=new Point(cam.x(),floor,cam.z());
        return new Frame(cam,look,st);
    }
}
