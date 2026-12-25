package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.quest.QuestDefinitions;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.quest.QuestsLink;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

/**
 * Opens the native MCA: Quests 2.0.6 wandering_trader_supply circumstance/opportunity
 * using only the verified public QuestsLink and QuestDefinitions APIs already in the repo.
 * Zero guessed reflection packages, zero duplicate reward authority, fail-closed when absent.
 */
public final class WanderingTraderQuestBridge {
    public static final String MCA_QUESTS_MOD_ID = "mcaquests";
    public static final ResourceLocation QUEST_LOC = ResourceLocation.parse(WanderingTraderPolicy.QUEST_ID);

    private WanderingTraderQuestBridge() {}

    public static boolean isReady() {
        return ModList.get().isLoaded(MCA_QUESTS_MOD_ID) && QuestsLink.ready();
    }

    public static boolean isDefinitionResolved(ServerLevel level) {
        if (level == null || !isReady()) {
            return false;
        }
        try {
            return QuestDefinitions.resolve(level.getServer(), QUEST_LOC) != null;
        } catch (RuntimeException ex) {
            TensuraHearthwrightMod.LOGGER.warn(
                    "[WanderingTraderLane] QuestDefinitions.resolve failed for {}: {}",
                    QUEST_LOC, ex.toString()
            );
            return false;
        }
    }

    public static boolean tryOpenOpportunity(ServerLevel level, Entity observedMerchant, WanderingTraderPolicy.SourceKind sourceKind) {
        if (level == null || observedMerchant == null || sourceKind == null || !isReady()) {
            return false;
        }
        try {
            boolean opened = QuestsLink.open(
                    level,
                    observedMerchant.blockPosition(),
                    WanderingTraderPolicy.CIRCUMSTANCE_ID,
                    WanderingTraderPolicy.OFFER_DURATION_TICKS
            );
            if (opened) {
                TensuraHearthwrightMod.LOGGER.info(
                        "[WanderingTraderLane] Opened {} from {} ({})",
                        WanderingTraderPolicy.CIRCUMSTANCE_ID,
                        sourceKind,
                        observedMerchant.getUUID()
                );
            }
            return opened;
        } catch (RuntimeException ex) {
            TensuraHearthwrightMod.LOGGER.warn(
                    "[WanderingTraderLane] QuestsLink.open failed for {}: {}",
                    WanderingTraderPolicy.CIRCUMSTANCE_ID, ex.toString()
            );
            return false;
        }
    }
}
