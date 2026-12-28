package dev.yucktheslime.tensurahearthwright.network;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Private per-player tab capability and the real, permission-filtered native orders. */
public record SubordinateViewPayload(UUID actor,boolean authorized,boolean colony,String status,List<WorkOrder> orders) implements CustomPacketPayload{
    public record WorkOrder(int id,BlockPos position,int targetLevel,String kind,boolean claimed){}
    private static Consumer<SubordinateViewPayload> receiver=x->{};
    public static void setReceiver(Consumer<SubordinateViewPayload> r){receiver=r;}
    public static void receive(SubordinateViewPayload p){receiver.accept(p);}
    public static final Type<SubordinateViewPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"subordinate_view_ui"));
    public static final StreamCodec<RegistryFriendlyByteBuf,SubordinateViewPayload> CODEC=StreamCodec.of(
        (b,p)->{b.writeUUID(p.actor);b.writeBoolean(p.authorized);b.writeBoolean(p.colony);b.writeUtf(p.status,256);
            b.writeVarInt(p.orders.size());for(var o:p.orders){b.writeVarInt(o.id);b.writeBlockPos(o.position);b.writeVarInt(o.targetLevel);b.writeUtf(o.kind.length()>64?o.kind.substring(0,64):o.kind,64);b.writeBoolean(o.claimed);}},
        b->{UUID actor=b.readUUID();boolean authorized=b.readBoolean(),colony=b.readBoolean();String status=b.readUtf(256);
            int n=b.readVarInt();if(n<0||n>32)throw new IllegalArgumentException("Invalid work order count");
            List<WorkOrder> orders=new ArrayList<>(n);for(int i=0;i<n;i++)orders.add(new WorkOrder(b.readVarInt(),b.readBlockPos(),b.readVarInt(),b.readUtf(64),b.readBoolean()));
            return new SubordinateViewPayload(actor,authorized,colony,status,List.copyOf(orders));});
    @Override public Type<SubordinateViewPayload> type(){return TYPE;}
}
