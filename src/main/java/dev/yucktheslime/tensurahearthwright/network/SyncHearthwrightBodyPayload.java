package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerEditAccess;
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

    private static final java.util.Map<ServerPlayer, Long> LAST_EDIT = new java.util.WeakHashMap<>();

    /** Yourself, always. A villager only up close, and only as an operator, with MCA's Villager Editor in hand, as family, or as the one who named them. */
    private static boolean mayEdit(ServerPlayer sender, LivingEntity target) {
        if (!sender.isAlive() || sender.isSpectator()) return false;
        if (target == sender) return true;
        if (!target.isAlive() || !VillagerEditAccess.inRange(sender, target)) return false;
        if (VillagerEditAccess.mayEdit(sender, target)) return true;
        return McaBridge.isMcaVillager(target)
            && (McaBridge.isSpouseOrChildOf(target, sender.getUUID()) || sender.getUUID().equals(SpellLearningEvents.namerOf(target)));
    }

    public static void handleOnServer(SyncHearthwrightBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            Entity target = sender.level().getEntity(payload.entityId());
            if (!(target instanceof LivingEntity living)) return;

            // Adult-only age gate enforced server-side as well
            if (!HearthwrightAgeGate.isShapeableAdult(living)) return;

            Long last = LAST_EDIT.get(sender);
            if (last != null && sender.level().getGameTime() >= last && sender.level().getGameTime() - last < 5) return;
            LAST_EDIT.put(sender, sender.level().getGameTime());
            if (!mayEdit(sender, living)) {
                sender.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tensura_hearthwright.body_edit_denied"), true);
                // the editor already shows the change on their side, so put the real one back
                PacketDistributor.sendToPlayer(sender, new SyncHearthwrightBodyPayload(living.getId(), living.getData(ModAttachments.HEARTHWRIGHT_BODY.get())));
                return;
            }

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
