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
    public static final double FIZZLE=STAMP+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY*.4,
        TENDRILS=WOUND_START+SPAN*.1, CRUSH=WOUND_START+SPAN*.4;

    public record Point(double x,double y,double z){
        public Point plus(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        public Point plus(double a,double b,double c){return new Point(x+a,y+b,z+c);}
        public Point minus(Point p){return plus(p.scale(-1));}
        public Point scale(double a){return new Point(x*a,y*a,z*a);}
        public Point mix(Point p,double t){return plus(p.minus(this).scale(t));}
        public double length(){return Math.sqrt(x*x+y*y+z*z);}
    }
    public enum Stage { SKY_BEAM, SKY_VORTEX, GROUND_SEAL, ARROW, REAR_SEAL, COMET, STAMP, FIZZLE, CRACK, TENDRILS, CRUSH }
    public record Frame(Point camera,Point focus,Stage stage){}

    private static double ease(double v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    public static boolean restoreOriginal(boolean cameraForced,boolean stillForcedType,boolean hasOriginal){return cameraForced&&stillForcedType&&hasOriginal;}
    public static Stage stage(double age){
        if(age<10)return Stage.SKY_BEAM;
        if(age<ARROW)return Stage.SKY_VORTEX;
        if(age<ARROW+8)return Stage.GROUND_SEAL;
        if(age<REAR)return Stage.ARROW;
        if(age<COMET)return Stage.REAR_SEAL;
        if(age<STAMP)return Stage.COMET;
        if(age<FIZZLE)return Stage.STAMP;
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
        Point sky=actor.plus(f.scale(2)).plus(0,CrossReverieAttackProfiles.SKY_VORTEX_HEIGHT,0);
        Point gem=actor.plus(f.scale(.75)).plus(s.scale(.4)).plus(0,1.5,0);
        Point face=target.plus(f.scale(-body));
        Stage st=stage(age);
        Point cam,look;
        switch(st){
            case SKY_BEAM->{ // wide from behind as the red beam rises
                double k=ease(age/10);
                look=actor.mix(sky,.4+.1*k);
                cam=actor.plus(f.scale(-16)).plus(s.scale(5)).plus(0,1.5,0);
            }
            case SKY_VORTEX->{ // low angle up into the vortex
                double k=ease((age-10)/(ARROW-10));
                look=sky;
                cam=actor.plus(f.scale(-5+k)).plus(s.scale(7-k)).plus(0,.6,0);
            }
            case GROUND_SEAL->{ // top-down on the pentagram
                double k=ease((age-ARROW)/8);
                look=actor;
                cam=actor.plus(f.scale(-1.6)).plus(0,5-.5*k,0);
            }
            case ARROW->{ // side profile of the arrow leaving the sky
                double u=Math.max(0,Math.min(1,(age-ARROW-8)/(REAR-ARROW-8)));
                Point to=target.plus(0,3,0);
                look=sky.mix(to,u);
                cam=look.plus(s.scale(9)).plus(f.scale(-1.5)).plus(0,.5,0);
            }
            case REAR_SEAL->{ // wide in front of the caster, giant seal behind
                double k=ease((age-REAR)/(COMET-REAR));
                look=actor.plus(f.scale(-1.5)).plus(0,4.2,0);
                cam=actor.plus(f.scale(13-1.5*k)).plus(s.scale(5)).plus(0,1.6,0);
            }
            case COMET->{ // side tracking the comet
                double u=Math.max(0,Math.min(1,(age-COMET)/(STAMP-COMET)));
                look=gem.mix(target,u*u*.4+u*.6);
                cam=look.plus(s.scale(7)).plus(f.scale(-1)).plus(0,.8,0);
            }
            case STAMP->{ // low angle on the stamped void
                double k=ease((age-STAMP)/(FIZZLE-STAMP));
                look=face.plus(f.scale(-1));
                cam=face.plus(f.scale(-6+.8*k)).plus(s.scale(5)).plus(0,-.4,0);
            }
            case FIZZLE->{ // the quiet: nothing happens
                double k=ease((age-FIZZLE)/(WOUND_START-FIZZLE));
                look=face;
                cam=face.plus(f.scale(-5+1.5*k)).plus(s.scale(2.2-.6*k)).plus(0,.4,0);
            }
            case CRACK->{ // extreme close-up on the red crack
                double k=ease((age-WOUND_START)/(TENDRILS-WOUND_START));
                look=face;
                cam=face.plus(f.scale(-2.2+.5*k)).plus(s.scale(.5)).plus(0,.1,0);
            }
            case TENDRILS->{ // wide as the tendrils wrap
                double k=ease((age-TENDRILS)/(CRUSH-TENDRILS));
                look=target.plus(0,1,0);
                cam=target.plus(f.scale(-11-2*k)).plus(s.scale(9)).plus(0,2.5,0);
            }
            default->{ // wide on the crushing vortex
                double k=ease((age-CRUSH)/(END-CRUSH));
                look=target.plus(0,4,0);
                cam=target.plus(f.scale(-17-3*k)).plus(s.scale(12-3*k)).plus(0,3+2*k,0);
            }
        }
        double floor=Math.min(actor.y(),target.y()-1)+.35;
        if(cam.y()<floor)cam=new Point(cam.x(),floor,cam.z());
        return new Frame(cam,look,st);
    }
}
