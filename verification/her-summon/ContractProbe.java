import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;
public class ContractProbe {
    static int checks;static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        UUID woman=UUID.randomUUID(),other=UUID.randomUUID(),actor=UUID.randomUUID(),otherActor=UUID.randomUUID();
        Random rng=new Random(991);
        for(int i=0;i<5000;i++){
            State s=State.empty();ok(start(s,woman,actor,false)==s);
            s=start(s,woman,actor,true);ok(s.phase()==Phase.PREPARING_FIRST);
            ok(start(s,other,otherActor,true)==s);ok(commit(s,other,actor,rng)==s);ok(abort(s,woman,actor).equals(State.empty()));
            s=commit(s,woman,actor,rng);ok(s.phase()==Phase.MANIFESTED&&s.generation()==1&&s.tier()==1&&s.supplies().equals(List.of(EarthItem.SPRAY)));
            ok(commit(s,woman,actor,rng)==s&&start(s,woman,otherActor,true)==s&&dismiss(s,other,actor)==s);
            for(int stage=1;stage<=ORDER.size();stage++){
                EarthItem item=ORDER.get(stage-1);ok(s.tier()==stage&&s.supplies().equals(List.of(item))&&s.uses()==durability(item));
                ok(!s.randomReturnEligible()&&!randomReturn(s,rng));ok(spend(s,otherActor,item)==s);
                s=spend(s,actor,item);int remaining=s.uses();
                var old=s;s=dismiss(s,woman,actor);ok(s.phase()==Phase.DISMISSED&&s.uses()==remaining);
                ok(start(s,other,actor,true)==s&&start(s,woman,otherActor,true)==s);
                s=start(s,woman,actor,true);ok(abort(s,woman,actor).phase()==Phase.DISMISSED);
                s=commit(s,woman,actor,rng);ok(s.uses()==remaining&&s.tier()==stage&&s.generation()==old.generation()+1&&s.actor().equals(actor));
                while(s.uses()>0){int n=s.uses();s=spend(s,actor,item);ok(s.uses()==n-1);}
                ok(s.supplies().isEmpty()&&s.randomReturnEligible());
                if(stage<ORDER.size()){s=commit(start(dismiss(s,woman,actor),woman,actor,true),woman,actor,rng);}
            }
            ok(s.tier()==ORDER.size()&&!s.mastered()&&stay(s,woman)==s);
            ok(grantLegendary(s,otherActor)==s);s=grantLegendary(s,actor);
            ok(s.mastered()&&s.supplies().equals(ORDER)&&!s.randomReturnEligible()&&!randomReturn(s,rng));
            for(EarthItem item:ORDER)ok(spend(s,actor,item)==s);
            ok(stay(s,other)==s);s=stay(s,woman);ok(s.permanent()&&stay(s,woman)==s);
        }
        ok(start(State.locked(woman,actor),woman,actor,true).phase()==Phase.LOCKED);
        ok(baseEp(1)==500000&&baseEp(MAX_TIER)==5000000);
        State legacy=restore(2,Phase.MANIFESTED,woman,actor,18,ORDER.subList(0,6),7,0,true,true);
        ok(legacy.mastered()&&legacy.permanent()&&legacy.generation()==18&&legacy.owner().equals(woman)&&legacy.actor().equals(actor)&&legacy.supplies().equals(ORDER));
        State previous=restore(2,Phase.MANIFESTED,woman,actor,4,List.of(EarthItem.PHARMACY_KIT),6,2,false,false);
        ok(previous.tier()==6&&previous.uses()==2&&previous.supplies().equals(List.of(EarthItem.PHARMACY_KIT)));
        ok(commit(start(dismiss(restore(2,Phase.MANIFESTED,woman,actor,6,List.of(),6,0,true,false),woman,actor),woman,actor,true),woman,actor,rng).supplies().equals(List.of(EarthItem.MOSQUITO_COIL)));
        for(int i=2;i<=MAX_TIER;i++)ok(baseEp(i)>baseEp(i-1));
        ok(resistance(1000,500000)<.04&&resistance(500000,500000)==1&&resistance(1200000,500000)==1);
        ok(resistance(Double.NaN,500000)==1);
        System.out.println("PASS Her Summon contract "+checks+" checks");
    }
}
