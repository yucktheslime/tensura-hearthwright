package dev.yucktheslime.tensurahearthwright.modules.follower;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/** Native 2.0.1.5 Goblin subordinate orders: never names, tames, spawns, replaces or adds AI goals. */
public final class NativeTensuraFollowerOrders {
    private static final ResourceLocation GOBLIN=ResourceLocation.fromNamespaceAndPath("tensura","goblin");
    private static final String NS="io.github.manasmods.tensura.";
    private record Api(Class<?> goblin,Class<?> subordinate,Method existence,Method temporary,Method summoner,
        Method ownerUuid,Method owner,Method ally,Method follow,Method stay,Method protect,Method passive,
        Method behavior,Method wander,Method sitting){}
    private static final class NativeApi {
        static final Api INSTANCE=resolve();
        private static Api resolve(){
            try {
                if(!ModList.get().isLoaded("tensura"))return null;
                Class<?> goblin=Class.forName(NS+"entity.monster.GoblinEntity");
                Class<?> subordinate=Class.forName(NS+"entity.template.subclass.ISubordinate");
                Class<?> helper=Class.forName(NS+"util.SubordinateHelper");
                Class<?> existence=Class.forName(NS+"storage.ep.IExistence");
                return new Api(goblin,subordinate,
                    Class.forName(NS+"storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class),
                    existence.getMethod("getTemporaryOwner"),existence.getMethod("getSummoner"),
                    helper.getMethod("getSubordinateOwnerUUID",LivingEntity.class),helper.getMethod("getSubordinateOwner",LivingEntity.class),
                    helper.getMethod("isAlly",LivingEntity.class,LivingEntity.class),
                    helper.getMethod("setFollow",Mob.class),helper.getMethod("setStay",Mob.class),
                    helper.getMethod("setProtect",Mob.class),helper.getMethod("setPassive",Mob.class),
                    subordinate.getMethod("getBehaviour"),subordinate.getMethod("isWandering"),subordinate.getMethod("isOrderedToSit"));
            } catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
        }
    }
    private NativeTensuraFollowerOrders(){}
    /** Exact tested species only: never redirect vanilla/other mod animals, multipart bosses, or dragons. */
    public static boolean nativeOwner(ServerPlayer owner,Entity entity){
        if(owner==null||!owner.isAlive()||owner.isSpectator()||!(entity instanceof TamableAnimal mob)
            ||!mob.isAlive()||mob.isBaby()||mob.level().isClientSide||mob.level()!=owner.level()
            ||mob.distanceToSqr(owner)>64||!GOBLIN.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())))return false;
        Api api=NativeApi.INSTANCE;
        if(api==null||mob.getClass()!=api.goblin()||!api.subordinate().isInstance(mob)
            ||!TensuraBridge.isNamedBy(mob,owner.getUUID()))return false;
        try{
            Object ex=api.existence().invoke(null,mob);
            return ex!=null&&api.temporary().invoke(ex)==null&&api.summoner().invoke(ex)==null
                &&mob.isTame()&&owner.getUUID().equals(mob.getOwnerUUID())
                &&owner.getUUID().equals(api.ownerUuid().invoke(null,mob))
                &&api.owner().invoke(null,mob)==owner&&Boolean.TRUE.equals(api.ally().invoke(null,mob,owner));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return false;}
    }
    /** Follow = native passive follow, Wait = native passive stay, Protect = native protective follow.
     * This retains native orders, safety predicates, attack selection, pathfinding and movement bounds. */
    public static boolean order(ServerPlayer owner,Entity entity,NativeFollowerOrders.Order order){
        if(order==null||!nativeOwner(owner,entity))return false;
        Api api=NativeApi.INSTANCE; Mob mob=(Mob)entity;
        try{
            switch(order){
                case FOLLOW->{api.passive().invoke(null,mob);api.follow().invoke(null,mob);}
                case WAIT->{api.passive().invoke(null,mob);api.stay().invoke(null,mob);}
                case PROTECT->{api.follow().invoke(null,mob);api.protect().invoke(null,mob);}
            }
            return nativeOwner(owner,mob)&&Boolean.FALSE.equals(api.wander().invoke(mob))
                &&Boolean.valueOf(order==NativeFollowerOrders.Order.WAIT).equals(api.sitting().invoke(mob))
                &&Integer.valueOf(order==NativeFollowerOrders.Order.PROTECT?3:1).equals(api.behavior().invoke(mob));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return false;}
    }
}
