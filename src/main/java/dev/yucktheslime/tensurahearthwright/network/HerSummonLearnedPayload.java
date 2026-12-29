package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.LearnedMove;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.function.Consumer;

/** Server-to-client cue only. No client packet can cast a learned attack or cause damage. */
public record HerSummonLearnedPayload(int actor,LearnedMove kind,int phase,int length,Vec3 from,Vec3 to) implements CustomPacketPayload{
    public static final Type<HerSummonLearnedPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","her_summon_learned"));
    private static Consumer<HerSummonLearnedPayload> client=p->{};
    public static void setReceiver(Consumer<HerSummonLearnedPayload> receiver){client=receiver;}
    public static final StreamCodec<FriendlyByteBuf,HerSummonLearnedPayload> CODEC=new StreamCodec<>(){
        public HerSummonLearnedPayload decode(FriendlyByteBuf b){
            int id=b.readVarInt(),k=b.readVarInt(),phase=b.readVarInt(),duration=b.readVarInt();Vec3 a=read(b),z=read(b);
            if(k<0||k>=LearnedMove.values().length||phase<0||phase>1||duration<1||duration>80||!finite(a)||!finite(z)||a.distanceToSqr(z)>1600)throw new IllegalArgumentException("invalid Her Summon learned cue");
            return new HerSummonLearnedPayload(id,LearnedMove.values()[k],phase,duration,a,z);
        }
        public void encode(FriendlyByteBuf b,HerSummonLearnedPayload p){b.writeVarInt(p.actor);b.writeVarInt(p.kind.ordinal());b.writeVarInt(p.phase);b.writeVarInt(p.length);write(b,p.from);write(b,p.to);}
        private boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
        private Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
        private void write(FriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
    };
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(PayloadRegistrar r){r.playToClient(TYPE,CODEC,(p,c)->c.enqueueWork(()->client.accept(p)));}
    public static void send(ServerLevel level,LivingEntity actor,LearnedMove kind,int phase,int length,Vec3 from,Vec3 to){
        PacketDistributor.sendToPlayersNear(level,null,from.x,from.y,from.z,128,new HerSummonLearnedPayload(actor.getId(),kind,phase,length,from,to));
    }
}
