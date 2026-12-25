package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated namespace: run in its own fresh server to preserve native world caps. */
@GameTestHolder("hearthwright_mowzie_probe")
@PrefixGameTestTemplate(false)
public final class MowzieBossRoutingProbe {
    @GameTest(template = "floor", timeoutTicks = 900, batch = "crossmod_mowzie_offer")
    public static void mowzieNativeDeathOffersAuthoredStory(GameTestHelper h) {
        CrossModBossRoutingProbe.mowzieNativeDeathOffersAuthoredStory(h);
    }
}
