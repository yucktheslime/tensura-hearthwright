import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.JsonOps;
import java.util.*;

public final class WeaponLegacyPersistenceTest {
    private static int checks;
    private static void ok(boolean b,String message) { checks++; if(!b) throw new AssertionError(message); }
    public static void main(String[] args) {
        for(String major:LegacyWeaponRules.MAJOR_IDS) {
            WeaponLegendComponent before=WeaponLegendComponent.fresh("Owner").recordKill(false,"Owner",false)
                .recordKill(true,"Owner",false).recordKill(false,"Owner",false);
            String name=LegacyWeaponRules.title("Fabled Relic",major,"Wither",false);
            WeaponLegendComponent awakened=before.awaken(name);
            ok(awakened.awakened(),"awake");
            ok(awakened.kills()==3&&awakened.bossKills()==1,"real counters preserved");
            ok(awakened.legendTitle().equals(name)&&awakened.legendId().equals(before.legendId()),"real id/title");
            WeaponLegendComponent admin=before.awaken(LegacyWeaponRules.title("Fabled Relic",major,null,true));
            ok(admin.kills()==before.kills()&&admin.bossKills()==before.bossKills(),"no fake kill by admin");
            ok(!admin.legendTitle().contains("Wither"),"no fake victim by admin");
            ok(WeaponLegendComponent.CODEC.parse(JsonOps.INSTANCE,
                WeaponLegendComponent.CODEC.encodeStart(JsonOps.INSTANCE,awakened).getOrThrow()).getOrThrow().equals(awakened),"legend DFU codec");
            var raw=Unpooled.buffer();
            WeaponLegendComponent.STREAM_CODEC.encode(raw,awakened);
            ok(WeaponLegendComponent.STREAM_CODEC.decode(raw).equals(awakened),"legend packet codec");
            raw.release();

            Map<String,Integer> traits=LegacyWeaponRules.grant(Map.of("dragonbane",3,"bloodrush",4),major);
            WeaponTraitsComponent stack=new WeaponTraitsComponent(traits,1750.5,2000);
            ok(stack.level(major)==1&&stack.level("dragonbane")==3&&stack.magicules()==1750.5,"major and old stats stored");
            var json=WeaponTraitsComponent.CODEC.encodeStart(JsonOps.INSTANCE,stack).getOrThrow();
            ok(WeaponTraitsComponent.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow().equals(stack),"actual traits DFU codec");
            var packet=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
            WeaponTraitsComponent.STREAM_CODEC.encode(packet,stack);
            ok(WeaponTraitsComponent.STREAM_CODEC.decode(packet).equals(stack),"actual traits network codec");
            packet.release();
        }
        System.out.println("PASS: "+checks+" actual compiled legend/trait persistence assertions");
    }
}
