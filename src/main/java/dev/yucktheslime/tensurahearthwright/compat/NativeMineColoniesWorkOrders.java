package dev.yucktheslime.tensurahearthwright.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.lang.reflect.Method;
import java.util.*;

/** Read-only bridge for real MCA workers into MineColonies 1.1.1448's existing work orders.
 * Deliberately does not claim, complete, remove, teleport, spawn citizens, or pay EP.
 * No worker job should rely on a fabricated ICitizenData. */
public final class NativeMineColoniesWorkOrders {
    private NativeMineColoniesWorkOrders(){}
    public record Order(int colonyId,int orderId,BlockPos location,int currentLevel,int targetLevel,
                        int priority,String kind,String pack,String path,boolean claimed,BlockPos claimedBy){}
    private record Api(Method manager,Method colonyAt,Method colonyId,Method permissions,Method permission,
                       Object manageHuts,Object placeBlocks,Method workManager,Method workOrders,
                       Class<?> serverOrder,Method valid,Method orderColony,Method orderId,Method location,
                       Method currentLevel,Method targetLevel,Method priority,Method kind,Method pack,
                       Method path,Method claimed,Method claimedBy){}
    private static final Api API=bind();

    private static Api bind(){
        try{
            String root="com.minecolonies.api.colony.";
            Class<?> manager=Class.forName(root+"IColonyManager"),colony=Class.forName(root+"IColony");
            Class<?> perm=Class.forName(root+"permissions.IPermissions"),action=Class.forName(root+"permissions.Action");
            Class<?> work=Class.forName(root+"workorders.IWorkManager"),so=Class.forName(root+"workorders.IServerWorkOrder"),order=Class.forName(root+"workorders.IWorkOrder");
            return new Api(manager.getMethod("getInstance"),manager.getMethod("getColonyByPosFromWorld",Level.class,BlockPos.class),
                colony.getMethod("getID"),colony.getMethod("getPermissions"),perm.getMethod("hasPermission",Player.class,action),
                action.getField("MANAGE_HUTS").get(null),action.getField("PLACE_BLOCKS").get(null),colony.getMethod("getWorkManager"),
                work.getMethod("getWorkOrders"),so,so.getMethod("isValid",colony),
                order.getMethod("getColony"),order.getMethod("getID"),order.getMethod("getLocation"),
                order.getMethod("getCurrentLevel"),order.getMethod("getTargetLevel"),order.getMethod("getPriority"),
                order.getMethod("getWorkOrderType"),order.getMethod("getStructurePack"),order.getMethod("getStructurePath"),
                order.getMethod("isClaimed"),order.getMethod("getClaimedBy"));
        }catch(ReflectiveOperationException|LinkageError ex){return null;}
    }

    /** Only a nearby authorized player can see a real adult MCA actor's current colony orders. */
    public static List<Order> available(ServerPlayer requester,LivingEntity worker){
        if(API==null||requester==null||worker==null||!worker.isAlive()||!McaBridge.isMcaVillagerAdult(worker)
            ||!(worker.level() instanceof ServerLevel level)||requester.level()!=level||requester.isSpectator()
            ||requester.distanceToSqr(worker)>64)return List.of();
        try {
            Object mgr=API.manager.invoke(null), colony=API.colonyAt.invoke(mgr,level,worker.blockPosition());
            if(colony==null)return List.of();
            Object permission=API.permissions.invoke(colony);
            if(!Boolean.TRUE.equals(API.permission.invoke(permission,requester,API.manageHuts))
                    ||!Boolean.TRUE.equals(API.permission.invoke(permission,requester,API.placeBlocks)))return List.of();
            Object raw=API.workOrders.invoke(API.workManager.invoke(colony));
            if(!(raw instanceof Map<?,?> orders))return List.of();
            int colonyId=((Number)API.colonyId.invoke(colony)).intValue();
            List<Order> result=new ArrayList<>();
            for(Object o:orders.values()){
                if(!API.serverOrder.isInstance(o)||API.orderColony.invoke(o)!=colony||!Boolean.TRUE.equals(API.valid.invoke(o,colony)))continue;
                Object pos=API.location.invoke(o);
                if(!(pos instanceof BlockPos location))continue;
                boolean used=Boolean.TRUE.equals(API.claimed.invoke(o));
                BlockPos claimedBy=API.claimedBy.invoke(o) instanceof BlockPos b?b.immutable():null;
                result.add(new Order(colonyId,((Number)API.orderId.invoke(o)).intValue(),location.immutable(),
                    ((Number)API.currentLevel.invoke(o)).intValue(),((Number)API.targetLevel.invoke(o)).intValue(),
                    ((Number)API.priority.invoke(o)).intValue(),String.valueOf(API.kind.invoke(o)),
                    String.valueOf(API.pack.invoke(o)),String.valueOf(API.path.invoke(o)),used,claimedBy));
            }
            return result.stream().sorted(Comparator.comparingInt(Order::priority).reversed().thenComparingInt(Order::orderId)).toList();
        }catch(ReflectiveOperationException|RuntimeException ex){return List.of();}
    }
}
