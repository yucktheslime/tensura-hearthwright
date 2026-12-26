package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookChoice;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** To the server: "give this dragon this look". To clients: the look it has now, and {@code open} to show the menu. Null choice = its own look. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record DragonLookPayload(int dragon, DragonLookChoice choice, boolean open) implements CustomPacketPayload {
    public static final Type<DragonLookPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "dragon_human_look"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DragonLookPayload> CODEC = StreamCodec.of(DragonLookPayload::write, DragonLookPayload::read);

    private static void write(RegistryFriendlyByteBuf b, DragonLookPayload p) {
        b.writeVarInt(p.dragon);
        b.writeBoolean(p.open);
        b.writeBoolean(p.choice != null);
        if (p.choice == null) return;
        b.writeBoolean(p.choice.woman());
        b.writeUtf(p.choice.hair(), 64);
        b.writeUtf(p.choice.clothes(), 64);
        b.writeVarInt(p.choice.skin() + 1);
        b.writeVarInt(p.choice.eyes() + 1);
        b.writeVarInt(p.choice.horns());
        b.writeVarInt(p.choice.hornColor() + 1);
        b.writeVarInt(p.choice.height());
        b.writeVarInt(p.choice.width());
        b.writeVarInt(p.choice.chest());
    }

    private static DragonLookPayload read(RegistryFriendlyByteBuf b) {
        int dragon = b.readVarInt();
        boolean open = b.readBoolean();
        return new DragonLookPayload(dragon, b.readBoolean() ? new DragonLookChoice(b.readBoolean(), b.readUtf(64), b.readUtf(64), b.readVarInt() - 1,
            b.readVarInt() - 1, b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt()) : null, open);
    }

    @Override
    public Type<DragonLookPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playBidirectional(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.flow().isServerbound()) {
                if (context.player() instanceof ServerPlayer player) DragonLookHandler.request(player, payload.dragon, payload.choice);
            } else {
                // Named in full and only reached on a client, so a server never loads it.
                dev.yucktheslime.tensurahearthwright.client.dragon.DragonLookScreen.receive(payload);
            }
        }));
    }
}
