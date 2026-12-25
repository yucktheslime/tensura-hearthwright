package local.hearthwright.probe;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthwright_charybdis_probe")
@PrefixGameTestTemplate(false)
public final class CharybdisRoutingProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="tensura_boss_contract")
    public static void actualNativeContract(GameTestHelper h){TensuraBossRoutingProbe.contract(h);}
    @GameTest(template="floor",timeoutTicks=2800,batch="tensura_charybdis_offer")
    public static void charybdisDeathOffersAuthoredStory(GameTestHelper h){
        TensuraBossRoutingProbe.run(h,TensuraBossRoutingProbe.CHARYBDIS,null,TensuraBossRoutingProbe.CHARYBDIS_QUEST,30,72);
    }
}
