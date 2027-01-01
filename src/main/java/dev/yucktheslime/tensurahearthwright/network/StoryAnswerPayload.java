package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** To the server: the answer picked in the story window, or an empty one when it was closed. Only a wish; the server checks everything again. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record StoryAnswerPayload(String story, String step, String choice) implements CustomPacketPayload {
    public static final Type<StoryAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoryAnswerPayload> CODEC = StreamCodec.of(StoryAnswerPayload::write, StoryAnswerPayload::read);

    /** Others who talk through the same window (dragons in human form). True when the answer was meant for them. */
    public interface Others { boolean answer(ServerPlayer player, String story, String choice); }

    private static volatile Others others = (player, story, choice) -> false;

    public static void alsoFor(Others who) { others = who; }

    private static void write(RegistryFriendlyByteBuf b, StoryAnswerPayload p) {
        b.writeUtf(p.story, 64);
        b.writeUtf(p.step, 64);
        b.writeUtf(p.choice, 64);
    }

    private static StoryAnswerPayload read(RegistryFriendlyByteBuf b) { return new StoryAnswerPayload(b.readUtf(64), b.readUtf(64), b.readUtf(64)); }

    @Override
    public Type<StoryAnswerPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && !others.answer(player, payload.story, payload.choice)) StoryEvents.onAnswer(player, payload.story, payload.step, payload.choice);
        }));
    }
}
