package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ensures saved HearthwrightBodyData, DescendantTensuraData and ModularAppearanceData sync to clients on tracking & login.
 */
public final class HearthwrightBodySyncHandler {
    private HearthwrightBodySyncHandler() {}

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof LivingEntity living)) return;
        SyncCultivationEyeEffectPayload.syncTo(player,living);
        if (living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            HearthwrightBodyData data = living.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
            PacketDistributor.sendToPlayer(player, new SyncHearthwrightBodyPayload(living.getId(), data));
        }
        if (living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
            PacketDistributor.sendToPlayer(player, new SyncDescendantTensuraPayload(
                    living.getId(), living.getData(ModAttachments.DESCENDANT_TENSURA.get())));
        }
        if (living.hasData(ModAttachments.MODULAR_APPEARANCE.get())) {
            ModularAppearanceData app = living.getData(ModAttachments.MODULAR_APPEARANCE.get());
            PacketDistributor.sendToPlayer(player, new SyncModularAppearancePayload(living.getId(), app));
        }
    }

    // The local player is recreated by the native respawn/dimension packet. Custom attachments
    // are not carried over on that new client player, so refresh the saved eye style afterwards.
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SyncCultivationEyeEffectPayload.syncTo(player, player);
            if (player.hasData(ModAttachments.HEARTHWRIGHT_BODY.get()))
                PacketDistributor.sendToPlayer(player, new SyncHearthwrightBodyPayload(player.getId(), player.getData(ModAttachments.HEARTHWRIGHT_BODY.get())));
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SyncCultivationEyeEffectPayload.syncTo(player, player);
            if (player.hasData(ModAttachments.HEARTHWRIGHT_BODY.get()))
                PacketDistributor.sendToPlayer(player, new SyncHearthwrightBodyPayload(player.getId(), player.getData(ModAttachments.HEARTHWRIGHT_BODY.get())));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SyncCultivationEyeEffectPayload.syncTo(player,player);
        if (player.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            HearthwrightBodyData data = player.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
            PacketDistributor.sendToPlayer(player, new SyncHearthwrightBodyPayload(player.getId(), data));
        }
        if (player.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
            PacketDistributor.sendToPlayer(player, new SyncDescendantTensuraPayload(
                    player.getId(), player.getData(ModAttachments.DESCENDANT_TENSURA.get())));
        }
        if (player.hasData(ModAttachments.MODULAR_APPEARANCE.get())) {
            ModularAppearanceData app = player.getData(ModAttachments.MODULAR_APPEARANCE.get());
            PacketDistributor.sendToPlayer(player, new SyncModularAppearancePayload(player.getId(), app));
        }
    }
}
