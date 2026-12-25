package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Coarse server-only observer for live wandering traders and native MCA road travelers.
 * Never spawns entities, never forces chunk loads, never replaces NPCs, and never alters trades.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class WanderingTraderTrigger {
    private WanderingTraderTrigger() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null || level.isClientSide()) {
            return;
        }
        long now = level.getGameTime();
        if (!WanderingTraderPolicy.isValidTick(now)) {
            return;
        }
        if (!WanderingTraderQuestBridge.isReady()) {
            return;
        }
        WanderingTraderCompatProbe.isVerifiedApiBound();

        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }

        WanderingTraderData data = WanderingTraderData.get(level);
        data.prune(now);

        int observed = 0;
        int start = Math.floorMod(now / WanderingTraderPolicy.TICK_INTERVAL, players.size());
        int maxPlayers = Math.min(4, players.size());

        for (int i = 0; i < maxPlayers && observed < WanderingTraderPolicy.MAX_OBSERVATIONS_PER_PASS; i++) {
            ServerPlayer player = players.get((start + i) % players.size());
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            AABB box = player.getBoundingBox().inflate(
                    WanderingTraderPolicy.PLAYER_SCAN_RADIUS,
                    24.0,
                    WanderingTraderPolicy.PLAYER_SCAN_RADIUS
            );
            List<Mob> candidates = level.getEntitiesOfClass(Mob.class, box, WanderingTraderTrigger::isEligibleMerchant);
            for (Mob merchant : candidates) {
                if (observed >= WanderingTraderPolicy.MAX_OBSERVATIONS_PER_PASS) {
                    break;
                }
                observed++;
                if (tryProcessMerchant(level, data, merchant, now)) {
                    return;
                }
            }
        }
    }

    public static boolean isEligibleMerchant(Entity entity) {
        if (entity == null || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof WanderingTrader) {
            return true;
        }
        return McaBridge.isMcaVillager(entity)
                && RoadAdventurers.isAdventurer(entity)
                && RoadAdventurers.currentDestination(entity).isPresent();
    }

    public static WanderingTraderPolicy.SourceKind classify(Entity entity) {
        if (entity instanceof WanderingTrader) {
            return WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER;
        }
        if (McaBridge.isMcaVillager(entity)
                && RoadAdventurers.isAdventurer(entity)
                && RoadAdventurers.currentDestination(entity).isPresent()) {
            return WanderingTraderPolicy.SourceKind.NATIVE_ROAD_ADVENTURER;
        }
        return null;
    }

    public static boolean tryProcessMerchant(ServerLevel level, WanderingTraderData data, Entity merchant, long now) {
        if (level == null || level.isClientSide() || data == null || merchant == null) {
            return false;
        }
        WanderingTraderPolicy.SourceKind source = classify(merchant);
        String vKey = WanderingTraderPolicy.villageKey(
                level.dimension().location().toString(),
                merchant.blockPosition().getX() >> 4,
                merchant.blockPosition().getZ() >> 4
        );
        boolean loaded = level.isLoaded(merchant.blockPosition()) && merchant.isAlive();
        WanderingTraderPolicy.Decision decision = WanderingTraderPolicy.evaluate(
                WanderingTraderQuestBridge.isReady(),
                data.hasSeen(merchant.getUUID()),
                now,
                data.lastVillageTrigger(vKey),
                data.hasActiveOffer(vKey, now),
                loaded,
                true,
                data.entityCount(),
                source
        );
        if (!decision.allow()) {
            return false;
        }
        if (!WanderingTraderQuestBridge.tryOpenOpportunity(level, merchant, source)) {
            return false;
        }
        data.recordTriggered(merchant.getUUID(), vKey, source, now);
        return true;
    }
}
