package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.NativeDungeonApproaches;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ApproachProbe {
    private static final ResourceLocation QUEST=ResourceLocation.parse("tensura_hearthwright:adventurer_approach");
    @GameTest(template="floor",timeoutTicks=240,batch="road_dungeon_approach")
    public static void actualNativeDungeonApproach(GameTestHelper h){
        ServerLevel level=h.getLevel();
        if(!ModList.get().isLoaded("atarikafa_roads")){
            h.assertTrue(!RoadAdventurers.roadIntegrationAvailable(),"Absent Roads API must remain dormant");
            System.out.println("[APPROACH_PROBE] absent Roads: dormant");h.succeed();return;
        }
        var e=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        h.assertTrue(e instanceof AgeableMob,"Native road adventurer fixture unavailable");
        var npc=(AgeableMob)e;npc.setAge(0);
        BlockPos anchor=h.absolutePos(new BlockPos(4,1,4));
        int x=anchor.getX(),y=anchor.getY()-1,z=anchor.getZ(),length=25;
        npc.setPos(x+0.5,y+1,z+0.5);
        h.assertTrue(level.addFreshEntity(npc),"Native adventurer fixture not added");
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"ApproachSurveyProbe"));
        var stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"ApproachWrongPlayer"));
        player.setPos(x+0.5,y+1,z+1.5);stranger.setPos(player.getX(),player.getY(),player.getZ());
        Map<Object,Object> cache=null;Map<Object,Object> prior=new HashMap<>();
        try{
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
            h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc)&&RoadAdventurers.usesNativeAdventurerJob(npc),"Native adventurer career was not assigned");
            UUID original=npc.getUUID();
            npc.getPersistentData().putLong("hearthwright_road_dungeon_arrived_until",level.getGameTime()+2400);
            h.assertTrue(RoadAdventurers.recentDungeonApproach(npc)&&RoadAdventurers.verifiedDungeonApproach(npc,0).isEmpty(),"A stale recent approach alone fabricated a valid destination");
            npc.getPersistentData().remove("hearthwright_road_dungeon_arrived_until");
            Class<?> impl=Class.forName("com.sinanisler.atarikafaroads.world.Roads");
            Class<?> node=Class.forName(impl.getName()+"$Node"),road=Class.forName(impl.getName()+"$Road");
            var cf=impl.getDeclaredField("REGIONS");cf.setAccessible(true);
            @SuppressWarnings("unchecked") Map<Object,Object> nativeCache=(Map<Object,Object>)cf.get(null);cache=nativeCache;
            var pack=impl.getDeclaredMethod("pack",int.class,int.class);pack.setAccessible(true);
            var makeNode=node.getDeclaredConstructor(int.class,int.class,boolean.class,String.class);makeNode.setAccessible(true);
            var makeRoad=road.getDeclaredConstructor(int[].class,int[].class,int[].class,boolean[].class,byte[].class,node,node);makeRoad.setAccessible(true);
            int[] xs=new int[length],ys=new int[length],zs=new int[length];
            for(int i=0;i<length;i++){
                xs[i]=x+i;ys[i]=y;zs[i]=z;
                BlockPos floor=new BlockPos(xs[i],ys[i],zs[i]);
                h.assertTrue(level.isLoaded(floor),"Road fixture would load an ungenerated chunk");
                level.setBlockAndUpdate(floor,Blocks.COBBLESTONE.defaultBlockState());
                level.setBlockAndUpdate(floor.above(),Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(floor.above(2),Blocks.AIR.defaultBlockState());
                Object key=pack.invoke(null,Math.floorDiv(xs[i],128),Math.floorDiv(z,128));
                if(!prior.containsKey(key)){prior.put(key,cache.get(key));cache.remove(key);}
            }
            BlockPos point=new BlockPos(xs[length-1],y+1,z);
            // Actual route cache records and actual placed surface, with fixture-persisted itinerary using production schema.
            // We intentionally do not claim the randomized route chooser made this fixture's initial itinerary.
            CompoundTag trip=new CompoundTag();trip.putInt("fromX",x);trip.putInt("fromZ",z);trip.putBoolean("fromDungeon",false);
            trip.putInt("toX",point.getX());trip.putInt("toZ",z);trip.putBoolean("toDungeon",true);
            trip.putInt("home",-1);trip.putBoolean("returning",false);trip.putString("dimension",level.dimension().location().toString());
            trip.putLong("destination",point.asLong());trip.putLong("expires",level.getGameTime()+72000);
            npc.getPersistentData().put("hearthwright_road_journey",trip);
            h.assertTrue(RoadAdventurers.currentDestination(npc).orElseThrow().equals(point)&&RoadAdventurers.isOnDungeonRoute(npc),"Persisted actual itinerary schema not recognized");
            h.assertTrue(RoadAdventurers.verifiedDungeonApproach(npc,0).isEmpty(),"Cold native cache fabricated an approach");
            h.assertTrue(prior.keySet().stream().noneMatch(nativeCache::containsKey),"Approach read queued native road planning");
            Object from=makeNode.newInstance(x,z,false,"Fixture Road Town End");
            Object to=makeNode.newInstance(point.getX(),z,true,"Fixture Possible Dungeon Approach");
            Object nativeRoad=makeRoad.newInstance(xs,zs,ys,new boolean[length],new byte[length],from,to);
            for(Object key:prior.keySet())cache.put(key,List.of(nativeRoad));
            h.assertTrue(RoadAdventurers.verifiedDungeonApproach(npc,26400).filter(point::equals).isPresent(),"Loaded physical native road endpoint not verified");
            var offer=NativeDungeonApproaches.class.getDeclaredMethod("offerFor",ServerLevel.class,ServerPlayer.class,Mob.class);offer.setAccessible(true);
            var check=NativeDungeonApproaches.class.getDeclaredMethod("canOffer",ServerPlayer.class,Entity.class);check.setAccessible(true);
            var arrive=NativeDungeonApproaches.class.getDeclaredMethod("observeArrival",ServerPlayer.class);arrive.setAccessible(true);
            var done=NativeDungeonApproaches.class.getDeclaredMethod("done",ServerPlayer.class);done.setAccessible(true);
            h.assertTrue(!Boolean.TRUE.equals(check.invoke(null,player,npc)),"No invitation but native approach appeared");
            h.assertTrue(Boolean.TRUE.equals(offer.invoke(null,level,player,npc)),"Verified actual road approach invitation refused");
            h.assertTrue(!RoadAdventurers.expeditionEligible(npc)&&RoadAdventurers.isAdventurer(npc),"Approach reservation did not pause existing traveler");
            // Boss cleanup is independent and must not release the active approach reservation.
            RoadAdventurers.setExpeditionBusy(npc,false);
            h.assertTrue(!RoadAdventurers.expeditionEligible(npc),"Boss pause cleanup released an unrelated approach");
            h.assertTrue(Boolean.TRUE.equals(check.invoke(null,player,npc))&&!Boolean.TRUE.equals(check.invoke(null,stranger,npc)),"Private native offer gate failed");
            var caps=Class.forName("dev.otectus.mcaquests.state.QuestCapabilities");
            Object data=((Optional<?>)caps.getMethod("get",Player.class).invoke(null,player)).orElseThrow();
            var sessions=Class.forName("dev.otectus.mcaquests.quest.OfferSessionService");
            var dataClass=Class.forName("dev.otectus.mcaquests.state.PlayerQuestData");
            var cards=(List<?>)sessions.getMethod("currentOffers",ServerPlayer.class,Entity.class,dataClass,Set.class).invoke(null,player,npc,data,Set.of(QUEST));
            h.assertTrue(!cards.isEmpty(),"Native MCA did not expose the verified approach offer");
            var manager=Class.forName("dev.otectus.mcaquests.quest.QuestManager");
            h.assertTrue(Boolean.TRUE.equals(manager.getMethod("accept",ServerPlayer.class,Entity.class,ResourceLocation.class).invoke(null,player,npc,QUEST)),"Native approach acceptance failed");
            var activeList=(List<?>)dataClass.getMethod("active").invoke(data);
            Object active=activeList.stream().filter(q->{try{return QUEST.equals(q.getClass().getMethod("questId").invoke(q));}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}}).findFirst().orElseThrow();
            h.assertTrue(((OptionalInt)active.getClass().getMethod("frozenReward",int.class).invoke(active,0)).isPresent(),"Useful native reward not frozen");
            var turnIn=manager.getMethod("turnIn",ServerPlayer.class,Entity.class,ResourceLocation.class);
            int before=player.totalExperience;
            arrive.invoke(null,player);
            h.assertTrue(!Boolean.TRUE.equals(done.invoke(null,player))&&!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Acceptance alone completed the approach");
            // No forced chunks or teleport in production. Position changes here only stage real test actors.
            player.setPos(point.getX()+0.5,point.getY(),point.getZ()+0.5);
            arrive.invoke(null,player);
            h.assertTrue(!Boolean.TRUE.equals(done.invoke(null,player))&&!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Lone player falsely completed a paired approach");
            npc.setPos(point.getX()+0.5,point.getY(),point.getZ()+0.5);
            h.assertTrue(RoadAdventurers.verifiedDungeonApproach(npc,0).filter(point::equals).isPresent(),"Arrival lost actual road verification");
            arrive.invoke(null,player);
            h.assertTrue(Boolean.TRUE.equals(done.invoke(null,player)),"Actual paired arrival was not recorded");
            manager.getMethod("settleProgress",ServerPlayer.class).invoke(null,player);
            h.assertTrue(Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Paired actual endpoint did not complete native quest");
            h.assertTrue(player.totalExperience-before==30,"Expected exactly one 30 XP native approach payout");
            h.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST))&&player.totalExperience-before==30,"Duplicate native reward paid");
            h.assertTrue(npc.isAlive()&&original.equals(npc.getUUID())&&level.getEntity(original)==npc,"Approach changed native NPC identity");
            System.out.println("[APPROACH_PROBE] actual cached native AtariKafa approach + physical endpoint + same MCA native adventurer and exact native MCA quest; lone arrival refused, paired arrival paid once");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        finally{
            RoadAdventurers.setDungeonApproachBusy(npc,false);npc.discard();player.discard();stranger.discard();
            if(cache!=null)for(var entry:prior.entrySet()){if(entry.getValue()==null)cache.remove(entry.getKey());else cache.put(entry.getKey(),entry.getValue());}
        }
    }
    @GameTest(template="floor",timeoutTicks=100,batch="road_dungeon_approach_state")
    public static void approachExactContextPersistence(GameTestHelper h){
        try{
            Class<?> cls=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.ApproachData");
            Class<?> trip=Class.forName(cls.getName()+"$Trip"),phase=Class.forName(cls.getName()+"$Phase");
            var dc=cls.getDeclaredConstructor();dc.setAccessible(true);Object data=dc.newInstance();
            var rc=trip.getDeclaredConstructor(UUID.class,UUID.class,String.class,long.class,long.class,phase,UUID.class,long.class);rc.setAccessible(true);
            Object offered=Arrays.stream(phase.getEnumConstants()).filter(v->v.toString().equals("OFFERED")).findFirst().orElseThrow();
            UUID p=UUID.randomUUID(),npc=UUID.randomUUID(),instance=UUID.randomUUID();
            long point=new BlockPos(120,66,-40).asLong();
            Object first=rc.newInstance(p,npc,"minecraft:overworld",point,100L,offered,null,0L);
            var reserve=cls.getDeclaredMethod("reserve",trip,long.class);reserve.setAccessible(true);
            h.assertTrue(Boolean.TRUE.equals(reserve.invoke(data,first,100L)),"Valid local context rejected");
            Object duplicate=rc.newInstance(UUID.randomUUID(),UUID.randomUUID(),"minecraft:overworld",point,100L,offered,null,0L);
            h.assertTrue(!Boolean.TRUE.equals(reserve.invoke(data,duplicate,100L)),"Same actual endpoint reserved twice");
            var bind=trip.getDeclaredMethod("bind",UUID.class,long.class);bind.setAccessible(true);
            Object active=bind.invoke(first,instance,120L);
            var limit=trip.getDeclaredMethod("limit");limit.setAccessible(true);
            h.assertTrue((long)limit.invoke(first)==2500L&&(long)limit.invoke(active)==24120L,"Approach deadline arithmetic invalid");
            var change=cls.getDeclaredMethod("change",trip,trip);change.setAccessible(true);change.invoke(data,first,active);
            CompoundTag saved=((net.minecraft.world.level.saveddata.SavedData)data).save(new CompoundTag(),h.getLevel().registryAccess());
            var load=cls.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
            Object restored=load.invoke(null,saved,h.getLevel().registryAccess());
            var of=cls.getDeclaredMethod("of",UUID.class);of.setAccessible(true);
            h.assertTrue(active.equals(of.invoke(restored,p)),"Exact player/NPC/endpoint/dimension/native instance context not recovered");
            var expire=trip.getDeclaredMethod("expired");expire.setAccessible(true);change.invoke(restored,active,expire.invoke(active));
            var busy=cls.getDeclaredMethod("busy",UUID.class);busy.setAccessible(true);
            h.assertTrue(!Boolean.TRUE.equals(busy.invoke(restored,npc)),"Expired approach still owns traveler");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
