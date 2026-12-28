package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

/** To the clients: what a slime player looks like and may do. How often the dark stayed silent and which foes counted stay on the server. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record ShadowStatePayload(int entity, int color, int path, int growth, int flags) implements CustomPacketPayload {
    public static final Type<ShadowStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadowStatePayload> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.entity);
        b.writeVarInt(p.color + 1);
        b.writeByte(p.path);
        b.writeByte(p.growth);
        b.writeByte(p.flags);
    }, b -> new ShadowStatePayload(b.readVarInt(), b.readVarInt() - 1, b.readByte(), b.readByte(), b.readByte()));

    private static ShadowStatePayload of(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        return new ShadowStatePayload(p.getId(), s.color(), s.path().ordinal(), s.growth(), (s.slime() ? 1 : 0) | (s.armed() ? 2 : 0) | (s.wings() ? 4 : 0) | (s.knowsHumanBody()?8:0));
    }

    public static void tell(ServerPlayer p) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, of(p)); }
    public static void tell(ServerPlayer viewer, ServerPlayer seen) { PacketDistributor.sendToPlayer(viewer, of(seen)); }

    @Override
    public Type<ShadowStatePayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            var e = context.player().level().getEntity(payload.entity);
            ShadowState.Path[] paths = ShadowState.Path.values();
            if (e == null || payload.path < 0 || payload.path >= paths.length) return;
            e.setData(ModAttachments.SHADOW_SLIME.get(), new ShadowState(payload.color, paths[payload.path], payload.growth, (payload.flags & 1) != 0, (payload.flags & 2) != 0, (payload.flags & 4) != 0, -1, 0, List.of(), (payload.flags & 8)!=0?ShadowState.BodyKnowledge.ACQUIRED:ShadowState.BodyKnowledge.LOCKED));
        }));
    }
}
