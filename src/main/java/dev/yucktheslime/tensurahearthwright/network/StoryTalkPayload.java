package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;

/** To one client: what somebody in a story says and what can be answered. Without answers it is their last word; {@link #CLOSE} shuts the window. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record StoryTalkPayload(String story, String step, int speaker, Component name, Component line, List<Answer> answers) implements CustomPacketPayload {
    public record Answer(String id, Component label, Component hint) {}

    public static final StoryTalkPayload CLOSE = new StoryTalkPayload("", "", 0, Component.empty(), Component.empty(), List.of());
    public static final Type<StoryTalkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story_talk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoryTalkPayload> CODEC = StreamCodec.of(StoryTalkPayload::write, StoryTalkPayload::read);
    private static final int MOST = 32;

    private static void write(RegistryFriendlyByteBuf b, StoryTalkPayload p) {
        b.writeUtf(p.story, 64);
        b.writeUtf(p.step, 64);
        b.writeVarInt(p.speaker);
        ComponentSerialization.STREAM_CODEC.encode(b, p.name);
        ComponentSerialization.STREAM_CODEC.encode(b, p.line);
        b.writeVarInt(p.answers.size());
        for (Answer a : p.answers) {
            b.writeUtf(a.id, 64);
            ComponentSerialization.STREAM_CODEC.encode(b, a.label);
            ComponentSerialization.STREAM_CODEC.encode(b, a.hint);
        }
    }

    private static StoryTalkPayload read(RegistryFriendlyByteBuf b) {
        String story = b.readUtf(64), step = b.readUtf(64);
        int speaker = b.readVarInt();
        Component name = ComponentSerialization.STREAM_CODEC.decode(b), line = ComponentSerialization.STREAM_CODEC.decode(b);
        int count = b.readVarInt();
        if (count < 0 || count > MOST) throw new IllegalArgumentException(count + " answers");
        List<Answer> answers = new ArrayList<>();
        for (int i = 0; i < count; i++) answers.add(new Answer(b.readUtf(64), ComponentSerialization.STREAM_CODEC.decode(b), ComponentSerialization.STREAM_CODEC.decode(b)));
        return new StoryTalkPayload(story, step, speaker, name, line, List.copyOf(answers));
    }

    @Override
    public Type<StoryTalkPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        // Named in full and only reached on a client, so a server never loads it.
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) ->
            context.enqueueWork(() -> dev.yucktheslime.tensurahearthwright.client.story.StoryTalkScreen.receive(payload)));
    }
}
