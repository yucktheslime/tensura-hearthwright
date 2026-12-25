import dev.yucktheslime.tensurahearthwright.modules.weapons.ElementalEdgeSettlement;
import java.util.Random;

public class ElementalEdgeSettlementTest {
    static int checks;
    static void ok(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        ok(ElementalEdgeSettlement.mayReserve(12,0,10),"positive upgraded damage reserves");
        ok(ElementalEdgeSettlement.mayReserve(12,11,10),"charged hit breaks through absorption");
        ok(!ElementalEdgeSettlement.mayReserve(12,12,10),"fully absorbed no escrow");
        ok(!ElementalEdgeSettlement.mayReserve(10,0,10),"late cap to free proposal no escrow");
        ok(!ElementalEdgeSettlement.mayReserve(4,0,10),"late cap below free proposal stays capped");
        ok(!ElementalEdgeSettlement.mayReserve(0,0,10),"late zero no escrow");
        ok(!ElementalEdgeSettlement.mayReserve(Float.NaN,0,10),"nonfinite no escrow");
        ok(ElementalEdgeSettlement.unpaidDamage(12,10)==10,"insufficient live balance removes provisional bonus");
        ok(ElementalEdgeSettlement.unpaidDamage(4,10)==4,"preserves another mod's cap");
        ok(ElementalEdgeSettlement.unpaidAbsorption(11,10)==10,"absorption recalculates after unpaid bonus removed");
        ok(ElementalEdgeSettlement.canAfford(25,25),"exact balance valid");
        ok(!ElementalEdgeSettlement.canAfford(24.99,25),"insufficient balance");
        ok(!ElementalEdgeSettlement.canAfford(Double.NaN,25),"no invalid balance");
        ok(!ElementalEdgeSettlement.finitePositive(0),"zero Post rolls back");
        ok(!ElementalEdgeSettlement.finitePositive(Float.POSITIVE_INFINITY),"nonfinite Post rolls back");

        var ledger=new ElementalEdgeSettlement.Ledger<Object,Object,Object,Integer>();
        Object outer=new Object(),inner=new Object(),victim=new Object(),source=new Object();
        var first=ledger.begin(outer,victim,source,10);
        ok(first.trySettle(),"first callback accepted");
        first.reserve(50);
        ok(!first.trySettle(),"duplicate callback never reserves twice");
        ok(ledger.begin(outer,victim,source,10)==null,"same Pre container never reapplies");
        var marker=ledger.begin(inner,victim,source,10);
        ok(marker!=null&&!marker.hasPayment(),"nested uncharged marker still distinct");
        ok(ledger.finish(victim,source,11)==null,"wrong original amount not matched");
        ok(ledger.finish(victim,new Object(),10)==null,"wrong source identity not matched");
        ok(ledger.finish(victim,source,10)==marker,"nested identical-source Post pops only its own marker");
        ok(ledger.find(outer)==first&&first.hasPayment(),"outer escrow untouched");
        ok(ledger.finish(victim,source,10)==first,"outer exact Post finishes");
        ok(first.takePayment()==50,"single escrow released for commit or refund");
        ok(first.takePayment()==null&&ledger.finish(victim,source,10)==null,"duplicate Post cannot double spend/refund");
        ok(ledger.isEmpty(),"all references removed");
        var orphan=ledger.begin(new Object(),victim,source,1);orphan.trySettle();orphan.reserve(25);
        var orphan2=ledger.begin(new Object(),victim,source,2);orphan2.trySettle();orphan2.reserve(75);
        var refunds=ledger.abort();
        ok(refunds.size()==2&&refunds.contains(25)&&refunds.contains(75),"incomplete tick refunds exact outstanding escrows");
        ok(ledger.abort().isEmpty(),"rollback is once only");
        var random=new Random(535291);
        for(int i=0;i<100_000;i++){
            float prior=random.nextFloat()*100f,free=random.nextFloat()*100f,absorb=random.nextFloat()*200f;
            float unpaid=ElementalEdgeSettlement.unpaidDamage(prior,free);
            ok(unpaid>=0&&unpaid<=prior&&unpaid<=free,"unpaid never raises cap or free proposal");
            ok(ElementalEdgeSettlement.unpaidAbsorption(absorb,unpaid)<=unpaid,"absorption bounded to revised damage");
            if(ElementalEdgeSettlement.mayReserve(prior,absorb,free))
                ok(prior>free&&prior>absorb,"strictly measurable positive damage");
        }
        System.out.println("PASS: "+checks+" elemental transaction/range/identity checks");
    }
}
