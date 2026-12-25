import com.google.gson.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.*;
import java.nio.file.*;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.DialogueTree.*;

public final class DialogueContractTest {
    static int checks;
    static void check(boolean condition){checks++;if(!condition)throw new AssertionError("check "+checks);}
    static void rejects(Runnable r){checks++;try{r.run();throw new AssertionError("expected rejection "+checks);}catch(IllegalArgumentException expected){}}
    static Choice choice(DialogueTree t,String node,String id){return t.nodes().get(node).choices().stream().filter(x->x.id().equals(id)).findFirst().orElseThrow();}
    public static void main(String[] args)throws Exception {
        String json=Files.readString(Path.of(args[0]));
        var t=DialogueTreeParser.parse(JsonParser.parseString(json));
        var q=QuestProgress.offered();
        check(t.id().equals("watch_patrol"));
        check(q.kill(t,"minecraft:zombie").equals(q));
        check(t.entry(q.phase(),null).id().equals("offer"));
        var ask=choice(t,"offer","ask");
        check(q.choose(t,ask).equals(q));
        var accept=choice(t,"offer","accept");
        var active=q.choose(t,accept);
        check(active.phase()==Phase.ACTIVE&&active.kills()==0);
        rejects(()->active.choose(t,accept));
        rejects(()->active.choose(t,choice(t,"ready","complete")));
        check(active.kill(t,"minecraft:skeleton").equals(active));
        var one=active.kill(t,"minecraft:zombie");check(one.kills()==1);
        var two=one.kill(t,"minecraft:zombie");check(two.kills()==2);
        var ready=two.kill(t,"minecraft:zombie");check(ready.phase()==Phase.READY&&ready.kills()==3);
        check(ready.kill(t,"minecraft:zombie").equals(ready));
        var done=ready.choose(t,choice(t,"ready","complete"));
        check(done.phase()==Phase.COMPLETED&&done.terminalNode().equals("completed"));
        rejects(()->done.choose(t,choice(t,"ready","complete")));
        check(t.entry(done.phase(),done.terminalNode()).id().equals("completed"));
        check(done.kill(t,"minecraft:zombie").equals(done));
        check(q.choose(t,choice(t,"offer","decline")).phase()==Phase.DECLINED);
        check(active.choose(t,choice(t,"progress","fail")).phase()==Phase.FAILED);
        UUID npc=UUID.randomUUID();
        var s=DialogueSession.create(npc,t,t.entry(q.phase(),null),q.phase(),100);
        String answer="accept|I'll put three of them down.";
        check(s.validate(npc,s.nonce(),answer,100).orElseThrow().equals(accept));
        check(s.validate(npc,s.nonce(),answer,1301).isEmpty());
        check(s.validate(UUID.randomUUID(),s.nonce(),answer,100).isEmpty());
        check(s.validate(npc,"hw_event_forged",answer,100).isEmpty());
        check(s.validate(npc,s.nonce(),"accept|forged",100).isEmpty());
        check(DialogueSession.displayLabel(s.nonce(),answer).equals("I'll put three of them down."));
        check(DialogueSession.displayLabel("main",answer).equals(answer));
        var s2=DialogueSession.create(npc,t,t.entry(Phase.ACTIVE,null),Phase.ACTIVE,100);
        check(!s.nonce().equals(s2.nonce()));
        check(s2.validate(npc,s.nonce(),answer,101).isEmpty());
        check(s2.options().size()==2);
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"schema\": 1","\"schema\": 2"))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"kind\": \"kill\"","\"kind\": \"command\""))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"count\": 3","\"count\": 0"))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"next\":\"completed\"","\"next\":\"missing\""))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"id\":\"ask\"","\"id\":\"accept\""))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"action\":\"ACCEPT\"","\"action\":\"COMPLETE\""))));
        rejects(()->DialogueTreeParser.parse(JsonParser.parseString(json.replace("\"schema\": 1","\"schema\": 1, \"command\": \"op @a\""))));
        System.out.println("Dialogue contract checks passed: "+checks);
    }
}
