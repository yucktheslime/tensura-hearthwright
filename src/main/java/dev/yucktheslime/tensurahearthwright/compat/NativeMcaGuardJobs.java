package dev.yucktheslime.tensurahearthwright.compat;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Chore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Comparator;
import java.util.UUID;

/** Bounded native registered MineColonies guard workplace backed by the existing MCA NPC.
 * No fake citizen, automatic raid, teleport, path replacement, or player-targeting.
 * Existing MCA guard professions retain native AI; other eligible custom MCA NPCs use
 * their own navigation and actual native melee attack against tracked hostiles only.
 */
public final class NativeMcaGuardJobs {
    public static final String ROOT="hearthwright_native_guard";
    private static final int RADIUS=24;
    private static final int ATTACK_COOLDOWN=20;
    private NativeMcaGuardJobs(){}
    public static boolean assigned(LivingEntity npc){return npc!=null&&npc.getPersistentData().contains(ROOT);}
    private static boolean adult(LivingEntity npc){return npc instanceof VillagerEntityMCA&&npc.isAlive()&&McaBridge.isMcaVillagerAdult(npc);}
    private static boolean inside(IColony c,ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&c.isCoordInColony(l,p);}
    private static boolean nearby(BlockPos hut,BlockPos pos){return hut.distSqr(pos)<=RADIUS*RADIUS;}
    private static boolean permit(IColony c,ServerPlayer owner){
        return owner!=null&&owner.isAlive()&&!owner.isSpectator()&&c.getPermissions().hasPermission(owner,Action.MANAGE_HUTS);
    }
    private static boolean validHut(IColony colony,BlockPos hut){
        return colony.getServerBuildingManager().getBuilding(hut) instanceof AbstractBuildingGuards tower
            &&tower.isBuilt()&&tower.getBuildingLevel()>0&&tower.getAllAssignedCitizen().isEmpty();
    }
    public static boolean assign(ServerPlayer owner,LivingEntity worker,BlockPos hut){
        if(owner==null||hut==null||!adult(worker)||assigned(worker)||NativeMcaColonyJobs.assigned(worker)
                ||NativeMcaBuilderJobs.assigned(worker)||NativeMcaMinerJobs.assigned(worker)
                ||!(worker.level() instanceof ServerLevel level)||owner.level()!=level||owner.distanceToSqr(worker)>64
                ||!level.hasChunkAt(hut)||!nearby(hut,worker.blockPosition()))return false;
        var npc=(VillagerEntityMCA)worker;
        if(npc.isNoAi()||npc.getVillagerBrain().getCurrentJob()!=Chore.NONE)return false;
        IColony colony=IColonyManager.getInstance().getColonyByPosFromWorld(level,hut);
        if(colony==null||!permit(colony,owner)||!inside(colony,level,hut)||!inside(colony,level,worker.blockPosition())||!validHut(colony,hut))return false;
        CompoundTag t=new CompoundTag();t.putUUID("owner",owner.getUUID());t.putInt("colony",colony.getID());t.putLong("hut",hut.asLong());
        t.putString("dimension",level.dimension().location().toString());store(npc,t,"assigned");return true;
    }
    private static void store(LivingEntity worker,CompoundTag t,String status){
        t.putString("status",status);worker.getPersistentData().put(ROOT,t);
    }
    private static void clearTarget(VillagerEntityMCA worker,CompoundTag t){
        if(!t.hasUUID("target"))return;
        UUID id=t.getUUID("target");var old=McaBridge.getCurrentAttackTarget(worker);
        McaBridge.clearAttackTargetIfMatches(worker,id);
        if(old!=null&&id.equals(old.getUUID()))worker.getNavigation().stop();
        t.remove("target");
    }
    public static boolean release(ServerPlayer owner,LivingEntity worker){
        if(owner==null||!assigned(worker)||worker.level()!=owner.level()||owner.distanceToSqr(worker)>64)return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(!t.hasUUID("owner")||!owner.getUUID().equals(t.getUUID("owner")))return false;
        if(worker instanceof VillagerEntityMCA npc)clearTarget(npc,t);
        worker.getPersistentData().remove(ROOT);return true;
    }
    private record Assignment(IColony colony,ServerPlayer owner,BlockPos hut){}
    private static Assignment validAssignment(VillagerEntityMCA npc,ServerLevel level,CompoundTag t){
        if(!t.hasUUID("owner")||!t.getString("dimension").equals(level.dimension().location().toString()))return null;
        if(npc.isNoAi()||npc.getVillagerBrain().getCurrentJob()!=Chore.NONE)return null;
        BlockPos hut=BlockPos.of(t.getLong("hut"));
        IColony colony=IColonyManager.getInstance().getColonyByWorld(t.getInt("colony"),level);
        ServerPlayer owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        return colony!=null&&owner!=null&&owner.level()==level&&permit(colony,owner)&&inside(colony,level,hut)
                &&inside(colony,level,npc.blockPosition())&&nearby(hut,npc.blockPosition())&&validHut(colony,hut)
                ?new Assignment(colony,owner,hut):null;
    }
    /** Name/ownership/faction protections also run on the death event, when isAlive and
     * canAttack may be false because the real attack has already reduced health to zero. */
    private static boolean protectedTarget(VillagerEntityMCA worker,LivingEntity target,Assignment a){
        if(target==null||target==worker||target instanceof Player||target.hasCustomName()
                ||target instanceof OwnableEntity||McaBridge.isMcaVillager(target)
                ||BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals("minecolonies"))return true;
        return worker.isAlliedTo(target)||target.isAlliedTo(worker)||a.owner.isAlliedTo(target)||target.isAlliedTo(a.owner)
            ||HiddenFactionService.sameFaction(worker,target)||HiddenFactionService.sameFaction(a.owner,target)
            ||TensuraBridge.protectedGuardTarget(target);
    }
    private static boolean validTarget(VillagerEntityMCA worker,LivingEntity target,Assignment a,ServerLevel level,boolean dying){
        return target instanceof Mob&&target instanceof Enemy&&target.level()==level&&!target.isRemoved()
            &&(dying||target.isAlive()&&worker.canAttack(target))&&!protectedTarget(worker,target,a)
            &&nearby(a.hut,target.blockPosition())&&inside(a.colony,level,target.blockPosition());
    }
    /** Called only from NpcProgression's actual LivingDeathEvent. This does not pay XP. */
    public static boolean confirmedTarget(LivingEntity worker,LivingEntity victim){
        if(!adult(worker)||!assigned(worker)||!(worker.level() instanceof ServerLevel level)||victim==null)return false;
        var npc=(VillagerEntityMCA)worker;CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(!t.hasUUID("target")||!t.getUUID("target").equals(victim.getUUID()))return false;
        try{
            Assignment a=validAssignment(npc,level,t);
            return a!=null&&validTarget(npc,victim,a,level,true);
        }catch(RuntimeException ex){return false;}
    }
    public static void tick(LivingEntity worker){
        if(!assigned(worker)||!adult(worker)||!(worker.level() instanceof ServerLevel level))return;
        var npc=(VillagerEntityMCA)worker;CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        try{
            tickInternal(npc,level,t);
        }catch(RuntimeException ex){
            clearTarget(npc,t);store(npc,t,"paused — guard workplace error");
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.warn("MCA colony guard paused",ex);
        }
    }
    private static void tickInternal(VillagerEntityMCA npc,ServerLevel level,CompoundTag t){
        if(npc.getVillagerBrain().getCurrentJob()!=Chore.NONE){
            clearTarget(npc,t);npc.getPersistentData().remove(ROOT);return;
        }
        Assignment a=validAssignment(npc,level,t);
        if(a==null){clearTarget(npc,t);store(npc,t,"paused — owner or tower unavailable");return;}
        // Respect existing native combat/follower target. Never overwrite unrelated attack.
        LivingEntity existing=McaBridge.getCurrentAttackTarget(npc);
        if(existing!=null&&existing.isAlive()&&(!t.hasUUID("target")||!existing.getUUID().equals(t.getUUID("target")))){
            clearTarget(npc,t);
            if(McaBridge.isGuard(npc)&&validTarget(npc,existing,a,level,false)){
                t.putUUID("target",existing.getUUID());store(npc,t,"native guard defending colony");return;
            }
            store(npc,t,"paused — existing combat target");return;
        }
        LivingEntity target=t.hasUUID("target")&&level.getEntity(t.getUUID("target")) instanceof LivingEntity e?e:null;
        if(!validTarget(npc,target,a,level,false)){
            clearTarget(npc,t);
            target=level.getEntitiesOfClass(Mob.class,new AABB(a.hut).inflate(RADIUS),e->validTarget(npc,e,a,level,false))
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        }
        if(target==null){
            // Return towards the registered workplace when the defense area has no hostile.
            if(npc.distanceToSqr(a.hut.getX()+.5,a.hut.getY(),a.hut.getZ()+.5)>36){
                BlockPos p=a.hut.relative(net.minecraft.core.Direction.NORTH);
                if(inside(a.colony,level,p))npc.getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,1.0);
            }
            store(npc,t,"watching colony");return;
        }
        t.putUUID("target",target.getUUID());store(npc,t,"defending colony");
        McaBridge.setAttackTarget(npc,target);
        if(npc.getTarget()!=target){clearTarget(npc,t);store(npc,t,"native targeting declined");return;}
        if(McaBridge.isGuard(npc))return; // do not duplicate a real MCA guard's native AI attack
        npc.getLookControl().setLookAt(target);
        if(npc.distanceToSqr(target)>4.0||!npc.hasLineOfSight(target)){
            npc.getNavigation().moveTo(target,1.0);return;
        }
        npc.getNavigation().stop();
        long now=level.getGameTime();
        if(now<t.getLong("nextAttack"))return;
        t.putLong("nextAttack",now+ATTACK_COOLDOWN);store(npc,t,"engaging hostile");
        npc.swing(InteractionHand.MAIN_HAND);
        npc.doHurtTarget(target); // actual MCA attack event/source/damage; no fabricated kill
    }
}
