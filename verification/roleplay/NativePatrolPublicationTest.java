import dev.yucktheslime.tensurahearthwright.modules.roleplay.NativePatrolPublication;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.NativePatrolPublication.*;
public final class NativePatrolPublicationTest {
    static int checks;
    static void check(boolean condition){checks++;if(!condition)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        for(var status:new NativePatrolPublication[]{QUEUED,DEDUPLICATED,REJECTED_RECURSION,REJECTED_LOOP,DROPPED_BACKPRESSURE,EXPIRED}){
            check(fromNative(status.name())==status);
            check(status.accepted()==(status==QUEUED||status==DEDUPLICATED));
        }
        check(fromNative(null)==UNKNOWN);
        check(fromNative("NO_VILLAGE")==UNKNOWN);
        check(fromNative("VISIBLE")==UNKNOWN);
        check(!NO_VILLAGE.accepted()&&!UNAVAILABLE.accepted()&&!UNKNOWN.accepted());
        check(QUEUED.message().contains("not confirmed"));
        check(DEDUPLICATED.message().contains("check its opportunity"));
        System.out.println("Native publication result checks passed: "+checks);
    }
}
