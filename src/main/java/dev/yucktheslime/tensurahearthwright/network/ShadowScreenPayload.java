package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.IntConsumer;

/** To the client: open the page where a slime picks its color, or the one with the choice. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record ShadowScreenPayload(int page) implements CustomPacketPayload {
    public static final int COLOR = 0, CHOICE = 1;
    public static final Type<ShadowScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadowScreenPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ShadowScreenPayload::page, ShadowScreenPayload::new);
    private static volatile IntConsumer opener = page -> {};

    public static void setClientOpener(IntConsumer o) { opener = o; }

    public static void open(ServerPlayer p, int page) { PacketDistributor.sendToPlayer(p, new ShadowScreenPayload(page)); }

    @Override
    public Type<ShadowScreenPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> opener.accept(payload.page)));
    }
}
