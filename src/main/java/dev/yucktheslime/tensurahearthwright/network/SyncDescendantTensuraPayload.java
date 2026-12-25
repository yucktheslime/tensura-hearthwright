package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client sync of an MCA descendant's DescendantTensuraData (race lineage + AppearanceGenetics).
 *
 * rc5 live-client finding: the descendant_tensura attachment is saved server-side but was never sent to
 * clients, and RaceTraitRenderLayer only draws racial traits on non-player entities that carry it, so
 * MCA descendants never showed Tensura racial traits in game. Sent on StartTracking, on login (self),
 * and whenever the server writes the attachment.
 */
public record SyncDescendantTensuraPayload(int entityId, DescendantTensuraData data) implements CustomPacketPayload {

    public static final Type<SyncDescendantTensuraPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_descendant_tensura")
    );

    public static final StreamCodec<ByteBuf, DescendantTensuraData> DATA_CODEC = StreamCodec.of(
            SyncDescendantTensuraPayload::encodeData,
            SyncDescendantTensuraPayload::decodeData
    );

    public static final StreamCodec<ByteBuf, SyncDescendantTensuraPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncDescendantTensuraPayload::entityId,
            DATA_CODEC, SyncDescendantTensuraPayload::data,
            SyncDescendantTensuraPayload::new
    );

    private static void encodeData(ByteBuf buf, DescendantTensuraData d) {
        buf.writeBoolean(d.seeded());
        buf.writeBoolean(d.adopted());
        ByteBufCodecs.STRING_UTF8.encode(buf, d.motherRaceId());
        ByteBufCodecs.STRING_UTF8.encode(buf, d.fatherRaceId());
        buf.writeDouble(d.seededEp());
        buf.writeDouble(d.seededMagicules());
        ByteBufCodecs.VAR_INT.encode(buf, d.inheritedSkillIds().size());
        for (String s : d.inheritedSkillIds()) ByteBufCodecs.STRING_UTF8.encode(buf, s);
        buf.writeBoolean(d.reputationApplied());
        ByteBufCodecs.STRING_UTF8.encode(buf, d.lineageTier());
        AppearanceGenetics.STREAM_CODEC.encode(buf, d.appearance() == null ? AppearanceGenetics.DEFAULT : d.appearance());
        // v0.2.0 trailing fields (schema marker + one-time coming-of-age flag).
        ByteBufCodecs.VAR_INT.encode(buf, d.schemaVersion());
        buf.writeBoolean(d.comingOfAgePlayed());
    }

    private static DescendantTensuraData decodeData(ByteBuf buf) {
        boolean seeded = buf.readBoolean();
        boolean adopted = buf.readBoolean();
        String mother = ByteBufCodecs.STRING_UTF8.decode(buf);
        String father = ByteBufCodecs.STRING_UTF8.decode(buf);
        double ep = buf.readDouble();
        double mag = buf.readDouble();
        int n = ByteBufCodecs.VAR_INT.decode(buf);
        List<String> skills = new ArrayList<>(Math.max(0, Math.min(n, 1024)));
        for (int i = 0; i < n; i++) skills.add(ByteBufCodecs.STRING_UTF8.decode(buf));
        boolean rep = buf.readBoolean();
        String tier = ByteBufCodecs.STRING_UTF8.decode(buf);
        AppearanceGenetics app = AppearanceGenetics.STREAM_CODEC.decode(buf);
        int schema = DescendantTensuraData.CURRENT_SCHEMA_VERSION;
        boolean comingOfAge = false;
        if (buf.readableBytes() > 0) {
            schema = ByteBufCodecs.VAR_INT.decode(buf);
            comingOfAge = buf.readBoolean();
        }
        return new DescendantTensuraData(seeded, adopted, mother, father, ep, mag, skills, rep, tier, app, schema, comingOfAge);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Client-bound only. */
    public static void handleOnServer(SyncDescendantTensuraPayload payload, IPayloadContext context) {
        // ignored: clients never author descendant lineage
    }

    public static void handleOnClient(SyncDescendantTensuraPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() == null || context.player().level() == null) return;
            Entity target = context.player().level().getEntity(payload.entityId());
            if (target instanceof LivingEntity living) {
                living.setData(ModAttachments.DESCENDANT_TENSURA.get(), payload.data());
            }
        });
    }

    /** Sends the entity's descendant data (if any) to every player tracking it and to itself. */
    public static void broadcast(LivingEntity living) {
        if (living == null || living.level().isClientSide) return;
        if (!living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) return;
        try {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    living, new SyncDescendantTensuraPayload(living.getId(), living.getData(ModAttachments.DESCENDANT_TENSURA.get())));
        } catch (Throwable ignored) {
            // No connected client can receive it (e.g. during worldgen); tracking sync covers later viewers.
        }
    }
}
