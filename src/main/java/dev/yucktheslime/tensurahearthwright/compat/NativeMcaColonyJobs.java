package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Native MineColonies hut -> same-body MCA worker assignment pilot.
 * Uses genuine native MCA harvest/chop/fishing behavior, at a real built MineColonies workplace.
 * It is NOT a MineColonies citizen, supply/request executor, or completed builder-order implementation.
 * No citizen entity or ICitizenData is created. Custom/canon-skinned MCA bodies use the identical path.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeMcaColonyJobs {
    private NativeMcaColonyJobs(){}
    public static final String ROOT="hearthwright_mca_colony_job";
    private static final int RANGE=24;
    public enum Work {
        FARMER("BuildingFarmer","HARVEST",NpcProgression.Job.FARMER),
        FORESTER("BuildingLumberjack","CHOP",NpcProgression.Job.FORESTER),
        FISHER("BuildingFisherman","FISH",NpcProgression.Job.FISHER);
        final String hut,chore;final NpcProgression.Job progression;
        Work(String hut,String chore,NpcProgression.Job progression){this.hut=hut;this.chore=chore;this.progression=progression;}
    }
    private record Api(Method manager,Method colonyAt,Method id,Method permissions,Method permission,
                       Object manage,Object place,Object breakBlocks,Method buildings,Method getBuilding,
                       Method built,Method brain,Method currentJob,Method assigner,Method assign,Method abandon,Method choreValue){}
    private static final class Binding { static final Api API=bind(); }
    private static Api bind(){
        if(!ModCompat.isMineColoniesLoaded()||!ModCompat.isMcaLoaded())return null;
        try{
            String p="com.minecolonies.api.colony.";
            Class<?> m=Class.forName(p+"IColonyManager"),c=Class.forName(p+"IColony");
            Class<?> perm=Class.forName(p+"permissions.IPermissions"),action=Class.forName(p+"permissions.Action");
            Class<?> bm=Class.forName(p+"managers.interfaces.IRegisteredStructureManager");
            Class<?> building=Class.forName(p+"buildings.IBuilding");
            Class<?> v=Class.forName("net.conczin.mca.entity.VillagerEntityMCA");
            Class<?> brain=v.getMethod("getVillagerBrain").getReturnType();
            Class<?> chore=Class.forName("net.conczin.mca.entity.ai.Chore");
            return new Api(m.getMethod("getInstance"),m.getMethod("getColonyByPosFromWorld",Level.class,BlockPos.class),
                c.getMethod("getID"),c.getMethod("getPermissions"),perm.getMethod("hasPermission",Player.class,action),
                action.getField("MANAGE_HUTS").get(null),action.getField("PLACE_BLOCKS").get(null),action.getField("BREAK_BLOCKS").get(null),
                c.getMethod("getServerBuildingManager"),bm.getMethod("getBuilding",BlockPos.class),building.getMethod("isBuilt"),
                v.getMethod("getVillagerBrain"),brain.getMethod("getCurrentJob"),brain.getMethod("getJobAssigner"),
                brain.getMethod("assignJob",chore,Player.class),brain.getMethod("abandonJob"),chore.getMethod("valueOf",String.class));
        }catch(ReflectiveOperationException|LinkageError ex){return null;}
    }
    public static boolean available(){return Binding.API!=null;}
    public static boolean assigned(LivingEntity worker){return worker.getPersistentData().contains(ROOT);}
    private static Object colony(Api a,ServerLevel level,BlockPos at)throws ReflectiveOperationException {
        return a.colonyAt.invoke(a.manager.invoke(null),level,at);
    }
    private static int id(Api a,Object colony)throws ReflectiveOperationException{return ((Number)a.id.invoke(colony)).intValue();}
    private static boolean permitted(Api a,Object colony,ServerPlayer owner)throws ReflectiveOperationException {
        Object p=a.permissions.invoke(colony);
        return Boolean.TRUE.equals(a.permission.invoke(p,owner,a.manage))
            &&Boolean.TRUE.equals(a.permission.invoke(p,owner,a.place))
            &&Boolean.TRUE.equals(a.permission.invoke(p,owner,a.breakBlocks));
    }
    private static boolean atWorkplace(Api a,Object c,BlockPos hut,Work work)throws ReflectiveOperationException {
        Object b=a.getBuilding.invoke(a.buildings.invoke(c),hut);
        if(b==null||!Boolean.TRUE.equals(a.built.invoke(b)))return false;
        Class<?> expected=Class.forName("com.minecolonies.core.colony.buildings.workerbuildings."+work.hut);
        return expected.isInstance(b);
    }
    private static boolean inRange(BlockPos a,BlockPos b){return a.distSqr(b)<=RANGE*RANGE;}
    private static boolean valid(Api a,LivingEntity worker,ServerPlayer owner,ServerLevel level,BlockPos hut,BlockPos target,Work work,int colonyId)throws ReflectiveOperationException {
        if(owner==null||owner.isSpectator()||owner.level()!=level||!McaBridge.isMcaVillagerAdult(worker)
                ||!level.hasChunkAt(hut)||!level.hasChunkAt(target)||!inRange(target,hut)||!inRange(worker.blockPosition(),hut))return false;
        Object home=colony(a,level,hut),workColony=colony(a,level,target);
        return home!=null&&workColony!=null&&id(a,home)==colonyId&&id(a,workColony)==colonyId
                &&permitted(a,home,owner)&&atWorkplace(a,home,hut,work);
    }
    private static Work work(CompoundTag tag){try{return Work.valueOf(tag.getString("job"));}catch(IllegalArgumentException e){return null;}}
    private static String active(Api a,Object brain)throws ReflectiveOperationException{return String.valueOf(a.currentJob.invoke(brain));}
    private static boolean ourAssigner(Api a,Object brain,ServerPlayer owner)throws ReflectiveOperationException {
        Object raw=a.assigner.invoke(brain);
        return raw instanceof Optional<?> optional&&optional.orElse(null) instanceof Player player&&player.getUUID().equals(owner.getUUID());
    }
    public static boolean assign(ServerPlayer owner,LivingEntity worker,BlockPos hut,Work job){
        Api a=Binding.API;if(a==null||owner==null||worker==null||job==null||worker.getPersistentData().contains("hearthwright_native_guard")||assigned(worker)||NativeMcaBuilderJobs.assigned(worker)||NativeMcaMinerJobs.assigned(worker)||!McaBridge.isMcaVillagerAdult(worker)
                ||!(worker.level() instanceof ServerLevel level)||owner.level()!=level||owner.distanceToSqr(worker)>64||!level.hasChunkAt(hut))return false;
        try{
            Object c=colony(a,level,hut);if(c==null||!valid(a,worker,owner,level,hut,worker.blockPosition(),job,id(a,c)))return false;
            Object b=a.brain.invoke(worker);
            if(!active(a,b).equals("NONE"))return false; // never overwrite a task the user already assigned
            a.assign.invoke(b,a.choreValue.invoke(null,job.chore),owner);
            if(!active(a,b).equals(job.chore)||!ourAssigner(a,b,owner))return false;
            CompoundTag t=new CompoundTag();t.putUUID("owner",owner.getUUID());t.putInt("colony",id(a,c));
            t.putLong("hut",hut.asLong());t.putString("dimension",level.dimension().location().toString());t.putString("job",job.name());
            worker.getPersistentData().put(ROOT,t);return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
    }
    /** Never permits a colony-owned chore mutation outside its actual registered work area. */
    public static boolean permitAction(LivingEntity worker,BlockPos pos){
        if(!assigned(worker))return true;
        Api a=Binding.API; if(a==null||pos==null||!(worker.level() instanceof ServerLevel level))return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);Work job=work(t);
        if(job==null||!t.hasUUID("owner")||!t.getString("dimension").equals(level.dimension().location().toString()))return false;
        ServerPlayer owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        try{return valid(a,worker,owner,level,BlockPos.of(t.getLong("hut")),pos,job,t.getInt("colony"))
                 &&active(a,a.brain.invoke(worker)).equals(job.chore)&&ourAssigner(a,a.brain.invoke(worker),owner);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
    }
    /** Maintain the persisted employment link without changing identity. An explicit user task
     * change gets precedence; inactivity pauses rather than paying XP or creating fake citizens. */
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(event.getEntity() instanceof LivingEntity builder&&builder.level() instanceof ServerLevel
                &&builder.getPersistentData().contains("hearthwright_native_builder")&&builder.tickCount%20==Math.floorMod(builder.getId(),20)&&available()){
            NativeMcaBuilderJobs.tick(builder);return;
        }
        if(event.getEntity() instanceof LivingEntity miner&&miner.level() instanceof ServerLevel
                &&miner.getPersistentData().contains("hearthwright_native_miner")&&miner.tickCount%10==Math.floorMod(miner.getId(),10)&&available()){
            NativeMcaMinerJobs.tick(miner);return;
        }
        if(event.getEntity() instanceof LivingEntity guard&&guard.level() instanceof ServerLevel
                &&guard.getPersistentData().contains("hearthwright_native_guard")&&available()){
            if(guard.tickCount%10==Math.floorMod(guard.getId(),10))NativeMcaGuardJobs.tick(guard);
            return;
        }
        if(!(event.getEntity() instanceof LivingEntity worker)||!assigned(worker)||!(worker.level() instanceof ServerLevel level)
                ||worker.tickCount%40!=Math.floorMod(worker.getId(),40))return;
        Api a=Binding.API;if(a==null)return;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);Work job=work(t);
        if(job==null||!t.hasUUID("owner"))return;
        ServerPlayer owner=level.getServer().getPlayerList().getPlayer(t.getUUID("owner"));
        try{
            Object b=a.brain.invoke(worker);String active=active(a,b);
            boolean valid=t.getString("dimension").equals(level.dimension().location().toString())
                &&valid(a,worker,owner,level,BlockPos.of(t.getLong("hut")),worker.blockPosition(),job,t.getInt("colony"));
            if(!active.equals("NONE")&&!active.equals(job.chore)){worker.getPersistentData().remove(ROOT);return;}
            if(!valid){
                // Pause only our own recorded chore. Offline owner means MCA's existing task will stop.
                if(active.equals(job.chore)&&owner!=null&&ourAssigner(a,b,owner))a.abandon.invoke(b);
                t.putBoolean("paused",true);worker.getPersistentData().put(ROOT,t);
            }else if(active.equals("NONE")){
                if(t.getBoolean("paused")){a.assign.invoke(b,a.choreValue.invoke(null,job.chore),owner);t.putBoolean("paused",false);worker.getPersistentData().put(ROOT,t);}
                else worker.getPersistentData().remove(ROOT); // explicit stop while working
            }else if(!ourAssigner(a,b,owner)){worker.getPersistentData().remove(ROOT);}
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){/* fail closed in permitAction */}
    }
    @SubscribeEvent public static void onWorkerLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(event.getEntity() instanceof LivingEntity worker&&event.getLevel() instanceof ServerLevel level
                &&worker.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.KILLED
                &&worker.getPersistentData().contains("hearthwright_native_builder")&&available())
            NativeMcaBuilderJobs.workerGone(worker,level);
    }
    public static boolean release(ServerPlayer owner,LivingEntity worker){
        if(!assigned(worker)||owner==null||owner.level()!=worker.level()||owner.distanceToSqr(worker)>64)return false;
        CompoundTag t=worker.getPersistentData().getCompound(ROOT);
        if(!t.hasUUID("owner")||!owner.getUUID().equals(t.getUUID("owner")))return false;
        Api a=Binding.API;if(a==null)return false;
        try{Work job=work(t);Object b=a.brain.invoke(worker);if(job!=null&&active(a,b).equals(job.chore)&&ourAssigner(a,b,owner))a.abandon.invoke(b);
            worker.getPersistentData().remove(ROOT);return true;}catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
    }
}
