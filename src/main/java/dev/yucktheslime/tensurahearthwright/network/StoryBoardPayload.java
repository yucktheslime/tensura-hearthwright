package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryBoard;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

/** To one client: every story, how it stands for this player, and whether this villager can tell it now. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record StoryBoardPayload(UUID villager, List<Row> rows) implements CustomPacketPayload {
    /** state: one of StoryBoard.State. */
    public record Row(String id, String title, String notice, boolean world, int state) {}

    public static final Type<StoryBoardPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story_board"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoryBoardPayload> CODEC = StreamCodec.of(StoryBoardPayload::write, StoryBoardPayload::read);
    private static final int MOST = 256;

    private static void write(RegistryFriendlyByteBuf b, StoryBoardPayload p) {
        b.writeUUID(p.villager);
        b.writeVarInt(p.rows.size());
        for (Row r : p.rows) {
            b.writeUtf(r.id, 64);
            b.writeUtf(r.title, 160);
            b.writeUtf(r.notice, 160);
            b.writeBoolean(r.world);
            b.writeVarInt(r.state);
        }
    }

    private static StoryBoardPayload read(RegistryFriendlyByteBuf b) {
        UUID villager = b.readUUID();
        int count = b.readVarInt();
        if (count < 0 || count > MOST) throw new IllegalArgumentException(count + " stories");
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) rows.add(new Row(b.readUtf(64), b.readUtf(160), b.readUtf(160), b.readBoolean(), b.readVarInt()));
        return new StoryBoardPayload(villager, List.copyOf(rows));
    }

    @Override
    public Type<StoryBoardPayload> type() { return TYPE; }

    /** To the server: which stories does this villager have, or, with a story, please tell me this one. */
    public record Ask(UUID villager, String story) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story_board_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.villager);
            b.writeUtf(p.story, 64);
        }, b -> new Ask(b.readUUID(), b.readUtf(64)));

        @Override
        public Type<Ask> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        var to = event.registrar("1");
        // Named in full and only reached on a client, so a server never loads it.
        to.playToClient(TYPE, CODEC, (payload, context) ->
            context.enqueueWork(() -> dev.yucktheslime.tensurahearthwright.client.story.StoryBoardRows.receive(payload)));
        to.playToServer(Ask.TYPE, Ask.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) StoryBoard.asked(p, payload.villager(), payload.story());
        }));
    }
}
