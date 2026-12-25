package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.mcaeditor.McaRaceEditHandler;
import dev.yucktheslime.tensurahearthwright.mcaeditor.RaceSelection;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client to server: "give this MCA villager this race and these parts". A request only; the server decides. */
public record SetVillagerRacePayload(UUID villager, String race, Map<String, String> parts) implements CustomPacketPayload {
    private static final int MAX_ID_LENGTH = 128;
    private static final int MAX_PARTS = 32;

    public static final Type<SetVillagerRacePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", "set_villager_race"));

    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(MAX_ID_LENGTH);
    private static final StreamCodec<ByteBuf, Map<String, String>> PARTS =
            ByteBufCodecs.<ByteBuf, String, String, Map<String, String>>map(HashMap::new, ID, ID, MAX_PARTS);

    public static final StreamCodec<RegistryFriendlyByteBuf, SetVillagerRacePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SetVillagerRacePayload::villager,
            ID, SetVillagerRacePayload::race,
            PARTS, SetVillagerRacePayload::parts,
            SetVillagerRacePayload::new
    );

    @Override
    public Type<SetVillagerRacePayload> type() {
        return TYPE;
    }

    /** Call from the existing RegisterPayloadHandlersEvent listener. */
    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(TYPE, STREAM_CODEC, SetVillagerRacePayload::handle);
    }

    private static void handle(SetVillagerRacePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            // MCA is optional: McaRaceEditHandler links to it, so it may only be touched when MCA is there.
            if (ModList.get().isLoaded("mca") && context.player() instanceof ServerPlayer player) {
                McaRaceEditHandler.handle(player, payload.villager(), new RaceSelection(payload.race(), payload.parts()));
            }
        });
    }
}

