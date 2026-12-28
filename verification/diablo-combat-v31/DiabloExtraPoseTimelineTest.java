import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline;
import java.util.HashSet;
import java.util.Set;
public final class DiabloExtraPoseTimelineTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static void bounded(CrossReveriePoseTimeline.Frame f){
        check(Double.isFinite(f.weight())&&f.weight()>=0&&f.weight()<=1,"bounded blend");
        for (var a:new CrossReveriePoseTimeline.Arm[]{f.pose().dominant(),f.pose().support()}){
            check(Double.isFinite(a.pitch())&&Math.abs(a.pitch())<=180,"pitch");
            check(Double.isFinite(a.yaw())&&Math.abs(a.yaw())<=90,"yaw");
            check(Double.isFinite(a.roll())&&Math.abs(a.roll())<=90,"roll");
        }
        check(f.pose().forRightDominant(false).forRightDominant(false).equals(f.pose()),"left-hand mirroring");
    }
    public static void main(String[] args){
        String[] pages={"dark_press","naraku","apocalypse_abyss"};
        int[] supportedChargeTicks={5,12,18,24,26,30,36,42,50,60,70,90,120};
        Set<CrossReveriePoseTimeline.Pose> charges=new HashSet<>(), releases=new HashSet<>();
        for(String page:pages){
            check(CrossReveriePoseTimeline.supports(page),"page supported");
            int length=CrossReveriePoseTimeline.releaseLength(page);
            check(length>=15&&length<=60,"bounded release length");
            for(int chargeTicks:supportedChargeTicks){
                var first=CrossReveriePoseTimeline.charge(page,0,chargeTicks);
                check(first.weight()==0,"initial charge zero");
                var held=CrossReveriePoseTimeline.charge(page,chargeTicks,chargeTicks);
                check(held.weight()==1,"ready full at server charge duration");
                check(CrossReveriePoseTimeline.release(page,0,held).equals(held),"release starts continuously");
                check(CrossReveriePoseTimeline.cancel(0,held).equals(held),"cancel starts continuously");
                check(CrossReveriePoseTimeline.cancel(6,held).weight()==0,"cancel clears");
                check(CrossReveriePoseTimeline.release(page,length,held).weight()==0,"release clears");
                for(double t=0;t<=chargeTicks+100;t+=.25)bounded(CrossReveriePoseTimeline.charge(page,t,chargeTicks));
                for(double t=0;t<=length;t+=.25)bounded(CrossReveriePoseTimeline.release(page,t,held));
                for(double t=0;t<=6;t+=.25)bounded(CrossReveriePoseTimeline.cancel(t,held));
            }
            // Distinct voices, at one common elapsed charge time independent of spell timing.
            var fullyCharged=CrossReveriePoseTimeline.charge(page,60,60);
            charges.add(fullyCharged.pose());
            releases.add(CrossReveriePoseTimeline.release(page,5,fullyCharged).pose());
        }
        check(charges.size()==3&&releases.size()==3,"three clearly distinct spells");
        // Verify exactly the server agent's published charge/descent durations.
        int[] declaredCharges={26,42,90}, declaredDescents={14,26,44}; 
        for(int i=0;i<pages.length;i++){
            var ready=CrossReveriePoseTimeline.charge(pages[i],declaredCharges[i],declaredCharges[i]);
            check(ready.weight()==1,"full weight at exact native charge duration");
            check(CrossReveriePoseTimeline.releaseLength(pages[i])>=declaredDescents[i]-1,"gesture survives until native impact");
        }
        var abyss=CrossReveriePoseTimeline.charge("apocalypse_abyss",90,90);
        var markerOne=CrossReveriePoseTimeline.release("apocalypse_abyss",8,abyss);
        var markerTwo=CrossReveriePoseTimeline.release("apocalypse_abyss",16,abyss);
        var markerThree=CrossReveriePoseTimeline.release("apocalypse_abyss",24,abyss);
        var markerFour=CrossReveriePoseTimeline.release("apocalypse_abyss",32,abyss);
        var closing=CrossReveriePoseTimeline.release("apocalypse_abyss",40,abyss);
        check(Set.of(markerOne.pose(),markerTwo.pose(),markerThree.pose(),markerFour.pose(),closing.pose()).size()==5,"four distinct marker/closing silhouettes");
        check(markerOne.weight()==1&&markerTwo.weight()==1&&markerThree.weight()==1&&markerFour.weight()==1&&closing.weight()==1,"marker gestures carry full weight");
        // The authored hold transitions and return are continuous at each phase boundary.
        for(double boundary:new double[]{8,16,24,32,40,44,56}){
            var left=CrossReveriePoseTimeline.release("apocalypse_abyss",boundary-.0001,abyss);
            var right=CrossReveriePoseTimeline.release("apocalypse_abyss",boundary+.0001,abyss);
            check(Math.abs(left.weight()-right.weight())<.001,"continuous weight boundary");
            check(Math.abs(left.pose().dominant().pitch()-right.pose().dominant().pitch())<.01,"continuous dominant pitch");
            check(Math.abs(left.pose().support().pitch()-right.pose().support().pitch())<.01,"continuous support pitch");
        }
        System.out.println("Diablo extra pose checks: "+checks);
    }
}
