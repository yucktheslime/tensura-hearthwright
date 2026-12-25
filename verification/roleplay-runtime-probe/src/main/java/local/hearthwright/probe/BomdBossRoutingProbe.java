package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthwright_bomd_probe")
@PrefixGameTestTemplate(false)
public final class BomdBossRoutingProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="hearthwright_bomd_probe_contract")
    public static void actualRegistryPlanarContract(GameTestHelper h){
        MirrorBreachNativeFixture.contract(h,"bosses_of_mass_destruction","bosses_of_mass_destruction:lich","minecraft:the_end",41,new String[]{"bosses_of_mass_destruction:lich","bosses_of_mass_destruction:obsidilith","bosses_of_mass_destruction:gauntlet","bosses_of_mass_destruction:void_blossom"},"twilightforest","twilightforest:naga");
    }
    @GameTest(template="floor",timeoutTicks=900,batch="hearthwright_bomd_probe_offer")
    public static void actualNativeDeathOffersAuthoredStory(GameTestHelper h){
        MirrorBreachNativeFixture.offer(h,"bosses_of_mass_destruction","bosses_of_mass_destruction:lich",3072,2048);
    }
}
