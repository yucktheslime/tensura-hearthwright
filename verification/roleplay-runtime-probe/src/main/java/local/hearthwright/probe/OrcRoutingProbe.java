package local.hearthwright.probe;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthwright_orc_probe")
@PrefixGameTestTemplate(false)
public final class OrcRoutingProbe {
    @GameTest(template="floor",timeoutTicks=3200,batch="tensura_orc_offer")
    public static void actualOrcFamilyOfferAndWorldCooldown(GameTestHelper h){
        // Optional alternate positive variant, only in a separate fresh world; both are actual native actors.
        boolean disasterFirst=Boolean.getBoolean("hearthwright.orc_probe.disaster_first");
        String first=disasterFirst?TensuraBossRoutingProbe.DISASTER:TensuraBossRoutingProbe.LORD;
        String second=disasterFirst?TensuraBossRoutingProbe.LORD:TensuraBossRoutingProbe.DISASTER;
        TensuraBossRoutingProbe.run(h,first,second,TensuraBossRoutingProbe.ORC_QUEST,32,86);
    }
}
