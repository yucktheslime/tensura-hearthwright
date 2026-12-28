package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.function.Consumer;

@EventBusSubscriber(modid="tensura_hearthwright",bus=EventBusSubscriber.Bus.MOD)
public record CrossReverieReflectionCue(double x,double y,double z,double tx,double ty,double tz) implements CustomPacketPayload {
    private static final Type<CrossReverieReflectionCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","cross_reverie_reflection"));
    private static volatile Consumer<CrossReverieReflectionCue> receiver=c->{};
    public static void setReceiver(Consumer<CrossReverieReflectionCue> consumer){receiver=consumer;}
    private static final StreamCodec<FriendlyByteBuf,CrossReverieReflectionCue> CODEC=new StreamCodec<>(){
        public CrossReverieReflectionCue decode(FriendlyByteBuf b){
            double[] a=new double[6];for(int i=0;i<a.length;i++){a[i]=b.readDouble();if(!Double.isFinite(a[i]))throw new IllegalArgumentException("reflection coordinate");}
            return new CrossReverieReflectionCue(a[0],a[1],a[2],a[3],a[4],a[5]);
        }
        public void encode(FriendlyByteBuf b,CrossReverieReflectionCue c){b.writeDouble(c.x);b.writeDouble(c.y);b.writeDouble(c.z);b.writeDouble(c.tx);b.writeDouble(c.ty);b.writeDouble(c.tz);}
    };
    public Type<CrossReverieReflectionCue> type(){return TYPE;}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){e.registrar("1").playToClient(TYPE,CODEC,(p,c)->c.enqueueWork(()->receiver.accept(p)));}
    static void send(ServerPlayer holder,LivingEntity caster){
        Vec3 start=holder.position().add(0,holder.getBbHeight()*.65,0),toward=caster.position().add(0,caster.getBbHeight()*.55,0);
        var c=new CrossReverieReflectionCue(start.x,start.y,start.z,toward.x,toward.y,toward.z);
        PacketDistributor.sendToPlayersNear(holder.serverLevel(),holder,start.x,start.y,start.z,64,c);
        PacketDistributor.sendToPlayer(holder,c);
    }
}
