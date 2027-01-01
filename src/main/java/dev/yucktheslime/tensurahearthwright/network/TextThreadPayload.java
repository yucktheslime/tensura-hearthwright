package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.text.TextThreads;
import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import dev.yucktheslime.tensurahearthwright.modules.text.TextMode;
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
public record TextThreadPayload(UUID contact, String name, int device, boolean typing, boolean asked, List<TextThreads.Line> lines, TextMode.Status status) implements CustomPacketPayload {
    public static final Type<TextThreadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "text_thread"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TextThreadPayload> CODEC = StreamCodec.of(TextThreadPayload::write, TextThreadPayload::read);

    /** Preserve the old Java constructor for in-process integrations. */
    public TextThreadPayload(UUID contact, String name, int device, boolean typing, boolean asked, List<TextThreads.Line> lines) {
        this(contact, name, device, typing, asked, lines, typing ? TextMode.Status.READY : TextMode.Status.UNAVAILABLE);
    }

    private static void write(RegistryFriendlyByteBuf b, TextThreadPayload p) {
        b.writeUUID(p.contact);
        b.writeUtf(p.name);
        b.writeVarInt(p.device + 1);
        b.writeBoolean(p.typing);
        b.writeBoolean(p.asked);
        b.writeEnum(p.status);
        b.writeVarInt(p.lines.size());
        for (TextThreads.Line l : p.lines) {
            b.writeBoolean(l.mine());
            ComponentSerialization.STREAM_CODEC.encode(b, l.text());
            b.writeVarLong(l.day());
            b.writeEnum(l.delivery());
            b.writeBoolean(l.request() != null);
            if (l.request() != null) b.writeUUID(l.request());
        }
    }

    private static TextThreadPayload read(RegistryFriendlyByteBuf b) {
        UUID contact = b.readUUID();
        String name = b.readUtf();
        int device = b.readVarInt() - 1;
        boolean typing = b.readBoolean(), asked = b.readBoolean();
        TextMode.Status status = b.readEnum(TextMode.Status.class);
        int count = b.readVarInt();
        if (count < 0 || count > TextThreads.KEPT) throw new IllegalArgumentException(count + " lines");
        List<TextThreads.Line> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            boolean mine = b.readBoolean();
            var text = ComponentSerialization.STREAM_CODEC.decode(b);
            long day = b.readVarLong();
            TextThreads.Delivery delivery = b.readEnum(TextThreads.Delivery.class);
            UUID request = b.readBoolean() ? b.readUUID() : null;
            lines.add(new TextThreads.Line(mine, text, day, delivery, request));
        }
        return new TextThreadPayload(contact, name, device, typing, asked, List.copyOf(lines), status);
    }

    @Override
    public Type<TextThreadPayload> type() { return TYPE; }

    /** To the server: show me what we wrote, and maybe something the player typed. */
    public record Ask(UUID contact, String typed, TextMode.Request request) implements CustomPacketPayload {
        public Ask(UUID contact, String typed) { this(contact, typed, typed.isBlank() ? TextMode.Request.OPEN : TextMode.Request.TYPED); }
        public static final int LONGEST = 256;
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "text_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.of((b, a) -> { b.writeUUID(a.contact); b.writeUtf(a.typed, LONGEST); b.writeEnum(a.request); }, b -> new Ask(b.readUUID(), b.readUtf(LONGEST), b.readEnum(TextMode.Request.class)));

        @Override
        public Type<Ask> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        // Named in full and only reached on a client, so a server never loads it.
        event.registrar("2").playToClient(TYPE, CODEC, (payload, context) ->
            context.enqueueWork(() -> dev.yucktheslime.tensurahearthwright.client.text.TextScreen.receive(payload)));
        event.registrar("2").playToServer(Ask.TYPE, Ask.CODEC, (ask, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Texts.asked(player, ask.contact, ask.typed, ask.request);
        }));
    }
}
