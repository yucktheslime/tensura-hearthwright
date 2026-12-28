package dev.yucktheslime.tensurahearthwright.compat;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingMiner;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Chore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.common.ItemAbilities;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Optional MineColonies MCA miner adapter: one explicitly marked ore target at a built
 * native miner hut. No native citizen, fake shaft progression, chunk loading or excavation.
 * Only a genuinely removed authorized ore block earns one native work reward.
 */
public final class NativeMcaMinerJobs {
    public static final String ROOT="hearthwright_native_miner";
    private static final int RADIUS=24;
    private NativeMcaMinerJobs(){}
    public static boolean assigned(LivingEntity worker){return worker!=null&&worker.getPersistentData().contains(ROOT);}
    private static boolean adult(LivingEntity w){return w instanceof VillagerEntityMCA&&w.isAlive()&&McaBridge.isMcaVillagerAdult(w);}
    private static boolean permissions(IColony colony,ServerPlayer p){
        return p!=null&&p.isAlive()&&!p.isSpectator()&&colony.getPermissions().hasPermission(p,Action.MANAGE_HUTS)
                &&colony.getPermissions().hasPermission(p,Action.BREAK_BLOCKS);
    }
    private static boolean inColony(IColony c,ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&c.isCoordInColony(l,p);}
    private static boolean within(BuildingMiner mine,ServerLevel level,BlockPos target){
        try{
            BlockPos ladder=mine.getLadderLocation();
            if(ladder==null||!level.hasChunkAt(target))return false;
            long dx=(long)target.getX()-ladder.getX(),dz=(long)target.getZ()-ladder.getZ();
            return dx*dx+dz*dz<=RADIUS*RADIUS&&target.getY()>=mine.getDepthLimit(level)&&target.getY()<=ladder.getY()+2;
        }catch(RuntimeException malformedHut){return false;}
    }
    private static boolean permittedOre(ServerLevel level,BlockPos pos){
        return level.hasChunkAt(pos)&&level.getBlockState(pos).is(Tags.Blocks.ORES)&&!level.getBlockState(pos).hasBlockEntity()
                &&level.getBlockState(pos).getDestroySpeed(level,pos)>=0;
    }
    private static void store(VillagerEntityMCA worker,CompoundTag t,String status){t.putString("status",status);worker.getPersistentData().put(ROOT,t);}
    public static boolean assign(ServerPlayer owner,LivingEntity worker,BlockPos hut,BlockPos target){
        if(owner==null||!adult(worker)||worker.getPersistentData().contains("hearthwright_native_guard")||assigned(worker)||NativeMcaColonyJobs.assigned(worker)||NativeMcaBuilderJobs.assigned(worker)
                ||!(worker.level() instanceof ServerLevel level)||owner.level()!=level||owner.distanceToSqr(worker)>64
                ||!level.hasChunkAt(hut)||!permittedOre(level,target))return false;
        var npc=(VillagerEntityMCA)worker;
        if(npc.getVillagerBrain().getCurrentJob()!=Chore.NONE)return false;
        IColony colony=IColonyManager.getInstance().getColonyByPosFromWorld(level,hut);
        if(colony==null||!permissions(colony,owner)||!inColony(colony,level,worker.blockPosition())||!inColony(colony,level,target)
                ||!(colony.getServerBuildingManager().getBuilding(hut) instanceof BuildingMiner mine)||!mine.isBuilt()||!mine.getAllAssignedCitizen().isEmpty()
                ||!within(mine,level,target))return false;
        CompoundTag t=new CompoundTag();t.putUUID("owner",owner.getUUID());t.putInt("colony",colony.getID());t.putLong("hut",hut.asLong());
        t.putLong("target",target.asLong());t.putString("dimension",level.dimension().location().toString());
        t.putString("ore",BuiltInRegistries.BLOCK.getKey(level.getBlockState(target).getBlock()).toString());
        store(npc,t,"assigned");return true;
    }
    private static boolean clear(LivingEntity worker){worker.getPersistentData().remove(ROOT);return true;}
    public static boolean release(ServerPlayer owner,LivingEntity worker) {
        if(owner==null||!assigned(worker)||worker.level()!=owner.level()||owner.distanceToSqr(worker)>64)return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        return t.hasUUID("owner")&&t.getUUID("owner").equals(owner.getUUID())&&clear(worker);
    }
    private static boolean visible(VillagerEntityMCA npc,ServerLevel level,BlockPos target){
        BlockHitResult hit=level.clip(new ClipContext(npc.getEyePosition(),Vec3.atCenterOf(target),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,npc));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(target);
    }
    private static void approach(VillagerEntityMCA npc,ServerLevel level,BlockPos target){
        BlockPos best=null;double d=Double.MAX_VALUE;
        for(Direction dir:Direction.Plane.HORIZONTAL){
            BlockPos p=target.relative(dir);
            if(!level.hasChunkAt(p)||!level.getBlockState(p).getCollisionShape(level,p).isEmpty()
                    ||!level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()
                    ||!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))continue;
            double nd=Vec3.atBottomCenterOf(p).distanceToSqr(npc.position());if(nd<d){best=p;d=nd;}
        }
        if(best!=null)npc.getNavigation().moveTo(best.getX()+.5,best.getY(),best.getZ()+.5,1.0);
    }
    /** Called from the real server entity tick only when assigned. Test harness calls with actual native ore and tool. */
    public static void tick(LivingEntity worker){
        try{tickInternal(worker);}catch(RuntimeException ex){
            if(worker instanceof VillagerEntityMCA npc&&assigned(worker)){
                CompoundTag t=npc.getPersistentData().getCompound(ROOT);store(npc,t,"paused — mining error");
                dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.warn("MCA marked ore worker paused",ex);
            }
        }
    }
    private static void tickInternal(LivingEntity worker){
        if(!assigned(worker)||!adult(worker)||!(worker.level() instanceof ServerLevel level))return;
        var npc=(VillagerEntityMCA)worker;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(!t.hasUUID("owner")||!t.getString("dimension").equals(level.dimension().location().toString()))return;
        if(npc.getVillagerBrain().getCurrentJob()!=Chore.NONE){clear(worker);return;}
        ServerPlayer owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        IColony colony=IColonyManager.getInstance().getColonyByWorld(t.getInt("colony"),level);
        BlockPos hut=BlockPos.of(t.getLong("hut")),target=BlockPos.of(t.getLong("target"));
        if(colony==null||owner==null||owner.level()!=level||!permissions(colony,owner)||!inColony(colony,level,worker.blockPosition())
                ||!inColony(colony,level,hut)||!inColony(colony,level,target)
                ||!(colony.getServerBuildingManager().getBuilding(hut) instanceof BuildingMiner mine)||!mine.isBuilt()
                ||!mine.getAllAssignedCitizen().isEmpty()||!within(mine,level,target)){store(npc,t,"paused — owner/hut/ore area unavailable");return;}
        BlockState state=level.getBlockState(target);
        if(!permittedOre(level,target)||!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(t.getString("ore"))){clear(worker);return;}
        var tool=npc.getMainHandItem();
        if(!tool.canPerformAction(ItemAbilities.PICKAXE_DIG)||!tool.isCorrectToolForDrops(state)){store(npc,t,"waiting for correct pickaxe");return;}
        if(npc.distanceToSqr(Vec3.atCenterOf(target))>16||!visible(npc,level,target)){
            t.putInt("progress",0);approach(npc,level,target);store(npc,t,"walking to marked ore");return;
        }
        npc.getNavigation().stop();
        // Tool hardness timing (progress is never paid until the actual block is removed).
        int needed=Math.max(1,Math.min(200, (int)Math.ceil(state.getDestroySpeed(level,target)*30.0/Math.max(1f,tool.getDestroySpeed(state))/10.0)));
        int progress=t.getInt("progress")+1;
        npc.swing(InteractionHand.MAIN_HAND);
        if(progress<needed){t.putInt("progress",progress);store(npc,t,"mining");return;}
        var event=new BlockEvent.BreakEvent(level,target,state,owner);
        if(NeoForge.EVENT_BUS.post(event).isCanceled()||!state.equals(level.getBlockState(target))){t.putInt("progress",0);store(npc,t,"break permission denied or target changed");return;}
        var search=new AABB(target).inflate(1.5);
        Set<UUID> previous=level.getEntitiesOfClass(ItemEntity.class,search).stream().map(ItemEntity::getUUID).collect(Collectors.toSet());
        if(!level.destroyBlock(target,false,npc)||state.equals(level.getBlockState(target))){t.putInt("progress",0);store(npc,t,"ore not removed");return;}
        // A real native drop calculation and Forge hooks, with the actor's actual equipped tool.
        Block.dropResources(state,level,target,null,npc,tool);
        tool.hurtAndBreak(1,npc,EquipmentSlot.MAINHAND);
        for(ItemEntity drop:level.getEntitiesOfClass(ItemEntity.class,search)){
            if(previous.contains(drop.getUUID())||!drop.isAlive())continue;
            var left=npc.getInventory().addItem(drop.getItem().copy());
            if(left.isEmpty())drop.discard();else drop.setItem(left);
        }
        clear(worker); // one completed marked ore, never chain-pay after unload/replay
        NpcProgression.confirmedNativeMiner(npc);
    }
}
