package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * v0.5.0 Server -> Client payload syncing NPC Reputation Reaction poses without entity replacement.
 * Uses reflection dispatch on the client so dedicated servers never resolve client classes.
 */
public record SyncReputationReactionPayload(ReputationReactionData data) implements CustomPacketPayload {
    public static final Type<SyncReputationReactionPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_reputation_reaction")
    );

    public static final StreamCodec<FriendlyByteBuf, SyncReputationReactionPayload> STREAM_CODEC =
        new StreamCodec<>() {
            @Override
            public SyncReputationReactionPayload decode(FriendlyByteBuf buf) {
                return new SyncReputationReactionPayload(new ReputationReactionData(
                    buf.readVarInt(),
                    buf.readUtf(48),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readUtf(256)
                ));
            }

            @Override
            public void encode(FriendlyByteBuf buf, SyncReputationReactionPayload payload) {
                ReputationReactionData d = payload.data();
                buf.writeVarInt(d.entityId());
                buf.writeUtf(d.reactionId(), 48);
                buf.writeVarInt(d.subjectEntityId());
                buf.writeVarInt(d.holdTicks());
                buf.writeVarLong(d.startGameTime());
                buf.writeUtf(d.dialogueLine(), 256);
            }
        };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void broadcastNearby(ServerLevel level, Entity npc, ReputationReactionData data) {
        if (level == null || npc == null || data == null) return;
        PacketDistributor.sendToPlayersNear(
            level,
            null,
            npc.getX(),
            npc.getY(),
            npc.getZ(),
            64.0,
            new SyncReputationReactionPayload(data)
        );
    }

    public static void handleOnServer(SyncReputationReactionPayload payload, IPayloadContext context) {
        // Purely server -> client visual sync; server ignores clientbound reflections.
    }

    public static void handleOnClient(SyncReputationReactionPayload payload, IPayloadContext context) {
        if (!FMLEnvironment.dist.isClient()) return;
        context.enqueueWork(() -> {
            try {
                Class<?> adapter = Class.forName(
                    "dev.yucktheslime.tensurahearthwright.client.reputation.ReputationReactionClientAdapter"
                );
                adapter.getMethod("acceptReaction", ReputationReactionData.class).invoke(null, payload.data());
            } catch (Throwable ignored) {
            }
        });
    }
}
