package dev.yucktheslime.tensurahearthwright.compat;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.api.RotationMirror;
import com.ldtteam.structurize.placement.IPlacementContext;
import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import com.ldtteam.structurize.util.BlockInfo;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.workorders.WorkOrderType;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingBuilder;
import com.minecolonies.core.colony.workorders.WorkOrderBuilding;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Chore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.Function;

/**
 * MCA-only native builder-work-order pilot, loaded only when exact optional mods are present.
 * Places available standard single blocks using Structurize's own placement handler and item
 * requirements. No fake citizens, no creative placement, no destructive clearing; unsupported
 * placeholders, block entities, multi-block arrangements and obstructed sites pause the order.
 * Does not mark a structure complete until every blueprint cell is independently verified.
 */
public final class NativeMcaBuilderJobs {
    private NativeMcaBuilderJobs(){}
    public static final String ROOT="hearthwright_native_builder";
    private static final int MAX_CELLS=32768, SCAN=96;
    private static final double REACH_SQUARED=25.0;
    private record Assignment(IColony colony,BuildingBuilder builder,WorkOrderBuilding order,IBuilding target,ServerPlayer owner){}
    private record PlacementContext(Level level,Blueprint blueprint,BlockPos center) implements IPlacementContext {
        public RotationMirror getRotationMirror(){return blueprint.getRotationMirror();}
        public boolean fancyPlacement(){return false;}
        public BlockState getSolidBlockForPos(BlockPos pos,Function<BlockPos,BlockState> getter){return getter.apply(pos);}
        public BlockPos getCenterPos(){return center;}
        public Blueprint getBluePrint(){return blueprint;}
    }
    public static boolean assigned(LivingEntity e){return e.getPersistentData().contains(ROOT);}
    private static boolean adult(LivingEntity e){return e instanceof VillagerEntityMCA&&McaBridge.isMcaVillagerAdult(e)&&e.isAlive();}
    private static boolean permissions(IColony colony,ServerPlayer p){
        var perms=colony.getPermissions();
        return p!=null&&!p.isSpectator()&&perms.hasPermission(p,Action.MANAGE_HUTS)
             &&perms.hasPermission(p,Action.PLACE_BLOCKS)&&perms.hasPermission(p,Action.BREAK_BLOCKS);
    }
    private static boolean inColony(IColony colony,ServerLevel level,BlockPos pos){
        return level.hasChunkAt(pos)&&colony.isCoordInColony(level,pos);
    }
    public static boolean assign(ServerPlayer owner,LivingEntity worker,BlockPos hut,int id){
        if(owner==null||!adult(worker)||worker.getPersistentData().contains("hearthwright_native_guard")||assigned(worker)||NativeMcaColonyJobs.assigned(worker)||NativeMcaMinerJobs.assigned(worker)
                ||!(worker.level() instanceof ServerLevel level)||owner.level()!=level||owner.distanceToSqr(worker)>64
                ||!level.hasChunkAt(hut)||worker.blockPosition().distSqr(hut)>32*32)return false;
        var m=(VillagerEntityMCA)worker;
        if(m.isNoAi()||m.getVillagerBrain().getCurrentJob()!=Chore.NONE)return false;
        IColony c=IColonyManager.getInstance().getColonyByPosFromWorld(level,hut);
        if(c==null||!permissions(c,owner)||!inColony(c,level,m.blockPosition()))return false;
        if(!(c.getServerBuildingManager().getBuilding(hut) instanceof BuildingBuilder builder)
                ||builder.hasWorkOrder()||!builder.getAllAssignedCitizen().isEmpty())return false;
        var candidate=c.getWorkManager().getWorkOrder(id);
        if(candidate==null||candidate.getClass()!=WorkOrderBuilding.class)return false;
        var order=(WorkOrderBuilding)candidate;
        if(!eligibleOrder(c,level,builder,order))return false;
        if(!inColony(c,level,order.getLocation())||c.getServerBuildingManager().getBuilding(order.getLocation())==null)return false;
        order.setClaimedBy(hut);builder.setWorkOrder(order);c.getWorkManager().setDirty(true);builder.markDirty();c.markDirty();
        CompoundTag t=new CompoundTag();t.putUUID("owner",owner.getUUID());t.putInt("colony",c.getID());
        t.putInt("order",id);t.putLong("hut",hut.asLong());t.putString("dimension",level.dimension().location().toString());
        t.putString("order_identity",orderIdentity(order));
        worker.getPersistentData().put(ROOT,t);return true;
    }
    /** Explicit opt-in: finish the initial real order, then keep employment and claim only
     * subsequent valid native orders from the same registered builder hut. */
    public static boolean assignAuto(ServerPlayer owner,LivingEntity worker,BlockPos hut,int firstOrder){
        if(!assign(owner,worker,hut,firstOrder))return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        t.putBoolean("auto",true);save(worker,t,"Automatic builder: initial native order claimed");
        return true;
    }
    private static boolean eligibleOrder(IColony c,ServerLevel level,BuildingBuilder builder,WorkOrderBuilding order){
        if(order.isClaimed()||!order.isValid(c)||!order.canBuild(builder)||order.getWorkOrderType()==WorkOrderType.REMOVE)return false;
        // Exact native WorkOrderBuilding permits a level-0 builder to build its own hut.
        // Do not treat an unbuilt hut as qualified for an unrelated order.
        if(!BuilderOrderPolicy.permitsHut(builder.isBuilt(),builder.getBuildingLevel(),order.getCurrentLevel(),order.getTargetLevel(),
                builder.getPosition().equals(order.getLocation()),order.getWorkOrderType()==WorkOrderType.BUILD))return false;
        return inColony(c,level,order.getLocation())&&c.getServerBuildingManager().getBuilding(order.getLocation())!=null;
    }
    private static String orderIdentity(WorkOrderBuilding order){
        return order.getLocation().asLong()+":"+order.getCurrentLevel()+":"+order.getTargetLevel()+":"+order.getWorkOrderType()+":"+order.getStructurePack()+":"+order.getStructurePath();
    }
    private static void resetIdle(CompoundTag t){
        t.putInt("order",0);
        for(String key:List.of("cursor","placed","blueprint_request","complete_in_progress","order_identity"))t.remove(key);
    }
    /** Does not acquire new employment, teleport, load chunks or waive permissions when owner is absent. */
    private static void claimNext(VillagerEntityMCA worker,ServerLevel level,CompoundTag t){
        if(!t.getBoolean("auto")||!t.hasUUID("owner")||!level.dimension().location().toString().equals(t.getString("dimension")))return;
        var owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        var c=IColonyManager.getInstance().getColonyByWorld(t.getInt("colony"),level);
        BlockPos hut=BlockPos.of(t.getLong("hut"));
        if(c==null||owner==null||owner.level()!=level||!permissions(c,owner)||worker.isNoAi()
            ||worker.getVillagerBrain().getCurrentJob()!=Chore.NONE||!inColony(c,level,hut)||!inColony(c,level,worker.blockPosition())
            ||!(c.getServerBuildingManager().getBuilding(hut) instanceof BuildingBuilder builder)
            ||builder.hasWorkOrder()||!builder.getAllAssignedCitizen().isEmpty()){
            save(worker,t,"Automatic builder paused: owner/hut/chore unavailable");return;
        }
        var next=c.getWorkManager().getWorkOrders().values().stream()
            .filter(o->o!=null&&o.getClass()==WorkOrderBuilding.class)
            .map(o->(WorkOrderBuilding)o)
            .filter(o->eligibleOrder(c,level,builder,o))
            .sorted(Comparator.comparingInt(WorkOrderBuilding::getPriority).reversed().thenComparingInt(WorkOrderBuilding::getID))
            .findFirst().orElse(null);
        if(next==null){save(worker,t,"Automatic builder waiting for a valid unclaimed native work order");return;}
        next.setClaimedBy(hut);builder.setWorkOrder(next);c.getWorkManager().setDirty(true);builder.markDirty();c.markDirty();
        resetIdle(t);t.putInt("order",next.getID());t.putString("order_identity",orderIdentity(next));save(worker,t,"Automatic builder claimed native order "+next.getID());
    }
    private static Assignment resolve(LivingEntity worker,ServerLevel level,CompoundTag t,boolean ownerRequired){
        if(!t.hasUUID("owner")||!level.dimension().location().toString().equals(t.getString("dimension")))return null;
        ServerPlayer owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        IColony colony=IColonyManager.getInstance().getColonyByWorld(t.getInt("colony"),level);
        if(colony==null||ownerRequired&&(owner==null||owner.level()!=level||!permissions(colony,owner)))return null;
        var hut=BlockPos.of(t.getLong("hut"));var found=colony.getWorkManager().getWorkOrder(t.getInt("order"));
        if(!(colony.getServerBuildingManager().getBuilding(hut) instanceof BuildingBuilder builder)
                ||found==null||found.getClass()!=WorkOrderBuilding.class)return null;
        var order=(WorkOrderBuilding)found;
        if((t.contains("order_identity")&&!t.getString("order_identity").equals(orderIdentity(order)))
            ||!order.isValid(colony)||!order.isClaimed()||!hut.equals(order.getClaimedBy())
            ||builder.getWorkOrder()!=order||!builder.getAllAssignedCitizen().isEmpty())return null;
        var target=colony.getServerBuildingManager().getBuilding(order.getLocation());
        return target==null?null:new Assignment(colony,builder,order,target,owner);
    }
    private static void save(LivingEntity worker,CompoundTag t,String status){t.putString("status",status);worker.getPersistentData().put(ROOT,t);}
    public static boolean release(ServerPlayer owner,LivingEntity worker){
        if(owner==null||!assigned(worker)||!(worker.level() instanceof ServerLevel level)||owner.level()!=level||owner.distanceToSqr(worker)>64)return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(!t.hasUUID("owner")||!owner.getUUID().equals(t.getUUID("owner")))return false;
        var a=resolve(worker,level,t,true);
        if(a==null){
            // The exact native order may have been canceled already. Clear only our own stale
            // employment record; do not touch a new claim made by someone else.
            var c=IColonyManager.getInstance().getColonyByWorld(t.getInt("colony"),level);
            if(c!=null&&!permissions(c,owner))return false;
            worker.getPersistentData().remove(ROOT);return true;
        }
        clearClaim(a);worker.getPersistentData().remove(ROOT);return true;
    }
    private static void clearClaim(Assignment a){
        a.order.setClaimedBy(null);a.builder.setWorkOrder(null);a.colony.getWorkManager().setDirty(true);a.builder.markDirty();a.colony.markDirty();
    }
    public static void workerGone(LivingEntity worker,ServerLevel level){
        if(!assigned(worker))return;
        var t=worker.getPersistentData().getCompound(ROOT);var a=resolve(worker,level,t,false);
        if(a!=null)clearClaim(a);
        worker.getPersistentData().remove(ROOT);
    }
    /** Called by the soft-loaded MCA compatibility event. Each action is bounded; no force loading. */
    public static void tick(LivingEntity worker){
        if(!assigned(worker)||!adult(worker)||!(worker.level() instanceof ServerLevel level))return;
        var npc=(VillagerEntityMCA)worker;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(t.getBoolean("auto")&&t.getInt("order")==0){
            // Only scan native orders once every five seconds per idle worker.
            if(worker.tickCount%100==Math.floorMod(worker.getId(),20))claimNext(npc,level,t);
            return;
        }
        var a=resolve(worker,level,t,true);
        if(a==null||npc.isNoAi()||npc.getVillagerBrain().getCurrentJob()!=Chore.NONE){save(worker,t,"Paused: owner/claim/site unavailable or another chore active");return;}
        if(!inColony(a.colony,level,worker.blockPosition())||!inColony(a.colony,level,a.builder.getPosition())||!inColony(a.colony,level,a.order.getLocation())){save(worker,t,"Paused: worker outside colony or workplace unavailable");return;}
        Blueprint bp=a.order.getBlueprint();
        if(bp==null){
            long now=level.getGameTime();
            if(!t.contains("blueprint_request")||now-t.getLong("blueprint_request")>=200){
                t.putLong("blueprint_request",now);
                a.order.loadBlueprint(level,loaded->level.getServer().execute(()->{
                    if(loaded!=null&&a.colony.getWorkManager().getWorkOrder(a.order.getID())==a.order)
                        a.order.setBlueprint(loaded,level);
                }));
            }
            save(worker,t,"Loading native blueprint");return;
        }
        bp.setRotationMirror(a.order.getRotationMirror(),level);
        long volume=(long)bp.getSizeX()*bp.getSizeY()*bp.getSizeZ();
        if(volume<=0||volume>MAX_CELLS){save(worker,t,"Paused: blueprint exceeds pilot bound");return;}
        List<BlockInfo> blocks=bp.getBlockInfoAsList();
        if(blocks.size()!=volume){save(worker,t,"Paused: blueprint has unsupported layout");return;}
        BlockPos origin=a.order.getLocation().subtract(bp.getPrimaryBlockOffset());
        var context=new PlacementContext(level,bp,a.order.getLocation());
        if(t.getBoolean("complete_in_progress")){save(worker,t,"Paused: native completion already attempted; inspect colony order");return;}
        int cursor=Math.floorMod(t.getInt("cursor"),blocks.size());
        int count=Math.min(SCAN,blocks.size());
        String lastBlocked="Checking blueprint, materials and obstructions";
        String materialBlocked=null;
        for(int i=0;i<count;i++){
            BlockInfo info=blocks.get((cursor+i)%blocks.size());BlockPos pos=origin.offset(info.getPos());
            if(!inColony(a.colony,level,pos))continue;
            if(level.getBlockState(pos).equals(info.getState()))continue;
            t.putInt("cursor",(cursor+i+1)%blocks.size());
            if(!eligibleBlock(level,pos,info)){lastBlocked="Paused at unsupported/obstructed block "+pos.toShortString();continue;}
            if(worker.distanceToSqr(Vec3.atCenterOf(pos))>REACH_SQUARED){
                npc.getNavigation().moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,1.0);
                t.putInt("cursor",(cursor+i)%blocks.size());save(worker,t,"Walking to "+pos.toShortString());return;
            }
            PlacementAttempt attempt=placeStandard(level,pos,info,context,npc.getInventory());
            if(attempt.placed()){
                npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                t.putInt("placed",Math.min(MAX_CELLS,t.getInt("placed")+1));save(worker,t,"Placed "+pos.toShortString());return;
            }
            if(attempt.missingMaterial()&&materialBlocked==null)materialBlocked=attempt.status()+" at "+pos.toShortString();
            lastBlocked=attempt.status()+" at "+pos.toShortString();
        }
        t.putInt("cursor",(cursor+count)%blocks.size());save(worker,t,materialBlocked==null?lastBlocked:materialBlocked);
        // One full independent verification pass is allowed only at the end of a bounded scan
        // and only if we have actually worked. Never infer completion from a cursor or timer.
        if(BuilderOrderPolicy.crossesEnd(cursor,count,blocks.size())&&t.getInt("placed")>0&&blueprintMatches(level,a,bp,blocks,origin)){
            finish(npc,level,t,a,bp);
        }
    }
    private static boolean eligibleBlock(ServerLevel level,BlockPos pos,BlockInfo info){
        BlockState s=info.getState();
        BlockState before=level.getBlockState(pos);
        if(!((before.isAir()||isDryConstructionTape(before)))||s.isAir()||s.hasBlockEntity()||info.hasTileEntityData()
                ||!s.getFluidState().isEmpty()||!s.canSurvive(level,pos)||!s.isCollisionShapeFullBlock(level,pos))return false;
        if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("structurize"))return false;
        // Generic single-block native placement only; special handlers may mutate neighbors or
        // create entities. Explicit support is needed for them before enabling.
        try{
            var handler=PlacementHandlers.getHandler(level,pos,s);
            return handler!=null&&handler.getClass().getName().equals("com.minecolonies.core.placementhandlers.GeneralBlockPlacementHandler");
        }catch(RuntimeException|LinkageError ex){return false;}
    }
    private static boolean isDryConstructionTape(BlockState s){
        return s.getFluidState().isEmpty()&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals("minecolonies:blockconstructiontape");
    }
    private record PlacementAttempt(boolean placed,boolean missingMaterial,String status){
        static PlacementAttempt blocked(String status){return new PlacementAttempt(false,false,status);}
        static PlacementAttempt missing(ItemStack req,int count){
            return new PlacementAttempt(false,true,"Supply "+count+" x "+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(req.getItem()));
        }
    }
    private static PlacementAttempt placeStandard(ServerLevel level,BlockPos pos,BlockInfo info,PlacementContext ctx,SimpleContainer inv){
        if(!eligibleBlock(level,pos,info))return PlacementAttempt.blocked("Unsupported or obstructed block");
        IPlacementHandler handler;
        List<ItemStack> required;
        try{
            handler=PlacementHandlers.getHandler(level,pos,info.getState());
            if(handler==null||!handler.getClass().getName().equals("com.minecolonies.core.placementhandlers.GeneralBlockPlacementHandler"))
                return PlacementAttempt.blocked("Native placement handler changed");
            required=handler.getRequiredItems(level,pos,info.getState(),null,ctx);
        }catch(RuntimeException|LinkageError ex){return PlacementAttempt.blocked("Native material lookup unavailable");}
        if(required==null||required.stream().anyMatch(Objects::isNull)||required.stream().noneMatch(req->!req.isEmpty()))
            return PlacementAttempt.blocked("Native material requirement unavailable"); // pilot never places free blocks
        List<ItemStack> snapshot=new ArrayList<>();
        for(int i=0;i<inv.getContainerSize();i++)snapshot.add(inv.getItem(i).copy());
        List<ItemStack> remaining=snapshot.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        for(ItemStack req:required){
            if(req.isEmpty())continue;
            int need=req.getCount();
            for(ItemStack slot:remaining)if(ItemStack.isSameItemSameComponents(req,slot)){
                int take=Math.min(slot.getCount(),need);slot.shrink(take);need-=take;if(need==0)break;
            }
            if(need!=0)return PlacementAttempt.missing(req,need);
        }
        for(int i=0;i<remaining.size();i++)inv.setItem(i,remaining.get(i));
        BlockState before=level.getBlockState(pos);
        try {
            var outcome=handler.handle(level,pos,info.getState(),null,ctx);
            if(outcome!=IPlacementHandler.ActionProcessingResult.DENY&&level.getBlockState(pos).equals(info.getState()))return new PlacementAttempt(true,false,"Placed");
        } catch(RuntimeException ex){TensuraHearthwrightMod.LOGGER.warn("MCA builder placement paused at {}",pos,ex);}
        if(level.getBlockState(pos).equals(before)||level.getBlockState(pos).isAir()){
            if(isDryConstructionTape(before)&&level.getBlockState(pos).isAir())level.setBlockAndUpdate(pos,before);
            for(int i=0;i<snapshot.size();i++)inv.setItem(i,snapshot.get(i));
        }
        return PlacementAttempt.blocked("Native placement refused or state mismatch");
    }
    private static boolean blueprintMatches(ServerLevel level,Assignment a,Blueprint bp,List<BlockInfo> blocks,BlockPos origin){
        if(!bp.getEntitiesAsList().isEmpty())return false;
        for(BlockInfo info:blocks){
            BlockPos p=origin.offset(info.getPos());
            if(!inColony(a.colony,level,p)||!level.getBlockState(p).equals(info.getState()))return false;
            if(info.hasTileEntityData()&&!p.equals(a.order.getLocation()))return false;
        }
        return level.getBlockEntity(a.order.getLocation()) instanceof AbstractTileEntityColonyBuilding t&&t.getSchematicName().isEmpty();
    }
    /** Exact WorkOrderBuilding only. Its 1.1.1448 completion implementation and superclass do
     * not dereference ICitizenData; use actual native callback, never manufacture a citizen. */
    private static void finish(VillagerEntityMCA worker,ServerLevel level,CompoundTag t,Assignment a,Blueprint bp){
        if(a.order.getClass()!=WorkOrderBuilding.class||a.order.getTargetLevel()<=0
                ||a.target.getBuildingLevel()!=a.order.getCurrentLevel())return;
        t.putBoolean("complete_in_progress",true);save(worker,t,"Native completion in progress");
        int id=a.order.getID(),target=a.order.getTargetLevel();
        try{
            // Same native builder completion contract and registered building hooks.
            a.builder.complete(null);
            a.target.onUpgradeComplete(bp,target);
            a.target.setBuildingLevel(target);
            com.minecolonies.api.IMinecoloniesAPI.getInstance().getEventBus().post(
                new com.minecolonies.api.eventbus.events.colony.buildings.BuildingConstructionModEvent(a.target,a.order));
            a.builder.resetNeededResources();a.builder.markDirty();a.target.markDirty();a.colony.markDirty();
            if(a.colony.getWorkManager().getWorkOrder(id)!=null||a.target.getBuildingLevel()!=target||!a.target.isBuilt()){
                save(worker,t,"Native completion verification failed; inspect order");return;
            }
            NpcProgression.confirmedNativeBuilder(worker);
            try{
                String stat=switch(a.order.getWorkOrderType()){
                    case BUILD->"build_built";
                    case UPGRADE->"build_upgraded";
                    case REPAIR->"build_repaired";
                    default->"";
                };
                if(!stat.isBlank()){
                    com.minecolonies.api.util.StatsUtil.trackStat(a.builder,stat,1);
                    a.colony.getStatisticsManager().increment(stat,a.colony.getDay());
                }
                var descriptions=a.colony.getEventDescriptionManager();
                switch(a.order.getWorkOrderType()){
                    case BUILD->descriptions.addEventDescription(new com.minecolonies.core.colony.eventhooks.buildingEvents.BuildingBuiltEvent(a.order.getLocation(),a.order.getTranslationKey()));
                    case UPGRADE->descriptions.addEventDescription(new com.minecolonies.core.colony.eventhooks.buildingEvents.BuildingUpgradedEvent(a.order.getLocation(),a.order.getTranslationKey(),target));
                    case REPAIR->descriptions.addEventDescription(new com.minecolonies.core.colony.eventhooks.buildingEvents.BuildingRepairedEvent(a.order.getLocation(),a.order.getTranslationKey(),target));
                    default->{}
                }
            }catch(RuntimeException statError){TensuraHearthwrightMod.LOGGER.warn("Verified MCA building completed; optional native statistic unavailable",statError);}
            if(t.getBoolean("auto")){resetIdle(t);save(worker,t,"Native order verified; automatic builder awaiting next order");}
            else worker.getPersistentData().remove(ROOT);
        }catch(RuntimeException ex){
            TensuraHearthwrightMod.LOGGER.error("MCA builder native completion paused for order {}",id,ex);
            save(worker,t,"Native completion interrupted; inspect order before retry");
        }
    }
}
