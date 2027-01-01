package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.function.Consumer;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Combat-only, read-only client VFX messages. No progression or client combat authority. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public record CrossReverieCue(int caster,int nonce,Page page,int phase,double x,double y,double z,int ticks,float radius) implements CustomPacketPayload {
    public static final int CHARGE=0,STOP=1,DESCENT=2,IMPACT=3;
    public static final Type<CrossReverieCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_cue"));
    private static volatile Consumer<CrossReverieCue> receiver=cue->{};
    public static void setReceiver(Consumer<CrossReverieCue> handler){receiver=handler;}
    public static final StreamCodec<FriendlyByteBuf,CrossReverieCue> CODEC=new StreamCodec<>(){
        @Override public CrossReverieCue decode(FriendlyByteBuf b){
            int caster=b.readVarInt(),nonce=b.readInt(),page=b.readVarInt(),phase=b.readVarInt();
            double x=b.readDouble(),y=b.readDouble(),z=b.readDouble();int ticks=b.readVarInt();float radius=b.readFloat();
            if(caster<0||page<0||page>=Page.values().length||phase<0||phase>3||ticks<0||ticks>200
                ||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(radius)||radius<0||radius>64)
                throw new IllegalArgumentException("cross reverie cue bounds");
            return new CrossReverieCue(caster,nonce,Page.values()[page],phase,x,y,z,ticks,radius);
        }
        @Override public void encode(FriendlyByteBuf b,CrossReverieCue p){
            b.writeVarInt(p.caster);b.writeInt(p.nonce);b.writeVarInt(p.page.ordinal());b.writeVarInt(p.phase);
            b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);b.writeVarInt(p.ticks);b.writeFloat(p.radius);
        }
    };
    @Override public Type<CrossReverieCue> type(){return TYPE;}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(payload,context)->context.enqueueWork(()->receiver.accept(payload)));
    }
    static void send(ServerPlayer p,Page page,int nonce,int phase,Vec3 at,int duration,float r){
        var cue=new CrossReverieCue(p.getId(),nonce,page,phase,at.x,at.y,at.z,duration,r);
        PacketDistributor.sendToPlayersNear(p.serverLevel(),p,at.x,at.y,at.z,128,cue);
        PacketDistributor.sendToPlayer(p,cue);
    }
}
