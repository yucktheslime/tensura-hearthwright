package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated namespace: run in its own fresh server to preserve native world caps. */
@GameTestHolder("hearthwright_cataclysm_probe")
@PrefixGameTestTemplate(false)
public final class CataclysmBossRoutingProbe {
    @GameTest(template = "floor", timeoutTicks = 900, batch = "crossmod_cataclysm_offer")
    public static void cataclysmNativeDeathOffersAuthoredStory(GameTestHelper h) {
        CrossModBossRoutingProbe.cataclysmNativeDeathOffersAuthoredStory(h);
    }
}
