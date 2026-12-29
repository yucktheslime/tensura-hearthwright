package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

/** Pure Gravity Abyss release storyboard: no Minecraft, entity access, camera
 * preferences, input mutation, or world queries. The client adapter clips each
 * interpolated frame against terrain and can abandon the shot at any moment. */
public final class GravityAbyssCameraTimeline {
    public static final double RETURN_START=112, END=130;
    private GravityAbyssCameraTimeline(){}
    public record Point(double x,double y,double z){
        public Point plus(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        public Point plus(double a,double b,double c){return new Point(x+a,y+b,z+c);}
        public Point minus(Point p){return plus(p.scale(-1));}
        public Point scale(double a){return new Point(x*a,y*a,z*a);}
        public Point mix(Point p,double t){return plus(p.minus(this).scale(t));}
        public double length(){return Math.sqrt(x*x+y*y+z*z);}
    }
    public enum Stage { MIRROR, ARROW_SEAL, GRAVITY_WELL, ARROW_FLIGHT, BEAM, RETURN }
    public record Frame(Point camera,Point focus,double share,double fovDelta,Stage stage){}
    private record Mark(double at,Point camera,Point focus,double fov){}
    public static boolean starts(boolean local,boolean combo,boolean descent,boolean permitted){return local&&combo&&descent&&permitted;}
    public static boolean restoreOriginal(boolean cameraForced,boolean stillForcedType,boolean hasOriginal){return cameraForced&&stillForcedType&&hasOriginal;}
    public static double smooth(double x){x=Math.max(0,Math.min(1,x));return x*x*x*(10+x*(-15+6*x));}
    public static Stage stage(double age){
        if(age>=RETURN_START)return Stage.RETURN;
        if(age>=96)return Stage.BEAM;
        if(age>=74)return Stage.ARROW_FLIGHT;
        if(age>=60)return Stage.GRAVITY_WELL;
        if(age>=30)return Stage.ARROW_SEAL;
        return Stage.MIRROR;
    }
    public static double share(double age){
        if(!Double.isFinite(age)||age<0||age>=END)return 0;
        return smooth(age/10)*smooth((END-age)/(END-RETURN_START));
    }
    /** Bounded local camera cancellation. The adapter supplies observed game state. */
    public static String exitReason(double age,boolean contextOK,boolean alive,boolean cameraOwned,boolean permitted,boolean screen,boolean movement,boolean manualView,boolean displaced){
        if(!contextOK)return "world_lost";
        if(!alive)return "death";
        if(!cameraOwned)return "camera_entity";
        if(!permitted)return "disabled";
        if(screen)return "screen";
        if(manualView)return "perspective";
        if(movement)return "movement";
        if(displaced)return "displaced";
        if(!Double.isFinite(age)||age<0||age>=END)return "returned";
        return null;
    }
    /** Coordinates follow the native raised cast: rear mirror, separate arrow
     * seal, elevated far well, then the actual targeted enemy beneath the well. */
    public static Frame frame(double age,Point actor,double eyeHeight,Point initial,Point target){
        double horizontal=Math.hypot(target.x-actor.x,target.z-actor.z);
        Point heading=horizontal>1e-5?new Point((target.x-actor.x)/horizontal,0,(target.z-actor.z)/horizontal):new Point(initial.x,0,initial.z);
        if(heading.length()<1e-5)heading=new Point(0,0,1);else heading=heading.scale(1/heading.length());
        Point right=new Point(-heading.z,0,heading.x);
        double d=Math.min(40,Math.max(0,horizontal)),gap=CrossReverieAttackProfiles.comboWellGap(horizontal);
        Point raised=actor.plus(0,eyeHeight+CrossReverieAttackProfiles.COMBO_ORIGIN_ELEVATION,0);
        Point rear=raised.plus(0,.25,0).plus(heading.scale(-3.2));
        Point arrow=raised.plus(heading.scale(CrossReverieAttackProfiles.comboArrowOffset(horizontal)));
        Point well=target.plus(0,CrossReverieAttackProfiles.COMBO_WELL_ELEVATION,0).plus(heading.scale(-gap));
        Point firstFocus=rear.mix(raised,.38).plus(0,-.75,0);
        // Keep caster's feet + mirror in frame, then dolly to an arrow close-up,
        // pull wide for well/flight, and walk the side of the actual downward beam.
        Point arrowFocus=raised.mix(arrow,.82).plus(0,-.40,0);
        Point flightFocus=arrow.mix(well,.48);
        Point beamFocus=well.mix(target,.52);
        Point cameraA=actor.plus(heading.scale(1.0)).plus(right.scale(10.2)).plus(0,6.0,0);
        Point cameraB=actor.plus(heading.scale(2.8)).plus(right.scale(9.4)).plus(0,6.0,0);
        Point cameraC=arrow.plus(heading.scale(1.5)).plus(right.scale(10.8)).plus(0,2.0,0);
        Point cameraD=arrow.mix(well,.45).plus(right.scale(Math.min(19,11+d*.21))).plus(0,3.0,0);
        Point cameraE=arrow.mix(well,.65).plus(right.scale(Math.min(18,11+d*.16))).plus(0,2.9,0);
        Point beamCamera=beamFocus.plus(heading.scale(-1.8)).plus(right.scale(Math.min(15,10+d*.10))).plus(0,4.2,0);
        Mark[] marks={
            new Mark(0,cameraA,firstFocus,-3),new Mark(24,cameraB,firstFocus,-3),
            new Mark(37,cameraC,arrowFocus,-5),new Mark(54,cameraC,arrowFocus,-5),
            new Mark(69,cameraD,flightFocus,5),new Mark(77,cameraD,flightFocus,5),
            new Mark(91,cameraE,well.mix(arrow,.18),3),new Mark(100,beamCamera,beamFocus,6),
            new Mark(112,beamCamera,beamFocus,6),new Mark(END,beamCamera,beamFocus,6)
        };
        double a=Math.max(0,Math.min(END,Double.isFinite(age)?age:END));
        for(int i=1;i<marks.length;i++){
            Mark x=marks[i-1],y=marks[i];
            if(a<=y.at){
                double t=smooth((a-x.at)/(y.at-x.at));
                return new Frame(x.camera.mix(y.camera,t),x.focus.mix(y.focus,t),share(a),x.fov+(y.fov-x.fov)*t,stage(a));
            }
        }
        return new Frame(beamCamera,beamFocus,0,0,Stage.RETURN);
    }
}

