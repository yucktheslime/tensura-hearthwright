import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitRules;
import java.util.*;

public final class LegacyWeaponRulesTest {
    private static int n;
    static void ok(boolean value,String label) { n++; if(!value) throw new AssertionError(label); }

    public static void main(String[] args) {
        Random rng=new Random(231800L);
        Map<String,Integer> rolls=new HashMap<>();
        for(int i=0;i<100_000;i++){
            UUID id=new UUID(rng.nextLong(),rng.nextLong());
            String power=LegacyWeaponRules.select(id,"minecraft:zombie","");
            ok(LegacyWeaponRules.isMajor(power),"known major");
            ok(power.equals(LegacyWeaponRules.select(id,"minecraft:zombie","")),"stable identity");
            rolls.merge(power,1,Integer::sum);
            ok(LegacyWeaponRules.select(id,"minecraft:wither","").equals(power),"wither cannot force roll");
            ok(LegacyWeaponRules.select(id,"minecraft:ender_dragon","storm").equals(power),"dragon type/variant cannot force roll");
            ok(LegacyWeaponRules.ORIGINAL_IDS.contains(LegacyWeaponRules.select(id,false)),"expansion off keeps original pool");
            Map<String,Integer> traits=LegacyWeaponRules.grant(Map.of("bloodrush",3),power);
            ok(traits.get(power)==1&&traits.get("bloodrush")==3,"grant preserves old");
            ok(LegacyWeaponRules.grant(traits,"true_edge").equals(traits),"one immutable major");
            String title=LegacyWeaponRules.title("Neutral",power,"Zombie",false);
            ok(title.contains("Zombie Legacy")&&title.startsWith(LegacyWeaponRules.displayName(power)),"natural victim");
            ok(!LegacyWeaponRules.title("Neutral",power,"Wither",true).contains("Wither"),"admin has no invented victim");
            Map<String,Integer> next=WeaponTraitRules.advance(traits,id,50,50,true,false,false,0,true);
            ok(next.get(power)==1&&next.get("bloodrush")>=3&&next.size()<=6,"ordinary progression keeps major");
        }
        ok(rolls.size()==LegacyWeaponRules.MAJOR_IDS.size(),"all declared powers reachable");
        ok(rolls.get("genocide")>=400&&rolls.get("genocide")<rolls.get("life_reaver"),"rare weighted genocide");
        ok(rolls.get("true_edge")>=1000&&rolls.get("true_edge")<rolls.get("skyfall"),"rare weighted true edge");
        ok(LegacyWeaponRules.grant(Map.of("bloodrush",1,"soul_drinker",1,"kingslayer",1,"oathbound",2,
            "elemental_edge",1,"guard_breaker",2),"genocide").size()==6,"do not evict old slots");
        ok(!LegacyWeaponRules.isMajor(null),"null safe");
        ok(LegacyWeaponRules.exactMatch("minecraft:zombie","","minecraft:zombie",""),"same mob");
        ok(!LegacyWeaponRules.exactMatch("minecraft:zombie","","minecraft:husk",""),"different entity type");
        ok(LegacyWeaponRules.exactMatch("tensura_hearthwright:true_dragon","storm","tensura_hearthwright:true_dragon","storm"),"same true dragon");
        ok(!LegacyWeaponRules.exactMatch("tensura_hearthwright:true_dragon","storm","tensura_hearthwright:true_dragon","frost"),"different dragon variant");
        ok(!LegacyWeaponRules.exactMatch("iceandfire:fire_dragon","wyvern","iceandfire:fire_dragon","ascended"),"IAF ascension tier");
        ok(LegacyWeaponRules.inRange(1024,32),"boundary included");
        ok(!LegacyWeaponRules.inRange(1024.1,32),"outside sphere excluded");
        ok(!LegacyWeaponRules.inRange(Double.NaN,32),"invalid distance excluded");
        ok(!LegacyWeaponRules.inRange(1,Double.POSITIVE_INFINITY),"invalid radius excluded");
        for(String major:LegacyWeaponRules.MAJOR_IDS)
            ok(!LegacyWeaponRules.description(major).isBlank(),"all powers explained");
        System.out.println("PASS: "+n+" pure source assertions; "+rolls);
    }
}
