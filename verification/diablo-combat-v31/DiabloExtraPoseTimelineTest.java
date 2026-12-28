import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline;
import java.util.HashSet;
import java.util.Set;

/** The three appended native pages and exact marker/impact boundaries. */
public final class DiabloExtraPoseTimelineTest {
    static int checks;
    static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    static CrossReveriePoseTimeline.Arm[] joints(CrossReveriePoseTimeline.Pose p){
        return new CrossReveriePoseTimeline.Arm[]{p.dominant(),p.support(),p.torso(),p.head(),p.dominantLeg(),p.supportLeg()};
    }
    static void bounds(CrossReveriePoseTimeline.Frame f){
        check(Double.isFinite(f.weight())&&f.weight()>=0&&f.weight()<=1,"bounded blend");
        var a=joints(f.pose());
        for(int i=0;i<a.length;i++){
            check(Double.isFinite(a[i].pitch())&&Math.abs(a[i].pitch())<=(i<2?180:26),"bounded joint pitch");
            check(Double.isFinite(a[i].yaw())&&Math.abs(a[i].yaw())<=(i<2?90:i<4?22:12),"bounded joint yaw");
            check(Double.isFinite(a[i].roll())&&Math.abs(a[i].roll())<=(i<2?90:i<4?10:14),"bounded joint roll");
        }
        check(f.pose().forRightDominant(false).forRightDominant(false).equals(f.pose()),"left-hand mirror involution");
    }
    static double delta(CrossReveriePoseTimeline.Pose a,CrossReveriePoseTimeline.Pose b){
        var x=joints(a);var y=joints(b);double max=0;
        for(int i=0;i<x.length;i++){
            max=Math.max(max,Math.abs(x[i].pitch()-y[i].pitch()));
            max=Math.max(max,Math.abs(x[i].yaw()-y[i].yaw()));
            max=Math.max(max,Math.abs(x[i].roll()-y[i].roll()));
        }
        return max;
    }
    public static void main(String[] args){
        String[] pages={"dark_press","naraku","apocalypse_abyss"};
        int[] durations={26,42,90}, impact={14,26,44};
        Set<CrossReveriePoseTimeline.Pose> ready=new HashSet<>(), strikes=new HashSet<>();
        for(int i=0;i<pages.length;i++){
            String page=pages[i];int d=durations[i], length=CrossReveriePoseTimeline.releaseLength(page);
            check(CrossReveriePoseTimeline.supports(page),"supported page");
            check(length>impact[i]&&length<=100,"recovery covers actual impact");
            var first=CrossReveriePoseTimeline.charge(page,0,d);var held=CrossReveriePoseTimeline.charge(page,d,d);
            check(first.weight()==0&&held.weight()==1,"exact server charge duration");
            check(CrossReveriePoseTimeline.release(page,0,held).equals(held),"continuous release");
            check(CrossReveriePoseTimeline.cancel(0,held).equals(held),"continuous cancel");
            check(CrossReveriePoseTimeline.cancel(6,held).weight()==0,"cancel returns native pose");
            check(CrossReveriePoseTimeline.release(page,length,held).weight()==0,"full recovery");
            check(delta(first.pose(),held.pose())>30,"substantial anticipation");
            ready.add(held.pose());strikes.add(CrossReveriePoseTimeline.release(page,impact[i],held).pose());
            var previous=first;
            for(double t=0;t<=d+100;t+=.25){var f=CrossReveriePoseTimeline.charge(page,t,d);bounds(f);check(delta(previous.pose(),f.pose())<35,"continuous charge");previous=f;}
            previous=held;
            for(double t=0;t<=length;t+=.25){var f=CrossReveriePoseTimeline.release(page,t,held);bounds(f);check(delta(previous.pose(),f.pose())<35,"continuous release");previous=f;}
            for(double t=0;t<=6;t+=.25)bounds(CrossReveriePoseTimeline.cancel(t,held));
        }
        check(ready.size()==3&&strikes.size()==3,"distinct new spell silhouettes");
        var abyss=CrossReveriePoseTimeline.charge("apocalypse_abyss",90,90);
        Set<CrossReveriePoseTimeline.Pose> markers=new HashSet<>();
        for(int t:new int[]{8,16,24,32,40,44,52}){
            var f=CrossReveriePoseTimeline.release("apocalypse_abyss",t,abyss);
            markers.add(f.pose());check(f.weight()==1,"marker/impact at full weight");
            var before=CrossReveriePoseTimeline.release("apocalypse_abyss",t-.0001,abyss);
            var after=CrossReveriePoseTimeline.release("apocalypse_abyss",t+.0001,abyss);
            check(delta(before.pose(),after.pose())<.01,"continuous exact server marker/impact boundary");
        }
        check(markers.size()==7,"four separate cardinal calls, seal, recoil and settle");
        var infinity=CrossReveriePoseTimeline.charge("infinity_detonation",90,90);
        Set<CrossReveriePoseTimeline.Pose> pulses=new HashSet<>();
        for(int t:new int[]{19,27,35,42}){
            var f=CrossReveriePoseTimeline.release("infinity_detonation",t,infinity);
            pulses.add(f.pose());check(f.weight()==1,"full native pulse silhouette");
        }
        check(pulses.size()==4,"Infinity native pulse-specific movement");
        System.out.println("Diablo v32 extra pose checks: "+checks);
    }
}
