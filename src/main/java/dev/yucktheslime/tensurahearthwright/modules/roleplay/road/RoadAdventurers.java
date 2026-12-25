package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * World-local Adventurer role layered onto native MCA villagers. No entity construction,
 * living employment replacement, despawn, village removal, teleportation, loot or player awards.
 * The role persists on the original NPC; roads only provide optional movement destinations.
 * Ordinary town trips need two different MCA towns; rare dungeon trips use a real planned road endpoint.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class RoadAdventurers {
    private static final String ROLE="hearthwright_road_adventurer";
    private static final String ROUTE="hearthwright_road_journey";
    private static final String NEXT="hearthwright_road_next_attempt";
    private static final String BUSY="hearthwright_expedition_busy_until";
    private static final String APPROACH_BUSY="hearthwright_approach_busy_until";
    private static final String RECON_BUSY="hearthwright_recon_busy_until";
    private static final String RUIN="hearthwright_road_dungeon_arrived_until";
    private static final long JOURNEY_LIFE=72_000, RETRY=2_400, ARRIVAL_REST=12_000;
    private static final int MAX_TRAVELERS_PER_PULSE=4, MAX_CANDIDATES_PER_PULSE=32;
    private static final Map<ServerLevel,Long> LAST_DEPARTURE=new WeakHashMap<>();
    private static final Map<ServerLevel,LinkedHashMap<Integer,Long>> HOME_DEPARTURES=new WeakHashMap<>();
    private record Home(int id,boolean raid) {}
    private RoadAdventurers(){}

    /** Optional exact Roads API is available; an individual trip also requires real cached road evidence. */
    public static boolean roadIntegrationAvailable(){return AtariRoads.available();}

    /** Persistent role, deliberately independent of temporary navigation and expedition ownership. */
    public static boolean isAdventurer(Entity entity){
        return entity!=null&&McaBridge.isMcaVillager(entity)
            &&(entity.getPersistentData().getBoolean(ROLE)||McaAdventurerCareer.nativeCareer(entity));
    }

    /** Real native Adventurer job is visible through MCA's existing profession and family UI. */
    public static boolean usesNativeAdventurerJob(Entity entity){return McaAdventurerCareer.nativeCareer(entity);}

    /** Real unattached adult only; no living employment is overwritten and existing home is retained. */
    public static boolean tryAssignAdventurer(Entity entity){
        if(!(entity instanceof Mob mob)||!(entity.level() instanceof ServerLevel)||!free(mob))return false;
        // An actual unemployed NPC gains MCA's existing Adventurer career. Existing workers keep their jobs.
        McaAdventurerCareer.adoptIfUnemployed(mob);
        entity.getPersistentData().putBoolean(ROLE,true);
        return true;
    }

    /** Pause road movement while another confirmed adventure is using this villager. */
    public static void setExpeditionBusy(Entity entity,boolean busy){
        if(entity==null||!(entity.level() instanceof ServerLevel level)||!isAdventurer(entity))return;
        if(busy)entity.getPersistentData().putLong(BUSY,level.getGameTime()+JOURNEY_LIFE);
        else entity.getPersistentData().remove(BUSY);
    }

    public static boolean expeditionEligible(Entity entity){
        return entity instanceof Mob mob && entity.level() instanceof ServerLevel level
                && isAdventurer(entity)&&!busy(mob,level.getGameTime())&&free(mob);
    }

    /** Stored destination of an actual chosen road journey, never an invented town or generated structure. */
    public static Optional<BlockPos> currentDestination(Entity entity){
        if(!isAdventurer(entity)||!(entity.level() instanceof ServerLevel level))return Optional.empty();
        CompoundTag data=entity.getPersistentData();
        if(!data.contains(ROUTE,Tag.TAG_COMPOUND))return Optional.empty();
        CompoundTag journey=data.getCompound(ROUTE);
        if(journey.getLong("expires")<=level.getGameTime()||!journey.getString("dimension").equals(level.dimension().location().toString())
                ||!journey.contains("destination",Tag.TAG_LONG))return Optional.empty();
        return Optional.of(BlockPos.of(journey.getLong("destination")));
    }

    /** Evidence only: a genuine loaded road-to-dungeon approach was reached recently. */
    public static boolean recentDungeonApproach(Entity entity){
        return isAdventurer(entity)&&entity.level() instanceof ServerLevel level
            && entity.getPersistentData().getLong(RUIN)>level.getGameTime();
    }
    public static boolean isOnDungeonRoute(Entity entity){
        return currentDestination(entity).isPresent()&&entity.getPersistentData().getCompound(ROUTE).getBoolean("toDungeon");
    }

    /** A separate scoped pause avoids boss-quest cleanup releasing an approach expedition (and vice versa). */
    public static void setDungeonApproachBusy(Entity entity,boolean busy){
        if(entity==null||!(entity.level() instanceof ServerLevel level))return;
        if(busy&&isAdventurer(entity))entity.getPersistentData().putLong(APPROACH_BUSY,level.getGameTime()+JOURNEY_LIFE);
        else if(!busy)entity.getPersistentData().remove(APPROACH_BUSY);
    }
    /** Distinct ownership for actual-structure reconnaissance. Other journey cleanup cannot release it. */
    public static void setRuinReconBusy(Entity entity,boolean busy){
        if(entity==null||!(entity.level() instanceof ServerLevel level))return;
        if(busy&&isAdventurer(entity))entity.getPersistentData().putLong(RECON_BUSY,level.getGameTime()+JOURNEY_LIFE);
        else if(!busy)entity.getPersistentData().remove(RECON_BUSY);
    }
    /** Physical standability only; the caller must separately verify exact generated structure evidence. */
    public static boolean reconStanding(Entity entity,BlockPos expected){
        if(!(entity instanceof Mob mob)||!(mob.level() instanceof ServerLevel level)||expected==null)return false;
        BlockPos physical=standing(level,new RoadRoutePlanner.Sample(expected.getX(),expected.getY()-1,expected.getZ()));
        return expected.equals(physical);
    }
    /** Movement to an already-loaded physical witness using the same bounded native MCA navigation envelope. */
    public static boolean guideRuinRecon(Entity entity,BlockPos expected){
        if(!(entity instanceof Mob mob)||!(mob.level() instanceof ServerLevel level)||!free(mob)
            ||expected==null||!mob.blockPosition().closerThan(expected,40)||!reconStanding(mob,expected)||!loadedEnvelope(level,mob,expected))return false;
        try{
            mob.getClass().getMethod("moveTowards",BlockPos.class,float.class,int.class).invoke(mob,expected,0.8F,1);
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }

    private record VerifiedApproach(RoadRoutePlanner.Route route,int index,RoadRoutePlanner.End target,BlockPos physical){}
    /** Reconfirm the persisted itinerary against the actual cached AtariKafa endpoint, every time it matters.
     * A stale flag, merely recent arrival, or absent/cold native road cache never creates a candidate. */
    private static Optional<VerifiedApproach> approach(Entity entity,long minRemaining){
        if(!(entity instanceof Mob mob)||!(mob.level() instanceof ServerLevel level)||!roadIntegrationAvailable()||!isOnDungeonRoute(mob))return Optional.empty();
        CompoundTag trip=mob.getPersistentData().getCompound(ROUTE);
        if(minRemaining<0||trip.getLong("expires")-level.getGameTime()<minRemaining)return Optional.empty();
        BlockPos saved=currentDestination(mob).orElse(null);
        if(saved==null)return Optional.empty();
        var found=AtariRoads.nearest(level,mob.getBlockX(),mob.getBlockZ());
        if(found.isEmpty())return Optional.empty();
        var spot=found.get();var route=spot.route();
        var origin=end(trip,"from");var target=end(trip,"to");
        if(!target.dungeon()||origin.equals(target)||route.direction(origin)==0||route.direction(target)==0)return Optional.empty();
        var sample=route.destination(target);
        if(saved.getX()!=sample.x()||saved.getZ()!=sample.z()||saved.getY()!=sample.y()+1)return Optional.empty();
        BlockPos physical=standing(level,sample);
        if(physical==null)return Optional.empty();
        return Optional.of(new VerifiedApproach(route,spot.index(),target,physical));
    }
    /** Verified loaded physical approach; the road tag is not evidence of an occupied/generated dungeon. */
    public static Optional<BlockPos> verifiedDungeonApproach(Entity entity,long minRemaining){
        return approach(entity,minRemaining).map(VerifiedApproach::physical);
    }
    /** Issue only a bounded real native MCA road waypoint; do not advance the saved itinerary or mark arrival. */
    public static boolean guideDungeonApproach(Entity entity,BlockPos expected){
        if(!(entity instanceof Mob mob)||!(mob.level() instanceof ServerLevel level)||!free(mob))return false;
        var route=approach(entity,0);
        if(route.isEmpty()||!route.get().physical().equals(expected))return false;
        var verified=route.get();var next=RoadRoutePlanner.next(verified.route(),verified.index(),verified.target(),mob.getX(),mob.getZ());
        if(next.isEmpty())return false;
        BlockPos goal=standing(level,next.get().target());
        if(goal==null||!loadedEnvelope(level,mob,goal))return false;
        if(next.get().arrived())return mob.distanceToSqr(goal.getX()+0.5,goal.getY(),goal.getZ()+0.5)<=9;
        try{
            mob.getClass().getMethod("moveTowards",BlockPos.class,float.class,int.class).invoke(mob,goal,0.8F,1);
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }

    /** No call to MCA to remove a home, unlink family, abandon work, or overwrite an existing job. */
    private static boolean free(Mob mob){
        if(!mob.isAlive()||mob.isBaby()||mob.isSleeping()||mob.isPassenger()||mob.isVehicle()
            ||mob.getHealth()<mob.getMaxHealth()*0.6F||!McaBridge.isMcaVillagerAdult(mob)
            ||mob.getPersistentData().contains("hw_story")||McaBridge.getCurrentAttackTarget(mob)!=null
            ||McaBridge.getFollowingPlayerUuid(mob).isPresent()
            ||mob instanceof AbstractVillager trader&&trader.getTradingPlayer()!=null)return false;
        try {
            if(Boolean.TRUE.equals(invoke(mob,"isHostile"))||!(mob.level() instanceof ServerLevel level)
                ||level.isRaided(mob.blockPosition()))return false;
            Optional<Home> home=home(mob,level);
            if(home.isEmpty()||home.get().raid)return false;
            if(home.get().id>=0){
                // A resident keeps the same native home; only actually unemployed adults take a round trip.
                if(!McaAdventurerCareer.unemployed(mob)&&!McaAdventurerCareer.nativeCareer(mob))return false;
            }
            Object brain=invoke(mob,"getVillagerBrain");
            if(!"MOVE".equals(String.valueOf(invoke(brain,"getMoveState")))
                ||!"NONE".equals(String.valueOf(invoke(brain,"getCurrentJob")))
                ||!empty(invoke(brain,"getJobAssigner"))||Boolean.TRUE.equals(invoke(brain,"isPanicking")))return false;
            Object relationships=invoke(mob,"getRelationships");
            if(!empty(invoke(relationships,"getPartnerUUID")))return false;
            Object family=invoke(relationships,"getFamilyEntry");
            if(!(invoke(family,"children") instanceof Set<?> children)||!children.isEmpty())return false;
            Object conversation=mob.getClass().getField("conversationManager").get(mob);
            return empty(invoke(conversation,"getCurrentMessage"));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex) { return false; }
    }
    /** Home ID is a native saved village ID, not a home assigned by Hearthwright. */
    private static Optional<Home> home(Mob mob,ServerLevel level){
        try {
            Object residency=invoke(mob,"getResidency");
            Object answer=invoke(residency,"getHomeVillage");
            if(!(answer instanceof Optional<?> village))return Optional.empty();
            if(village.isEmpty())return empty(invoke(residency,"getHome"))?Optional.of(new Home(-1,false)):Optional.empty();
            Object nativeVillage=village.get();
            if(!Boolean.TRUE.equals(invoke(nativeVillage,"isVillage"))
                ||!(invoke(nativeVillage,"getCenter") instanceof Vec3i center))return Optional.empty();
            int id=(int)invoke(nativeVillage,"getId");
            return id<0?Optional.empty():Optional.of(new Home(id,level.isRaided(new BlockPos(center))));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return Optional.empty();}
    }
    private static Object invoke(Object target,String method)throws ReflectiveOperationException {
        if(target==null)throw new ReflectiveOperationException("Missing native MCA value");
        return target.getClass().getMethod(method).invoke(target);
    }
    private static boolean empty(Object o){return o instanceof Optional<?> optional&&optional.isEmpty();}
    private static boolean busy(Entity e,long now){return e.getPersistentData().getLong(BUSY)>now||e.getPersistentData().getLong(APPROACH_BUSY)>now||e.getPersistentData().getLong(RECON_BUSY)>now;}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        ServerLevel level=event.getServer().overworld();
        if(level==null||level.getGameTime()%40!=0||!AtariRoads.available())return;
        long now=level.getGameTime();
        List<ServerPlayer> players=level.players();
        if(players.isEmpty())return;
        Set<UUID> seen=new HashSet<>();
        List<Mob> traveling=new ArrayList<>(), candidates=new ArrayList<>();
        int start=Math.floorMod(now/40,players.size());
        // Only players' currently loaded 48-block neighbourhoods, max four players per pulse.
        for(int n=0;n<Math.min(4,players.size());n++){
            ServerPlayer player=players.get((start+n)%players.size());
            if(player.isSpectator()||!player.isAlive())continue;
            AABB box=player.getBoundingBox().inflate(48,24,48);
            for(Mob npc:level.getEntitiesOfClass(Mob.class,box,McaBridge::isMcaVillager)){
                if(!seen.add(npc.getUUID()))continue;
                if(npc.getPersistentData().contains(ROUTE,Tag.TAG_COMPOUND)){
                    if(traveling.size()<MAX_TRAVELERS_PER_PULSE)traveling.add(npc);
                }else if(candidates.size()<MAX_CANDIDATES_PER_PULSE)candidates.add(npc);
            }
        }
        for(Mob npc:traveling) advance(level,npc,now);
        // At most one real departure per 30 seconds world-wide, four active near observers per pulse.
        if(traveling.size()>=MAX_TRAVELERS_PER_PULSE||now-LAST_DEPARTURE.getOrDefault(level,-600L)<600)return;
        if(candidates.isEmpty())return;
        int first=level.random.nextInt(candidates.size());
        for(int i=0;i<candidates.size();i++){
            Mob npc=candidates.get((first+i)%candidates.size());
            CompoundTag data=npc.getPersistentData();
            if(data.getLong(NEXT)>now||busy(npc,now)||!free(npc)||playerNear(level,npc))continue;
            // Role remains rare; established adventurers retry more often than newcomers.
            data.putLong(NEXT,now+RETRY+level.random.nextInt(1200));
            if(!isAdventurer(npc)&&level.random.nextInt(4)!=0)continue;
            if(!loadedEnvelope(level,npc,npc.blockPosition()))continue;
            if(startJourney(level,npc,now)){LAST_DEPARTURE.put(level,now);break;}
        }
    }
    private static boolean playerNear(ServerLevel level,Mob mob){
        for(ServerPlayer player:level.players())
            if(!player.isSpectator()&&player.distanceToSqr(mob)<25)return true;
        return false;
    }
    private static boolean startJourney(ServerLevel level,Mob mob,long now){
        Optional<Home> residence=home(mob,level);
        if(residence.isEmpty()||residence.get().raid)return false;
        int homeId=residence.get().id;
        LinkedHashMap<Integer,Long> hometowns=HOME_DEPARTURES.computeIfAbsent(level,l->new LinkedHashMap<>());
        if(homeId>=0&&hometowns.getOrDefault(homeId,0L)>now)return false;
        Optional<AtariRoads.Spot> found=AtariRoads.nearest(level,mob.getBlockX(),mob.getBlockZ());
        if(found.isEmpty())return false;
        AtariRoads.Spot spot=found.get(); RoadRoutePlanner.Route road=spot.route();
        int from=village(level,road.from(),road.sample(0)),to=village(level,road.to(),road.sample(road.size()-1));
        Optional<RoadRoutePlanner.End> pick=RoadRoutePlanner.choose(road,from,to,spot.index(),
            level.random.nextInt(8)==0,level.random.nextBoolean());
        if(pick.isEmpty())return false;
        RoadRoutePlanner.End destination=pick.get();
        if(homeId>=0&&!RoadRoutePlanner.residentMayDepart(road,destination,spot.index(),from,to,homeId))return false;
        RoadRoutePlanner.End origin=road.direction(destination)==1?road.from():road.to();
        RoadRoutePlanner.Sample last=road.destination(destination);
        // Dungeon roads are only an approach: require an already-loaded physical walkable endpoint.
        // It is not a claim that a dungeon is occupied, nor does it spawn any encounter.
        if(destination.dungeon()&&standing(level,last)==null)return false;
        var next=RoadRoutePlanner.next(road,spot.index(),destination,mob.getX(),mob.getZ());
        if(next.isEmpty()||next.get().arrived()||standing(level,next.get().target())==null)return false;
        if(!tryAssignAdventurer(mob))return false; // also safely upgrades existing unemployed role holders
        CompoundTag journey=new CompoundTag();
        putEnd(journey,"from",origin); putEnd(journey,"to",destination);
        journey.putInt("home",homeId);
        journey.putBoolean("returning",false);
        journey.putString("dimension",level.dimension().location().toString());
        journey.putLong("destination",new BlockPos(last.x(),last.y()+1,last.z()).asLong());
        journey.putLong("expires",now+JOURNEY_LIFE);
        mob.getPersistentData().put(ROUTE,journey);
        if(homeId>=0){
            hometowns.put(homeId,now+48_000);
            while(hometowns.size()>128)hometowns.remove(hometowns.keySet().iterator().next());
        }
        advance(level,mob,now);
        return true;
    }
    private static void putEnd(CompoundTag tag,String key,RoadRoutePlanner.End end){
        tag.putInt(key+"X",end.x());tag.putInt(key+"Z",end.z());tag.putBoolean(key+"Dungeon",end.dungeon());
    }
    private static RoadRoutePlanner.End end(CompoundTag tag,String key){
        return new RoadRoutePlanner.End(tag.getInt(key+"X"),tag.getInt(key+"Z"),tag.getBoolean(key+"Dungeon"));
    }

    private static void advance(ServerLevel level,Mob mob,long now){
        CompoundTag data=mob.getPersistentData(),trip=data.getCompound(ROUTE);
        if(currentDestination(mob).isEmpty()){stopTrip(mob,now+RETRY);return;}
        // A quest, fight, family, native job, raid, conversation or player interaction always wins.
        if(busy(mob,now)||!free(mob)||playerNear(level,mob)||trip.getLong("restUntil")>now)return;
        Optional<Home> residence=home(mob,level);
        // Native home is never reassigned or removed. If MCA changes it itself, abandon our own itinerary.
        if(residence.isEmpty()||!trip.contains("home",Tag.TAG_INT)||residence.get().id!=trip.getInt("home")){
            stopTrip(mob,now+RETRY);return;
        }
        if(!loadedEnvelope(level,mob,mob.blockPosition()))return;
        Optional<AtariRoads.Spot> found=AtariRoads.nearest(level,mob.getBlockX(),mob.getBlockZ());
        if(found.isEmpty())return;
        var spot=found.get(); var road=spot.route();
        var origin=end(trip,"from");var target=end(trip,"to");
        if(road.direction(origin)==0||road.direction(target)==0||origin.equals(target))return;
        Optional<RoadRoutePlanner.Decision> next=RoadRoutePlanner.next(road,spot.index(),target,mob.getX(),mob.getZ());
        if(next.isEmpty())return;
        var choice=next.get();
        BlockPos goal=standing(level,choice.target());
        if(goal==null||!loadedEnvelope(level,mob,goal))return;
        if(choice.arrived()){
            // Arrival means actual position at the loaded endpoint, not a countdown or virtual move.
            if(mob.distanceToSqr(goal.getX()+0.5,goal.getY(),goal.getZ()+0.5)>9)return;
            if(target.dungeon())data.putLong(RUIN,now+2400);
            if(trip.getInt("home")>=0&&!trip.getBoolean("returning")){
                // Round trip: reverse the same actual road, not a new random destination or teleport.
                RoadRoutePlanner.Sample homeEnd=road.destination(origin);
                putEnd(trip,"from",target);putEnd(trip,"to",origin);
                trip.putLong("destination",new BlockPos(homeEnd.x(),homeEnd.y()+1,homeEnd.z()).asLong());
                trip.putBoolean("returning",true);
                trip.putLong("restUntil",now+600);
                trip.putLong("expires",now+JOURNEY_LIFE);
                data.put(ROUTE,trip);
            }else stopTrip(mob,now+ARRIVAL_REST);
            return;
        }
        try {
            // Native MCA walk-target request. No forced navigation during combat or interaction.
            mob.getClass().getMethod("moveTowards",BlockPos.class,float.class,int.class).invoke(mob,goal,0.8F,1);
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ignored) {
            stopTrip(mob,now+RETRY);
        }
    }
    private static void stopTrip(Mob mob,long next){
        mob.getPersistentData().remove(ROUTE);
        mob.getPersistentData().putLong(NEXT,next);
    }
    /** Real settlement recognized by MCA's existing village manager; not a generated/candidate ID. */
    private static int village(ServerLevel level,RoadRoutePlanner.End end,RoadRoutePlanner.Sample point){
        if(end.dungeon())return -1;
        try {
            Class<?> cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
            Object manager=cls.getMethod("get",ServerLevel.class).invoke(null,level);
            BlockPos where=new BlockPos(end.x(),point.y(),end.z());
            Object answer=cls.getMethod("findNearestVillage",BlockPos.class,int.class).invoke(manager,where,96);
            if(!(answer instanceof Optional<?> optional)||optional.isEmpty())return -1;
            Object village=optional.get();
            if(!Boolean.TRUE.equals(invoke(village,"isVillage")))return -1;
            if(!(invoke(village,"getCenter") instanceof Vec3i center))return -1;
            long dx=(long)center.getX()-end.x(),dz=(long)center.getZ()-end.z();
            if(dx*dx+dz*dz>96L*96L)return -1;
            return (int)invoke(village,"getId");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return -1;}
    }
    /** Check before ALL block reads. Path search neighborhood must already be loaded, not ticketed. */
    private static boolean loadedEnvelope(ServerLevel level,Mob mob,BlockPos target){
        double reach=mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        if(!Double.isFinite(reach)||reach<0||reach>48)return false;
        int radius=Math.max(32,(int)Math.ceil(reach)+16);
        int minX=Math.floorDiv(Math.min(mob.getBlockX(),target.getX())-radius,16);
        int maxX=Math.floorDiv(Math.max(mob.getBlockX(),target.getX())+radius,16);
        int minZ=Math.floorDiv(Math.min(mob.getBlockZ(),target.getZ())-radius,16);
        int maxZ=Math.floorDiv(Math.max(mob.getBlockZ(),target.getZ())+radius,16);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(!level.isLoaded(new BlockPos(x*16+8,target.getY(),z*16+8)))return false;
        return true;
    }
    private static BlockPos standing(ServerLevel level,RoadRoutePlanner.Sample point){
        // Collision shapes may consult neighboring cells, so check their chunks too.
        int cx=Math.floorDiv(point.x(),16),cz=Math.floorDiv(point.z(),16);
        for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++)
            if(!level.isLoaded(new BlockPos(x*16+8,point.y(),z*16+8)))return null;
        for(int dy:new int[]{1,0,2,-1,-2}){
            BlockPos at=new BlockPos(point.x(),point.y()+dy,point.z());
            if(!level.isLoaded(at)||!level.isLoaded(at.above())||!level.isLoaded(at.below()))continue;
            BlockState feet=level.getBlockState(at),head=level.getBlockState(at.above()),floor=level.getBlockState(at.below());
            if(feet.is(Blocks.POWDER_SNOW)||feet.is(Blocks.SWEET_BERRY_BUSH)||feet.is(Blocks.FIRE)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))continue;
            if(!feet.getFluidState().isEmpty()||!head.getFluidState().isEmpty()||!floor.getFluidState().isEmpty())continue;
            if(!feet.getCollisionShape(level,at).isEmpty()||!head.getCollisionShape(level,at.above()).isEmpty()
                ||floor.getCollisionShape(level,at.below()).isEmpty())continue;
            return at;
        }
        return null;
    }

    /** Native interaction remains untouched: a brief role callout, no replacement screen or canceled event. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interaction(PlayerInteractEvent.EntityInteract event){
        if(event.getEntity() instanceof ServerPlayer player&&isAdventurer(event.getTarget())){
            String activity=currentDestination(event.getTarget()).map(p->" — traveling toward "+p.getX()+", "+p.getZ()).orElse("");
            player.displayClientMessage(Component.literal("Adventurer"+activity),true);
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_adventurer").requires(s->s.hasPermission(2))
            .then(Commands.literal("status").then(Commands.argument("npc",EntityArgument.entity()).executes(ctx->{
                Entity npc=EntityArgument.getEntity(ctx,"npc");
                String dest=currentDestination(npc).map(p->p.getX()+", "+p.getY()+", "+p.getZ()).orElse("none");
                ctx.getSource().sendSuccess(()->Component.literal("Adventurer="+isAdventurer(npc)
                    +" | native Adventurer job="+usesNativeAdventurerJob(npc)
                    +" | expedition eligible="+expeditionEligible(npc)+" | destination="+dest),false);return 1;
            })))
            .then(Commands.literal("assign").then(Commands.argument("npc",EntityArgument.entity()).executes(ctx->{
                Entity npc=EntityArgument.getEntity(ctx,"npc");
                if(!tryAssignAdventurer(npc)){
                    ctx.getSource().sendFailure(Component.literal("Only unattached adult MCA NPCs without family, active duties or raids (home-free or unemployed residents) can become adventurers."));return 0;
                }
                ctx.getSource().sendSuccess(()->Component.literal(usesNativeAdventurerJob(npc)
                    ?"Native MCA Adventurer job assigned; identity and home unchanged."
                    :"Adventurer road role assigned without overwriting existing employment."),false);return 1;
            }))));
    }
}
