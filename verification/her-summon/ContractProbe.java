import java.util.*;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;
public class ContractProbe {
    static int checks;static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        UUID woman=UUID.randomUUID(),other=UUID.randomUUID(),actor=UUID.randomUUID(),otherActor=UUID.randomUUID();
        Random rng=new Random(991);
        for(int i=0;i<10000;i++){
            State s=State.empty();
            ok(start(s,woman,actor,false)==s);
            s=start(s,woman,actor,true);ok(s.phase()==Phase.PREPARING_FIRST);
            ok(start(s,other,otherActor,true)==s);ok(commit(s,other,actor,rng)==s);
            ok(abort(s,woman,actor).equals(State.empty()));
            s=commit(s,woman,actor,rng);ok(s.phase()==Phase.MANIFESTED&&s.generation()==1);
            ok(s.supplies().size()>=3&&s.supplies().size()<=5);ok(commit(s,woman,actor,rng)==s);
            ok(start(s,woman,otherActor,true)==s&&dismiss(s,other,actor)==s);
            while(!s.supplies().isEmpty()){
                EarthItem item=s.supplies().getFirst();int n=s.supplies().size();
                ok(spend(s,otherActor,item)==s);s=spend(s,actor,item);ok(s.supplies().size()==n-1);
            }
            State exhausted=s;ok(spend(exhausted,actor,EarthItem.LIGHTER)==exhausted);
            s=dismiss(s,woman,actor);ok(s.phase()==Phase.DISMISSED&&s.supplies().isEmpty());
            ok(start(s,other,actor,true)==s);ok(start(s,woman,otherActor,true)==s);
            s=start(s,woman,actor,true);ok(s.phase()==Phase.PREPARING_RETURN&&s.supplies().isEmpty());
            ok(abort(s,woman,actor).phase()==Phase.DISMISSED);
            s=commit(s,woman,actor,rng);ok(s.generation()==2&&s.actor().equals(actor)&&s.owner().equals(woman)&&!s.supplies().isEmpty());
        }
        State lock=State.locked(woman,actor);ok(start(lock,woman,actor,true)==lock);
        System.out.println("PASS Her Summon contract "+checks+" checks");
    }
}
