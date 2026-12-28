import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline;
import java.util.HashSet;
import java.util.Set;

/** Pure numerical invariants for the ten continued native pages. */
public final class DiabloPoseTimelineTest {
    static int checks;
    static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    static CrossReveriePoseTimeline.Arm[] joints(CrossReveriePoseTimeline.Pose p){
        return new CrossReveriePoseTimeline.Arm[]{p.dominant(),p.support(),p.torso(),p.head(),p.dominantLeg(),p.supportLeg()};
    }
    static void bounds(CrossReveriePoseTimeline.Frame f){
        check(Double.isFinite(f.weight())&&f.weight()>=0&&f.weight()<=1,"bounded frame weight");
        var a=joints(f.pose());
        for(int i=0;i<a.length;i++){
            double pitch=i<2?180:26, yaw=i<2?90:i<4?22:12, roll=i<2?90:i<4?10:14;
            check(Double.isFinite(a[i].pitch())&&Math.abs(a[i].pitch())<=pitch,"bounded pitch["+i+"]");
            check(Double.isFinite(a[i].yaw())&&Math.abs(a[i].yaw())<=yaw,"bounded yaw["+i+"]");
            check(Double.isFinite(a[i].roll())&&Math.abs(a[i].roll())<=roll,"bounded roll["+i+"]");
        }
        check(f.pose().forRightDominant(false).forRightDominant(false).equals(f.pose()),"whole-body handedness");
    }
    static double delta(CrossReveriePoseTimeline.Pose before,CrossReveriePoseTimeline.Pose after){
        var a=joints(before);var b=joints(after);double max=0;
        for(int i=0;i<a.length;i++){
            max=Math.max(max,Math.abs(a[i].pitch()-b[i].pitch()));
            max=Math.max(max,Math.abs(a[i].yaw()-b[i].yaw()));
            max=Math.max(max,Math.abs(a[i].roll()-b[i].roll()));
        }
        return max;
    }
    static void checkMotion(CrossReveriePoseTimeline.Influence i){
        for(double v:new double[]{i.arms(),i.torso(),i.head(),i.legs()})check(Double.isFinite(v)&&v>=0&&v<=1,"bounded influence");
    }
    public static void main(String[] args){
        String[] pages={"dark_arc_seek","black_hole_arrow","absolute_zero","flare_burst","gravity_abyss",
            "white_nova","shining_lance","darkness_lance","annihilation_sphere","infinity_detonation"};
        int[] durations={12,18,25,25,35,60,30,30,70,90};
        int[] requiredVisualTicks={7,15,12,8,24,60,4,9,24,42};
        Set<CrossReveriePoseTimeline.Pose> ready=new HashSet<>(),strikes=new HashSet<>();
        Set<String> bodySignatures=new HashSet<>();
        for(int i=0;i<pages.length;i++){
            String page=pages[i];int d=durations[i];
            check(CrossReveriePoseTimeline.supports(page),"supports "+page);
            var first=CrossReveriePoseTimeline.charge(page,0,d);
            var held=CrossReveriePoseTimeline.charge(page,d,d);
            check(first.weight()==0&&held.weight()==1,"native charge phase boundaries");
            ready.add(held.pose());
            strikes.add(CrossReveriePoseTimeline.release(page,8,held).pose());
            var p=held.pose();
            bodySignatures.add(p.torso()+":"+p.head()+":"+p.dominantLeg()+":"+p.supportLeg());
            check(delta(first.pose(),p)>30,"substantial authored anticipation "+page);
            check(CrossReveriePoseTimeline.release(page,0,held).equals(held),"release starts continuously");
            check(CrossReveriePoseTimeline.cancel(0,held).equals(held),"cancellation starts continuously");
            check(CrossReveriePoseTimeline.cancel(6,held).weight()==0,"cancellation clears");
            int r=CrossReveriePoseTimeline.releaseLength(page);
            check(r>=requiredVisualTicks[i]&&r<=100,"release covers relevant visual phase "+page);
            check(CrossReveriePoseTimeline.release(page,r,held).weight()==0,"recovery restores native pose");
            var previous=first;
            for(double t=0;t<=d+100;t+=.25){
                var f=CrossReveriePoseTimeline.charge(page,t,d);bounds(f);
                check(delta(previous.pose(),f.pose())<35,"continuous charge trajectory "+page);previous=f;
            }
            previous=held;
            Set<CrossReveriePoseTimeline.Pose> releaseFrames=new HashSet<>();
            for(double t=0;t<=r;t+=.25){
                var f=CrossReveriePoseTimeline.release(page,t,held);bounds(f);releaseFrames.add(f.pose());
                check(delta(previous.pose(),f.pose())<35,"continuous release trajectory "+page);
                check(Math.abs(previous.weight()-f.weight())<.25,"continuous blend");
                previous=f;
            }
            check(releaseFrames.size()>20,"not a static loop/pose "+page);
            for(double t=0;t<=6;t+=.25)bounds(CrossReveriePoseTimeline.cancel(t,held));
        }
        check(ready.size()==10&&strikes.size()==10&&bodySignatures.size()==10,"ten distinct full-body gestures");
        for(double speed=0;speed<=1;speed+=.005){
            var i=CrossReveriePoseTimeline.influence(true,false,false,false,false,speed);checkMotion(i);
            check(CrossReveriePoseTimeline.influence(false,false,false,false,false,speed).legs()==0,"native aerial legs");
            check(CrossReveriePoseTimeline.influence(true,true,false,false,false,speed).legs()==0,"native glide legs");
            check(CrossReveriePoseTimeline.influence(true,false,true,false,false,speed).legs()==0,"native swim legs");
            check(CrossReveriePoseTimeline.influence(true,false,false,true,false,speed).legs()==0,"native seated legs");
            check(CrossReveriePoseTimeline.influence(true,false,false,false,true,speed).legs()<=i.legs(),"native crouch");
        }
        check(CrossReveriePoseTimeline.influence(true,false,false,false,false,0).legs()==1,"stationary brace");
        check(CrossReveriePoseTimeline.influence(true,false,false,false,false,.5).legs()==0,"fast moving native stride");
        check(CrossReveriePoseTimeline.influence(true,false,false,false,false,Double.NaN).legs()==0,"invalid speed conservative");
        check(!CrossReveriePoseTimeline.supports("flight"),"no redundant flight page");
        System.out.println("Diablo v32 pose checks: "+checks);
    }
}
