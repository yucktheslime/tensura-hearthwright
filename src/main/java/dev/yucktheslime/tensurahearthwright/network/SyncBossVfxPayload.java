package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossCombatVfxData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server-to-client visual sync payload for Boss Combat VFX (5 meshes, 8 elements).
 * Purely visual — carries zero gameplay damage mutations and never loads client classes on server.
 */
public record SyncBossVfxPayload(BossCombatVfxData data) implements CustomPacketPayload {
    public static final Type<SyncBossVfxPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_boss_vfx")
    );

    public static final StreamCodec<FriendlyByteBuf, SyncBossVfxPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SyncBossVfxPayload decode(FriendlyByteBuf buf) {
            return new SyncBossVfxPayload(new BossCombatVfxData(
                buf.readVarInt(),
                buf.readUtf(32),
                buf.readUtf(24),
                buf.readUtf(24),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt()
            ));
        }

        @Override
        public void encode(FriendlyByteBuf buf, SyncBossVfxPayload payload) {
            BossCombatVfxData d = payload.data();
            buf.writeVarInt(d.vfxId());
            buf.writeUtf(d.effectId(), 32);
            buf.writeUtf(d.elementId(), 24);
            buf.writeUtf(d.phaseId(), 24);
            buf.writeVarInt(d.casterEntityId());
            buf.writeDouble(d.x());
            buf.writeDouble(d.y());
            buf.writeDouble(d.z());
            buf.writeFloat(d.yawDeg());
            buf.writeFloat(d.pitchDeg());
            buf.writeFloat(d.scaleX());
            buf.writeFloat(d.scaleY());
            buf.writeFloat(d.scaleZ());
            buf.writeVarInt(d.durationTicks());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void broadcastNearby(ServerLevel level, BossCombatVfxData data) {
        if (level == null || data == null) return;
        PacketDistributor.sendToPlayersNear(level, null, data.x(), data.y(), data.z(), 128.0, new SyncBossVfxPayload(data));
    }

    public static void handleOnServer(SyncBossVfxPayload payload, IPayloadContext context) {
        // Purely server->client visual sync; server ignores clientbound reflections.
    }

    public static void handleOnClient(SyncBossVfxPayload payload, IPayloadContext context) {
        if (!FMLEnvironment.dist.isClient()) return;
        context.enqueueWork(() -> {
            try {
                Class<?> renderer = Class.forName("dev.yucktheslime.tensurahearthwright.client.dragon.BossVfxClientRenderer");
                renderer.getMethod("acceptVfx", BossCombatVfxData.class).invoke(null, payload.data());
            } catch (Throwable ignored) {
            }
        });
    }
}
