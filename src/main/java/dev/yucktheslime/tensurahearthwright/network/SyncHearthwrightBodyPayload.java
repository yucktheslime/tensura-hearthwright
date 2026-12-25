package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Bidirectional NeoForge 1.21.1 payload synchronizing HearthwrightBodyData
 * between server and tracking clients (editor saves, join sync, and tracking sync).
 */
public record SyncHearthwrightBodyPayload(int entityId, HearthwrightBodyData data) implements CustomPacketPayload {

    public static final Type<SyncHearthwrightBodyPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_hearthwright_body")
    );

    public static final StreamCodec<ByteBuf, SyncHearthwrightBodyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncHearthwrightBodyPayload::entityId,
            HearthwrightBodyData.STREAM_CODEC, SyncHearthwrightBodyPayload::data,
            SyncHearthwrightBodyPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(SyncHearthwrightBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            Entity target = sender.level().getEntity(payload.entityId());
            if (!(target instanceof LivingEntity living)) return;

            // Adult-only age gate enforced server-side as well
            if (!HearthwrightAgeGate.isShapeableAdult(living)) return;

            // Allow editing self, or any nearby adult villager within 16 blocks (or ops)
            boolean allowed = (living == sender)
                    || sender.hasPermissions(2)
                    || (living.distanceToSqr(sender) <= 256.0);
            if (!allowed) return;

            living.setData(ModAttachments.HEARTHWRIGHT_BODY.get(), payload.data());
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, new SyncHearthwrightBodyPayload(living.getId(), payload.data()));
        });
    }

    public static void handleOnClient(SyncHearthwrightBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() == null || context.player().level() == null) return;
            Entity target = context.player().level().getEntity(payload.entityId());
            if (target instanceof LivingEntity living) {
                living.setData(ModAttachments.HEARTHWRIGHT_BODY.get(), payload.data());
            }
        });
    }
}
