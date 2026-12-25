package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadMerchantEvidence;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.BossAftermathQuests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Server-only, low-rate, read-only sightings. Native MCA Quests owns the village-supply quest and payout. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class WanderingTraderTrigger {
    private WanderingTraderTrigger(){}
    private static final double RESIDENT_RANGE=40.0;
    @SubscribeEvent public static void onServerTick(ServerTickEvent.Post event){
        ServerLevel level=event.getServer().overworld();long now=level.getGameTime();
        if(level.isClientSide()||level.getDifficulty()==Difficulty.PEACEFUL||!enabled()
                ||!WanderingTraderPolicy.isValidTick(now)||!WanderingTraderQuestBridge.isReady())return;
        List<ServerPlayer> players=level.players();if(players.isEmpty())return;
        WanderingTraderData data=WanderingTraderData.get(level);data.prune(now);
        int observed=0, start=(int)Math.floorMod(now/WanderingTraderPolicy.TICK_INTERVAL,(long)players.size());
        for(int i=0;i<Math.min(4,players.size())&&observed<WanderingTraderPolicy.MAX_OBSERVATIONS_PER_PASS;i++){
            ServerPlayer p=players.get((start+i)%players.size());
            if(p instanceof FakePlayer||!safeWitness(level,p))continue;
            var candidates=level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(WanderingTraderPolicy.PLAYER_SCAN_RADIUS),
                m->m.isAlive()&&!data.hasSeen(m.getUUID())&&potentialMerchant(m));
            if(candidates.isEmpty())continue;
            int offset=(int)Math.floorMod(now/WanderingTraderPolicy.TICK_INTERVAL,(long)candidates.size());
            for(int j=0;j<candidates.size()&&observed++<WanderingTraderPolicy.MAX_OBSERVATIONS_PER_PASS;j++){
                if(offerFor(level,data,candidates.get((j+offset)%candidates.size()),p,now)!=null)return;
            }
        }
    }
    private static boolean enabled(){
        try{return SuperPatchConfig.STORIES_ENABLED.get();}
        catch(IllegalStateException ignored){return false;}
    }
    private static boolean potentialMerchant(Entity e){
        return e instanceof WanderingTrader&&e.getType()==EntityType.WANDERING_TRADER
            || McaBridge.isMcaVillager(e)&&RoadAdventurers.isAdventurer(e)&&RoadAdventurers.currentDestination(e).isPresent();
    }
    public static boolean isEligibleMerchant(Entity e){return classify(e)!=null;}
    public static WanderingTraderPolicy.SourceKind classify(Entity e){
        if(!(e instanceof Mob m)||!(e.level() instanceof ServerLevel level)||!e.isAlive()||level.getEntity(e.getUUID())!=e
            ||!level.isLoaded(e.blockPosition())||m.getTarget()!=null||m.isAggressive()||recentlyHurt(m))return null;
        if(e instanceof AbstractVillager v&&v.getTradingPlayer()!=null)return null;
        if(e instanceof WanderingTrader&&e.getType()==EntityType.WANDERING_TRADER)
            return WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER;
        if(potentialMerchant(e)&&RoadMerchantEvidence.confirmedActiveTrip(e))
            return WanderingTraderPolicy.SourceKind.NATIVE_ROAD_ADVENTURER;
        return null;
    }
    private static boolean recentlyHurt(LivingEntity e){
        return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;
    }
    private static boolean safeWitness(ServerLevel level,ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&p.serverLevel()==level&&!recentlyHurt(p)
            &&level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(32),m->m.isAlive()&&p.equals(m.getTarget())).isEmpty();
    }
    private record Home(int id,BlockPos center){}
    private static Home home(Mob npc){
        try{
            Object r=npc.getClass().getMethod("getResidency").invoke(npc);
            Object v=r.getClass().getMethod("getHomeVillage").invoke(r);
            if(!(v instanceof Optional<?> found)||found.isEmpty())return null;
            Object village=found.get();int id=(int)village.getClass().getMethod("getId").invoke(village);
            return id<0?null:new Home(id,new BlockPos((Vec3i)village.getClass().getMethod("getCenter").invoke(village)));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    /** Explicit real witness and actual MCA settlement. Only one persisted claim may publish. */
    public static UUID offerFor(ServerLevel level,WanderingTraderData data,Entity merchant,ServerPlayer witness,long now){
        if(level==null||data==null||merchant==null||witness==null||level!=level.getServer().overworld()
            ||data!=WanderingTraderData.get(level)||now!=level.getGameTime()
            ||level.getDifficulty()==Difficulty.PEACEFUL||!enabled()||!WanderingTraderQuestBridge.isDefinitionResolved(level)
            ||merchant.level()!=level||merchant.distanceToSqr(witness)>WanderingTraderPolicy.PLAYER_SCAN_RADIUS*WanderingTraderPolicy.PLAYER_SCAN_RADIUS
            ||!safeWitness(level,witness)||data.hasSeen(merchant.getUUID()))return null;
        var source=classify(merchant);if(source==null)return null;
        var residents=new ArrayList<>(level.getEntitiesOfClass(Mob.class,witness.getBoundingBox().inflate(RESIDENT_RANGE),
            npc->npc.isAlive()&&npc!=merchant&&!npc.isBaby()&&McaBridge.isMcaVillagerAdult(npc)
                &&!GoblinKidnappingService.isRestrainedCaptive(npc)&&npc.getTarget()==null&&!recentlyHurt(npc)
                &&!(npc instanceof AbstractVillager trading&&trading.getTradingPlayer()!=null)
                &&BossAftermathQuests.residentWelcomes(npc,witness)));
        residents.sort(Comparator.comparingDouble(npc->npc.distanceToSqr(witness)));
        int checked=0;
        for(Mob npc:residents){
            if(++checked>8)break;
            var home=home(npc);
            if(home==null||!npc.blockPosition().closerThan(home.center(),64)
                ||!home.center().closerThan(merchant.blockPosition(),Math.sqrt(WanderingTraderPolicy.SETTLEMENT_PROXIMITY_SQ)))continue;
            if(!data.reserve(merchant.getUUID(),home.id(),source,now))continue;
            try{
                UUID circumstance=WanderingTraderQuestBridge.open(level,home.id(),npc.getUUID(),merchant.getUUID());
                if(circumstance==null){data.rejected(merchant.getUUID());return null;}
                data.published(merchant.getUUID(),circumstance);
                TensuraHearthwrightMod.LOGGER.info("[Roleplay] roadside supply circumstance {} from actual {} {} in village {}",circumstance,source,merchant.getUUID(),home.id());
                return circumstance;
            }catch(RuntimeException|LinkageError ex){
                TensuraHearthwrightMod.LOGGER.warn("[Roleplay] roadside supply publication uncertain for {}: {}",merchant.getUUID(),ex.toString());
                return null; // fail closed: no duplicate retry after uncertain native outcome
            }
        }
        return null;
    }
}
