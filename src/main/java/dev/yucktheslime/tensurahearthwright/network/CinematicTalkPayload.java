package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.text.FaceTalks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.UUID;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public record CinematicTalkPayload(UUID actor, UUID request, boolean success,String text) implements CustomPacketPayload {
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,path);}
    public static final Type<CinematicTalkPayload> TYPE=new Type<>(id("cinematic_toi_reply"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CinematicTalkPayload> CODEC=StreamCodec.of(
        (b,p)->{b.writeUUID(p.actor);b.writeUUID(p.request);b.writeBoolean(p.success);b.writeUtf(p.text,600);},
        b->new CinematicTalkPayload(b.readUUID(),b.readUUID(),b.readBoolean(),b.readUtf(600)));
    @Override public Type<CinematicTalkPayload> type(){return TYPE;}
    public record Ask(UUID actor,UUID request,boolean cancel,String text) implements CustomPacketPayload {
        public static final Type<Ask> TYPE=new Type<>(id("cinematic_toi_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Ask> CODEC=StreamCodec.of(
            (b,p)->{b.writeUUID(p.actor);b.writeUUID(p.request);b.writeBoolean(p.cancel);b.writeUtf(p.text,256);},
            b->new Ask(b.readUUID(),b.readUUID(),b.readBoolean(),b.readUtf(256)));
        @Override public Type<Ask> type(){return TYPE;}
    }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(p,c)->c.enqueueWork(()->dev.yucktheslime.tensurahearthwright.client.text.CinematicAiUi.receive(p)));
        e.registrar("1").playToServer(Ask.TYPE,Ask.CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer player) FaceTalks.ask(player,p);}));
    }
}
