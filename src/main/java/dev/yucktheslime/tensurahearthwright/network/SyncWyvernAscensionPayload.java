package dev.yucktheslime.tensurahearthwright.network;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension.Visual;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.UUID;

/** Clientbound only. UUID check prevents recycled entity IDs accepting stale snapshots. */
public record SyncWyvernAscensionPayload(int entityId,UUID uuid,Visual visual) implements CustomPacketPayload {
    public static final Type<SyncWyvernAscensionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","wyvern_ascension_visual"));
    public static final StreamCodec<FriendlyByteBuf,SyncWyvernAscensionPayload> STREAM_CODEC=new StreamCodec<>(){
        public SyncWyvernAscensionPayload decode(FriendlyByteBuf b){
            return new SyncWyvernAscensionPayload(b.readVarInt(),b.readUUID(),new Visual(b.readBoolean(),b.readBoolean(),b.readFloat(),b.readBoolean()));
        }
        public void encode(FriendlyByteBuf b,SyncWyvernAscensionPayload p){
            b.writeVarInt(p.entityId);b.writeUUID(p.uuid);b.writeBoolean(p.visual.rename());b.writeBoolean(p.visual.ascended());
            b.writeFloat(p.visual.renderSize());b.writeBoolean(p.visual.humanoid());
        }
    };
    public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void receive(SyncWyvernAscensionPayload p,IPayloadContext c){
        if(c.flow().isServerbound())return;
        c.enqueueWork(()->{
            if(!c.player().level().isClientSide)return;
            if(c.player().level().getEntity(p.entityId) instanceof LivingEntity e&&e.getUUID().equals(p.uuid))
                IafWyvernAscension.acceptVisual(e,p.visual);
        });
    }
    private static SyncWyvernAscensionPayload of(LivingEntity e){return new SyncWyvernAscensionPayload(e.getId(),e.getUUID(),IafWyvernAscension.visual(e));}
    public static void send(ServerPlayer p,LivingEntity e){PacketDistributor.sendToPlayer(p,of(e));}
    public static void broadcast(LivingEntity e){if(!e.level().isClientSide)PacketDistributor.sendToPlayersTrackingEntity(e,of(e));}
}
