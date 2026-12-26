package local.hearthwright.compat.nativebridge;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=Addon.ID,bus=EventBusSubscriber.Bus.MOD)
public final class Wire {
    public record Packet(int kind,UUID identity,long seq,UUID speaker) implements CustomPacketPayload {
        public static final Type<Packet> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Addon.ID,"receipt"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Packet> CODEC=StreamCodec.of(
            (b,p)->{b.writeByte(p.kind);b.writeUUID(p.identity);b.writeLong(p.seq);b.writeUUID(p.speaker);},
            b->new Packet(b.readUnsignedByte(),b.readUUID(),b.readLong(),b.readUUID()));
        @Override public Type<Packet> type(){return TYPE;}
    }
    public static final UUID ZERO=new UUID(0,0);
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playBidirectional(Packet.TYPE,Packet.CODEC,(p,c)->c.enqueueWork(()->{
            if(c.flow().isServerbound()&&c.player() instanceof ServerPlayer s) ServerBridge.receive(s,p);
            else if(c.flow().isClientbound()) ClientBridge.receive(p);
        }));
    }
}
