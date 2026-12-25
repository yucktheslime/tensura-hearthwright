package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthwright_twilight_probe")
@PrefixGameTestTemplate(false)
public final class TwilightBossRoutingProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="hearthwright_twilight_probe_contract")
    public static void actualRegistryPlanarContract(GameTestHelper h){
        MirrorBreachNativeFixture.contract(h,"twilightforest","twilightforest:naga","twilightforest:twilight_forest",31,new String[]{"twilightforest:naga","twilightforest:lich","twilightforest:minoshroom","twilightforest:hydra","twilightforest:knight_phantom","twilightforest:ur_ghast","twilightforest:alpha_yeti","twilightforest:snow_queen"},"bosses_of_mass_destruction","bosses_of_mass_destruction:lich");
    }
    @GameTest(template="floor",timeoutTicks=900,batch="hearthwright_twilight_probe_offer")
    public static void actualNativeDeathOffersAuthoredStory(GameTestHelper h){
        MirrorBreachNativeFixture.offer(h,"twilightforest","twilightforest:naga",3072,1024);
    }
}
