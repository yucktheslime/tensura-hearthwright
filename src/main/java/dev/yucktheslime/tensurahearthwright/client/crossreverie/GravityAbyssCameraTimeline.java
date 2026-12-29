package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

/** Authored Gravity Abyss cutscene clock. No Minecraft, entity access, camera
 * preferences, input mutation, or world queries. The client adapter clips each
 * interpolated frame against terrain and can abandon the shot at any moment.
 * Damage stays on the server clock; skipping this camera never changes hits. */
public final class GravityAbyssCameraTimeline {
    public static final double RETURN_START=176, END=192;
    public static final double WOUND_START=CrossReverieAttackProfiles.MULTIPLEX_BEAM
        +CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY;
    private GravityAbyssCameraTimeline(){}
    public record Point(double x,double y,double z){
        public Point plus(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        public Point plus(double a,double b,double c){return new Point(x+a,y+b,z+c);}
        public Point minus(Point p){return plus(p.scale(-1));}
        public Point scale(double a){return new Point(x*a,y*a,z*a);}
        public Point mix(Point p,double t){return plus(p.minus(this).scale(t));}
        public double length(){return Math.sqrt(x*x+y*y+z*z);}
    }
    public enum Stage { MIRROR, ARROW_SEAL, GRAVITY_WELL, ARROW_FLIGHT, PAUSE, BEAM, SILENCE, WOUND, RETURN }
    public record Frame(Point camera,Point focus,double share,double fovDelta,Stage stage){}
    private record Mark(double at,Point camera,Point focus,double fov){}
    public static boolean starts(boolean local,boolean combo,boolean descent,boolean permitted){return local&&combo&&descent&&permitted;}
    public static boolean restoreOriginal(boolean cameraForced,boolean stillForcedType,boolean hasOriginal){return cameraForced&&stillForcedType&&hasOriginal;}
    public static double smooth(double x){x=Math.max(0,Math.min(1,x));return x*x*x*(10+x*(-15+6*x));}
    public static Stage stage(double age){
        if(age>=RETURN_START)return Stage.RETURN;
        if(age>=WOUND_START)return Stage.WOUND;
        if(age>=112)return Stage.SILENCE;
        if(age>=100)return Stage.BEAM;
        if(age>=96)return Stage.PAUSE;
        if(age>=74)return Stage.ARROW_FLIGHT;
        if(age>=60)return Stage.GRAVITY_WELL;
        if(age>=30)return Stage.ARROW_SEAL;
        return Stage.MIRROR;
    }
    public static double share(double age){
        if(!Double.isFinite(age)||age<0||age>=END)return 0;
        return smooth(age/8)*smooth((END-age)/(END-RETURN_START));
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
    /** Held composed shots: caster and rear mirror, arrow seal, front well,
     * arrow flight, pause, downward beam through the whole target, silence,
     * then the survivor wound. Eases between holds; never a free dolly. */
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
        Point casterFocus=rear.mix(raised,.42).plus(0,-.55,0);
        Point arrowFocus=raised.mix(arrow,.78).plus(0,-.25,0);
        Point wellFocus=well.mix(target,.28);
        Point flightFocus=arrow.mix(well,.55);
        Point pauseFocus=well.mix(target,.40);
        Point beamFocus=well.mix(target,.50);
        Point bodyFocus=target.plus(0,Math.max(1.1,eyeHeight*.72),0);
        Point cameraCaster=actor.plus(heading.scale(.4)).plus(right.scale(9.6)).plus(0,5.4,0);
        Point cameraArrow=actor.plus(heading.scale(2.2)).plus(right.scale(8.2)).plus(0,4.6,0);
        Point cameraWell=well.plus(heading.scale(-1.4)).plus(right.scale(Math.min(16,10+d*.14))).plus(0,3.4,0);
        Point cameraFlight=arrow.mix(well,.48).plus(right.scale(Math.min(17,10+d*.18))).plus(0,3.1,0);
        Point cameraPause=well.plus(heading.scale(-.6)).plus(right.scale(Math.min(15,9.5+d*.12))).plus(0,3.6,0);
        Point cameraBeam=beamFocus.plus(heading.scale(-2.2)).plus(right.scale(Math.min(16,11+d*.10))).plus(0,3.8,0);
        Point cameraWound=target.plus(heading.scale(-3.4)).plus(right.scale(Math.min(14,9+d*.08))).plus(0,2.6,0);
        Mark[] marks={
            new Mark(0,cameraCaster,casterFocus,-4),
            new Mark(8,cameraCaster,casterFocus,-4),
            new Mark(28,cameraCaster,casterFocus,-4),
            new Mark(40,cameraArrow,arrowFocus,-6),
            new Mark(56,cameraArrow,arrowFocus,-6),
            new Mark(70,cameraWell,wellFocus,3),
            new Mark(74,cameraWell,wellFocus,3),
            new Mark(84,cameraFlight,flightFocus,2),
            new Mark(96,cameraPause,pauseFocus,1),
            new Mark(100,cameraPause,pauseFocus,0),
            new Mark(106,cameraBeam,beamFocus,5),
            new Mark(112,cameraBeam,beamFocus,5),
            new Mark(124,cameraWound,bodyFocus,2),
            new Mark(142,cameraWound,bodyFocus,1),
            new Mark(176,cameraWound,bodyFocus,1),
            new Mark(END,cameraWound,bodyFocus,0)
        };
        double a=Math.max(0,Math.min(END,Double.isFinite(age)?age:END));
        for(int i=1;i<marks.length;i++){
            Mark x=marks[i-1],y=marks[i];
            if(a<=y.at){
                double span=Math.max(1e-6,y.at-x.at);
                double t=smooth((a-x.at)/span);
                return new Frame(x.camera.mix(y.camera,t),x.focus.mix(y.focus,t),share(a),x.fov+(y.fov-x.fov)*t,stage(a));
            }
        }
        return new Frame(cameraWound,bodyFocus,0,0,Stage.RETURN);
    }
}
