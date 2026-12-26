package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.text.TextThreads;
import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** To one client: all he and one person wrote to each other. Device is -1 when it did not change; asked means he is looking at it already. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record TextThreadPayload(UUID contact, String name, int device, boolean typing, boolean asked, List<TextThreads.Line> lines) implements CustomPacketPayload {
    public static final Type<TextThreadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "text_thread"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TextThreadPayload> CODEC = StreamCodec.of(TextThreadPayload::write, TextThreadPayload::read);

    private static void write(RegistryFriendlyByteBuf b, TextThreadPayload p) {
        b.writeUUID(p.contact);
        b.writeUtf(p.name);
        b.writeVarInt(p.device + 1);
        b.writeBoolean(p.typing);
        b.writeBoolean(p.asked);
        b.writeVarInt(p.lines.size());
        for (TextThreads.Line l : p.lines) {
            b.writeBoolean(l.mine());
            ComponentSerialization.STREAM_CODEC.encode(b, l.text());
            b.writeVarLong(l.day());
        }
    }

    private static TextThreadPayload read(RegistryFriendlyByteBuf b) {
        UUID contact = b.readUUID();
        String name = b.readUtf();
        int device = b.readVarInt() - 1;
        boolean typing = b.readBoolean(), asked = b.readBoolean();
        int count = b.readVarInt();
        if (count < 0 || count > TextThreads.KEPT) throw new IllegalArgumentException(count + " lines");
        List<TextThreads.Line> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) lines.add(new TextThreads.Line(b.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(b), b.readVarLong()));
        return new TextThreadPayload(contact, name, device, typing, asked, List.copyOf(lines));
    }

    @Override
    public Type<TextThreadPayload> type() { return TYPE; }

    /** To the server: show me what we wrote, and maybe something the player typed. */
    public record Ask(UUID contact, String typed) implements CustomPacketPayload {
        public static final int LONGEST = 256;
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "text_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.of((b, a) -> { b.writeUUID(a.contact); b.writeUtf(a.typed, LONGEST); }, b -> new Ask(b.readUUID(), b.readUtf(LONGEST)));

        @Override
        public Type<Ask> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        // Named in full and only reached on a client, so a server never loads it.
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) ->
            context.enqueueWork(() -> dev.yucktheslime.tensurahearthwright.client.text.TextScreen.receive(payload)));
        event.registrar("1").playToServer(Ask.TYPE, Ask.CODEC, (ask, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Texts.asked(player, ask.contact, ask.typed);
        }));
    }
}
