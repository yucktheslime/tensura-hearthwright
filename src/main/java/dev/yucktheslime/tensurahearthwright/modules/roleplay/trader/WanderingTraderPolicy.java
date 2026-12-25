package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import java.util.Objects;
import java.util.UUID;

/**
 * Pure policy rules for the wandering trader / road merchant encounter quest lane.
 * Kept free of Minecraft/NeoForge classes so it can be unit-tested standalone.
 */
public final class WanderingTraderPolicy {
    public static final String LANE_ID = "tensura_hearthwright:wandering_trader_supply";
    public static final String QUEST_ID = LANE_ID;
    public static final String CIRCUMSTANCE_ID = LANE_ID;
    public static final String ARCHETYPE_ID = LANE_ID;

    public static final long TICK_INTERVAL = 200L;
    public static final long VILLAGE_COOLDOWN_TICKS = 24_000L;
    public static final long OFFER_DURATION_TICKS = 48_000L;
    public static final long RETENTION_TICKS = 168_000L;
    public static final int MAX_OBSERVATIONS_PER_PASS = 8;
    public static final int MAX_LEDGER_ENTRIES = 256;
    public static final double PLAYER_SCAN_RADIUS = 48.0;
    public static final double SETTLEMENT_PROXIMITY_SQ = 32.0 * 32.0;

    private WanderingTraderPolicy() {}

    /**
     * Source classification for an observed merchant encounter.
     */
    public enum SourceKind {
        VANILLA_WANDERING_TRADER,
        NATIVE_ROAD_ADVENTURER,
        OPTIONAL_COMPAT_TRADER
    }

    /**
     * Immutable evaluation decision produced by {@link #evaluate}.
     */
    public record Decision(boolean allow, String reason) {
        public static Decision ok() {
            return new Decision(true, "eligible");
        }
        public static Decision deny(String reason) {
            return new Decision(false, Objects.requireNonNull(reason, "reason"));
        }
    }

    public static boolean isValidTick(long gameTime) {
        return gameTime >= 0L && (gameTime % TICK_INTERVAL == 0L);
    }

    public static Decision evaluate(
            boolean mcaQuestsReady,
            boolean alreadySeenEntity,
            long nowTick,
            long lastVillageTriggerTick,
            boolean hasActiveOffer,
            boolean aliveAndLoaded,
            boolean nearSettlementOrPlayer,
            int currentLedgerSize,
            SourceKind sourceKind
    ) {
        if (!mcaQuestsReady) {
            return Decision.deny("mcaquests_unavailable");
        }
        if (!aliveAndLoaded) {
            return Decision.deny("entity_not_alive_or_unloaded");
        }
        if (!nearSettlementOrPlayer) {
            return Decision.deny("not_near_settlement_or_player");
        }
        if (sourceKind == null) {
            return Decision.deny("missing_source_kind");
        }
        if (alreadySeenEntity) {
            return Decision.deny("entity_already_recorded");
        }
        if (hasActiveOffer) {
            return Decision.deny("village_offer_active");
        }
        if (lastVillageTriggerTick >= 0L && (nowTick - lastVillageTriggerTick) < VILLAGE_COOLDOWN_TICKS) {
            return Decision.deny("village_cooldown_active");
        }
        if (currentLedgerSize >= MAX_LEDGER_ENTRIES) {
            return Decision.deny("ledger_capacity_reached");
        }
        return Decision.ok();
    }

    public static boolean isExpired(long recordedTick, long nowTick) {
        return nowTick < recordedTick || (nowTick - recordedTick) >= RETENTION_TICKS;
    }

    public static boolean isOfferActive(long offerExpiresTick, long nowTick) {
        return offerExpiresTick > nowTick;
    }

    public static String villageKey(String dimensionId, int chunkX, int chunkZ) {
        String dim = (dimensionId == null || dimensionId.isBlank()) ? "minecraft:overworld" : dimensionId;
        int cellX = Math.floorDiv(chunkX, 4);
        int cellZ = Math.floorDiv(chunkZ, 4);
        return dim + "@" + cellX + "," + cellZ;
    }

    public static boolean sameEntity(UUID a, UUID b) {
        return a != null && a.equals(b);
    }
}
