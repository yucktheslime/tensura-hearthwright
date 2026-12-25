import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.WorldEventRouting;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.WorldEventRouting.*;
import java.io.*;
import java.util.*;
import java.util.function.Predicate;

public final class WorldEventRoutingTest {
    static int checks;
    static void check(boolean result){if(!result)throw new AssertionError("check "+checks);checks++;}
    static final Predicate<String> PRESENT=x->true, ABSENT=x->false;
    static ParleyFacts calm(boolean bonded){return new ParleyFacts(true,true,false,true,true,true,bonded,OptionalInt.of(0),40);}
    public static void main(String[] args)throws Exception {
        var c=WorldEventRouting.bundled();
        check(c.families().size()==36);check(c.routeCount()==272);
        for(int i=1;i<=36;i++){check(c.families().containsKey(i));check(c.families().get(i).cooldownTicks()>0);}
        check(c.families().get(1).key().equals("goblin_naming_schism"));check(c.families().get(35).key().equals("midnight_wake"));
        check(c.lookup("mowziesmobs:umvuthi",PRESENT).status()==Status.CANDIDATE);
        check(c.lookup("mowziesmobs:umvuthi",ABSENT).status()==Status.DORMANT_MOD_ABSENT);
        check(c.lookup("unknown:made_up",PRESENT).status()==Status.UNMAPPED);
        check(c.lookup("tensura:evil_centipede_body",PRESENT).status()==Status.EXCLUDED);
        check(c.lookup("born_in_chaos_v1:lifestealer_true_form",PRESENT).status()==Status.EXCLUDED);
        check(c.lookup("born_in_chaos_v1:lifestealer",PRESENT).status()==Status.CANDIDATE);
        check(c.lookup("born_in_chaos_v1:seared_spirit_not_despawn",PRESENT).status()==Status.EXCLUDED);
        check(c.lookup("tensura_hearthwright:hollow_dragon_egg",PRESENT).status()==Status.EXCLUDED);
        check(c.lookup("cataclysm:octohost_spawn_egg",PRESENT).status()==Status.EXCLUDED);
        check(c.titleCandidate("cataclysm:the_leviathan",PRESENT));check(!c.titleCandidate("cataclysm:the_baby_leviathan",PRESENT));
        check(c.permitsRestrictedParley("mowziesmobs:umvuthi",PRESENT,calm(false)));
        check(!c.permitsRestrictedParley("mowziesmobs:frostmaw",PRESENT,calm(true)));
        check(!c.permitsRestrictedParley("cataclysm:ignis",PRESENT,calm(true)));
        check(!c.permitsRestrictedParley("tensura:direwolf",PRESENT,calm(false)));
        check(c.permitsRestrictedParley("tensura:direwolf",PRESENT,calm(true)));
        check(!c.permitsRestrictedParley("mowziesmobs:umvuthi",ABSENT,calm(true)));
        check(!c.permitsRestrictedParley("mowziesmobs:umvuthi",PRESENT,new ParleyFacts(true,true,true,true,true,true,true,OptionalInt.of(0),40)));
        check(!c.permitsRestrictedParley("mowziesmobs:umvuthi",PRESENT,new ParleyFacts(true,true,false,true,true,false,true,OptionalInt.of(0),40)));
        check(!c.permitsRestrictedParley("mowziesmobs:umvuthi",PRESENT,new ParleyFacts(true,true,false,true,true,true,true,OptionalInt.empty(),40)));
        check(!c.permitsRestrictedParley("mowziesmobs:umvuthi",PRESENT,new ParleyFacts(true,true,false,true,true,true,true,OptionalInt.of(40),40)));
        var yes=new Evidence(Set.of(34,13),Set.of(34,13),0,0,false);
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,yes).stream().map(Family::number).toList().equals(List.of(34)));
        check(c.candidates("mowziesmobs:umvuthi",ABSENT,yes).isEmpty());
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,new Evidence(Set.of(),Set.of(34),0,0,false)).isEmpty());
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,new Evidence(Set.of(34),Set.of(),0,0,false)).isEmpty());
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,new Evidence(Set.of(34),Set.of(34),6,0,false)).isEmpty());
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,new Evidence(Set.of(34),Set.of(34),0,2,false)).isEmpty());
        check(c.candidates("mowziesmobs:umvuthi",PRESENT,new Evidence(Set.of(34),Set.of(34),0,0,true)).isEmpty());
        check(c.eligibleFamily(13,yes).isPresent());check(c.eligibleFamily(12,yes).isEmpty());
        try{WorldEventRouting.read(new StringReader("bad"),new StringReader(""),new StringReader(""));throw new AssertionError("bad header accepted");}catch(IOException expected){checks++;}
        System.out.println("World event routing checks passed: "+checks);
    }
}
