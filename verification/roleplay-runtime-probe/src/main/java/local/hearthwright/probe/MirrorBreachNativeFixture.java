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
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

/** Shared fixture only. Production discovery, evidence, story gates and MCA opportunity are not replaced. */
final class MirrorBreachNativeFixture {
    static final String STORY_ID="twilight_mirror_breach";
    static final String QUEST_ID="tensura_hearthwright:twilight_mirror_breach";
    static void contract(GameTestHelper h,String mod,String bossId,String deathDim,int villageId,String[] ids,String otherMod,String otherBoss){
        try{
            var catalog=WorldEventRouting.bundled();
            var facts=new WorldEventRouting.Evidence(Set.of(36),Set.of(36),0,0,false);
            for(String id:ids){
                var b=NativeStoryRoutes.binding(id).orElseThrow();
                h.assertTrue(b.family()==36&&STORY_ID.equals(b.story()),"Wrong family "+id);
                for(String dim:new String[]{"twilightforest:twilight_forest","minecraft:the_nether","minecraft:the_end"})
                    h.assertTrue(b.permitsReturnFrom(dim),"Missing planar return "+dim);
                h.assertTrue(!b.permitsReturnFrom("minecraft:overworld"),"Overworld is local, not planar return");
                h.assertTrue(NativeStoryRoutes.select(catalog,id,x->true,x->false,facts).isEmpty(),"Absent mod accepted "+id);
                h.assertTrue(NativeStoryRoutes.select(catalog,id,x->false,x->true,facts).isEmpty(),"Unregistered boss accepted "+id);
                if(ModList.get().isLoaded(mod)){
                    h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(id)),"Pinned actual registry missing "+id);
                    h.assertTrue(NativeEncounterRouting.isBossEvidenceType(id),"Loaded boss was not native evidence "+id);
                    h.assertTrue(NativeEncounterRouting.storyCandidate(id,facts).orElseThrow().family().number()==36,"Wrong loaded candidate "+id);
                }else h.assertTrue(!NativeEncounterRouting.isBossEvidenceType(id),"Absent optional boss enabled "+id);
            }
            if(!ModList.get().isLoaded(otherMod))h.assertTrue(!NativeEncounterRouting.isBossEvidenceType(otherBoss)
                &&NativeEncounterRouting.storyCandidate(otherBoss,facts).isEmpty(),"Absent peer optional mod accepted");
            h.assertTrue(NativeStoryRoutes.select(catalog,bossId,x->true,x->true,new WorldEventRouting.Evidence(Set.of(36),Set.of(36),6,0,false)).isEmpty(),"Catalog world cap ignored");
            h.assertTrue(NativeStoryRoutes.select(catalog,bossId,x->true,x->true,new WorldEventRouting.Evidence(Set.of(36),Set.of(36),0,0,true)).isEmpty(),"Combat gate ignored");
            var match=NativeStoryRoutes.select(catalog,bossId,x->true,x->true,facts).orElseThrow();
            var data=new EncounterEvidenceData();
            var d=new EncounterEvidenceData.ObservedDeath(UUID.randomUUID(),UUID.randomUUID(),bossId,deathDim,100L,BlockPos.ZERO.asLong());
            h.assertTrue(data.record(d)&&data.reserveStory(d,villageId,300L,2,match.family()),"Contract-only claim failed");
            UUID circumstance=UUID.randomUUID(); data.published(d.entity(),circumstance);
            h.assertTrue(!data.reserve(d,villageId+1,300L,2),"Duplicate generic claim");
            var restored=EncounterEvidenceData.load(data.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
            h.assertTrue(restored.publishedCircumstance(d.entity()).orElseThrow().equals(circumstance),"Persisted claim missing");
            System.out.println("[MIRROR_BREACH_PROBE] exact "+mod+" contract; loaded="+ModList.get().isLoaded(mod)+", IDs="+ids.length+", planar-return/world-cap/absence/dedup");
            h.succeed();
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }

