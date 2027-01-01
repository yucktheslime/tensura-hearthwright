package dev.yucktheslime.tensurahearthwright.modules.race.flight;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.pvp.PvpGuardDefenseHandler;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NativeNpcEvolution;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import java.util.UUID;

/** Identity-preserving limited powered flight for native, winged MCA races. 
 * Combat pursuit / high path destinations only, no player flying injection, no portal,
 * teleport, chunk loads, or movement replacement. All other MCA AI remains intact.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class RacialNpcFlight {
    private static final String ACTIVE="hearthwright_racial_flight", TIME="hearthwright_flight_ticks", COOLDOWN="hearthwright_flight_cooldown";
    private static final String PHASE="hearthwright_flight_phase", BLOCKED="hearthwright_flight_blocked", AVOID_SIDE="hearthwright_flight_avoid_side", FLIGHT_YAW="hearthwright_flight_yaw";
    private static final String RETREAT="hearthwright_flight_retreat", RETREAT_X="hearthwright_flight_retreat_x", RETREAT_Y="hearthwright_flight_retreat_y", RETREAT_Z="hearthwright_flight_retreat_z";
    private static final String LAST_THREAT="hearthwright_flight_last_retreat_threat", LAST_HURT="hearthwright_flight_last_retreat_hurt";
    private RacialNpcFlight(){}
    static boolean eligible(Mob npc){
        if(!npc.isAlive()||!McaBridge.isMcaVillagerAdult(npc)||npc.isNoAi()||npc.isPassenger()||npc.isVehicle()
            ||npc.isLeashed()||npc.isSleeping()||npc.isInWater()||!npc.hasData(ModAttachments.DESCENDANT_TENSURA.get()))return false;
        String race=VillagerRaceChange.current(npc),sub=VillagerRaceChange.subtype(npc);
        // Native race, not a cosmetic accessory, is authoritative.
        if(race.isBlank()||!race.equals(NativeNpcEvolution.current(npc)))return false;
        var a=npc.getData(ModAttachments.DESCENDANT_TENSURA.get()).appearance();
        if(!RacialFlightPolicy.capable(race,sub,true,a.humanoidForm(),true))return false;
        long seed=npc.getUUID().getMostSignificantBits()^npc.getUUID().getLeastSignificantBits();
        var modular=npc.getData(ModAttachments.MODULAR_APPEARANCE.get());
        ModularAppearance parts=modular.seeded()?modular.appearance():ModularAppearance.defaults(race,sub,a.secondarySubtypeId(),a.humanoidForm(),seed,a.hairColorRgb(),a.accentColorRgb());
        boolean visible=ModularTraitCatalog.resolve(race,sub,a.secondarySubtypeId(),a.humanoidForm(),true,parts.selected(),parts.nativeHair(),parts.nativeHairId())
            .stream().anyMatch(id->"wings".equals(ModularTraitCatalog.slot(id)));
        return visible;
    }
    private record Goal(Vec3 point,boolean combat,boolean grounded,boolean retreat){}
    /** Actual native owner/follower/companion identity, not proximity or guessed affinity.
     * Shared owners remain protected while offline, alongside current allied owners. */
    private static boolean ownedAlly(Mob npc,LivingEntity target){
        UUID mine=LuminousTalk.master(npc),theirs=LuminousTalk.master(target);
        if(mine!=null&&(mine.equals(target.getUUID())||mine.equals(theirs)))return true;
        if(theirs!=null&&theirs.equals(npc.getUUID()))return true;
        if(!(npc.level() instanceof ServerLevel level))return false;
        var owner=mine==null?null:level.getServer().getPlayerList().getPlayer(mine);
        var other=theirs==null?null:level.getServer().getPlayerList().getPlayer(theirs);
        return owner!=null&&KingdomCompatBridge.areAllied(owner,target)
            ||other!=null&&KingdomCompatBridge.areAllied(npc,other)
            ||owner!=null&&other!=null&&KingdomCompatBridge.areAllied(owner,other);
    }
    private static boolean allowedThreat(Mob npc,LivingEntity target,boolean directRecentHurt){
        if(target==null||target==npc||!target.isAlive()||target.level()!=npc.level()||npc.distanceToSqr(target)>24*24
            ||!npc.canAttack(target)||KingdomCompatBridge.areAllied(npc,target)||MineColoniesBridge.isColonyCitizen(target)
            ||McaBridge.isRelativeOf(npc,target.getUUID())||McaBridge.isFollowingPlayer(npc,target.getUUID())||TensuraBridge.isNamedBy(npc,target.getUUID())
            ||HiddenFactionService.sameFaction(npc,target)||ownedAlly(npc,target))return false;
        if(target instanceof Player player){
            if(player.isCreative()||player.isSpectator())return false;
            // Never create PvP aggression. A recent direct attacker can cause defensive escape only.
            return directRecentHurt||PvpGuardDefenseHandler.isActivePvpAggressorForAnyRelativeOrOwner(npc,player,npc.level().getGameTime());
        }
        return true;
    }
    private static Goal goal(Mob npc,LivingEntity rawTarget,LivingEntity target){
        if(target!=null)return new Goal(target.position(),true,target.onGround(),false);
        // A rejected native combat assignment must not become passive navigation to the same enemy/friend.
        // Leave the existing MCA brain and navigation untouched; ordinary passive paths still work with no combat target.
        if(rawTarget!=null)return null;
        var p=npc.getPersistentData();
        // Combat retains the established priority. Passive elevated path flight never steals a colony worker's movement.
        if(p.contains("hearthwright_native_builder")||p.contains("hearthwright_native_miner")||p.contains("hearthwright_mca_colony_job")
            ||p.contains("hearthwright_native_guard"))return null;
        var nav=npc.getNavigation();BlockPos dst=nav.getTargetPos();
        if(!nav.isDone()&&dst!=null&&npc.blockPosition().distSqr(dst)<=24*24)return new Goal(Vec3.atBottomCenterOf(dst),false,true,false);
        return null;
    }
    private static boolean lowHealth(Mob npc){return npc.getMaxHealth()>0&&npc.getHealth()<=npc.getMaxHealth()*.30f;}
    private static boolean recentHit(Mob npc,LivingEntity t){return t!=null&&t==npc.getLastHurtByMob()&&npc.tickCount-npc.getLastHurtByMobTimestamp()>=0&&npc.tickCount-npc.getLastHurtByMobTimestamp()<=100;}
    private static LivingEntity retreatThreat(Mob npc,LivingEntity assigned){
        if(!lowHealth(npc))return null;
        LivingEntity last=npc.getLastHurtByMob();
        if(recentHit(npc,last)&&allowedThreat(npc,last,true)&&npc.distanceToSqr(last)<=14*14)return last;
        return assigned!=null&&npc.distanceToSqr(assigned)<=14*14?assigned:null;
    }
    private static boolean freshRetreat(Mob npc,LivingEntity threat){
        var n=npc.getPersistentData();
        if(!n.hasUUID(LAST_THREAT)||!n.getUUID(LAST_THREAT).equals(threat.getUUID()))return true;
        // Same assignment cannot repeatedly trigger escape. Another real hit, or recovery above 45%, re-arms it.
        return recentHit(npc,threat)&&npc.getLastHurtByMobTimestamp()!=n.getInt(LAST_HURT);
    }
    private static Goal beginRetreat(Mob npc,ServerLevel level,LivingEntity threat){
        Vec3 away=npc.position().subtract(threat.position());double len=Math.hypot(away.x,away.z);
        if(len<.01){double yaw=Math.toRadians(npc.getYRot());away=new Vec3(-Math.sin(yaw),0,Math.cos(yaw));len=1;}
        double ax=away.x/len,az=away.z/len;var n=npc.getPersistentData();
        // One bounded destination search for this threat episode. Prefer straight away, then lateral alternatives;
        // all endpoint corners must already be loaded. The normal local collision steering handles the route.
        n.putUUID(LAST_THREAT,threat.getUUID());n.putInt(LAST_HURT,recentHit(npc,threat)?npc.getLastHurtByMobTimestamp():-1);
        for(double radius:new double[]{10,7,5})for(double ang:new double[]{0,.65,-.65,1.20,-1.20}){
            double c=Math.cos(ang),s=Math.sin(ang);Vec3 delta=new Vec3((ax*c-az*s)*radius,2.4,(ax*s+az*c)*radius);
            var point=npc.position().add(delta);if(!clear(npc,level,delta))continue;
            n.putBoolean(RETREAT,true);n.putDouble(RETREAT_X,point.x);n.putDouble(RETREAT_Y,point.y);n.putDouble(RETREAT_Z,point.z);
            return new Goal(point,false,false,true);
        }
        return null;
    }
    private static Goal storedRetreat(Mob npc){var n=npc.getPersistentData();return n.getBoolean(RETREAT)?new Goal(new Vec3(n.getDouble(RETREAT_X),n.getDouble(RETREAT_Y),n.getDouble(RETREAT_Z)),false,false,true):null;}
    private static boolean clear(Mob npc,ServerLevel level,Vec3 delta){
        AABB b=npc.getBoundingBox().move(delta);
        // Check all horizontal corners before querying collision; never acquire/generate missing chunks.
        if(!level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.minZ))||!level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.minZ))
            ||!level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.maxZ))||!level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.maxZ)))return false;
        return level.noCollision(npc,b);
    }
    private static boolean pathClear(Mob npc,ServerLevel level,Vec3 v){
        return clear(npc,level,v)&&(v.lengthSqr()<.005||clear(npc,level,v.scale(2.25)));
    }
    private static boolean below(Mob npc,ServerLevel level,double down){return !clear(npc,level,new Vec3(0,-down,0));}
    private static RacialFlightPolicy.Motion motion(Vec3 v){return new RacialFlightPolicy.Motion(v.x,v.y,v.z);}
    private static Vec3 vector(RacialFlightPolicy.Motion v){return new Vec3(v.x(),v.y(),v.z());}
    private static Vec3 ease(Vec3 current,Vec3 wanted,RacialFlightPolicy.Phase phase){return vector(RacialFlightPolicy.eased(motion(current),motion(wanted),phase));}
    private static RacialFlightPolicy.Phase storedPhase(Mob npc){
        int id=npc.getPersistentData().getInt(PHASE);var values=RacialFlightPolicy.Phase.values();return values[Math.max(0,Math.min(id,values.length-1))];
    }
    private static Vec3 turn(Vec3 v,double angle,double lift){double c=Math.cos(angle),s=Math.sin(angle);return new Vec3((v.x*c-v.z*s)*.86,Math.max(v.y,lift),(v.x*s+v.z*c)*.86);}
    /** At most a pair of local side probes and a capped climb if a forward sweep is obstructed. */
    private static Vec3 steer(Mob npc,ServerLevel level,Vec3 velocity,Vec3 desired,Goal goal,RacialFlightPolicy.Phase phase){
        var n=npc.getPersistentData();Vec3 proposed=ease(velocity,desired,phase);
        if(pathClear(npc,level,proposed)){n.putInt(BLOCKED,0);return proposed;}
        int sign=n.getInt(AVOID_SIDE);if(sign==0)sign=(npc.getId()&1)==0?1:-1;
        if(desired.horizontalDistanceSqr()>.0025){
            for(int i=0;i<2;i++){int s=i==0?sign:-sign;
                Vec3 alternative=turn(desired,s*1.00,goal!=null&&npc.getY()<goal.point.y+2?.10:0);
                Vec3 eased=ease(velocity,alternative,phase);
                if(pathClear(npc,level,eased)){n.putInt(AVOID_SIDE,s);n.putInt(BLOCKED,0);return eased;}
                // If braking is already obstructed, permit a slower lateral escape rather than tunneling.
                Vec3 cautious=alternative.scale(.60);
                if(pathClear(npc,level,cautious)){n.putInt(AVOID_SIDE,s);n.putInt(BLOCKED,0);return cautious;}
            }
        }
        n.putInt(BLOCKED,n.getInt(BLOCKED)+1);
        if(goal!=null&&npc.getY()<goal.point.y+2.5){Vec3 climb=ease(velocity,new Vec3(0,.18,0),phase);if(pathClear(npc,level,climb))return climb;}
        Vec3 brake=ease(velocity,Vec3.ZERO,phase);return clear(npc,level,brake)?brake:Vec3.ZERO;
    }
    private static void face(Mob npc,Vec3 v,Goal goal){
        // A combat approach faces the actual assigned foe, even while braking or sidestepping.
        // Escape and passive navigation face travel. Native MCA look/body controllers can reset
        // their yaw each tick, so ease from the flight controller's previous heading instead.
        Vec3 toward=goal==null?Vec3.ZERO:goal.point.subtract(npc.position());
        Vec3 look=goal!=null&&goal.combat&&toward.horizontalDistanceSqr()>.003?toward:v.horizontalDistanceSqr()>.003?v:toward;
        if(look.horizontalDistanceSqr()>.003){
            var n=npc.getPersistentData();float wanted=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
            float prior=n.contains(FLIGHT_YAW)?n.getFloat(FLIGHT_YAW):npc.getYRot();
            float yaw=Mth.approachDegrees(prior,wanted,18);n.putFloat(FLIGHT_YAW,yaw);
            npc.setYRot(yaw);npc.setYBodyRot(yaw);npc.setYHeadRot(yaw);
        }
        if(goal!=null)npc.getLookControl().setLookAt(goal.point.x,goal.point.y+1,goal.point.z);
    }
    private static void stop(Mob npc){
        var n=npc.getPersistentData();if(!n.getBoolean(ACTIVE))return;
        n.remove(ACTIVE);n.remove(TIME);n.remove(PHASE);n.remove(FLIGHT_YAW);n.remove(BLOCKED);n.remove(AVOID_SIDE);n.remove(RETREAT);n.remove(RETREAT_X);n.remove(RETREAT_Y);n.remove(RETREAT_Z);n.putLong(COOLDOWN,npc.level().getGameTime()+60);
        npc.setNoGravity(false);
        // Do not erase legitimate damage or grant persistent fall immunity.
        if(npc.onGround())npc.fallDistance=0;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob npc)||!(npc.level() instanceof ServerLevel level))return;
        var n=npc.getPersistentData();boolean active=n.getBoolean(ACTIVE);
        if(!active){if(npc.tickCount%10!=Math.floorMod(npc.getId(),10)||!McaBridge.isMcaVillager(npc))return;}
        if(!eligible(npc)){if(active)stop(npc);return;}
        if(npc.getHealth()>npc.getMaxHealth()*.45f){n.remove(LAST_THREAT);n.remove(LAST_HURT);}
        // Read only actual native target memory; never acquire a new target by scanning.
        LivingEntity rawTarget=McaBridge.getCurrentAttackTarget(npc);
        LivingEntity assigned=allowedThreat(npc,rawTarget,false)?rawTarget:null;
        LivingEntity danger=retreatThreat(npc,assigned);
        Goal goal=storedRetreat(npc);boolean continuingRetreat=goal!=null;
        if(!continuingRetreat&&danger!=null&&freshRetreat(npc,danger)
                &&(active&&storedPhase(npc)!=RacialFlightPolicy.Phase.LANDING||!active&&!npc.isNoGravity()&&npc.onGround()
                &&level.getGameTime()>=n.getLong(COOLDOWN)&&clear(npc,level,new Vec3(0,.8,0)))){
            goal=beginRetreat(npc,level,danger);
            if(goal!=null&&active)n.putInt(PHASE,RacialFlightPolicy.Phase.PURSUIT.ordinal());
        }
        // A low-health fighter that already fled this threat does not auto-fly back to attack it.
        // Keep vanilla/native ground behavior; do not replace or clear any actual target memory.
        boolean sameConsumedThreat=assigned!=null&&n.hasUUID(LAST_THREAT)&&n.getUUID(LAST_THREAT).equals(assigned.getUUID())
            &&npc.getHealth()<=npc.getMaxHealth()*.45f;
        if(goal==null&&danger==null&&!sameConsumedThreat)goal=goal(npc,rawTarget,assigned);
        boolean valid=goal!=null&&level.hasChunkAt(BlockPos.containing(goal.point))&&npc.position().distanceToSqr(goal.point)<=24*24;
        if(!active){
            if(!valid||npc.isNoGravity()||level.getGameTime()<n.getLong(COOLDOWN)
                ||!RacialFlightPolicy.mustTakeOff(goal.point.y-npc.getY(),npc.position().distanceTo(goal.point),npc.onGround(),clear(npc,level,new Vec3(0,.8,0)),goal.combat,goal.retreat)){
                // If a retreat endpoint was staged but the takeoff gate closed, never leave a stale escape active.
                n.remove(RETREAT);n.remove(RETREAT_X);n.remove(RETREAT_Y);n.remove(RETREAT_Z);return;
            }
            n.putBoolean(ACTIVE,true);n.putInt(TIME,0);n.putInt(PHASE,RacialFlightPolicy.Phase.TAKEOFF.ordinal());n.putInt(BLOCKED,0);npc.setNoGravity(true);
        }
        int age=n.getInt(TIME)+1;n.putInt(TIME,age);
        if(age>240){stop(npc);return;}
        Vec3 offset=valid?goal.point.subtract(npc.position()):Vec3.ZERO;
        double horizontal=Math.sqrt(offset.horizontalDistanceSqr());
        double dy=offset.y+(valid&&goal.combat?RacialFlightPolicy.combatHoverHeight(goal.grounded,horizontal):0);
        boolean support=valid&&(!goal.combat||goal.grounded)&&horizontal<1.6&&Math.abs(dy)<1.1&&below(npc,level,1.0);
        boolean retreatArrived=valid&&goal.retreat&&horizontal<1.0&&Math.abs(dy)<1.1;
        var phase=RacialFlightPolicy.nextPhase(storedPhase(npc),age,valid,age>160||n.getInt(BLOCKED)>=24||retreatArrived,valid&&goal.combat,valid&&goal.grounded,horizontal,dy,support);
        n.putInt(PHASE,phase.ordinal());Vec3 current=npc.getDeltaMovement();boolean landing=phase==RacialFlightPolicy.Phase.LANDING;
        if(landing&&(npc.onGround()||below(npc,level,.17))){stop(npc);return;}
        Vec3 desired=vector(RacialFlightPolicy.desired(phase,age,offset.x,dy,offset.z,valid&&goal.combat,landing&&below(npc,level,.70)));
        Vec3 v;
        if(landing){
            v=ease(current,desired,phase);
            if(!clear(npc,level,v)){Vec3 down=new Vec3(0,Math.min(-.085,v.y),0);if(clear(npc,level,down))v=down;else{stop(npc);return;}}
        }else v=steer(npc,level,current,desired,valid?goal:null,phase);
        face(npc,v,landing?null:goal);
        npc.setNoGravity(true);npc.setDeltaMovement(v);npc.fallDistance=0;
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(event.getEntity() instanceof Mob npc&&npc.getPersistentData().getBoolean(ACTIVE))stop(npc);
    }
}
