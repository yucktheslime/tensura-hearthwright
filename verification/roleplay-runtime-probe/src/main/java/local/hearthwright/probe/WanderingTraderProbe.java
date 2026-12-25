package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadMerchantEvidence;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.BossAftermathQuests;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class WanderingTraderProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="merchant_contract")
    public static void actualLedgerAndDefinition(GameTestHelper h){
        h.assertTrue(WanderingTraderQuestBridge.isDefinitionResolved(h.getLevel()),"Actual native merchant quest definition missing");
        h.assertTrue(!WanderingTraderCompatProbe.isVerifiedApiBound(),"Unverified optional trader API must remain dormant");
        var data=new WanderingTraderData();UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        var vanilla=WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER;
        var road=WanderingTraderPolicy.SourceKind.NATIVE_ROAD_ADVENTURER;
        h.assertTrue(data.reserve(a,7,vanilla,100),"First actual settlement reservation refused");
        h.assertTrue(!data.reserve(a,8,road,101),"Same merchant UUID accepted via other source");
        h.assertTrue(!data.reserve(b,7,road,101),"Actual MCA settlement cooldown ignored");
        h.assertTrue(data.reserve(b,8,road,101),"Second settlement wrongly blocked");
        h.assertTrue(!data.reserve(c,9,road,102),"World active cap ignored");
        data.rejected(b);h.assertTrue(data.reserve(c,9,road,103),"Explicit rejection didn't release capacity");
        UUID circumstance=UUID.randomUUID();data.published(a,circumstance);
        var loaded=WanderingTraderData.load(data.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(loaded.claimFor(a).circumstance().equals(circumstance)&&loaded.claimFor(a).villageId()==7,"Native settlement/claim not saved");
        h.assertTrue(loaded.claimFor(c).source()==road&&loaded.hasSeen(a),"Source/merchant dedup lost on NBT");
        h.assertTrue(!loaded.reserve(a,99,vanilla,104),"Duplicate accepted after NBT");
        h.assertTrue(!loaded.reserve(UUID.randomUUID(),99,WanderingTraderPolicy.SourceKind.OPTIONAL_COMPAT_TRADER,104),"Unverified source reserved native offer");
        h.assertTrue(!loaded.reserve(UUID.randomUUID(),99,vanilla,50),"Backward clock reopened claims");
        h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=2400,batch="merchant_vanilla_offer")
    public static void actualVanillaTraderReport(GameTestHelper h){report(h,false);}
    @GameTest(template="floor",timeoutTicks=2400,batch="merchant_road_offer")
    public static void actualNativeRoadTravelerReport(GameTestHelper h){
        if(!RoadAdventurers.roadIntegrationAvailable()){
            System.out.println("[MERCHANT_PROBE] Optional road API absent: road source dormant");
            h.succeed();return;
        }
        report(h,true);
    }

    private static void report(GameTestHelper h,boolean road){
        var level=h.getLevel();
        // Separate real villages and shared world ledger, not a grid-key or fake village.
        var origin=road?h.absolutePos(BlockPos.ZERO).offset(2048,0,2048):h.absolutePos(BlockPos.ZERO);
        var forced=new ArrayList<ChunkPos>();
        Runnable release=()->{for(var ch:forced)level.setChunkForced(ch.x,ch.z,false);forced.clear();};
        try{
            var ch=new ChunkPos(origin);
            // Isolated GameTest terrain only; the production trigger never loads chunks.
            if(road)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                var at=new ChunkPos(ch.x+x,ch.z+z);
                if(level.setChunkForced(at.x,at.z,true))forced.add(at);
                level.getChunk(at.x,at.z);
            }
            var actorAt=road?origin.offset(8,1,14):origin.offset(8,1,4);
            awaitEntityTicking(h,level,origin.offset(4,1,3),actorAt,80,release,()->reportInitialized(h,road,level,origin,actorAt,release));
        }catch(RuntimeException ex){release.run();throw ex;}
    }

    // Actual 1.21.1 public ServerLevel gates; adding actors before remote entity sections tick
    // can return true yet remain outside the observable entity lookup for an entire test.
    private static void awaitEntityTicking(GameTestHelper h,ServerLevel level,BlockPos resident,BlockPos actor,
            int remaining,Runnable cleanup,Runnable next){
        boolean ready=level.areEntitiesLoaded(ChunkPos.asLong(resident.getX()>>4,resident.getZ()>>4))
            &&level.areEntitiesLoaded(ChunkPos.asLong(actor.getX()>>4,actor.getZ()>>4))
            &&level.isPositionEntityTicking(resident)&&level.isPositionEntityTicking(actor);
        if(ready){next.run();return;}
        if(remaining==0){cleanup.run();h.assertTrue(false,"Fixture chunks did not become loaded/entity-ticking before actor setup");return;}
        h.runAfterDelay(20,()->awaitEntityTicking(h,level,resident,actor,remaining-1,cleanup,next));
    }

    private static void reportInitialized(GameTestHelper h,boolean road,ServerLevel level,BlockPos origin,BlockPos actorAt,Runnable release){
        try{
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)for(int y=0;y<=4;y++){
                if(y==0||y==4||x==1||x==7||z==1||z==7)
                    level.setBlockAndUpdate(origin.offset(x,y,z),Blocks.OAK_PLANKS.defaultBlockState());
                else level.setBlockAndUpdate(origin.offset(x,y,z),Blocks.AIR.defaultBlockState());
            }
            var door=origin.offset(4,1,1);
            level.setBlockAndUpdate(door,Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(door.above(),Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            var bed=origin.offset(3,1,4);
            level.setBlockAndUpdate(bed,Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.FOOT));
            level.setBlockAndUpdate(bed.east(),Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.HEAD));
            var cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
            var manager=cls.getMethod("get",ServerLevel.class).invoke(null,level);
            cls.getMethod("processBuilding",BlockPos.class).invoke(manager,bed);
            var npc=(AgeableMob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(npc!=null,"Native adult settlement resident missing");npc.setAge(0);npc.setPersistenceRequired();
            if(road)npc.setNoAi(true); // disposable resident remains in its genuine home during remote fixture initialization
            var pos=origin.offset(4,1,3);npc.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            h.assertTrue(level.addFreshEntity(npc),"Could not add actual resident");
            npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
            var residency=npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            h.assertTrue(((Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency)).isPresent(),"Actual MCA settlement missing");
            var witness=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"SupplyWitness"));
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            var merchant=road?(Mob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level):EntityType.WANDERING_TRADER.create(level);
            h.assertTrue(merchant!=null,"Native merchant/traveler fixture missing");merchant.setNoAi(true);merchant.setPersistenceRequired();
            if(merchant instanceof AgeableMob age)age.setAge(0);
            var anchor=actorAt;merchant.setPos(anchor.getX()+.5,anchor.getY(),anchor.getZ()+.5);
            h.assertTrue(level.addFreshEntity(merchant),"Couldn't add real native merchant/traveler");
            UUID original=merchant.getUUID();
            h.runAfterDelay(220,()->{
                Runnable[] restoreRoad={()->{}};
                try{
                    witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
                    h.assertTrue(level.getEntity(original)==merchant&&level.isLoaded(merchant.blockPosition()),"Native merchant not registered/loaded after initialization");
                    if(road){
                        merchant.getClass().getMethod("setProfession",VillagerProfession.class).invoke(merchant,VillagerProfession.NONE);
                        h.assertTrue(RoadAdventurers.tryAssignAdventurer(merchant)&&RoadAdventurers.usesNativeAdventurerJob(merchant),"Real native Adventurer assignment failed");
                        h.assertTrue(WanderingTraderTrigger.classify(merchant)==null,"Native Adventurer without a route was treated as merchant");
                        restoreRoad[0]=seedRealRoad(h,level,merchant,anchor);
                        merchant.setNoAi(false);
                        h.assertTrue(RoadMerchantEvidence.confirmedActiveTrip(merchant),"Native Adventurer's active cached physical road was not confirmed");
                    }
                    var expected=road?WanderingTraderPolicy.SourceKind.NATIVE_ROAD_ADVENTURER:WanderingTraderPolicy.SourceKind.VANILLA_WANDERING_TRADER;
                    h.assertTrue(WanderingTraderTrigger.classify(merchant)==expected,"Native merchant source not recognized");
                    List<Integer> tradeUses=merchant instanceof WanderingTrader trader?trader.getOffers().stream().map(MerchantOffer::getUses).toList():List.of();
                    var ledger=WanderingTraderData.get(level);
                    witness.setPos(npc.getX()+300,npc.getY(),npc.getZ());
                    h.assertTrue(WanderingTraderTrigger.offerFor(level,ledger,merchant,witness,level.getGameTime())==null,"Remote witness produced an offer");
                    witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
                    h.assertTrue(WanderingTraderTrigger.offerFor(level,ledger,merchant,null,level.getGameTime())==null,"No witness produced an offer");
                    assertReady(h,level,ledger,merchant,witness,npc,expected);
                    UUID circumstance=WanderingTraderTrigger.offerFor(level,ledger,merchant,witness,level.getGameTime());
                    h.assertTrue(circumstance!=null,"All named merchant gates passed, native publication declined for "+expected+"; current claim="+ledger.claimFor(original)+", world claims="+ledger.entityCount());
                    h.assertTrue(ledger.claimFor(original).source()==expected&&ledger.claimFor(original).circumstance().equals(circumstance),"Actual merchant source/claim not persisted");
                    h.assertTrue(WanderingTraderTrigger.offerFor(level,ledger,merchant,witness,level.getGameTime())==null,"Same live merchant produced second offer");
                    h.runAfterDelay(220,()->{
                        try{
                            var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                            var all=(List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                            Object found=null;
                            for(var row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                &&WanderingTraderPolicy.QUEST_ID.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=row;
                            h.assertTrue(found!=null,"Native supply opportunity not offered to the real resident");
                            UUID opportunity=(UUID)found.getClass().getMethod("opportunityId").invoke(found);
                            var qm=Class.forName("dev.otectus.mcaquests.quest.QuestManager");
                            var playerType=net.minecraft.server.level.ServerPlayer.class;
                            h.assertTrue(Boolean.TRUE.equals(qm.getMethod("acceptOpportunity",playerType,UUID.class).invoke(null,witness,opportunity)),"Native supply quest acceptance failed");
                            var turn=qm.getMethod("turnIn",playerType,Entity.class,ResourceLocation.class);
                            var quest=ResourceLocation.parse(WanderingTraderPolicy.QUEST_ID);
                            h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Native report paid without required emerald");
                            witness.getInventory().add(new ItemStack(Items.EMERALD));
                            qm.getMethod("settleProgress",playerType).invoke(null,witness);
                            int xp=witness.totalExperience,bread=witness.getInventory().countItem(Items.BREAD);
                            h.assertTrue(Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Actual native supply turn-in refused");
                            h.assertTrue(witness.totalExperience-xp==10&&witness.getInventory().countItem(Items.BREAD)-bread==4&&witness.getInventory().countItem(Items.EMERALD)==0,"Native supply payout/consumption mismatch");
                            h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Native supply duplicate payout accepted");
                            h.assertTrue(witness.totalExperience-xp==10&&witness.getInventory().countItem(Items.BREAD)-bread==4,"Native duplicate reward added");
                            h.assertTrue(merchant.isAlive()&&level.getEntity(original)==merchant,"Native merchant identity replaced");
                            if(merchant instanceof WanderingTrader trader)
                                h.assertTrue(trader.getTradingPlayer()==null&&tradeUses.equals(trader.getOffers().stream().map(MerchantOffer::getUses).toList()),"Native trades mutated by local village-supply quest");
                            if(road)h.assertTrue(RoadAdventurers.usesNativeAdventurerJob(merchant),"Native Adventurer occupation changed");
                            System.out.println("[MERCHANT_PROBE] "+expected+" exact live UUID -> native resident supply quest -> emerald consumed -> 4 bread + 10 XP once; identity/trades preserved");
                            h.succeed();
                        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                        finally{restoreRoad[0].run();merchant.discard();npc.discard();witness.discard();release.run();}
                    });
                }catch(ReflectiveOperationException|RuntimeException ex){restoreRoad[0].run();merchant.discard();npc.discard();witness.discard();release.run();throw new IllegalStateException(ex);}
            });
        }catch(ReflectiveOperationException|RuntimeException ex){release.run();throw new IllegalStateException(ex);}
    }

    /** Every stable production gate checked against real actor/resident/world state before publishing. */
    private static void assertReady(GameTestHelper h,ServerLevel level,WanderingTraderData ledger,Mob merchant,
            ServerPlayer witness,Mob npc,WanderingTraderPolicy.SourceKind expected)throws ReflectiveOperationException{
        var trigger=WanderingTraderTrigger.class;
        var enabled=trigger.getDeclaredMethod("enabled");enabled.setAccessible(true);
        var safe=trigger.getDeclaredMethod("safeWitness",ServerLevel.class,ServerPlayer.class);safe.setAccessible(true);
        var hurt=trigger.getDeclaredMethod("recentlyHurt",LivingEntity.class);hurt.setAccessible(true);
        boolean loaded=level.getEntity(merchant.getUUID())==merchant&&merchant.level()==level&&level.isLoaded(merchant.blockPosition());
        boolean witnessSafe=Boolean.TRUE.equals(safe.invoke(null,level,witness));
        boolean nearWitness=merchant.distanceToSqr(witness)<=WanderingTraderPolicy.PLAYER_SCAN_RADIUS*WanderingTraderPolicy.PLAYER_SCAN_RADIUS;
        var visible=level.getEntitiesOfClass(Mob.class,witness.getBoundingBox().inflate(40),m->m==npc).contains(npc);
        boolean adult=npc.isAlive()&&!npc.isBaby()&&McaBridge.isMcaVillagerAdult(npc)&&!GoblinKidnappingService.isRestrainedCaptive(npc);
        boolean calm=npc.getTarget()==null&&!Boolean.TRUE.equals(hurt.invoke(null,npc))&&!(npc instanceof AbstractVillager trading&&trading.getTradingPlayer()!=null);
        boolean welcomes=BossAftermathQuests.residentWelcomes(npc,witness);
        var residence=npc.getClass().getMethod("getResidency").invoke(npc);
        var home=(Optional<?>)residence.getClass().getMethod("getHomeVillage").invoke(residence);
        h.assertTrue(home.isPresent(),"Merchant gate: native resident's actual home missing");
        var actual=home.get();int village=(int)actual.getClass().getMethod("getId").invoke(actual);
        var center=new BlockPos((net.minecraft.core.Vec3i)actual.getClass().getMethod("getCenter").invoke(actual));
        boolean nearHome=village>=0&&npc.blockPosition().closerThan(center,64)
            &&center.closerThan(merchant.blockPosition(),Math.sqrt(WanderingTraderPolicy.SETTLEMENT_PROXIMITY_SQ));
        var sourceNow=WanderingTraderTrigger.classify(merchant);
        CompoundTag saved=ledger.save(new CompoundTag(),level.registryAccess());
        // Real serialized production ledger is tested on a private copy, never reserving/publishing a second live claim.
        var checkLedger=WanderingTraderData.load(saved,level.registryAccess());
        boolean budget=checkLedger.reserve(merchant.getUUID(),village,expected,level.getGameTime());
        var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
        var live=(List<?>)api.getMethod("liveCircumstances",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
        var localNative=(List<?>)api.getMethod("liveCircumstancesForSettlement",net.minecraft.server.MinecraftServer.class,ResourceLocation.class,int.class)
            .invoke(null,level.getServer(),level.dimension().location(),village);
        System.out.println("[MERCHANT_PROBE_GATES] source="+sourceNow+", expected="+expected+", loaded="+loaded+", witnessSafe="+witnessSafe
            +", nearWitness="+nearWitness+", residentVisible="+visible+", residentTicking="+level.isPositionEntityTicking(npc.blockPosition())
            +", adult="+adult+", calm="+calm+", welcomes="+welcomes+", village="+village+", center="+center
            +", residentPos="+npc.blockPosition()+", merchantPos="+merchant.blockPosition()+", nearHome="+nearHome
            +", actualLedgerCanReserve="+budget+", existingClaims="+saved+", nativeLiveGlobal="+live.size()+", nativeLiveLocal="+localNative.size());
        h.assertTrue(Boolean.TRUE.equals(enabled.invoke(null))&&WanderingTraderQuestBridge.isDefinitionResolved(level),"Merchant gate: config/native quest API not ready");
        h.assertTrue(loaded&&sourceNow==expected&&witnessSafe&&nearWitness,"Merchant gate: actual active source/witness qualification failed");
        h.assertTrue(visible&&adult&&calm&&welcomes&&nearHome,"Merchant gate: actual resident/settlement qualification failed");
        h.assertTrue(ledger==WanderingTraderData.get(level)&&!ledger.hasSeen(merchant.getUUID())&&budget,"Merchant gate: actual world ledger reservation rejected");
    }

    /** Native cached road and selected itinerary fixture, as in the existing physical road GameTest. */
    private static Runnable seedRealRoad(GameTestHelper h,ServerLevel level,Mob merchant,BlockPos anchor)throws ReflectiveOperationException{
        Class<?> impl=Class.forName("com.sinanisler.atarikafaroads.world.Roads");
        Class<?> node=Class.forName(impl.getName()+"$Node"),road=Class.forName(impl.getName()+"$Road");
        var cacheField=impl.getDeclaredField("REGIONS");cacheField.setAccessible(true);
        @SuppressWarnings("unchecked") Map<Object,Object> cache=(Map<Object,Object>)cacheField.get(null);
        var pack=impl.getDeclaredMethod("pack",int.class,int.class);pack.setAccessible(true);
        var makeNode=node.getDeclaredConstructor(int.class,int.class,boolean.class,String.class);makeNode.setAccessible(true);
        var makeRoad=road.getDeclaredConstructor(int[].class,int[].class,int[].class,boolean[].class,byte[].class,node,node);makeRoad.setAccessible(true);
        int x=anchor.getX(),z=anchor.getZ(),y=anchor.getY()-1,start=x-6,end=x+6;
        int[] xs=new int[13],ys=new int[13],zs=new int[13];
        for(int i=0;i<13;i++){
            xs[i]=start+i;ys[i]=y;zs[i]=z;
            var surface=new BlockPos(xs[i],y,z);
            level.setBlockAndUpdate(surface,Blocks.COBBLESTONE.defaultBlockState());
            level.setBlockAndUpdate(surface.above(),Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(surface.above(2),Blocks.AIR.defaultBlockState());
        }
        Object from=makeNode.newInstance(start,z,false,"Supply road fixture A"),to=makeNode.newInstance(end,z,false,"Supply road fixture B");
        Object nativeRoad=makeRoad.newInstance(xs,zs,ys,new boolean[13],new byte[13],from,to);
        Map<Object,Object> old=new HashMap<>();
        for(int ix=start;ix<=end;ix++){
            Object key=pack.invoke(null,Math.floorDiv(ix,128),Math.floorDiv(z,128));
            if(!old.containsKey(key)){old.put(key,cache.get(key));cache.put(key,List.of(nativeRoad));}
        }
        Object residence=merchant.getClass().getMethod("getResidency").invoke(merchant);
        var home=(Optional<?>)residence.getClass().getMethod("getHomeVillage").invoke(residence);
        int homeId=home.isPresent()?(int)home.get().getClass().getMethod("getId").invoke(home.get()):-1;
        CompoundTag trip=new CompoundTag();
        trip.putInt("fromX",start);trip.putInt("fromZ",z);trip.putBoolean("fromDungeon",false);
        trip.putInt("toX",end);trip.putInt("toZ",z);trip.putBoolean("toDungeon",false);
        trip.putInt("home",homeId);trip.putBoolean("returning",false);
        trip.putString("dimension",level.dimension().location().toString());
        trip.putLong("destination",new BlockPos(end,y+1,z).asLong());trip.putLong("expires",level.getGameTime()+72000);
        merchant.getPersistentData().put("hearthwright_road_journey",trip);
        return ()->old.forEach((k,v)->{if(v==null)cache.remove(k);else cache.put(k,v);});
    }
}
