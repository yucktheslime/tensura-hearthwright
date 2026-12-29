package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.UUID;
import java.util.function.Consumer;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** A short, cosmetic-only confirmation of a native accepted hurt call, never an
 * instruction to damage, slow, move or kill. UUID protects against reused entity IDs. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public record CrossReverieHitCue(int caster,int nonce,Page page,int target,UUID uuid,double x,double y,double z,
                                 float width,float height,boolean survived,int coldTicks) implements CustomPacketPayload {
    public static final int MAX_PER_CAST=10;
    public static final Type<CrossReverieHitCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_hit_cue"));
    private static volatile Consumer<CrossReverieHitCue> receiver=cue->{};
    public static void setReceiver(Consumer<CrossReverieHitCue> handler){receiver=handler;}
    public static final StreamCodec<FriendlyByteBuf,CrossReverieHitCue> CODEC=new StreamCodec<>(){
        @Override public CrossReverieHitCue decode(FriendlyByteBuf b){
            int c=b.readVarInt(),n=b.readInt(),p=b.readVarInt(),target=b.readVarInt();
            UUID uuid=b.readUUID();double x=b.readDouble(),y=b.readDouble(),z=b.readDouble();float w=b.readFloat(),h=b.readFloat();boolean survived=b.readBoolean();int coldTicks=b.readVarInt();
            if(c<0||target<0||p<0||p>=Page.values().length||Page.values()[p]==Page.FLIGHT
                ||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(w)||!Float.isFinite(h)
                ||w<.2f||w>8||h<.2f||h>12||coldTicks< -80||coldTicks>120)throw new IllegalArgumentException("cross reverie hit cue bounds");
            return new CrossReverieHitCue(c,n,Page.values()[p],target,uuid,x,y,z,w,h,survived,coldTicks);
        }
        @Override public void encode(FriendlyByteBuf b,CrossReverieHitCue p){
            b.writeVarInt(p.caster);b.writeInt(p.nonce);b.writeVarInt(p.page.ordinal());b.writeVarInt(p.target);b.writeUUID(p.uuid);
            b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);b.writeFloat(p.width);b.writeFloat(p.height);b.writeBoolean(p.survived);b.writeVarInt(p.coldTicks);
        }
    };
    @Override public Type<CrossReverieHitCue> type(){return TYPE;}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(payload,context)->context.enqueueWork(()->receiver.accept(payload)));
    }
    static void send(ServerPlayer p,Page page,int nonce,LivingEntity target){
        send(p,page,nonce,target,0);
    }
    static void send(ServerPlayer p,Page page,int nonce,LivingEntity target,int coldTicks){
        float width=Math.max(.2f,Math.min(8,target.getBbWidth())),height=Math.max(.2f,Math.min(12,target.getBbHeight()));
        var cue=new CrossReverieHitCue(p.getId(),nonce,page,target.getId(),target.getUUID(),target.getX(),target.getY(),target.getZ(),width,height,target.isAlive(),coldTicks);
        PacketDistributor.sendToPlayersNear(p.serverLevel(),p,cue.x,cue.y,cue.z,96,cue);
        PacketDistributor.sendToPlayer(p,cue);
    }
}
