package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.client.crossreverie.GravityAbyssCameraTimeline.Point;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

/** Authored Apocalypse Abyss shots on the server's descent and impact clocks. Pure math. */
public final class ApocalypseCameraTimeline {
    private ApocalypseCameraTimeline(){}
    public record Shot(Point camera,Point focus){}
    private record Mark(double at,Point camera,Point focus){}
    private static double smooth(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private static Shot track(Mark[] m,double age){
        for(int i=1;i<m.length;i++){
            Mark a=m[i-1],b=m[i];
            if(age<=b.at){double t=smooth((age-a.at)/Math.max(1e-6,b.at-a.at));return new Shot(a.camera.mix(b.camera,t),a.focus.mix(b.focus,t));}
        }
        Mark l=m[m.length-1];return new Shot(l.camera,l.focus);
    }
    private static Point heading(Point actor,Point target){
        double dx=target.x()-actor.x(),dz=target.z()-actor.z(),d=Math.hypot(dx,dz);
        return d<1e-5?new Point(0,0,1):new Point(dx/d,0,dz/d);
    }
    public static Shot descent(double age,int ticks,Point actor,Point target,double radius){
        double T=age*CrossReverieAttackProfiles.APOCALYPSE_DURATION/Math.max(1,ticks);
        double r=Math.max(7,Math.min(10,radius)),h=CrossReverieAttackProfiles.APOCALYPSE_HEIGHT;
        Point f=heading(actor,target),s=new Point(-f.z(),0,f.x());
        Point body=target.plus(0,1.5,0),lid=target.plus(0,h,0);
        // Over the caster's shoulder, tilting from the target up to the sky seal.
        Point tiltCam=actor.plus(f.scale(-3)).plus(s.scale(2.2)).plus(0,2.6,0);
        Point overCam=target.plus(f.scale(-r*1.25)).plus(s.scale(r*.3)).plus(0,h-2,0);
        Point overFocus=target.plus(0,.5,0);
        Point face=actor.plus(0,1.45,0);
        Point closeCam=actor.plus(f.scale(2.6)).plus(s.scale(.9)).plus(0,1.6,0);
        Point lowCam=target.plus(f.scale(-r*1.15)).plus(s.scale(r*.35)).plus(0,.8,0);
        Point lowFocus=target.plus(0,h*.72,0);
        Point wideFocus=target.plus(0,h*.45,0);
        Point wideCam=target.plus(f.scale(-r*2.4)).plus(s.scale(r*1.6)).plus(0,h*.45,0);
        int L=CrossReverieAttackProfiles.APOCALYPSE_LIGHT,S=CrossReverieAttackProfiles.APOCALYPSE_SHOUT,C=CrossReverieAttackProfiles.APOCALYPSE_CAGE;
        int P=CrossReverieAttackProfiles.APOCALYPSE_PULSE_0;
        return track(new Mark[]{
            new Mark(0,tiltCam,body),
            new Mark(4,tiltCam,body),
            new Mark(L-2,tiltCam,lid),
            new Mark(L+8,overCam,overFocus),
            new Mark(S-8,overCam,overFocus),
            new Mark(S,closeCam,face),
            new Mark(C-4,closeCam,face),
            new Mark(C+4,lowCam,lowFocus),
            new Mark(P+10,lowCam,lowFocus),
            new Mark(P+26,wideCam,wideFocus),
            new Mark(CrossReverieAttackProfiles.APOCALYPSE_DURATION,wideCam,wideFocus)
        },T);
    }
    public static Shot impact(double age,Point actor,Point target,double radius){
        double r=Math.max(7,Math.min(10,radius)),h=CrossReverieAttackProfiles.APOCALYPSE_HEIGHT;
        Point f=heading(actor,target),s=new Point(-f.z(),0,f.x());
        Point wideFocus=target.plus(0,h*.45,0);
        Point wideCam=target.plus(f.scale(-r*2.4)).plus(s.scale(r*1.6)).plus(0,h*.45,0);
        Point upCam=target.plus(f.scale(-r*.55)).plus(s.scale(1)).plus(0,1.2,0);
        Point upFocus=target.plus(f.scale(-r*.15)).plus(0,h,0);
        Point craterCam=target.plus(f.scale(-r*1.3)).plus(s.scale(r*.5)).plus(0,r*.8,0);
        Point craterFocus=target.plus(0,.8,0);
        return track(new Mark[]{
            new Mark(0,wideCam,wideFocus),
            new Mark(6,wideCam,wideFocus),
            new Mark(14,upCam,upFocus),
            new Mark(38,upCam,upFocus),
            new Mark(50,craterCam,craterFocus),
            new Mark(CrossReverieAttackProfiles.APOCALYPSE_IMPACT,craterCam,craterFocus)
        },age);
    }
    public static String beat(double age,int ticks){
        double T=age*CrossReverieAttackProfiles.APOCALYPSE_DURATION/Math.max(1,ticks);
        if(T<CrossReverieAttackProfiles.APOCALYPSE_LIGHT)return "Thirteen anchors";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_PILLARS)return "The anchors ignite";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_SHOUT)return "Pillars rise";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_CAGE)return "Apocalypse Abyss!";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_PULSE_0-8)return "The cage locks";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_PULSE_1-8)return "Water and ice";
        if(T<CrossReverieAttackProfiles.APOCALYPSE_PULSE_2-8)return "Fire";
        if(T<140)return "Four elements converge";
        return "Detonation";
    }
}
