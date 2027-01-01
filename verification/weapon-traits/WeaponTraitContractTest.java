import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.JsonOps;
import java.util.*;

public final class WeaponTraitContractTest {
    static int n;
    static void ok(boolean result,String why){n++;if(!result)throw new AssertionError(why);}
    public static void main(String[] a){
        Set<String> all=new HashSet<>();
        for(int i=0;i<200;i++){
            UUID seed=new UUID(i,i*201L+123);
            Map<String,Integer> traits=Map.of();
            for(int kills=20;kills<=350;kills++){
                Map<String,Integer> prev=traits;
                traits=WeaponTraitRules.advance(traits,seed,kills,20,kills==20,i%3==0,i%4==0,i%2==0?60:0,true);
                ok(traits.size()<=6,"trait limit");
                for(var e:traits.entrySet()){
                    ok(WeaponTraitRules.IDS.contains(e.getKey()),"known trait");
                    ok(e.getValue()>=1&&e.getValue()<=5,"bounded level");
                    ok(e.getValue()>=prev.getOrDefault(e.getKey(),0),"never demote");
                }
                all.addAll(traits.keySet());
                ok(WeaponTraitRules.advance(traits,seed,kills,20,false,false,false,0,false).equals(traits),"toggle");
                for(double hp:new double[]{0,.25,1,Double.NaN}){
                    double free=WeaponTraitRules.damageBonus(traits,true,true,true,hp,false,.65);
                    double paid=WeaponTraitRules.damageBonus(traits,true,true,true,hp,true,.65);
                    ok(free>=0&&paid>=free&&paid<=.65,"damage budget");
                    ok(WeaponTraitRules.damageBonus(traits,true,true,true,hp,true,.35)<=.35,"Apotheosis cap");
                }
            }
        }
        ok(all.size()==8,"all eight traits reachable");
        ok(WeaponTraitRules.chargeAmount(900,1000,500,500)==100,"fill limit");
        ok(WeaponTraitRules.chargeAmount(10,1000,20,500)==20,"native available limit");
        ok(WeaponTraitRules.chargeAmount(10,1000,9999,500)==500,"config transfer limit");
        ok(WeaponTraitRules.chargeAmount(Double.NaN,1000,9999,500)==0,"finite guard");
        ok(WeaponTraitRules.capacity(30)<=100000,"storage limit");
        Map<String,Integer> over=new HashMap<>();
        for(String id:WeaponTraitRules.IDS)over.put(id,999);
        over.put("bad-id",5);
        WeaponTraitsComponent c=new WeaponTraitsComponent(over,Double.POSITIVE_INFINITY,Double.MAX_VALUE);
        ok(c.traits().size()==6,"component limit");
        ok(c.traits().values().stream().allMatch(v->v==5),"component level limit");
        ok(c.magicules()==0&&c.capacity()==WeaponTraitsComponent.MAX_CAPACITY,"component finite cap");
        c=c.store(150);
        var json=WeaponTraitsComponent.CODEC.encodeStart(JsonOps.INSTANCE,c).getOrThrow();
        ok(WeaponTraitsComponent.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow().equals(c),"actual DFU codec round trip");
        var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        WeaponTraitsComponent.STREAM_CODEC.encode(buf,c);
        ok(WeaponTraitsComponent.STREAM_CODEC.decode(buf).equals(c),"actual NeoForge packet codec round trip");
        buf.release();
        System.out.println("PASS: "+n+" checks on real compiled project classes, including codecs.");
    }
}
