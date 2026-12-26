package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** To the server: a slime player picked a color, made the choice, or changes form. The server checks whether it is allowed. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record ShadowActionPayload(int action, int value) implements CustomPacketPayload {
    public static final int COLOR = 0, CHOICE = 1, FORM = 2;
    public static final Type<ShadowActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadowActionPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ShadowActionPayload::action, ByteBufCodecs.VAR_INT, ShadowActionPayload::value, ShadowActionPayload::new);

    @Override
    public Type<ShadowActionPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) act(p, payload.action, payload.value);
        }));
    }

    private static void act(ServerPlayer p, int action, int value) {
        switch (action) {
            case COLOR -> ShadowSlime.pick(p, value);
            case CHOICE -> ShadowSlime.choose(p, value == 1);
            case FORM -> {
                if (!p.isAlive() || p.isSpectator() || !TensuraBridge.isSlimeRace(p)) return;
                if (ShadowSlime.of(p).color() < 0) ShadowSlime.askColor(p);
                else SlimeForm.toggle(p);
            }
            default -> {}
        }
    }
}
