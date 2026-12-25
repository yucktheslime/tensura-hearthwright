package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.util.*;
import java.util.function.Consumer;

/** Common test-only helpers, no independent GameTest registration in the other world's namespace. */
final class TensuraBossRoutingProbe {
    static final String CHARYBDIS="tensura:charybdis", LORD="tensura:orc_lord", DISASTER="tensura:orc_disaster";
    static final String CHARYBDIS_QUEST="tensura_hearthwright:megalodon_charybdis", ORC_QUEST="tensura_hearthwright:orc_lord_famine_march";
    private TensuraBossRoutingProbe(){}

    static void contract(GameTestHelper h){
        try{
            var catalog=WorldEventRouting.bundled();
            var skyFacts=new WorldEventRouting.Evidence(Set.of(30),Set.of(30),0,0,false);
            var famineFacts=new WorldEventRouting.Evidence(Set.of(32),Set.of(32),0,0,false);
            var sky=NativeEncounterRouting.storyCandidate(CHARYBDIS,skyFacts).orElseThrow();
            var lord=NativeEncounterRouting.storyCandidate(LORD,famineFacts).orElseThrow();
            var disaster=NativeEncounterRouting.storyCandidate(DISASTER,famineFacts).orElseThrow();
            h.assertTrue(sky.family().number()==30&&sky.binding().story().equals("megalodon_charybdis"),"Charybdis exact mapping failed");
            h.assertTrue(lord.family().number()==32&&lord.binding().story().equals("orc_lord_famine_march")
                &&disaster.family().number()==32&&disaster.binding().story().equals("orc_lord_famine_march"),"Actual registered Orc mapping failed");
            h.assertTrue(NativeStoryRoutes.select(catalog,CHARYBDIS,id->true,id->true,famineFacts).isEmpty(),"Charybdis mapped to wrong family");
            h.assertTrue(NativeStoryRoutes.select(catalog,LORD,id->true,id->true,skyFacts).isEmpty()
                &&NativeStoryRoutes.select(catalog,DISASTER,id->true,id->true,skyFacts).isEmpty(),"Orc mapped to wrong family");
            h.assertTrue(NativeStoryRoutes.select(catalog,CHARYBDIS,id->false,id->true,skyFacts).isEmpty(),"Absent registry or script allowed routing");
            h.assertTrue(NativeStoryRoutes.select(catalog,LORD,id->true,id->false,famineFacts).isEmpty(),"Absent registry or script allowed routing");
            h.assertTrue(NativeEncounterRouting.storyCandidate(CHARYBDIS,new WorldEventRouting.Evidence(Set.of(30),Set.of(30),6,0,false)).isEmpty(),"World event cap ignored");
            h.assertTrue(NativeEncounterRouting.storyCandidate(DISASTER,new WorldEventRouting.Evidence(Set.of(32),Set.of(32),0,0,true)).isEmpty(),"Active combat allowed story");
            h.assertTrue(sky.family().scope()==WorldEventRouting.Scope.REGION&&lord.family().scope()==WorldEventRouting.Scope.WORLD,"Unexpected authored scope");
            String a=NativeStoryRoutes.cooldownScope(sky.family(),"minecraft:overworld",10,4,7);
            h.assertTrue(a.equals(NativeStoryRoutes.cooldownScope(sky.family(),"minecraft:overworld",20,4,8)),"Region cooldown wrongly varies by village");
            h.assertTrue(!a.equals(NativeStoryRoutes.cooldownScope(sky.family(),"minecraft:overworld",700,4,8)),"Unrelated sector wrongly shares region cooldown");
            String b=NativeStoryRoutes.cooldownScope(lord.family(),"minecraft:overworld",10,4,7);
            h.assertTrue(b.equals(NativeStoryRoutes.cooldownScope(disaster.family(),"minecraft:overworld",1700,400,8)),"Orc family world cooldown varies by village/variant");
            System.out.println("[TENSURA_BOSS_CONTRACT] actual registered 2.0.1.5 bindings; #30 region; #32 world; fail-closed selectors");
            h.succeed();
        }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
    }

    static void run(GameTestHelper h,String primary,String secondary,String quest,int family,int ring){
        var level=h.getLevel();long priorDay=level.getDayTime();
        // Namespaces run in fresh worlds. Use the actual GameTest-ticking local structure, not distant uninitialized entities.
        BlockPos origin=h.absolutePos(BlockPos.ZERO), residentAt=origin.offset(4,1,3), bossAt=origin.offset(10,family==30?18:1,6);
        var forced=new ArrayList<ChunkPos>();
        Runnable release=()->{level.setDayTime(priorDay);for(var c:forced)level.setChunkForced(c.x,c.z,false);forced.clear();};
        try{
            for(var point:List.of(residentAt,bossAt)){
                ChunkPos chunk=new ChunkPos(point);
                if(!level.isPositionEntityTicking(point)&&level.setChunkForced(chunk.x,chunk.z,true))forced.add(chunk);
                level.getChunk(chunk.x,chunk.z);
            }
            awaitReady(h,level,residentAt,bossAt,80,release,()->initialized(h,level,origin,residentAt,bossAt,primary,secondary,quest,family,ring,release));
        }catch(RuntimeException ex){release.run();throw ex;}
    }

