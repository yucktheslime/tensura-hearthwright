package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem;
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

/** Server-to-client cue only. No client packet can spend a supply or cause damage. */
public record HerSummonCastPayload(int actor,EarthItem kind,int phase,int length,Vec3 from,Vec3 to) implements CustomPacketPayload{
    public static final Type<HerSummonCastPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","her_summon_cast"));
    private static Consumer<HerSummonCastPayload> client=p->{};
    public static void setReceiver(Consumer<HerSummonCastPayload> receiver){client=receiver;}
    public static final StreamCodec<FriendlyByteBuf,HerSummonCastPayload> CODEC=new StreamCodec<>(){
        public HerSummonCastPayload decode(FriendlyByteBuf b){
            int id=b.readVarInt(),k=b.readVarInt(),phase=b.readVarInt(),duration=b.readVarInt();Vec3 a=read(b),z=read(b);
            if(k<0||k>=EarthItem.values().length||phase<0||phase>1||duration<1||duration>80||!finite(a)||!finite(z)||a.distanceToSqr(z)>1600)throw new IllegalArgumentException("invalid Her Summon cue");
            return new HerSummonCastPayload(id,EarthItem.values()[k],phase,duration,a,z);
        }
        public void encode(FriendlyByteBuf b,HerSummonCastPayload p){b.writeVarInt(p.actor);b.writeVarInt(p.kind.ordinal());b.writeVarInt(p.phase);b.writeVarInt(p.length);write(b,p.from);write(b,p.to);}
        private boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
        private Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
        private void write(FriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
    };
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(PayloadRegistrar r){r.playToClient(TYPE,CODEC,(p,c)->c.enqueueWork(()->client.accept(p)));}
    public static void send(ServerLevel level,LivingEntity actor,EarthItem kind,int phase,int length,Vec3 from,Vec3 to){
        PacketDistributor.sendToPlayersNear(level,null,from.x,from.y,from.z,128,new HerSummonCastPayload(actor.getId(),kind,phase,length,from,to));
    }
}
