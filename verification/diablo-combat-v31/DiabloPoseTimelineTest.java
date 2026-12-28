import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline;
import java.util.HashSet;
import java.util.Set;
public final class DiabloPoseTimelineTest {
    public static void main(String[] args){
        String[] pages={"dark_arc_seek","black_hole_arrow","absolute_zero","flare_burst","gravity_abyss","white_nova","shining_lance","darkness_lance","annihilation_sphere","infinity_detonation"};
        int[] durations={12,18,25,25,35,60,30,30,70,90};
        Set<CrossReveriePoseTimeline.Pose> ready=new HashSet<>(), strikes=new HashSet<>();
        int checks=0;
        for(int i=0;i<pages.length;i++){
            String page=pages[i]; int duration=durations[i];
            var first=CrossReveriePoseTimeline.charge(page,0,duration);
            check(first.weight()==0,"initial charge no jump");checks++;
            var held=CrossReveriePoseTimeline.charge(page,duration,duration);
            check(held.weight()==1,"ready full weight");checks++;
            ready.add(held.pose());
            check(CrossReveriePoseTimeline.release(page,0,held).equals(held),"continuous release start");checks++;
            strikes.add(CrossReveriePoseTimeline.release(page,7,held).pose());
            int release=CrossReveriePoseTimeline.releaseLength(page);
            check(CrossReveriePoseTimeline.release(page,release,held).weight()==0,"release restores baseline");checks++;
            check(CrossReveriePoseTimeline.cancel(0,held).equals(held),"continuous cancellation");checks++;
            check(CrossReveriePoseTimeline.cancel(6,held).weight()==0,"cancel restores baseline");checks++;
            check(!CrossReveriePoseTimeline.supports("flight"),"no redundant flight handling");checks++;
            for(double t=0;t<duration+100;t+=.25){
                var c=CrossReveriePoseTimeline.charge(page,t,duration);checkFrame(c);checks++;
            }
            for(double t=0;t<=release;t+=.25){
                var c=CrossReveriePoseTimeline.release(page,t,held);checkFrame(c);checks++;
            }
            for(double t=0;t<=6;t+=.25){
                var c=CrossReveriePoseTimeline.cancel(t,held);checkFrame(c);checks++;
            }
        }
        check(ready.size()==10&&strikes.size()==10,"ten distinct authored gestures");checks++;
        System.out.println("Diablo pose timeline checks: "+checks);
    }
    private static void checkFrame(CrossReveriePoseTimeline.Frame frame){
        check(Double.isFinite(frame.weight())&&frame.weight()>=0&&frame.weight()<=1,"bounded weight");
        for(var arm:new CrossReveriePoseTimeline.Arm[]{frame.pose().dominant(),frame.pose().support()}){
            check(Double.isFinite(arm.pitch())&&Math.abs(arm.pitch())<=180,"finite pitch");
            check(Double.isFinite(arm.yaw())&&Math.abs(arm.yaw())<=90,"finite yaw");
            check(Double.isFinite(arm.roll())&&Math.abs(arm.roll())<=90,"finite roll");
        }
        check(frame.pose().forRightDominant(false).forRightDominant(false).equals(frame.pose()),"hand mirror involution");
    }
    private static void check(boolean isTrue,String msg){if(!isTrue)throw new AssertionError(msg);}
}