    private static void awaitReady(GameTestHelper h,ServerLevel level,BlockPos resident,BlockPos boss,int remaining,Runnable cleanup,Runnable next){
        if(level.areEntitiesLoaded(ChunkPos.asLong(resident.getX()>>4,resident.getZ()>>4))&&level.areEntitiesLoaded(ChunkPos.asLong(boss.getX()>>4,boss.getZ()>>4))
            &&level.isPositionEntityTicking(resident)&&level.isPositionEntityTicking(boss)){next.run();return;}
        if(remaining==0){cleanup.run();h.assertTrue(false,"Tensura fixture chunks not actual entity-ticking before creation");return;}
        h.runAfterDelay(20,()->awaitReady(h,level,resident,boss,remaining-1,cleanup,next));
    }

    private static void initialized(GameTestHelper h,ServerLevel level,BlockPos origin,BlockPos residentAt,BlockPos bossAt,
            String primary,String secondary,String quest,int family,int ring,Runnable release){
        try{
            h.assertTrue(level.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL,"Real native boss requires non-peaceful difficulty");
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)for(int y=0;y<=4;y++)
                level.setBlockAndUpdate(origin.offset(x,y,z),(y==0||y==4||x==1||x==7||z==1||z==7)?Blocks.OAK_PLANKS.defaultBlockState():Blocks.AIR.defaultBlockState());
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
            h.assertTrue(npc!=null,"Real native MCA resident missing");
            npc.setAge(0);npc.setNoAi(true);npc.setPersistenceRequired();
            npc.setPos(residentAt.getX()+.5,residentAt.getY(),residentAt.getZ()+.5);
            h.assertTrue(level.addFreshEntity(npc),"Native resident could not enter entity-ticking world");
            npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
            var residency=npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            var home=(Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency);
            h.assertTrue(home.isPresent(),"Genuine native MCA home did not register");
            int village=(int)home.get().getClass().getMethod("getId").invoke(home.get());
            var witness=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"TensuraWitness"));
            var wrong=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"WrongWitness"));
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);wrong.setPos(witness.getX(),witness.getY(),witness.getZ());
            Runnable cleanup=()->{npc.discard();witness.discard();wrong.discard();release.run();};
            h.assertTrue(level.getEntity(npc.getUUID())==npc,"Native settlement giver is not visible");
            killNative(h,level,bossAt,primary,witness,death->{
                try{
                    var ledger=EncounterEvidenceData.get(level);
                    h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,level.getGameTime(),true)==StoryDirector.NativeOffer.NOT_ROUTED,"Immediate post-death route ignored MIN_AGE");
                    h.runAfterDelay(220,()->{
                        try{
                            long now=level.getGameTime();
                            h.assertTrue(level.getEntity(npc.getUUID())==npc&&npc.isAlive(),"Actual resident absent at offer");
                            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);wrong.setPos(witness.getX(),witness.getY(),witness.getZ());
                            // Genuine fixture terrain in authored radius; never change production site-selection or load chunks from it.
                            for(int radius:new int[]{ring-12,ring,ring+12})for(int a=0;a<12;a++){
                                double theta=Math.PI*2*a/12;
                                var at=residentAt.offset((int)Math.round(Math.cos(theta)*radius),0,(int)Math.round(Math.sin(theta)*radius));
                                for(int x=-7;x<=7;x+=7)for(int z=-7;z<=7;z+=7)level.getChunkAt(at.offset(x,0,z));
                            }
                            level.setDayTime(18000);
                            h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,true)==StoryDirector.NativeOffer.WAIT,"Daytime authored route opened at night");
                            h.assertTrue(!ledger.claimed(death.entity()),"Night did not leave claim unreserved");
                            level.setDayTime(6000);
                            h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,wrong,now,true)==StoryDirector.NativeOffer.NOT_ROUTED,"Wrong native witness accepted");
                            h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,false)==StoryDirector.NativeOffer.WAIT,"Not-ready bounded scheduler ignored");
                            var offered=StoryDirector.NativeOffer.WAIT;
                            for(int i=0;i<4&&offered==StoryDirector.NativeOffer.WAIT;i++)offered=StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,true);
                            h.assertTrue(offered==StoryDirector.NativeOffer.STARTED,"Actual "+primary+" death failed authored route ("+quest+"): "+offered+", existing claims="+ledger.save(new CompoundTag(),level.registryAccess()));
                            UUID circumstance=ledger.publishedCircumstance(death.entity()).orElseThrow();
                            h.assertTrue(!ledger.reserve(death,99,now,2),"Generic duplicate allowed for actual native death");
                            var reload=EncounterEvidenceData.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                            h.assertTrue(reload.publishedCircumstance(death.entity()).orElseThrow().equals(circumstance)
                                &&!reload.reserve(death,99,now,2),"Actual native death claim lost on NBT reload");
                            h.runAfterDelay(220,()->{
                                try{
                                    var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                                    var all=(List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                                    boolean found=false;
                                    for(var row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                        &&quest.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                        &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=true;
                                    h.assertTrue(found,"Real native MCA opportunity not found for "+primary+" -> "+quest);
                                    System.out.println("[TENSURA_BOSS_PROBE] "+primary+" real native death -> family #"+family+" -> "+quest+" exact MCA opportunity; night/wrong witness/generic duplicate refused, NBT claim persisted");
                                    if(secondary==null){cleanup.run();h.succeed();return;}
                                    // Same family 32 has WORLD cooldown. A second genuine death cannot produce a second authored event.
                                    killNative(h,level,bossAt,secondary,witness,other->h.runAfterDelay(220,()->{
                                        try{
                                            long later=level.getGameTime();level.setDayTime(6000);
                                            var match=NativeEncounterRouting.storyCandidate(secondary,new WorldEventRouting.Evidence(Set.of(32),Set.of(32),0,0,false)).orElseThrow();
                                            h.assertTrue(match.family().number()==32&&match.family().scope()==WorldEventRouting.Scope.WORLD,"Secondary mapping not same world family");
                                            h.assertTrue(!ledger.cooledForStory(other,match.family(),village,later),"Actual second Orc death ignored family WORLD cooldown");
                                            h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,other,witness,later,true)==StoryDirector.NativeOffer.NOT_ROUTED
                                                &&!ledger.claimed(other.entity()),"Second genuine Orc death improperly opened another authored family #32 story");
                                            System.out.println("[TENSURA_BOSS_PROBE] "+secondary+" real native death, exact family #32 mapping; second authored offer refused by actual WORLD cooldown");
                                            h.succeed();
                                        }finally{cleanup.run();}
                                    }),cleanup);
                                }catch(ReflectiveOperationException|RuntimeException ex){cleanup.run();throw new IllegalStateException(ex);}
                            });
                        }catch(RuntimeException ex){cleanup.run();throw ex;}
                    });
                }catch(RuntimeException ex){cleanup.run();throw ex;}
            },cleanup);
        }catch(ReflectiveOperationException|RuntimeException ex){release.run();throw new IllegalStateException(ex);}
    }

    /** Real command lifecycle (normal native finalizeSpawn) then actual player damage; no fabricated event/health assignment. */
    private static void killNative(GameTestHelper h,ServerLevel level,BlockPos at,String id,FakePlayer witness,
            Consumer<EncounterEvidenceData.ObservedDeath> next,Runnable cleanup){
        try{
            var key=ResourceLocation.parse(id);
            h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(key),"Pinned native actor unregistered: "+id);
            var actor=BuiltInRegistries.ENTITY_TYPE.get(key).spawn(level,at,MobSpawnType.COMMAND);
            h.assertTrue(actor instanceof Mob,"Native command spawn failed: "+id);
            var boss=(Mob)actor;boss.setNoAi(true);boss.setPersistenceRequired();UUID original=boss.getUUID();
            h.assertTrue(!boss.isRemoved()&&boss.isAlive()&&boss.getType()==BuiltInRegistries.ENTITY_TYPE.get(key),"Native actor self-removed/replaced on command spawn: "+id);
            h.runAfterDelay(20,()->strike(h,level,boss,original,id,witness,0,next,cleanup));
        }catch(RuntimeException ex){cleanup.run();throw ex;}
    }
    private static void strike(GameTestHelper h,ServerLevel level,Mob boss,UUID original,String id,FakePlayer witness,int attempt,
            Consumer<EncounterEvidenceData.ObservedDeath> next,Runnable cleanup){
        try{
            h.assertTrue(!boss.isRemoved()&&boss.isAlive()&&level.getEntity(original)==boss,"Native "+id+" self-removed/changed lifecycle before fatal hit; UUID="+original+", tick="+level.getGameTime());
            float before=boss.getHealth();
            boolean accepted=boss.hurt(level.damageSources().playerAttack(witness),attempt==0?100000f:1000000f);
            System.out.println("[TENSURA_NATIVE_HIT] "+id+" UUID="+original+" accepted="+accepted+" before="+before+" after="+boss.getHealth()+" attempt="+attempt);
            if(boss.isAlive()){
                h.assertTrue(attempt<3,"Actual native "+id+" survived bounded real player damage; HP="+boss.getHealth()+", accepted="+accepted);
                h.runAfterDelay(24,()->strike(h,level,boss,original,id,witness,attempt+1,next,cleanup));return;
            }
            var ledger=EncounterEvidenceData.get(level);
            var death=ledger.recent().stream().filter(d->d.entity().equals(original)).findFirst()
                .orElseThrow(()->new IllegalStateException("Actual native "+id+" died but production death hook did not record UUID "+original));
            h.assertTrue(death.entityType().equals(id)&&death.player().equals(witness.getUUID())&&death.position()!=null,
                "Actual death evidence changed native type, witness or position: "+death);
            // Do not discard before death evidence. Native corpse may finish its actual death animation.
            next.accept(death);
        }catch(RuntimeException ex){boss.discard();cleanup.run();throw ex;}
    }
}
