package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.BanditsNotorietyNativeBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.UUID;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class BanditNativeProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="bandit_contract")
    public static void actualLedgerAndDefinition(GameTestHelper h){
        var ledger=new BanditDefectorData(); UUID first=UUID.randomUUID(), second=UUID.randomUUID(), third=UUID.randomUUID();
        h.assertTrue(BanditDefectorQuestBridge.isDefinitionLoaded(BanditDefectorTrigger.QUEST),"Native bandit quest definition not loaded");
        h.assertTrue(ledger.reserve(first,7,100L,true,2),"Initial reserve refused");
        h.assertTrue(!ledger.reserve(first,8,101L,false,2),"Duplicate bandit UUID accepted");
        h.assertTrue(!ledger.reserve(second,7,101L,false,2),"Settlement cooldown ignored");
        h.assertTrue(ledger.reserve(second,8,101L,false,2),"Unrelated settlement blocked");
        h.assertTrue(!ledger.reserve(third,9,102L,false,2),"World cap ignored");
        ledger.rejected(second);
        h.assertTrue(ledger.reserve(third,9,103L,false,2),"Explicit rejection did not release capacity");
        UUID circumstance=UUID.randomUUID(); ledger.published(first,circumstance);
        var restored=BanditDefectorData.load(ledger.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(restored.claimFor(first).circumstanceId().equals(circumstance)&&restored.claimFor(first).leader(),"Native published UUID not persisted");
        h.assertTrue(!restored.reserve(first,10,104L,false,2),"Duplicate after save accepted");
        var real=EntityType.PILLAGER.create(h.getLevel());
        h.assertTrue(real!=null,"Native pillager missing");
        if(!BanditsNotorietyNativeBridge.isModLoaded()){
            h.assertTrue(!BanditsNotorietyNativeBridge.read(real).apiAvailable(),"Absent optional native API reported available");
            h.assertTrue(BanditDefectorTrigger.offerFor(h.getLevel(),BanditDefectorData.get(h.getLevel()),real,null,h.getLevel().getGameTime())==null,"Absent optional mod opened an offer");
            System.out.println("[BANDIT_PROBE] Optional mod absent: fail closed. Real native flow exercised only in pinned expanded matrix");
        }
        real.discard();h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=900,batch="bandit_native_offer")
    public static void actualDefectorReport(GameTestHelper h){
        if(!BanditsNotorietyNativeBridge.isModLoaded()){h.succeed();return;}
        var level=h.getLevel();
        // Separate actual MCA settlement; GameTest batches reuse a single overworld.
        var isolated=h.absolutePos(BlockPos.ZERO).offset(1024,0,-1024);
        var forced=new ArrayList<ChunkPos>();
        Runnable release=()->{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);forced.clear();};
        try{
            var chunk=new ChunkPos(isolated);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                var at=new ChunkPos(chunk.x+x,chunk.z+z);
                if(level.setChunkForced(at.x,at.z,true))forced.add(at);
                level.getChunk(at.x,at.z);
            }
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)for(int y=0;y<=4;y++){
                if(y==0||y==4||x==1||x==7||z==1||z==7)
                    level.setBlockAndUpdate(isolated.offset(x,y,z),Blocks.OAK_PLANKS.defaultBlockState());
                else level.setBlockAndUpdate(isolated.offset(x,y,z),Blocks.AIR.defaultBlockState());
            }
            var door=isolated.offset(4,1,1);
            level.setBlockAndUpdate(door,Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(door.above(),Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            var bed=isolated.offset(3,1,4);
            level.setBlockAndUpdate(bed,Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.FOOT));
            level.setBlockAndUpdate(bed.east(),Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.HEAD));
            var cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
            var manager=cls.getMethod("get",net.minecraft.server.level.ServerLevel.class).invoke(null,level);
            cls.getMethod("processBuilding",BlockPos.class).invoke(manager,bed);
            var npc=(AgeableMob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(npc!=null,"MCA adult fixture missing");npc.setAge(0);
            var pos=isolated.offset(4,1,3);npc.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            h.assertTrue(level.addFreshEntity(npc),"Could not add MCA adult");
            npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
            var residency=npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            h.assertTrue(((java.util.Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency)).isPresent(),"MCA home not recognized");
            var witness=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"BanditWitness"));
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            // Native fixture only. Creation and the transition are test setup, never production.
            var id=ResourceLocation.parse("banditsnotoriety:bandit");
            h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(id),"Pinned Bandits actor missing");
            var bandit=(Mob)BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            h.assertTrue(bandit!=null,"Native bandit entity missing");bandit.setNoAi(true);bandit.setPersistenceRequired();
            bandit.setPos(witness.getX()+2,witness.getY(),witness.getZ());
            h.assertTrue(level.addFreshEntity(bandit),"Could not add native Bandits fixture");
            var original=bandit.getUUID();
            h.runAfterDelay(220,()->{
            try{
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            var beforeState=BanditsNotorietyNativeBridge.read(bandit);
            h.assertTrue(beforeState.apiAvailable()&&!beforeState.defector(),"Native non-defector not recognized: "+beforeState);
            var ledger=BanditDefectorData.get(level);long now=level.getGameTime();
            h.assertTrue(BanditDefectorTrigger.offerFor(level,ledger,bandit,witness,now)==null,"Native non-defector produced report");
            // Real beta.8 public method; synthetic fixture only, not an adapter write or a user-world change.
            Class.forName("com.bandit.BanditEntity").getMethod("becomeDefector").invoke(bandit);
            var state=BanditsNotorietyNativeBridge.read(bandit);
            h.assertTrue(state.apiAvailable()&&state.defector(),"Actual native beta.8 defection not recognized: "+state);
            assertRealReady(h,level,bandit,witness,npc,ledger);
            h.assertTrue(bandit.isAlive()&&level.getEntity(original)==bandit,"Native defection replaced fixture identity");
            witness.setPos(npc.getX()+300,npc.getY(),npc.getZ());
            h.assertTrue(BanditDefectorTrigger.offerFor(level,ledger,bandit,witness,now)==null,"Remote witness published native offer");
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            h.assertTrue(BanditDefectorTrigger.offerFor(level,ledger,bandit,null,now)==null,"Missing witness published native offer");
            UUID circumstance=BanditDefectorTrigger.offerFor(level,ledger,bandit,witness,now);
            h.assertTrue(circumstance!=null,"All real observer gates passed but native report rejected; ledger claim="+ledger.claimFor(original)+", claims="+ledger.size());
            h.assertTrue(BanditDefectorTrigger.offerFor(level,ledger,bandit,witness,now)==null,"Same live bandit UUID produced duplicate circumstance");
            h.assertTrue(ledger.claimFor(original).leader()==state.leader(),"Published leader classification did not retain actual native flag");
            h.assertTrue(bandit.isAlive()&&level.getEntity(original)==bandit,"Live bandit identity changed");
            h.runAfterDelay(220,()->{
                try{
                    var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                    var all=(java.util.List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                    Object found=null;
                    for(var row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                        &&BanditDefectorTrigger.QUEST.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                        &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=row;
                    h.assertTrue(found!=null,"Native MCA report opportunity absent");
                    UUID opportunity=(UUID)found.getClass().getMethod("opportunityId").invoke(found);
                    var qm=Class.forName("dev.otectus.mcaquests.quest.QuestManager");var playerType=net.minecraft.server.level.ServerPlayer.class;
                    h.assertTrue(Boolean.TRUE.equals(qm.getMethod("acceptOpportunity",playerType,UUID.class).invoke(null,witness,opportunity)),"Native report acceptance failed");
                    var turn=qm.getMethod("turnIn",playerType,net.minecraft.world.entity.Entity.class,ResourceLocation.class);
                    var quest=ResourceLocation.parse(BanditDefectorTrigger.QUEST);
                    h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Report paid without required book");
                    witness.getInventory().add(new ItemStack(Items.BOOK));
                    qm.getMethod("settleProgress",playerType).invoke(null,witness);
                    int xp=witness.totalExperience, emerald=witness.getInventory().countItem(Items.EMERALD);
                    h.assertTrue(Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Native report turn-in refused");
                    h.assertTrue(witness.totalExperience-xp==12&&witness.getInventory().countItem(Items.EMERALD)-emerald==3&&witness.getInventory().countItem(Items.BOOK)==0,"Native payout/consumption mismatch");
                    h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Duplicate report payout accepted");
                    h.assertTrue(witness.totalExperience-xp==12&&witness.getInventory().countItem(Items.EMERALD)-emerald==3,"Duplicate native reward");
                    h.assertTrue(bandit.isAlive()&&level.getEntity(original)==bandit&&BanditsNotorietyNativeBridge.read(bandit).defector(),"Original native defector changed or removed through report");
                    System.out.println("[BANDIT_PROBE] Real beta.8 native defector -> one MCA report -> book consumed -> 3 emeralds+12 XP once; UUID preserved");
                    h.succeed();
                }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                finally{bandit.discard();npc.discard();witness.discard();release.run();}
            });
            }catch(ReflectiveOperationException|RuntimeException ex){bandit.discard();npc.discard();witness.discard();release.run();throw new IllegalStateException(ex);}
            });
        }catch(ReflectiveOperationException|RuntimeException ex){release.run();throw new IllegalStateException(ex);}
    }
    /** Assert actual production gate inputs with names; no synthetic native claims or bypass. */
    private static void assertRealReady(GameTestHelper h,ServerLevel level,Mob bandit,ServerPlayer witness,Mob npc,BanditDefectorData ledger)
            throws ReflectiveOperationException {
        var trigger=BanditDefectorTrigger.class;
        var enabled=trigger.getDeclaredMethod("enabled");enabled.setAccessible(true);
        var safe=trigger.getDeclaredMethod("safeWitness",ServerLevel.class,ServerPlayer.class);safe.setAccessible(true);
        var welcome=trigger.getDeclaredMethod("welcomes",Mob.class,ServerPlayer.class);welcome.setAccessible(true);
        var hurt=trigger.getDeclaredMethod("recentlyHurt",LivingEntity.class);hurt.setAccessible(true);
        var state=BanditsNotorietyNativeBridge.read(bandit);
        boolean loaded=bandit.level()==level&&level.isLoaded(bandit.blockPosition())&&level.getEntity(bandit.getUUID())==bandit;
        boolean witnessSafe=Boolean.TRUE.equals(safe.invoke(null,level,witness));
        boolean nativeCalm=bandit.getTarget()==null&&!bandit.isAggressive()&&!Boolean.TRUE.equals(hurt.invoke(null,bandit));
        boolean residentCalm=npc.getTarget()==null&&!Boolean.TRUE.equals(hurt.invoke(null,npc));
        boolean residentVisible=level.getEntitiesOfClass(Mob.class,witness.getBoundingBox().inflate(BanditDefectorTrigger.RESIDENT_RANGE),
            e->e.getUUID().equals(npc.getUUID())).contains(npc);
        boolean residentAdult=npc.isAlive()&&!npc.isBaby()&&McaBridge.isMcaVillagerAdult(npc)&&!GoblinKidnappingService.isRestrainedCaptive(npc);
        boolean residentWelcomes=Boolean.TRUE.equals(welcome.invoke(null,npc,witness));
        var residence=npc.getClass().getMethod("getResidency").invoke(npc);
        var home=(java.util.Optional<?>)residence.getClass().getMethod("getHomeVillage").invoke(residence);
        h.assertTrue(home.isPresent(),"Observer gate: actual home missing after entity initialization");
        var village=home.get();int villageId=(int)village.getClass().getMethod("getId").invoke(village);
        var center=new BlockPos((net.minecraft.core.Vec3i)village.getClass().getMethod("getCenter").invoke(village));
        boolean nearHome=villageId>=0&&center.closerThan(bandit.blockPosition(),BanditDefectorTrigger.VILLAGE_RADIUS)&&npc.blockPosition().closerThan(center,64);
        boolean nearWitness=bandit.distanceToSqr(witness)<=BanditDefectorTrigger.BANDIT_RANGE*BanditDefectorTrigger.BANDIT_RANGE;
        System.out.println("[BANDIT_PROBE_GATES] now="+level.getGameTime()+", actorLoaded="+loaded+", witnessSafe="+witnessSafe
            +", nativeCalm="+nativeCalm+", nativeState="+state+", visibleResident="+residentVisible+", adultResident="+residentAdult
            +", residentCalm="+residentCalm+", welcomes="+residentWelcomes+", home="+villageId+", center="+center
            +", nearHome="+nearHome+", nearWitness="+nearWitness+", existingClaims="+ledger.size());
        h.assertTrue(Boolean.TRUE.equals(enabled.invoke(null))&&QuestsLink.ready()&&BanditDefectorQuestBridge.isDefinitionLoaded(BanditDefectorTrigger.QUEST),"Observer gate: stories or native quest API/definition unavailable");
        h.assertTrue(loaded,"Observer gate: native actor not registered as loaded in its own level");
        h.assertTrue(nearWitness&&witness.serverLevel()==level&&witnessSafe,"Observer gate: unsafe/distant witness");
        h.assertTrue(nativeCalm&&state.apiAvailable()&&state.defector(),"Observer gate: native actor is not actually calm/defected: "+state);
        h.assertTrue(residentVisible&&residentAdult&&residentCalm&&residentWelcomes&&nearHome,"Observer gate: real MCA adult/residency/relationship qualification failed");
        h.assertTrue(!ledger.claimed(bandit.getUUID()),"Observer gate: unexpected preexisting actor claim");
    }


}
