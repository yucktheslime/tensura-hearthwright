package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.*;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;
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
public final class OutlawNativeProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="outlaw_contract")
    public static void actualLedgerAndDefinition(GameTestHelper h){
        var ledger=new OutlawParleyData(); UUID first=UUID.randomUUID(), second=UUID.randomUUID(), third=UUID.randomUUID();
        h.assertTrue(OutlawMcaQuestBridge.isDefinitionLoaded(OutlawParleyTrigger.QUEST),"Native outlaw quest definition not loaded");
        h.assertTrue(ledger.reserve(first,7,100L,2),"Initial reserve refused");
        h.assertTrue(!ledger.reserve(first,8,101L,2),"Duplicate outlaw UUID accepted");
        h.assertTrue(!ledger.reserve(second,7,101L,2),"Settlement cooldown ignored");
        h.assertTrue(ledger.reserve(second,8,101L,2),"Unrelated settlement blocked");
        h.assertTrue(!ledger.reserve(third,9,102L,2),"World cap ignored");
        ledger.rejected(second);
        h.assertTrue(ledger.reserve(third,9,103L,2),"Explicit rejection did not release capacity");
        UUID circumstance=UUID.randomUUID(); ledger.published(first,circumstance);
        var restored=OutlawParleyData.load(ledger.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(restored.claimFor(first).circumstanceId().equals(circumstance),"Native published UUID not persisted");
        h.assertTrue(!restored.reserve(first,10,104L,2),"Duplicate after save accepted");
        var real=EntityType.PILLAGER.create(h.getLevel());
        h.assertTrue(real!=null,"Native pillager missing");
        if(!McaOutlawsNativeBridge.isModLoaded()){
            h.assertTrue(!McaOutlawsNativeBridge.read(real).apiAvailable(),"Absent optional native API reported available");
            h.assertTrue(OutlawParleyTrigger.offerFor(h.getLevel(),OutlawParleyData.get(h.getLevel()),real,null,h.getLevel().getGameTime())==null,"Absent optional mod opened an offer");
            System.out.println("[OUTLAW_PROBE] Optional mod absent: fail closed. Real native flow exercised only in pinned expanded matrix");
        }
        real.discard();h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=900,batch="outlaw_native_offer")
    public static void actualSurrenderedOutlawReport(GameTestHelper h){
        if(!McaOutlawsNativeBridge.isModLoaded()){h.succeed();return;}
        var level=h.getLevel();
        // Separate actual MCA settlement; GameTest batches reuse a single overworld.
        var isolated=h.absolutePos(BlockPos.ZERO).offset(-1024,0,1024);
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
            var witness=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"OutlawWitness"));
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            // Create an unarmed native Pillager fixture without spawn-finalizing weapons, conversion, or native surrender mutation.
            var outlaw=EntityType.PILLAGER.create(level);
            h.assertTrue(outlaw!=null,"Native outlaw entity missing");outlaw.setNoAi(true);outlaw.setPersistenceRequired();
            // Shield the actual unarmed fixture from unrelated village combat during its 220-tick initialization.
            // No flags, last-hurt state, target, or native surrender status are altered; the production gate still checks them.
            for(int x=10;x<=12;x++)for(int z=3;z<=5;z++)for(int y=0;y<=4;y++){
                boolean boundary=y==0||y==4||x==10||x==12||z==3||z==5;
                level.setBlockAndUpdate(isolated.offset(x,y,z),boundary
                    ? (x==11&&z==4&&y==4?Blocks.GLOWSTONE:Blocks.STONE).defaultBlockState()
                    : Blocks.AIR.defaultBlockState());
            }
            var protectedPos=isolated.offset(11,1,4);
            outlaw.setPos(protectedPos.getX()+.5,protectedPos.getY(),protectedPos.getZ()+.5);
            h.assertTrue(level.addFreshEntity(outlaw),"Could not add native outlaw fixture");
            var original=outlaw.getUUID();
            // Production scans loaded actors periodically, not synchronously on entity creation.
            // Remote forced chunks need a real entity-manager/MCA settlement update window.
            h.runAfterDelay(220,()->{
            try{
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            var state=McaOutlawsNativeBridge.read(outlaw);
            h.assertTrue(state.apiAvailable()&&state.surrendered()&&!state.angry()&&!state.lastStand()&&state.looksSurrendered(),"Native 0.3.1 surrender rules did not recognize live unarmed fixture: "+state);
            var ledger=OutlawParleyData.get(level);long now=level.getGameTime();
            assertRealReady(h,level,outlaw,witness,npc,ledger);
            witness.setPos(npc.getX()+300,npc.getY(),npc.getZ());
            h.assertTrue(OutlawParleyTrigger.offerFor(level,ledger,outlaw,witness,now)==null,"Remote witness published native offer");
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            h.assertTrue(OutlawParleyTrigger.offerFor(level,ledger,outlaw,null,now)==null,"Missing witness published native offer");
            UUID circumstance=OutlawParleyTrigger.offerFor(level,ledger,outlaw,witness,now);
            h.assertTrue(circumstance!=null,"All observer gates passed but MCA rejected native report; ledger claim="+ledger.claimFor(original)+", claims="+ledger.size());
            h.assertTrue(OutlawParleyTrigger.offerFor(level,ledger,outlaw,witness,now)==null,"Same live outlaw UUID produced duplicate circumstance");
            h.assertTrue(outlaw.isAlive()&&level.getEntity(original)==outlaw,"Live outlaw identity changed");
            h.runAfterDelay(220,()->{
                try{
                    var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                    var all=(java.util.List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                    Object found=null;
                    for(var row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                        &&OutlawParleyTrigger.QUEST.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                        &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=row;
                    h.assertTrue(found!=null,"Native MCA report opportunity absent");
                    UUID opportunity=(UUID)found.getClass().getMethod("opportunityId").invoke(found);
                    var qm=Class.forName("dev.otectus.mcaquests.quest.QuestManager");var playerType=net.minecraft.server.level.ServerPlayer.class;
                    h.assertTrue(Boolean.TRUE.equals(qm.getMethod("acceptOpportunity",playerType,UUID.class).invoke(null,witness,opportunity)),"Native report acceptance failed");
                    var turn=qm.getMethod("turnIn",playerType,net.minecraft.world.entity.Entity.class,ResourceLocation.class);
                    var quest=ResourceLocation.parse(OutlawParleyTrigger.QUEST);
                    h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Report paid without required paper");
                    witness.getInventory().add(new ItemStack(Items.PAPER));
                    qm.getMethod("settleProgress",playerType).invoke(null,witness);
                    int xp=witness.totalExperience, emerald=witness.getInventory().countItem(Items.EMERALD);
                    h.assertTrue(Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Native report turn-in refused");
                    h.assertTrue(witness.totalExperience-xp==10&&witness.getInventory().countItem(Items.EMERALD)-emerald==2&&witness.getInventory().countItem(Items.PAPER)==0,"Native payout/consumption mismatch");
                    h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,witness,npc,quest)),"Duplicate report payout accepted");
                    h.assertTrue(witness.totalExperience-xp==10&&witness.getInventory().countItem(Items.EMERALD)-emerald==2,"Duplicate native reward");
                    h.assertTrue(outlaw.isAlive()&&level.getEntity(original)==outlaw,"Original native outlaw changed or removed through report");
                    System.out.println("[OUTLAW_PROBE] Real 0.3.1 unarmed outlaw -> one MCA report -> paper consumed -> 2 emeralds+10 XP once; UUID preserved");
                    h.succeed();
                }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                finally{outlaw.discard();npc.discard();witness.discard();release.run();}
            });
            }catch(ReflectiveOperationException|RuntimeException ex){outlaw.discard();npc.discard();witness.discard();release.run();throw new IllegalStateException(ex);}
            });
        }catch(ReflectiveOperationException|RuntimeException ex){release.run();throw new IllegalStateException(ex);}
    }
    /** Assert actual production gate inputs with names; no synthetic native claims or bypass. */
    private static void assertRealReady(GameTestHelper h,ServerLevel level,AbstractIllager outlaw,ServerPlayer witness,Mob npc,OutlawParleyData ledger)
            throws ReflectiveOperationException {
        var trigger=OutlawParleyTrigger.class;
        var enabled=trigger.getDeclaredMethod("enabled");enabled.setAccessible(true);
        var safe=trigger.getDeclaredMethod("safeWitness",ServerLevel.class,ServerPlayer.class);safe.setAccessible(true);
        var welcome=trigger.getDeclaredMethod("welcomes",Mob.class,ServerPlayer.class);welcome.setAccessible(true);
        var hurt=trigger.getDeclaredMethod("recentlyHurt",LivingEntity.class);hurt.setAccessible(true);
        var state=McaOutlawsNativeBridge.read(outlaw);
        boolean loaded=outlaw.level()==level&&level.isLoaded(outlaw.blockPosition())&&level.getEntity(outlaw.getUUID())==outlaw;
        boolean witnessSafe=Boolean.TRUE.equals(safe.invoke(null,level,witness));
        boolean actorRecentlyHurt=Boolean.TRUE.equals(hurt.invoke(null,outlaw));
        boolean nativeCalm=outlaw.getTarget()==null&&!outlaw.isAggressive()&&!actorRecentlyHurt;
        boolean residentCalm=npc.getTarget()==null&&!Boolean.TRUE.equals(hurt.invoke(null,npc));
        boolean residentVisible=level.getEntitiesOfClass(Mob.class,witness.getBoundingBox().inflate(OutlawParleyTrigger.RESIDENT_RANGE),
            e->e.getUUID().equals(npc.getUUID())).contains(npc);
        boolean residentAdult=npc.isAlive()&&!npc.isBaby()&&McaBridge.isMcaVillagerAdult(npc)&&!GoblinKidnappingService.isRestrainedCaptive(npc);
        boolean residentWelcomes=Boolean.TRUE.equals(welcome.invoke(null,npc,witness));
        var residence=npc.getClass().getMethod("getResidency").invoke(npc);
        var home=(java.util.Optional<?>)residence.getClass().getMethod("getHomeVillage").invoke(residence);
        h.assertTrue(home.isPresent(),"Observer gate: actual home missing after entity initialization");
        var village=home.get();int villageId=(int)village.getClass().getMethod("getId").invoke(village);
        var center=new BlockPos((net.minecraft.core.Vec3i)village.getClass().getMethod("getCenter").invoke(village));
        boolean nearHome=villageId>=0&&center.closerThan(outlaw.blockPosition(),OutlawParleyTrigger.VILLAGE_RADIUS)&&npc.blockPosition().closerThan(center,64);
        boolean nearWitness=outlaw.distanceToSqr(witness)<=OutlawParleyTrigger.OUTLAW_RANGE*OutlawParleyTrigger.OUTLAW_RANGE;
        System.out.println("[OUTLAW_PROBE_GATES] now="+level.getGameTime()+", actorLoaded="+loaded+", witnessSafe="+witnessSafe
            +", nativeCalm="+nativeCalm+", nativeTarget="+(outlaw.getTarget()==null?"none":outlaw.getTarget().getType())+", aggressive="+outlaw.isAggressive()+", recentlyHurt="+actorRecentlyHurt+", lastHurtBy="+(outlaw.getLastHurtByMob()==null?"none":outlaw.getLastHurtByMob().getType())+", nativeState="+state+", visibleResident="+residentVisible+", adultResident="+residentAdult
            +", residentCalm="+residentCalm+", welcomes="+residentWelcomes+", home="+villageId+", center="+center
            +", nearHome="+nearHome+", nearWitness="+nearWitness+", existingClaims="+ledger.size());
        h.assertTrue(Boolean.TRUE.equals(enabled.invoke(null))&&QuestsLink.ready()&&OutlawMcaQuestBridge.isDefinitionLoaded(OutlawParleyTrigger.QUEST),"Observer gate: stories or native quest API/definition unavailable");
        h.assertTrue(loaded,"Observer gate: native actor not registered as loaded in its own level");
        h.assertTrue(nearWitness&&witness.serverLevel()==level&&witnessSafe,"Observer gate: unsafe/distant witness");
        h.assertTrue(nativeCalm&&state.apiAvailable()&&state.surrendered()&&!state.angry()&&!state.lastStand()&&state.canBeDisarmed()&&state.unarmed()&&state.looksSurrendered(),"Observer gate: native actor is not actually calm/surrendered: "+state);
        h.assertTrue(residentVisible&&residentAdult&&residentCalm&&residentWelcomes&&nearHome,"Observer gate: real MCA adult/residency/relationship qualification failed");
        h.assertTrue(!ledger.claimed(outlaw.getUUID()),"Observer gate: unexpected preexisting actor claim");
    }

}
