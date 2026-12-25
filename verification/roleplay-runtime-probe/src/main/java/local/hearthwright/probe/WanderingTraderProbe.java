package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderCompatProbe;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderData;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderQuestBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class WanderingTraderProbe {
    @GameTest(template = "floor", timeoutTicks = 120, batch = "wandering_trader_probe")
    public static void wanderingTraderClassifierAndFailClosedCompat(GameTestHelper h) {
        var level = h.getLevel();
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        h.assertTrue(trader != null, "Vanilla WanderingTrader entity missing");
        try {
            BlockPos pos = h.absolutePos(new BlockPos(4, 1, 4));
            trader.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            h.assertTrue(level.addFreshEntity(trader), "WanderingTrader could not enter world");

            h.assertTrue(WanderingTraderTrigger.isEligibleMerchant(trader), "Live WanderingTrader not recognized");
            h.assertTrue(
                    WanderingTraderTrigger.classify(trader) == WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER,
                    "Unexpected SourceKind for WanderingTrader"
            );
            h.assertTrue(
                    !WanderingTraderCompatProbe.isVerifiedApiBound(),
                    "Unverified optional compat JAR must remain fail-closed"
            );

            WanderingTraderData data = WanderingTraderData.get(level);
            long now = level.getGameTime();
            String vKey = WanderingTraderPolicy.villageKey(
                    level.dimension().location().toString(),
                    pos.getX() >> 4,
                    pos.getZ() >> 4
            );
            data.recordTriggered(trader.getUUID(), vKey, WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER, now);
            h.assertTrue(data.hasSeen(trader.getUUID()), "Ledger did not record merchant UUID");
            h.assertTrue(data.hasActiveOffer(vKey, now + 1), "Ledger did not activate offer window");

            if (WanderingTraderQuestBridge.isReady()) {
                h.assertTrue(
                        WanderingTraderQuestBridge.isDefinitionResolved(level),
                        "Native MCA: Quests definition did not resolve for " + WanderingTraderPolicy.QUEST_ID
                );
            }
            h.succeed();
        } finally {
            trader.discard();
        }
    }
}
