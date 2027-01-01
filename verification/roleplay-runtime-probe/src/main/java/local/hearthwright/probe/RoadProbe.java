package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadRoutePlanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class RoadProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="road_probe")
    public static void actualNativeAdventurerRole(GameTestHelper h){
        var level=h.getLevel();
        var entity=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        h.assertTrue(entity instanceof AgeableMob,"Native MCA adult fixture missing");
        var npc=(AgeableMob)entity;
        try {
            npc.setAge(0);
            BlockPos pos=h.absolutePos(new BlockPos(4,1,4));
            npc.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
            h.assertTrue(level.addFreshEntity(npc),"MCA fixture could not enter world");
            npc.setCustomName(Component.literal("Road Test Adventurer"));
            // A deterministic real native unemployed fixture, never changing production workers.
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
            var uuid=npc.getUUID();
            String name=npc.getDisplayName().getString();
            var profession=npc.getClass().getMethod("getProfessionId");
            h.assertTrue(profession.invoke(npc).equals(ResourceLocation.parse("minecraft:none")),"Native unemployed fixture missing");
            Object clothes=npc.getClass().getMethod("getClothes").invoke(npc);
            var residence=npc.getClass().getMethod("getResidency").invoke(npc);
            var home=residence.getClass().getMethod("getHomeVillage");
            var originalHome=(Optional<?>)home.invoke(residence);
            // A real home-less adult, no fake persistence tag or artificial conversion.
            h.assertTrue(originalHome.isEmpty(),"Isolated MCA test adult already received a home");
            h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc),"Native free MCA adult could not become Adventurer");
            h.assertTrue(RoadAdventurers.isAdventurer(npc),"Persistent road role not observable");
            h.assertTrue(npc.getUUID().equals(uuid)&&level.getEntity(uuid)==npc,"Adventurer replaced native MCA entity");
            h.assertTrue(npc.getDisplayName().getString().equals(name),"Native name was altered");
            var adventurerId=ResourceLocation.parse("mca:adventurer");
            h.assertTrue(RoadAdventurers.usesNativeAdventurerJob(npc)&&adventurerId.equals(profession.invoke(npc)),"Real MCA Adventurer career was not assigned");
            h.assertTrue(Boolean.TRUE.equals(npc.getClass().getMethod("isProfessionImportant").invoke(npc)),"MCA does not recognize native Adventurer job as important");
            Object relationships=npc.getClass().getMethod("getRelationships").invoke(npc);
            Object family=relationships.getClass().getMethod("getFamilyEntry").invoke(relationships);
            h.assertTrue(adventurerId.equals(family.getClass().getMethod("getProfessionId").invoke(family)),"Native saved family occupation did not become Adventurer");
            h.assertTrue("mca.adventurer".equals(family.getClass().getMethod("getProfessionName").invoke(family)),"Native MCA occupation UI key missing");
            h.assertTrue(clothes.equals(npc.getClass().getMethod("getClothes").invoke(npc)),"Existing native outfit not retained");
            npc.getPersistentData().remove("hearthwright_road_adventurer");
            h.assertTrue(RoadAdventurers.isAdventurer(npc),"A native existing Adventurer must be recognized without Hearthwright tag");
            h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc),"Native career could not retain persistent road role");
            h.assertTrue(originalHome.equals(home.invoke(residence)),"Native home registration was altered");
            CompoundTag saved=npc.saveWithoutId(new CompoundTag());
            h.assertTrue(saved.toString().contains("hearthwright_road_adventurer"),"Actual entity NBT omitted role");
            h.assertTrue(RoadAdventurers.expeditionEligible(npc),"Assigned native MCA NPC not eligible");
            RoadAdventurers.setExpeditionBusy(npc,true);
            h.assertTrue(!RoadAdventurers.expeditionEligible(npc)&&RoadAdventurers.isAdventurer(npc),"Busy expedition erased role or didn't pause");
            RoadAdventurers.setExpeditionBusy(npc,false);
            h.assertTrue(RoadAdventurers.expeditionEligible(npc),"Expedition release failed");
            h.assertTrue(RoadAdventurers.currentDestination(npc).isEmpty(),"Assignment fabricated route");
            boolean installed=ModList.get().isLoaded("atarikafa_roads");
            h.assertTrue(RoadAdventurers.roadIntegrationAvailable()==installed,"Exact optional road binding did not match installed stack");
            // Check the same native actor after an explicit in-game/editor-style profession change.
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.FARMER);
            RoadAdventurers.tryAssignAdventurer(npc);
            h.assertTrue(ResourceLocation.parse("minecraft:farmer").equals(profession.invoke(npc)),"Existing paid occupation was overwritten by role assignment");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        finally{npc.discard();}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="road_cache_probe")
    public static void actualRoadApiCachedPath(GameTestHelper h){
        var level=h.getLevel();
        boolean installed=ModList.get().isLoaded("atarikafa_roads");
        if(!installed){
            h.assertTrue(!RoadAdventurers.roadIntegrationAvailable(),"Absent optional road API must remain dormant");
            h.succeed();return;
        }
        h.assertTrue(RoadAdventurers.roadIntegrationAvailable(),"Exact 1.0.1 road binding unavailable");
        try {
            Class<?> impl=Class.forName("com.sinanisler.atarikafaroads.world.Roads");
            Class<?> node=Class.forName(impl.getName()+"$Node"),road=Class.forName(impl.getName()+"$Road");
            var running=impl.getDeclaredField("running");running.setAccessible(true);
            h.assertTrue(running.get(null)==level.getServer(),"Native AtariKafa world/server not initialized");
            var cacheField=impl.getDeclaredField("REGIONS");cacheField.setAccessible(true);
            @SuppressWarnings("unchecked") Map<Object,Object> cache=(Map<Object,Object>)cacheField.get(null);
            var pack=impl.getDeclaredMethod("pack",int.class,int.class);pack.setAccessible(true);
            var makeNode=node.getDeclaredConstructor(int.class,int.class,boolean.class,String.class);makeNode.setAccessible(true);
            var makeRoad=road.getDeclaredConstructor(int[].class,int[].class,int[].class,boolean[].class,byte[].class,node,node);
            makeRoad.setAccessible(true);
            Class<?> adapter=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.road.AtariRoads");
            var nearest=adapter.getDeclaredMethod("nearest",ServerLevel.class,int.class,int.class);nearest.setAccessible(true);
            var physical=RoadAdventurers.class.getDeclaredMethod("standing",ServerLevel.class,RoadRoutePlanner.Sample.class);
            physical.setAccessible(true);
            BlockPos anchor=h.absolutePos(new BlockPos(4,1,4));
            int x=anchor.getX(),y=anchor.getY()-1,z=anchor.getZ();
            Object key=pack.invoke(null,Math.floorDiv(x,128),Math.floorDiv(z,128));
            Object old=cache.remove(key); // deterministic fixture: restored in finally, test worlds only.
            try {
                // Real adapter must NOT call native planner when this region has no cached roads.
                h.assertTrue(((Optional<?>)nearest.invoke(null,level,x,z)).isEmpty(),"Cold-region adapter fabricated a road");
                h.assertTrue(!cache.containsKey(key),"Cold-region call started planning/populated cache");
                int[] xs=new int[7],ys=new int[7],zs=new int[7];
                for(int i=0;i<7;i++){xs[i]=x+i-3;ys[i]=y;zs[i]=z;
                    BlockPos surface=new BlockPos(xs[i],ys[i],zs[i]);
                    h.assertTrue(level.isLoaded(surface),"fixture surface not already loaded");
                    // Isolated test terrain: the native floor template or worldgen may occupy headroom.
                    level.setBlockAndUpdate(surface,Blocks.COBBLESTONE.defaultBlockState());
                    level.setBlockAndUpdate(surface.above(),Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(surface.above(2),Blocks.AIR.defaultBlockState());
                }
                // Populate the ACTUAL Roads 1.0.1 cached Road record, not a replacement fake road API.
                Object from=makeNode.newInstance(xs[0],z,false,"Road Fixture A");
                Object to=makeNode.newInstance(xs[6],z,false,"Road Fixture B");
                Object nativeRoad=makeRoad.newInstance(xs,zs,ys,new boolean[7],new byte[7],from,to);
                cache.put(key,List.of(nativeRoad));
                Optional<?> hit=(Optional<?>)nearest.invoke(null,level,x,z);
                h.assertTrue(hit.isPresent(),"Actual cached RoadNetwork.nearest did not supply fixture");
                Object spot=hit.orElseThrow();
                Method routeMethod=spot.getClass().getDeclaredMethod("route"),indexMethod=spot.getClass().getDeclaredMethod("index");
                routeMethod.setAccessible(true);indexMethod.setAccessible(true);
                var route=(RoadRoutePlanner.Route)routeMethod.invoke(spot);int index=(int)indexMethod.invoke(spot);
                h.assertTrue(index==3&&route.size()==7&&route.from().x()==xs[0]&&route.to().x()==xs[6],
                    "Actual API sample/endpoint metadata lost");
                var waypoint=RoadRoutePlanner.next(route,index,route.to(),x+0.5,z+0.5).orElseThrow();
                h.assertTrue(!waypoint.arrived()&&waypoint.target().x()>x,"Forward waypoint not present");
                // The GameTest harness tickets only its own structure chunks. Production
                // deliberately rejects a point unless its whole 3x3 collision neighborhood is loaded.
                // Explicitly prepare this isolated test fixture (never used by the road integration).
                var sample=waypoint.target();
                int cx=Math.floorDiv(sample.x(),16),cz=Math.floorDiv(sample.z(),16),missing=0;
                for(int ix=cx-1;ix<=cx+1;ix++)for(int iz=cz-1;iz<=cz+1;iz++){
                    BlockPos chunkCenter=new BlockPos(ix*16+8,sample.y(),iz*16+8);
                    if(!level.isLoaded(chunkCenter)){
                        missing++;
                        level.getChunk(ix,iz);
                    }
                    h.assertTrue(level.isLoaded(chunkCenter),"GameTest fixture collision neighborhood still unloaded: "+chunkCenter);
                }
                BlockPos surface=new BlockPos(sample.x(),sample.y(),sample.z());
                h.assertTrue(level.getBlockState(surface).is(Blocks.COBBLESTONE),"Road fixture surface missing at "+surface);
                h.assertTrue(level.getBlockState(surface.above()).isAir()&&level.getBlockState(surface.above(2)).isAir(),
                    "Road fixture headroom obstructed at "+surface);
                System.out.println("[ROAD_PROBE] explicitly prepared "+missing+" previously unloaded GameTest collision-neighborhood chunks");
                // Physical production standing gate reads actual loaded placed blocks.
                BlockPos destination=(BlockPos)physical.invoke(null,level,waypoint.target());
                h.assertTrue(destination!=null&&level.isLoaded(destination)&&destination.getY()==y+1,
                    "Loaded physical actual road stepping cell was not found");
                var e=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
                h.assertTrue(e instanceof AgeableMob,"MCA native walk target fixture missing");
                var npc=(AgeableMob)e;
                npc.setAge(0);npc.setPos(x+0.5,y+1,z+0.5);
                h.assertTrue(level.addFreshEntity(npc),"Native road walker could not enter world");
                try {
                    var uuid=npc.getUUID();
                    // Exact same native MCA walk-target method as production, not a manual move/teleport.
                    npc.getClass().getMethod("moveTowards",BlockPos.class,float.class,int.class).invoke(npc,destination,0.8F,1);
                    var brain=(net.minecraft.world.entity.ai.Brain<?>)npc.getClass().getMethod("getMCABrain").invoke(npc);
                    var walk=brain.getMemory(MemoryModuleType.WALK_TARGET);
                    h.assertTrue(walk.isPresent()&&walk.get().getTarget().currentBlockPosition().equals(destination),
                        "Native MCA did not store real road navigation waypoint");
                    h.assertTrue(npc.getUUID().equals(uuid)&&level.getEntity(uuid)==npc,"Native road walker identity lost");
                    // Target memory was tested; intentionally do NOT claim a completed natural journey.
                    h.succeed();
                }finally{npc.discard();}
            }finally{if(old==null)cache.remove(key);else cache.put(key,old);}
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }

    /**
     * A physical native AI walk on the actual optional road cache. This test seeds a
     * selected itinerary, not a fictitious native village; actual town discovery is
     * covered separately by the village probe. No entity position is set after spawn.
     */
    @GameTest(template="floor",timeoutTicks=240,batch="road_natural_walk")
    public static void actualNativeRoadWalking(GameTestHelper h){
        if(!ModList.get().isLoaded("atarikafa_roads")){
            h.assertTrue(!RoadAdventurers.roadIntegrationAvailable(),"Absent road integration should stay dormant");
            h.succeed();return;
        }
        try{
            var level=h.getLevel();
            Class<?> impl=Class.forName("com.sinanisler.atarikafaroads.world.Roads");
            Class<?> node=Class.forName(impl.getName()+"$Node"),road=Class.forName(impl.getName()+"$Road");
            var cacheField=impl.getDeclaredField("REGIONS");cacheField.setAccessible(true);
            @SuppressWarnings("unchecked") Map<Object,Object> cache=(Map<Object,Object>)cacheField.get(null);
            var pack=impl.getDeclaredMethod("pack",int.class,int.class);pack.setAccessible(true);
            var makeNode=node.getDeclaredConstructor(int.class,int.class,boolean.class,String.class);makeNode.setAccessible(true);
            var makeRoad=road.getDeclaredConstructor(int[].class,int[].class,int[].class,boolean[].class,byte[].class,node,node);
            makeRoad.setAccessible(true);
            var advance=RoadAdventurers.class.getDeclaredMethod("advance",ServerLevel.class,net.minecraft.world.entity.Mob.class,long.class);
            advance.setAccessible(true);
            var envelope=RoadAdventurers.class.getDeclaredMethod("loadedEnvelope",ServerLevel.class,net.minecraft.world.entity.Mob.class,BlockPos.class);
            envelope.setAccessible(true);
            BlockPos anchor=h.absolutePos(new BlockPos(4,1,4));
            int x=anchor.getX(),y=anchor.getY()-1,z=anchor.getZ();
            int start=x-3,end=x+3;
            // Actual physical 7x5 flat road, no random obstruction or fake collision result.
            for(int ix=start;ix<=end;ix++)for(int iz=z-2;iz<=z+2;iz++){
                BlockPos surface=new BlockPos(ix,y,iz);
                level.getChunk(Math.floorDiv(ix,16),Math.floorDiv(iz,16));
                level.setBlockAndUpdate(surface,Blocks.COBBLESTONE.defaultBlockState());
                level.setBlockAndUpdate(surface.above(),Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(surface.above(2),Blocks.AIR.defaultBlockState());
            }
            int[] xs=new int[7],ys=new int[7],zs=new int[7];
            for(int i=0;i<7;i++){xs[i]=start+i;ys[i]=y;zs[i]=z;}
            Object from=makeNode.newInstance(start,z,false,"Walk test A");
            Object to=makeNode.newInstance(end,z,false,"Walk test B");
            Object nativeRoad=makeRoad.newInstance(xs,zs,ys,new boolean[7],new byte[7],from,to);
            Map<Object,Object> old=new java.util.HashMap<>();
            for(int ix=start;ix<=end;ix++){
                Object key=pack.invoke(null,Math.floorDiv(ix,128),Math.floorDiv(z,128));
                if(!old.containsKey(key)){old.put(key,cache.get(key));cache.put(key,List.of(nativeRoad));}
            }
            var entity=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(entity instanceof AgeableMob,"Road test native MCA actor unavailable");
            var npc=(AgeableMob)entity;
            npc.setAge(0);
            npc.setPos(start+0.5,y+1,z+0.5); // the ONLY position setter in this test
            Runnable cleanup=()->{npc.discard();old.forEach((k,v)->{
                if(v==null)cache.remove(k);else cache.put(k,v);
            });};
            try{
                h.assertTrue(level.addFreshEntity(npc),"Native MCA road actor could not enter world");
                npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
                h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc),"Native road actor was not eligible");
                h.assertTrue(RoadAdventurers.usesNativeAdventurerJob(npc),"Actual native Adventurer job absent");
                var uuid=npc.getUUID();
                var residence=npc.getClass().getMethod("getResidency").invoke(npc);
                h.assertTrue(((Optional<?>)residence.getClass().getMethod("getHomeVillage").invoke(residence)).isEmpty(),"Fixture already has native home");
                BlockPos target=new BlockPos(end,y+1,z);
                CompoundTag trip=new CompoundTag();
                trip.putInt("fromX",start);trip.putInt("fromZ",z);trip.putBoolean("fromDungeon",false);
                trip.putInt("toX",end);trip.putInt("toZ",z);trip.putBoolean("toDungeon",false);
                trip.putInt("home",-1);trip.putBoolean("returning",false);
                trip.putString("dimension",level.dimension().location().toString());
                trip.putLong("destination",target.asLong());
                trip.putLong("expires",level.getGameTime()+72000);
                npc.getPersistentData().put("hearthwright_road_journey",trip);
                h.assertTrue(RoadAdventurers.currentDestination(npc).orElseThrow().equals(target),"Real production itinerary missing");
                // Prepare only fixture chunks; game code still requires the entire loaded envelope.
                // A GameTest has no observing real player, so call the very same native advance
                // entry point on its normal 40-tick cadence instead of fabricating player presence.
                var maxProgress=new double[]{0};
                var reached=new boolean[]{false};
                var requests=new int[]{0};
                Runnable advanceReal=()->{
                    try{
                        double range=npc.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
                        int radius=Math.max(32,(int)Math.ceil(range)+16);
                        int minX=Math.floorDiv(Math.min(npc.getBlockX(),target.getX())-radius,16);
                        int maxX=Math.floorDiv(Math.max(npc.getBlockX(),target.getX())+radius,16);
                        int minZ=Math.floorDiv(Math.min(npc.getBlockZ(),target.getZ())-radius,16);
                        int maxZ=Math.floorDiv(Math.max(npc.getBlockZ(),target.getZ())+radius,16);
                        for(int cx=minX;cx<=maxX;cx++)for(int cz=minZ;cz<=maxZ;cz++)
                            if(!level.isLoaded(new BlockPos(cx*16+8,y+1,cz*16+8)))level.getChunk(cx,cz);
                        h.assertTrue(Boolean.TRUE.equals(envelope.invoke(null,level,npc,target)),"GameTest could not prepare production loaded pathfinding envelope");
                        advance.invoke(null,level,npc,level.getGameTime());
                        requests[0]++;
                    }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                    catch(RuntimeException ex){cleanup.run();throw ex;}
                };
                advanceReal.run();
                // Every ten actual server ticks inspect position. Never drive movement ourselves.
                for(int i=10;i<=180;i+=10){
                    final int tick=i;
                    h.runAtTickTime(i,()->{
                        if(reached[0])return;
                        try{
                            h.assertTrue(npc.isAlive()&&npc.getUUID().equals(uuid)&&level.getEntity(uuid)==npc,"Native route actor identity lost");
                            maxProgress[0]=Math.max(maxProgress[0],npc.getX()-(start+0.5));
                            if(npc.distanceToSqr(target.getX()+0.5,target.getY(),target.getZ()+0.5)<=2.25){
                                reached[0]=true;
                                System.out.println("[ROAD_NATURAL_WALK] native MCA Adventurer reached physical road endpoint after "+tick+" real ticks; movement="+maxProgress[0]+", requests="+requests[0]);
                                cleanup.run();h.succeed();return;
                            }
                            if(tick==180){
                                h.assertTrue(false,"Native MCA did not walk to actual road endpoint: progress="+maxProgress[0]+", npc="+npc.position()+", expected="+target+", advance requests="+requests[0]+", trip="+RoadAdventurers.currentDestination(npc));
                            }
                            if(tick%40==0)advanceReal.run();
                        }catch(RuntimeException ex){cleanup.run();throw ex;}
                    });
                }
            }catch(ReflectiveOperationException|RuntimeException ex){cleanup.run();throw ex;}
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
