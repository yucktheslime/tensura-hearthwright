package dev.yucktheslime.tensurahearthwright.network;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.social.SubordinateOrders;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import dev.yucktheslime.tensurahearthwright.compat.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;
import java.util.List;
import java.util.Set;

/** Fixed actions with actor-scoped owner validation, not a generic command proxy. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public record SubordinateUiPayload(UUID actor,String action,BlockPos hut,BlockPos ore,int workOrder) implements CustomPacketPayload {
    public static final Type<SubordinateUiPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"subordinate_order_ui"));
    public static final StreamCodec<RegistryFriendlyByteBuf,SubordinateUiPayload> CODEC=StreamCodec.of(
        (b,p)->{b.writeUUID(p.actor);b.writeUtf(p.action,32);b.writeBlockPos(p.hut);b.writeBlockPos(p.ore);b.writeVarInt(p.workOrder);},
        b->new SubordinateUiPayload(b.readUUID(),b.readUtf(32),b.readBlockPos(),b.readBlockPos(),b.readVarInt()));
    @Override public Type<SubordinateUiPayload> type(){return TYPE;}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("1");
        r.playToServer(TYPE,CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer owner)p.handle(owner);}));
        r.playToClient(SubordinateViewPayload.TYPE,SubordinateViewPayload.CODEC,(p,c)->c.enqueueWork(()->SubordinateViewPayload.receive(p)));
    }
    private static final String[] EMPLOYMENT={NativeMcaColonyJobs.ROOT,"hearthwright_native_builder","hearthwright_native_miner","hearthwright_native_guard"};
    private static boolean ownsEmployment(ServerPlayer p,LivingEntity actor){
        for(String key:EMPLOYMENT)if(actor.getPersistentData().contains(key)){
            var n=actor.getPersistentData().getCompound(key);if(n.hasUUID("owner")&&p.getUUID().equals(n.getUUID("owner")))return true;
        }
        return false;
    }
    private static boolean mayAssign(ServerPlayer p,LivingEntity actor){
        return actor instanceof Mob mob&&!mob.isNoAi()&&mob.getTarget()==null
            &&HumanoidSocialGate.canUseHumanoidSocial(actor)&&actor.hasLineOfSight(p)
            &&McaBridge.getFollowingPlayerUuid(actor).isEmpty();
    }
    private static final java.util.Map<ServerPlayer,Long> LAST_QUERY=new java.util.WeakHashMap<>(),LAST_ACTION=new java.util.WeakHashMap<>();
    private void handle(ServerPlayer owner){
        boolean query="view".equals(action)||"work_view".equals(action);
        {
            long now=owner.serverLevel().getGameTime();var clock=query?LAST_QUERY:LAST_ACTION;Long prev=clock.get(owner);
            // Client refreshes are bounded; real actions still receive immediate confirmation.
            if(prev!=null&&now>=prev&&now-prev<5)return;
            clock.put(owner,now);
        }
        LivingEntity npc=owner.serverLevel().getEntity(actor) instanceof LivingEntity e?e:null;
        if(!SubordinateOrders.authorized(owner,npc,8)||!owner.hasLineOfSight(npc)){
            PacketDistributor.sendToPlayer(owner,new SubordinateViewPayload(actor,false,false,"",List.of()));return;
        }
        boolean colony=NativeMcaColonyJobs.available();
        String status="";
        if(!"view".equals(action)&&!"work_view".equals(action)){
            boolean ok=switch(action){
                case "follow","stay","protect","inventory","free" -> SubordinateOrders.order(owner,npc,action);
                case "release_work" -> colony&&ownsEmployment(owner,npc)&&(NativeMcaColonyJobs.release(owner,npc)
                    ||NativeMcaBuilderJobs.release(owner,npc)||NativeMcaMinerJobs.release(owner,npc)||NativeMcaGuardJobs.release(owner,npc));
                case "builder","builder_auto" -> colony&&mayAssign(owner,npc)&&owner.serverLevel().hasChunkAt(hut)
                    &&NativeMineColoniesWorkOrders.available(owner,npc).stream().anyMatch(o->o.orderId()==workOrder&&!o.claimed())
                    &&("builder_auto".equals(action)?NativeMcaBuilderJobs.assignAuto(owner,npc,hut,workOrder):NativeMcaBuilderJobs.assign(owner,npc,hut,workOrder));
                case "miner" -> colony&&mayAssign(owner,npc)&&owner.serverLevel().hasChunkAt(hut)&&owner.serverLevel().hasChunkAt(ore)&&NativeMcaMinerJobs.assign(owner,npc,hut,ore);
                case "guard" -> colony&&mayAssign(owner,npc)&&owner.serverLevel().hasChunkAt(hut)&&NativeMcaGuardJobs.assign(owner,npc,hut);
                case "farmer","forester","fisher" -> colony&&mayAssign(owner,npc)&&owner.serverLevel().hasChunkAt(hut)
                    &&NativeMcaColonyJobs.assign(owner,npc,hut,NativeMcaColonyJobs.Work.valueOf(action.toUpperCase(java.util.Locale.ROOT)));
                default -> false;
            };
            status=ok?"Order accepted.":"Order refused: verify ownership, permissions, free chore and loaded workplace.";
        }
        List<SubordinateViewPayload.WorkOrder> orders=colony&&Set.of("work_view","builder","builder_auto","miner","guard","farmer","forester","fisher","release_work").contains(action)?NativeMineColoniesWorkOrders.available(owner,npc).stream().limit(32)
            .map(o->new SubordinateViewPayload.WorkOrder(o.orderId(),o.location(),o.targetLevel(),o.kind(),o.claimed())).toList():List.of();
        PacketDistributor.sendToPlayer(owner,new SubordinateViewPayload(actor,true,colony,status,orders));
    }
}
