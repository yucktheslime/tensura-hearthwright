import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import java.util.*;
public final class LegendTierRulesTest {
    static long n;
    static void ok(boolean b,String label){n++;if(!b)throw new AssertionError(label);}
    public static void main(String[] args){
        Random random=new Random(44);
        ok(LegacyWeaponRules.MAJOR_IDS.size()==44,"44 actual defined major IDs");
        ok(LegacyWeaponRules.earnedMajorSlots(249,100,250,3,1000,10)==1,"mythic kill gate");
        ok(LegacyWeaponRules.earnedMajorSlots(250,2,250,3,1000,10)==1,"mythic boss gate");
        ok(LegacyWeaponRules.earnedMajorSlots(250,3,250,3,1000,10)==2,"mythic both");
        ok(LegacyWeaponRules.earnedMajorSlots(1000,9,250,3,1000,10)==2,"god boss gate");
        ok(LegacyWeaponRules.earnedMajorSlots(1000,10,250,3,1000,10)==3,"god both");
        for(int i=0;i<10000;i++){
            UUID id=new UUID(random.nextLong(),random.nextLong());
            Map<String,Integer> traits=Map.of("bloodrush",2,"oathbound",3,"last_stand",1);
            for(int slot=1;slot<=3;slot++){
                String power=LegacyWeaponRules.selectNext(id,slot,traits,true);
                ok(LegacyWeaponRules.canGrant(traits,power),"new compatible major");
                ok(power.equals(LegacyWeaponRules.selectNext(id,slot,traits,true)),"stable slot");
                var next=LegacyWeaponRules.grantAdditional(traits,power);
                ok(next.size()==traits.size()+1&&next.entrySet().containsAll(traits.entrySet()),"no deletion/reroll");
                ok(LegacyWeaponRules.majorCount(next)==slot,"actual slot count");
                traits=next;
            }
            ok(traits.size()==6&&LegacyWeaponRules.tier(traits).equals("God-Grade"),"6 total, 3 major max");
            ok(LegacyWeaponRules.selectNext(id,4,traits,true).isEmpty(),"no fourth major");
            ok(LegacyWeaponRules.grantAdditional(traits,"genocide").equals(traits),"full unchanged");
            Map<String,Integer> progression=LegacyWeaponRules.grant(Map.of(),"genocide");
            for(int kills=50;kills<1000;kills++)progression=WeaponTraitRules.advanceReserved(progression,id,kills,50,false,false,false,0,true,3);
            ok(progression.size()<=4&&LegacyWeaponRules.majorCount(progression)==1,"reserve slots through minor progression");
        }
        ok(!LegacyWeaponRules.canGrant(Map.of("genocide",1),"death_sentence"),"execution incompatible");
        ok(!LegacyWeaponRules.canGrant(Map.of("genocide",1),"final_judgment"),"execution family");
        ok(!LegacyWeaponRules.canGrant(Map.of("death_ward",1),"second_dawn"),"single revival family");
        ok(!LegacyWeaponRules.canGrant(Map.of("true_edge",1),"aegis_shatter"),"severing family");
        System.out.println("PASS: "+n+" tier slot, exclusion, deterministic progression assertions");
    }
}
