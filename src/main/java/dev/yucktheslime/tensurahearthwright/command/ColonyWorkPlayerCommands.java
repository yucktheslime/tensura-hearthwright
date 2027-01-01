package dev.yucktheslime.tensurahearthwright.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.*;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.Comparator;

/** No OP escalation, selector, proxy player or native citizen record. Point at an actual MCA adult
 * and use the survival admission action; every backend repeats the actual colony permissions. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class ColonyWorkPlayerCommands {
    private ColonyWorkPlayerCommands(){}
    private static final double REACH=6;
    private record Hit(LivingEntity actor,double distance){}
    private static LivingEntity target(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator())return null;
        Vec3 from=p.getEyePosition(),to=from.add(p.getLookAngle().scale(REACH));
        AABB bounds=new AABB(from,to).inflate(1);
        // Take the nearest real living body along the ray, not the nearest eligible actor
        // through another NPC. Server line of sight and distance must also agree.
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,bounds,e->e!=p&&e.isAlive()&&e.isPickable())
            .stream().map(e->new Hit(e,e.getBoundingBox().inflate(.12).clip(from,to).map(from::distanceToSqr).orElse(Double.POSITIVE_INFINITY)))
            .filter(h->Double.isFinite(h.distance)&&h.distance<=REACH*REACH)
            .min(Comparator.comparingDouble(Hit::distance)).map(Hit::actor)
            .filter(e->p.distanceToSqr(e)<=64&&p.hasLineOfSight(e)&&McaBridge.isMcaVillagerAdult(e)).orElse(null);
    }
    private static boolean mayHire(ServerPlayer p,LivingEntity actor){
        if(!(actor instanceof Mob mob)||!actor.isAlive()||mob.isNoAi()||mob.getTarget()!=null
                ||!HumanoidSocialGate.canUseHumanoidSocial(actor)||!actor.hasLineOfSight(p)
                ||McaBridge.getFollowingPlayerUuid(actor).isPresent())return false;
        if(actor instanceof OwnableEntity pet&&pet.getOwnerUUID()!=null&&!p.getUUID().equals(pet.getOwnerUUID()))return false;
        boolean named=TensuraBridge.isNamedBy(actor,p.getUUID());
        // Existing permanent, temporary or summoner ownership must not be stolen. Unknown
        // native ownership also fails closed via this verified bridge; owner may name directly.
        // Explicit conservative Hearthwright trust requirement for non-OP admission;
        // not a claim about MCA's configurable general interaction threshold.
        return ColonyPlayerAdmissionPolicy.permits(named,!named&&TensuraBridge.protectedGuardTarget(actor),
            McaBridge.isSpouseOrChildOf(actor,p.getUUID()),McaBridge.getHearts(actor,p));
    }
    private static boolean ownsEmployment(ServerPlayer p,LivingEntity actor){
        for(String key:new String[]{NativeMcaColonyJobs.ROOT,"hearthwright_native_builder","hearthwright_native_miner","hearthwright_native_guard"}){
            if(actor.getPersistentData().contains(key)){
                var t=actor.getPersistentData().getCompound(key);
                return t.hasUUID("owner")&&p.getUUID().equals(t.getUUID("owner"));
            }
        }
        return false;
    }
    private static int result(ServerPlayer p,boolean ok){
        p.displayClientMessage(Component.literal(ok?"MCA colony work updated.":"Not assigned: look at an adult friendly/owned MCA villager, stop following/other jobs, and verify native colony permissions and workplace."),false);return ok?1:0;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!NativeMcaColonyJobs.available())return;
        var root=Commands.literal("colony-work");
        var choices=Commands.argument("hut",BlockPosArgument.blockPos());
        for(var work:NativeMcaColonyJobs.Work.values()){
            choices.then(Commands.literal(work.name().toLowerCase(java.util.Locale.ROOT)).executes(c->{
                var player=c.getSource().getPlayerOrException();var actor=target(player);
                return result(player,mayHire(player,actor)&&NativeMcaColonyJobs.assign(player,actor,BlockPosArgument.getLoadedBlockPos(c,"hut"),work));
            }));
        }
        root.then(Commands.literal("assign").then(choices));
        for(boolean auto:new boolean[]{false,true}){
            root.then(Commands.literal(auto?"builder-auto":"builder").then(Commands.argument("hut",BlockPosArgument.blockPos()).then(Commands.argument("order",IntegerArgumentType.integer(1)).executes(c->{
                var p=c.getSource().getPlayerOrException();var actor=target(p);
                if(!mayHire(p,actor))return result(p,false);
                var hut=BlockPosArgument.getLoadedBlockPos(c,"hut");int id=IntegerArgumentType.getInteger(c,"order");
                return result(p,auto?NativeMcaBuilderJobs.assignAuto(p,actor,hut,id):NativeMcaBuilderJobs.assign(p,actor,hut,id));
            }))));
        }
        root.then(Commands.literal("miner").then(Commands.argument("hut",BlockPosArgument.blockPos()).then(Commands.argument("ore",BlockPosArgument.blockPos()).executes(c->{
            var p=c.getSource().getPlayerOrException();var actor=target(p);
            return result(p,mayHire(p,actor)&&NativeMcaMinerJobs.assign(p,actor,BlockPosArgument.getLoadedBlockPos(c,"hut"),BlockPosArgument.getLoadedBlockPos(c,"ore")));
        }))));
        root.then(Commands.literal("guard").then(Commands.argument("hut",BlockPosArgument.blockPos()).executes(c->{
            var p=c.getSource().getPlayerOrException();var actor=target(p);
            return result(p,mayHire(p,actor)&&NativeMcaGuardJobs.assign(p,actor,BlockPosArgument.getLoadedBlockPos(c,"hut")));
        })));
        root.then(Commands.literal("release").executes(c->{
            var p=c.getSource().getPlayerOrException();var actor=target(p);
            boolean ok=actor!=null&&ownsEmployment(p,actor)&&(NativeMcaColonyJobs.release(p,actor)||NativeMcaBuilderJobs.release(p,actor)||NativeMcaMinerJobs.release(p,actor)||NativeMcaGuardJobs.release(p,actor));
            return result(p,ok);
        }));
        root.then(Commands.literal("orders").executes(c->{
            var p=c.getSource().getPlayerOrException();var actor=target(p);
            if(actor==null||(!mayHire(p,actor)&&!ownsEmployment(p,actor)))return result(p,false);
            var orders=NativeMineColoniesWorkOrders.available(p,actor);
            if(orders.isEmpty())p.displayClientMessage(Component.literal("No authorized native work orders in this MCA villager's colony."),false);
            orders.stream().limit(32).forEach(o->p.displayClientMessage(Component.literal("#"+o.orderId()+" "+o.kind()+" at "+o.location().toShortString()+" (level "+o.targetLevel()+")"+(o.claimed()?" — claimed":"")),false));
            return orders.size();
        }));
        root.then(Commands.literal("status").executes(c->{
            var p=c.getSource().getPlayerOrException();var actor=target(p);
            if(actor==null||!ownsEmployment(p,actor))return result(p,false);
            for(String key:new String[]{NativeMcaColonyJobs.ROOT,"hearthwright_native_builder","hearthwright_native_miner","hearthwright_native_guard"}){
                if(!actor.getPersistentData().contains(key))continue;
                var t=actor.getPersistentData().getCompound(key);String status=t.getString("status");
                if(status.isBlank())status=t.getBoolean("paused")?"Paused":t.getString("job")+" assigned";
                p.displayClientMessage(Component.literal(actor.getName().getString()+": "+status),false);return 1;
            }
            return 0;
        }));
        event.getDispatcher().register(Commands.literal("hearthwright").then(root));
    }
}
