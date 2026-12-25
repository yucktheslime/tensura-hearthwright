package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.boss.SpellCircleRenderData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * Server -> Client sync of animated 8-element magic circle VFX cues.
 * Strictly zero client class imports; client renderer registers a callback via setClientCueReceiver.
 */
public record SyncSpellCirclePayload(SpellCircleRenderData cue) implements CustomPacketPayload {

    public static final Type<SyncSpellCirclePayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_spell_circle")
    );

    private static volatile Consumer<SpellCircleRenderData> clientCueReceiver = cue -> {};

    public static void setClientCueReceiver(Consumer<SpellCircleRenderData> receiver) {
        clientCueReceiver = receiver != null ? receiver : cue -> {};
    }

    public static final StreamCodec<ByteBuf, SyncSpellCirclePayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            SpellCircleRenderData d = payload.cue();
            ByteBufCodecs.VAR_INT.encode(buf, d.cueId());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.element());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.anchorMode());
            ByteBufCodecs.VAR_INT.encode(buf, d.entityId());
            buf.writeDouble(d.x());
            buf.writeDouble(d.y());
            buf.writeDouble(d.z());
            buf.writeFloat(d.radius());
            ByteBufCodecs.VAR_INT.encode(buf, d.chargeTicks());
            ByteBufCodecs.VAR_INT.encode(buf, d.activeTicks());
        },
        buf -> new SyncSpellCirclePayload(new SpellCircleRenderData(
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.STRING_UTF8.decode(buf),
            ByteBufCodecs.STRING_UTF8.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readFloat(),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf)
        ))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(SyncSpellCirclePayload payload, IPayloadContext context) {
        // Server-authoritative only
    }

    public static void handleOnClient(SyncSpellCirclePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientCueReceiver.accept(payload.cue()));
    }

    /** Broadcasts a spell circle cue to all players within 96 blocks of the anchor. */
    public static int broadcastNearby(ServerLevel level, SpellCircleRenderData cue) {
        if (level == null || cue == null) return 0;
        SyncSpellCirclePayload packet = new SyncSpellCirclePayload(cue);
        int sent = 0;
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(cue.x(), cue.y(), cue.z()) <= 96.0 * 96.0) {
                try {
                    PacketDistributor.sendToPlayer(sp, packet);
                    sent++;
                } catch (Throwable ignored) {
                }
            }
        }
        return sent;
    }
}
