import dev.yucktheslime.tensurahearthwright.modules.weapons.ElementalEdgeSettlement;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Uses the exact compiled NeoForge DamageContainer/Pre/Post APIs, not a fake API or runtime game claim. */
public class ElementalEdgeNeoForgeReductionTest {
    static int checks;
    static void ok(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    static void test(float late,float absorption,int liveBalance,boolean lateAbsorb,int expectedBalance,float expectedDamage){
        DamageContainer c=new DamageContainer(null,10f);
        LivingDamageEvent.Pre pre=new LivingDamageEvent.Pre(null,c);
        pre.setNewDamage(12);
        int[] balance={liveBalance};int[] escrow={0};
        c.addModifier(DamageContainer.Reduction.ABSORPTION,(context,reduction)->{
            if(ElementalEdgeSettlement.mayReserve(context.getNewDamage(),reduction,10)
                    &&ElementalEdgeSettlement.canAfford(balance[0],25)){
                balance[0]-=25;escrow[0]=25;return reduction;
            }
            float unpaid=ElementalEdgeSettlement.unpaidDamage(context.getNewDamage(),10);
            context.setNewDamage(unpaid);
            return ElementalEdgeSettlement.unpaidAbsorption(reduction,unpaid);
        });
        // Registered after the production callback, mimics a foreign later absorption reducer.
        if(lateAbsorb)c.addModifier(DamageContainer.Reduction.ABSORPTION,(context,reduction)->context.getNewDamage());
        // Exact 21.1.211 LivingEntity patch: other Pre listeners finish, then setReduction(ABSORPTION,...).
        pre.setNewDamage(late);
        c.setReduction(DamageContainer.Reduction.ABSORPTION,Math.min(absorption,c.getNewDamage()));
        LivingDamageEvent.Post post=new LivingDamageEvent.Post(null,c);
        if(!ElementalEdgeSettlement.finitePositive(post.getNewDamage()))balance[0]+=escrow[0];
        escrow[0]=0;
        ok(balance[0]==expectedBalance,"expected live pool settlement, actual "+balance[0]);
        ok(post.getNewDamage()==expectedDamage,"expected actual reduction, actual "+post.getNewDamage());
    }
    public static void main(String[] args){
        test(12,0,100,false,75,12);
        test(12,11,100,false,75,1);
        test(12,20,100,false,100,0);
        test(10,0,100,false,100,10);
        test(5,0,100,false,100,5);
        test(0,0,100,false,100,0);
        test(12,0,0,false,0,10);
        test(12,11,0,false,0,0);
        test(12,0,100,true,100,0); // later absorption modifier temporarily escrowed then Post rolls back
        System.out.println("PASS: "+checks+" actual NeoForge DamageContainer/Pre/Post reduction assertions");
    }
}
