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
        check(abyssMarkerVisibility(7.99,44,0)==0,"first marker waits until tick 8");
        check(abyssMarkerVisibility(8.5,44,0)>0 && abyssMarkerVisibility(8.5,44,1)==0,"marker 1 only");
        check(abyssMarkerVisibility(16.5,44,1)>0 && abyssMarkerVisibility(16.5,44,2)==0,"marker 2 only");
        check(abyssMarkerVisibility(24.5,44,2)>0 && abyssMarkerVisibility(24.5,44,3)==0,"marker 3 only");
        check(abyssMarkerVisibility(32.5,44,3)>0,"marker 4 starts at tick 32");
        check(abyssMarkerRadius(32,44)==7 && abyssMarkerRadius(43,44)<1 && abyssMarkerRadius(44,44)>.39,"hold and near-center collapse");
        for(int duration=1;duration<=200;duration++){
            double lastRadius=Double.POSITIVE_INFINITY,lastImpact=Double.POSITIVE_INFINITY;
            for(int t=-2;t<=duration+2;t++){
                double a=t+.25, r=abyssMarkerRadius(a,duration), impact=abyssImpactRadius(a,duration);
                check(r>=.399 && r<=7 && r<=lastRadius+1e-10,"marker radius monotonic and bounded");
                check(impact>=.549 && impact<=4 && impact<=lastImpact+1e-10,"impact contracts");
                lastRadius=r;lastImpact=impact;
                double earlier=1;
                for(int marker=0;marker<4;marker++){
                    double alpha=abyssMarkerVisibility(a,duration,marker);
                    check(alpha>=0 && alpha<=earlier+1e-10,"marker order and fade");
                    if(a<0||a>=duration)check(alpha==0,"expired marker alpha zero");
                    earlier=alpha;count+=2;
                }
                for(boolean hit:new boolean[]{true,false}){
                    check(Math.abs(abyssFovDelta(hit,a,duration,1))<=3,"abyss FOV bounds");
                    check(abyssFovDelta(hit,a,duration,0)==0,"abyss accessibility off");
                    if(a<0||a>=duration)check(abyssFovDelta(hit,a,duration,1)==0,"abyss FOV reset");
                    count+=3;
                }
                count+=2;
            }
        }
        System.out.println("Cinematic timeline OK; "+count+" numeric assertions");
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
}