    static void offer(GameTestHelper h, String mod, String bossId, int offsetX, int offsetZ) {
        // Dedicated native matrix must actually load the requested boss mod (no skip-green).
        h.assertTrue(ModList.get().isLoaded(mod),"Required dedicated mod not loaded "+mod);
        var level = h.getLevel();
        long priorDay = level.getDayTime();
        var isolated = h.absolutePos(BlockPos.ZERO).offset(offsetX, 0, offsetZ);
        var forced = new ArrayList<ChunkPos>();
        var spawned = new ArrayList<Entity>();
        Runnable release = () -> {
            for(var entity:spawned)if(!entity.isRemoved())entity.discard();
            spawned.clear();
            for (var chunk : forced) {
                level.setChunkForced(chunk.x, chunk.z, false);
            }
            forced.clear();
        };
        try {
            var homeChunk = new ChunkPos(isolated);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    var chunk = new ChunkPos(homeChunk.x + x, homeChunk.z + z);
                    if (level.setChunkForced(chunk.x, chunk.z, true)) {
                        forced.add(chunk);
                    }
                    level.getChunk(chunk.x, chunk.z);
                }
            }
            for (int x = 1; x <= 7; x++) {
                for (int z = 1; z <= 7; z++) {
                    for (int y = 0; y <= 4; y++) {
                        if (y == 0 || y == 4 || x == 1 || x == 7 || z == 1 || z == 7) {
                            level.setBlockAndUpdate(isolated.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
                        } else {
                            level.setBlockAndUpdate(isolated.offset(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            var door = isolated.offset(4, 1, 1);
            level.setBlockAndUpdate(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            var bed = isolated.offset(3, 1, 4);
            level.setBlockAndUpdate(bed, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT));
            level.setBlockAndUpdate(bed.east(), Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.HEAD));

            var cls = Class.forName("net.conczin.mca.server.world.data.VillageManager");
            var manager = cls.getMethod("get", net.minecraft.server.level.ServerLevel.class).invoke(null, level);
            cls.getMethod("processBuilding", BlockPos.class).invoke(manager, bed);

            var npc = (AgeableMob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(npc != null, "MCA resident fixture missing");
            spawned.add(npc);
            npc.setAge(0);
            var pos = isolated.offset(4, 1, 3);
            npc.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            h.assertTrue(level.addFreshEntity(npc), "MCA resident could not be added");
            npc.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed.east()));
            var residency = npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            var home = (java.util.Optional<?>) residency.getClass().getMethod("getHomeVillage").invoke(residency);
            h.assertTrue(home.isPresent(), "Real village not recognized");

            var witness = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MirrorStoryWitness"));
            var wrong = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherMirrorWitness"));
            spawned.add(witness);spawned.add(wrong);
            witness.setPos(npc.getX(), npc.getY(), npc.getZ() + 1);
            wrong.setPos(witness.getX(), witness.getY(), witness.getZ());

            var bossEntity = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(bossId)).create(level);
            h.assertTrue(bossEntity instanceof LivingEntity, "Boss entity not instantiable: " + bossId);
            var boss = (LivingEntity) bossEntity;
            spawned.add(boss);
            // Spawn a genuine stationary native boss on nearby open terrain outside the house.
            // Naga enforces attacker/direct-source home boundaries; keep witness adjacent to the boss.
            var battle=isolated.offset(9,1,4);
            boss.setPos(battle.getX()+.5,battle.getY(),battle.getZ()+.5);
            witness.setPos(boss.getX()+2,boss.getY(),boss.getZ());
            if(boss instanceof Mob m){
                m.finalizeSpawn(level,level.getCurrentDifficultyAt(m.blockPosition()),MobSpawnType.COMMAND,null);
                m.setNoAi(true);
            }
            h.assertTrue(level.addFreshEntity(boss), "Could not add actual native boss: " + bossId);
            h.assertTrue(boss.hurt(level.damageSources().playerAttack(witness), 100000f),"Actual native damage denied "+bossId);
            h.assertTrue(!boss.isAlive(), "Actual native boss death failed: " + bossId);
            // Native delayed death animation/XP cleanup is allowed to execute on its own.
            witness.setPos(npc.getX(),npc.getY(),npc.getZ()+1);wrong.setPos(witness.getX(),witness.getY(),witness.getZ());

            var ledger = EncounterEvidenceData.get(level);
            var death = ledger.recent().stream().filter(d -> d.entity().equals(boss.getUUID())).findFirst().orElseThrow();
            h.assertTrue(death.entityType().equals(bossId)&&death.player().equals(witness.getUUID())&&death.dimension().equals(level.dimension().location().toString()),"Real captured death attribution mismatch");

            h.assertTrue(
                    StoryDirector.offerNativeEncounter(level, ledger, death, witness, level.getGameTime(), true) == StoryDirector.NativeOffer.NOT_ROUTED,
                    "A just-killed boss immediately produced a story: " + bossId
            );

            h.runAfterDelay(220, () -> {
                try {
                    long now = level.getGameTime();
                    level.setDayTime(1000);
                    h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,true)==StoryDirector.NativeOffer.WAIT,"Family 36 opened in daylight");
                    h.assertTrue(!ledger.claimed(death.entity()),"Daylight consumed native boss claim");
                    level.setDayTime(15000);
                    for (int a = 0; a < 12; a++) {
                        double angle = Math.PI * 2 * a / 12;
                        var at = pos.offset((int) Math.round(Math.cos(angle) * 55), 0, (int) Math.round(Math.sin(angle) * 55));
                        for (int x = -7; x <= 7; x += 7) {
                            for (int z = -7; z <= 7; z += 7) {
                                level.getChunkAt(at.offset(x, 0, z));
                            }
                        }
                    }

                    h.assertTrue(StoryDirector.offerNativeEncounter(level, ledger, death, wrong, now, true) == StoryDirector.NativeOffer.NOT_ROUTED, "Wrong witness allowed");
                    h.assertTrue(StoryDirector.offerNativeEncounter(level, ledger, death, witness, now, false) == StoryDirector.NativeOffer.WAIT, "Story did not wait for opportunity window");
                    StoryDirector.NativeOffer offer = StoryDirector.NativeOffer.WAIT;
                    for (int i = 0; i < 4 && offer == StoryDirector.NativeOffer.WAIT; i++) {
                        offer = StoryDirector.offerNativeEncounter(level, ledger, death, witness, now, true);
                    }
                    h.assertTrue(offer == StoryDirector.NativeOffer.STARTED, "Actual boss death did not open authored story for " + bossId + ": " + offer);
                    var circumstance = ledger.publishedCircumstance(death.entity()).orElseThrow();
                    h.assertTrue(!ledger.reserve(death, 99, now, 2), "Generic patrol allowed after native story claim for " + bossId);
                    h.assertTrue(StoryDirector.offerNativeEncounter(level,ledger,death,witness,now,true)==StoryDirector.NativeOffer.NOT_ROUTED,"Actual authored offer replay allowed");

                    h.runAfterDelay(220, () -> {
                        try {
                            var api = Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                            var all = (java.util.List<?>) api.getMethod("availableOpportunities", net.minecraft.server.MinecraftServer.class).invoke(null, level.getServer());
                            int found = 0;
                            for (var row : all) {
                                if (circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                        && QUEST_ID.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                        && npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row))) {
                                    found++;
                                }
                            }
                            h.assertTrue(found==1, "Expected exactly one native MCA opportunity for " + QUEST_ID+"; found="+found);
                            System.out.println("[MIRROR_BREACH_PROBE] actual "+bossId+" death -> nighttime family 36 -> one native MCA authored offer; daylight/too-young/wrong-witness/replay/generic refused");
                            h.succeed();
                        } catch (ReflectiveOperationException ex) {
                            throw new IllegalStateException(ex);
                        } finally {
                            level.setDayTime(priorDay);
                            npc.discard();
                            witness.discard();
                            wrong.discard();
                            release.run();
                        }
                    });
                } catch (RuntimeException ex) {
                    level.setDayTime(priorDay);
                    npc.discard();
                    witness.discard();
                    wrong.discard();
                    release.run();
                    throw ex;
                }
            });
        } catch (ReflectiveOperationException | RuntimeException ex) {
            level.setDayTime(priorDay);
            release.run();
            throw new IllegalStateException(ex);
        }
    }
}
