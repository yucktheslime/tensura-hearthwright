import static dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematicTimeline.*;
public class CinematicTimelineTest {
    public static void main(String[] args){
        int count=0;
        check(clamp(Double.NaN)==0,"NaN clamp");
        check(envelope(Double.POSITIVE_INFINITY,20,5,8)==0,"infinite age safely ended");
        check(envelope(1,0,5,8)==0,"zero duration");
        for(int duration=1;duration<=200;duration++){
            double lastAltitude=Double.POSITIVE_INFINITY,lastRadius=Double.POSITIVE_INFINITY,lastWave=-1;
            for(int t=-2;t<=duration+2;t++){
                double a=t+.25;double e=envelope(a,duration,5,8);check(Double.isFinite(e)&&e>=0&&e<=1,"envelope bounds");
                if(a<0||a>=duration)check(e==0,"expired tail");
                check(progress(a,duration)>=0&&progress(a,duration)<=1,"progress bounds");
                double altitude=novaAltitude(a,duration),radius=sphereRadius(a,duration),wave=novaWave(a,duration,64);
                check(altitude>=.55&&altitude<=18.55&&altitude<=lastAltitude+1e-10,"star descends monotonically");
                check(radius>=.85-1e-10&&radius<=2.3&&radius<=lastRadius+1e-10,"sphere contracts monotonically");
                check(wave>=.6&&wave<=64&&wave>=lastWave-1e-10,"wave expands bounded");
                lastAltitude=altitude;lastRadius=radius;lastWave=wave;
                for(boolean nova:new boolean[]{true,false})for(boolean impact:new boolean[]{true,false}){
                    double d=fovDelta(nova,impact,a,duration,1);check(Double.isFinite(d)&&Math.abs(d)<=4,"bounded FOV");
                    check(fovDelta(nova,impact,a,duration,0)==0,"accessibility off");
                    if(a<0||a>=duration)check(d==0,"FOV resets on end");
                    count+=3;
                }
                count+=6;
            }
        }
        System.out.println("Cinematic timeline OK; "+count+" numeric assertions");
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
}
