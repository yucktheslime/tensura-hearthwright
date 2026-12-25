package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Tells clients that an Ice and Fire dragon looks like a person now, or a dragon again. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record IafPersonPayload(int dragon, boolean human, boolean woman) implements CustomPacketPayload {
    public static final Type<IafPersonPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "iaf_person"));
    public static final StreamCodec<RegistryFriendlyByteBuf, IafPersonPayload> CODEC = StreamCodec.of(
        (b, p) -> { b.writeVarInt(p.dragon); b.writeBoolean(p.human); b.writeBoolean(p.woman); },
        b -> new IafPersonPayload(b.readVarInt(), b.readBoolean(), b.readBoolean()));

    @Override
    public Type<IafPersonPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player().level().getEntity(p.dragon) instanceof LivingEntity e) IafPerson.show(e, p.human, p.woman);
        }));
    }
}
