package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NativeStoryRoutingProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="native_story_contract")
    public static void actualRouteContractAndNbt(GameTestHelper h){
        try{
            var catalog=WorldEventRouting.bundled();
            var facts=new WorldEventRouting.Evidence(Set.of(35),Set.of(35),0,0,false);
            var match=NativeEncounterRouting.storyCandidate("born_in_chaos_v1:fallen_chaos_knight",facts).orElseThrow();
            h.assertTrue(match.family().number()==35&&match.binding().story().equals("midnight_wake"),"Native boss not mapped to exact authored ID");
            h.assertTrue(NativeEncounterRouting.storyCandidate("mowziesmobs:umvuthi",new WorldEventRouting.Evidence(Set.of(34),Set.of(34),0,0,false)).isEmpty(),"Absent optional mod allowed native routing");
            h.assertTrue(NativeStoryRoutes.select(catalog,"tensura:orc_lord",id->true,id->true,new WorldEventRouting.Evidence(Set.of(30),Set.of(30),0,0,false)).isEmpty(),"An Orc Lord was wrongly treated as a sea event");
            h.assertTrue(NativeStoryRoutes.select(catalog,"iceandfire:fire_dragon",id->true,id->true,new WorldEventRouting.Evidence(Set.of(3),Set.of(3),0,0,false)).isEmpty(),"Dragon death was wrongly treated as awakening");
            h.assertTrue(NativeEncounterRouting.storyCandidate("born_in_chaos_v1:fallen_chaos_knight",new WorldEventRouting.Evidence(Set.of(35),Set.of(35),6,0,false)).isEmpty(),"World story cap ignored");
            h.assertTrue(NativeEncounterRouting.storyCandidate("born_in_chaos_v1:fallen_chaos_knight",new WorldEventRouting.Evidence(Set.of(35),Set.of(35),0,0,true)).isEmpty(),"Active fighting allowed story");
            var data=new EncounterEvidenceData();var player=UUID.randomUUID();
            var first=new EncounterEvidenceData.ObservedDeath(UUID.randomUUID(),player,"born_in_chaos_v1:fallen_chaos_knight","minecraft:overworld",100L,BlockPos.ZERO.asLong());
            h.assertTrue(data.record(first)&&data.reserveStory(first,7,300,2,match.family()),"Native story reservation failed");
            UUID circumstance=UUID.randomUUID();data.published(first.entity(),circumstance);
            h.assertTrue(!data.reserve(first,8,300,2),"Same native death allowed generic aftermath too");
            var restored=EncounterEvidenceData.load(data.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
            h.assertTrue(restored.publishedCircumstance(first.entity()).orElseThrow().equals(circumstance),"Story claim lost on save/reload");
            var other=new EncounterEvidenceData.ObservedDeath(UUID.randomUUID(),player,first.entityType(),first.dimension(),102L,new BlockPos(20,64,10).asLong());
            h.assertTrue(restored.record(other)&&!restored.cooledForStory(other,match.family(),7,400L),"Family-settlement cooldown lost on reload");
            h.assertTrue(restored.cooledForStory(other,match.family(),8,400L),"Unrelated village family cooldown was blocked");
            h.assertTrue(restored.cooledForStory(other,match.family(),7,300L+match.family().cooldownTicks()),"Family cooldown never expires");
            h.succeed();
        }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
    }

    @GameTest(template="floor",timeoutTicks=900,batch="native_story_offer")
    public static void actualNativeDeathOffersAuthoredStory(GameTestHelper h) {
        var level=h.getLevel();
        long priorDay=level.getDayTime();
        // GameTest batches share an overworld and MCA merges nearby fixture buildings.
        // Put this home's real resident/incident beyond all ordinary fixture villages so the
        // production village cooldown is still meaningful and does not consume another test's claim.
        var isolated=h.absolutePos(BlockPos.ZERO).offset(1024,0,1024);
        var forced=new ArrayList<ChunkPos>();
        Runnable release=()->{
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            forced.clear();
        };
        try{
            var homeChunk=new ChunkPos(isolated);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                var chunk=new ChunkPos(homeChunk.x+x,homeChunk.z+z);
                if(level.setChunkForced(chunk.x,chunk.z,true))forced.add(chunk);
                level.getChunk(chunk.x,chunk.z);
            }
            // A genuine native MCA enclosed home and adult resident, as in the aftermath probe.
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
            h.assertTrue(npc!=null,"MCA resident fixture missing");npc.setAge(0);
            var pos=isolated.offset(4,1,3);
            npc.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            h.assertTrue(level.addFreshEntity(npc),"MCA resident could not be added");
            npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
            var residency=npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            var home=(java.util.Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency);
            h.assertTrue(home.isPresent(),"Real village not recognized");
            System.out.println("[NATIVE_STORY_PROBE] Isolated MCA settlement at "+pos+", village "+home.get().getClass().getMethod("getId").invoke(home.get()));
            var witness=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"StoryWitness"));
            var wrong=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"OtherWitness"));
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);wrong.setPos(witness.getX(),witness.getY(),witness.getZ());
            var boss=(LivingEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("born_in_chaos_v1:fallen_chaos_knight")).create(level);
            if(boss instanceof Mob m)m.setNoAi(true);
            boss.setPos(witness.getX()+2,witness.getY(),witness.getZ());
            h.assertTrue(level.addFreshEntity(boss),"Could not add actual native boss");
            boss.hurt(level.damageSources().playerAttack(witness),100000f);
            h.assertTrue(!boss.isAlive(),"Actual native death failed");
            var ledger=EncounterEvidenceData.get(level);
            var death=ledger.recent().stream().filter(d->d.entity().equals(boss.getUUID())).findFirst().orElseThrow();
            boss.discard();
            h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,level.getGameTime(),true)==StoryDirector.NativeOffer.NOT_ROUTED,
                "A just-killed boss immediately produced a story");
            h.runAfterDelay(220,()->{
                try{
                    long now=level.getGameTime();
                    level.setDayTime(15000);
                    // Prepare a genuinely loaded outer ring of ordinary terrain for the real site finder.
                    // Test-only chunk loading; the production director refuses unloaded terrain.
                    for(int a=0;a<12;a++){
                        double angle=Math.PI*2*a/12;
                        var at=pos.offset((int)Math.round(Math.cos(angle)*55),0,(int)Math.round(Math.sin(angle)*55));
                        for(int x=-7;x<=7;x+=7)for(int z=-7;z<=7;z+=7)level.getChunkAt(at.offset(x,0,z));
                    }

                    h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,wrong,now,true)==StoryDirector.NativeOffer.NOT_ROUTED,"Wrong witness allowed");
                    h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,false)==StoryDirector.NativeOffer.WAIT,"Exact native story did not wait for its opportunity window");
                    StoryDirector.NativeOffer offer=StoryDirector.NativeOffer.WAIT;
                    for(int i=0;i<4&&offer==StoryDirector.NativeOffer.WAIT;i++)offer=StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,true);
                    h.assertTrue(offer==StoryDirector.NativeOffer.STARTED,"Actual native death did not open its authored village story: "+offer);
                    var circumstance=ledger.publishedCircumstance(death.entity()).orElseThrow();
                    h.assertTrue(!ledger.reserve(death,99,now,2),"Generic patrol allowed after native story claim");
                    h.runAfterDelay(220,()->{
                        try{
                            var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                            var all=(java.util.List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                            boolean found=false;
                            for(var row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                &&"tensura_hearthwright:midnight_wake".equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=true;
                            h.assertTrue(found,"Native MCA opportunity for exact authored midnight_wake not found");
                            System.out.println("[NATIVE_STORY_PROBE] Actual boss death -> exact family #35 -> real MCA native authored opportunity; generic duplicate refused");
                            h.succeed();
                        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                        finally{level.setDayTime(priorDay);npc.discard();witness.discard();wrong.discard();release.run();}
                    });
                }catch(RuntimeException ex){level.setDayTime(priorDay);npc.discard();witness.discard();wrong.discard();release.run();throw ex;}
            });
        }catch(ReflectiveOperationException|RuntimeException ex){level.setDayTime(priorDay);release.run();throw new IllegalStateException(ex);}
    }
}
