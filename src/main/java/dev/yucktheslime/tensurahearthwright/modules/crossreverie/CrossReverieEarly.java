package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;

/** Three modest action modes. Detection/projectile modes remain closed until exact native APIs are inspected. */
public final class CrossReverieEarly {
    private CrossReverieEarly(){}
    private static final Map<ServerPlayer,Long> WARDS=new WeakHashMap<>();
    private record Threat(UUID mob,ServerLevel level,long until){}
    private static final Map<ServerPlayer,Threat> THREATS=new WeakHashMap<>();
    static double fraction(int mode){return switch(mode){case 1->.02;case 2,4->.025;default->0;};}
    static int rest(int mode){return switch(mode){case 1->15;case 2->12;case 4->45;default->0;};}
    static Runnable plan(ServerPlayer p,int mode){
        return switch(mode){
            case 1 -> panic(p);
            case 2 -> evade(p);
            case 4 -> WARDS.getOrDefault(p,0L)>p.level().getGameTime()?null:()->WARDS.put(p,p.level().getGameTime()+100);
            default -> null;
        };
    }
    private static Runnable panic(ServerPlayer p){
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN);
        if(!Double.isFinite(ep)||ep<=0)return null;
        var foes=p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(5),
            e->e.isAlive()&&e.getTarget()==p&&WeaponTraitHandler.eligibleEnemy(p,e)
                &&TensuraBridge.getEp(e).stream().anyMatch(theirs->Double.isFinite(theirs)&&theirs>0&&theirs<=ep*0.5));
        if(foes.isEmpty())return null;
        return ()->{for(Mob e:foes)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,1,false,true));};
    }
    private static Runnable evade(ServerPlayer p){
        if(!p.onGround())return null;
        Vec3 look=p.getLookAngle().multiply(1,0,1);
        if(look.lengthSqr()<1e-4)return null;
        Vec3 displacement=look.normalize().scale(-2);
        ServerLevel level=p.serverLevel();Vec3 end=null;
        // Entire swept body path and ground support, bounded to loaded chunks and world border.
        for(int i=1;i<=8;i++){
            Vec3 to=p.position().add(displacement.scale(i/8.0));
            AABB body=p.getBoundingBox().move(to.subtract(p.position()));
            BlockPos feet=BlockPos.containing(to.x,to.y,to.z);
            if(!level.isInWorldBounds(feet)||!level.getWorldBorder().isWithinBounds(feet)
                ||!loaded(level,body)||!level.noCollision(p,body.deflate(1e-6))
                ||level.noCollision(p,body.move(0,-0.12,0).deflate(1e-6)))break;
            end=to;
        }
        if(end==null||end.distanceToSqr(p.position())<1)return null;
        Vec3 safe=end;
        return ()->{p.connection.teleport(safe.x,safe.y,safe.z,p.getYRot(),p.getXRot());p.resetFallDistance();};
    }
    private static boolean loaded(ServerLevel level,AABB b){
        return level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.minZ))&&level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.minZ))
            &&level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.maxZ))&&level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.maxZ));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void ward(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.isCanceled()||event.getAmount()<=0||BossYield.absolute(event.getSource()))return;
        if(WARDS.getOrDefault(p,0L)<=p.level().getGameTime()||!NativeCrossReverie.entitled(p,false))return;
        if(!event.getSource().is(DamageTypes.MAGIC)&&!event.getSource().is(DamageTypes.INDIRECT_MAGIC))return;
        WARDS.remove(p);
        event.setAmount(event.getAmount()*0.5f);
    }
    @SubscribeEvent public static void threat(LivingDamageEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.isAlive()||p.isCreative()||p.isSpectator()
            ||event.getNewDamage()<=0||p.getHealth()>p.getMaxHealth()*.35
            ||!(event.getSource().getEntity() instanceof Mob foe)||foe.getTarget()!=p||!WeaponTraitHandler.eligibleEnemy(p,foe))return;
        var state=CrossReverieAuthority.current(p);
        if(state.isEmpty()||state.get().ownsFacade()||THREATS.containsKey(p))return;
        double own=TensuraBridge.getEp(p).orElse(Double.NaN),enemy=TensuraBridge.getEp(foe).orElse(Double.NaN);
        if(!Double.isFinite(own)||!Double.isFinite(enemy)||own<=0||enemy<own*1.25)return;
        THREATS.put(p,new Threat(foe.getUUID(),p.serverLevel(),p.level().getGameTime()+100));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        long now=p.level().getGameTime();
        if(WARDS.getOrDefault(p,0L)<=now)WARDS.remove(p);
        Threat threat=THREATS.get(p);
        if(threat==null)return;
        if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.serverLevel()!=threat.level()){THREATS.remove(p);return;}
        if(now<threat.until())return;
        THREATS.remove(p);
        CrossReverieSavedData.get(p).update(p.getUUID(),state->state.creditSurvival(threat.mob(),true,true,false));
        NativeCrossReverie.reconcile(p);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer p){THREATS.remove(p);WARDS.remove(p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){THREATS.remove(p);WARDS.remove(p);}
    }
}
