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

/**
 * Isolated GameTests verifying existing NativeStoryRoutes family 36 (twilight_mirror_breach) mappings for:
 * - The Twilight Forest 4.8.3345 (fixture: twilightforest:naga)
 * - Bosses of Mass Destruction 1.3.3 (fixture: bosses_of_mass_destruction:lich)
 *
 * Separate class from PR #49's CrossModBossRoutingProbe.
 * Does NOT duplicate or modify production NativeStoryRoutes.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class MirrorBreachBossRoutingProbe {
    private static final String TF_MOD_ID = "twilightforest";
    private static final String TF_BOSS_ID = "twilightforest:naga";
    private static final String BOMD_MOD_ID = "bosses_of_mass_destruction";
    private static final String BOMD_BOSS_ID = "bosses_of_mass_destruction:lich";
    private static final String STORY_ID = "twilight_mirror_breach";
    private static final String QUEST_ID = "tensura_hearthwright:twilight_mirror_breach";

    @GameTest(template = "floor", timeoutTicks = 120, batch = "mirror_breach_tf_contract")
    public static void twilightForestRouteContractAndFailClosed(GameTestHelper h) {
        verifyFamily36Contract(h, TF_BOSS_ID, "twilightforest:twilight_forest", 31);
    }

    @GameTest(template = "floor", timeoutTicks = 120, batch = "mirror_breach_bomd_contract")
    public static void bomdRouteContractAndFailClosed(GameTestHelper h) {
        verifyFamily36Contract(h, BOMD_BOSS_ID, "minecraft:the_end", 41);
    }

    @GameTest(template = "floor", timeoutTicks = 900, batch = "mirror_breach_tf_offer")
    public static void twilightForestNativeDeathOffersAuthoredStory(GameTestHelper h) {
        if (!ModList.get().isLoaded(TF_MOD_ID)) {
            h.assertTrue(!NativeEncounterRouting.isBossEvidenceType(TF_BOSS_ID),
                    "Absent twilightforest must not be active boss evidence");
            h.succeed();
            return;
        }
        runFamily36BossOfferFixture(h, TF_BOSS_ID, 3072, 1024);
    }

    @GameTest(template = "floor", timeoutTicks = 900, batch = "mirror_breach_bomd_offer")
    public static void bomdNativeDeathOffersAuthoredStory(GameTestHelper h) {
        if (!ModList.get().isLoaded(BOMD_MOD_ID)) {
            h.assertTrue(!NativeEncounterRouting.isBossEvidenceType(BOMD_BOSS_ID),
                    "Absent bosses_of_mass_destruction must not be active boss evidence");
            h.succeed();
            return;
        }
        runFamily36BossOfferFixture(h, BOMD_BOSS_ID, 3072, 2048);
    }

    private static void verifyFamily36Contract(GameTestHelper h, String bossId, String deathDim, int villageId) {
        try {
            var catalog = WorldEventRouting.bundled();
            var binding = NativeStoryRoutes.binding(bossId).orElseThrow();
            h.assertTrue(binding.family() == 36, bossId + " must map to family 36");
            h.assertTrue(STORY_ID.equals(binding.story()), bossId + " story id mismatch");
            h.assertTrue(binding.permitsReturnFrom("twilightforest:twilight_forest"), "Family 36 must permit Twilight Forest return");
            h.assertTrue(binding.permitsReturnFrom("minecraft:the_nether"), "Family 36 must permit Nether return");
            h.assertTrue(binding.permitsReturnFrom("minecraft:the_end"), "Family 36 must permit End return");
            h.assertTrue(!binding.permitsReturnFrom("minecraft:overworld"), "Family 36 must not treat Overworld as return dimension");

            var facts = new WorldEventRouting.Evidence(Set.of(36), Set.of(36), 0, 0, false);
            // Fail-closed when optional mod is absent
            h.assertTrue(
                    NativeStoryRoutes.select(catalog, bossId, id -> true, id -> false, facts).isEmpty(),
                    "Absent optional mod must fail closed for " + bossId
            );
            // World cap & active fighting guards
            h.assertTrue(
                    NativeStoryRoutes.select(catalog, bossId, id -> true, id -> true,
                            new WorldEventRouting.Evidence(Set.of(36), Set.of(36), 6, 0, false)).isEmpty(),
                    "World story cap ignored for " + bossId
            );
            h.assertTrue(
                    NativeStoryRoutes.select(catalog, bossId, id -> true, id -> true,
                            new WorldEventRouting.Evidence(Set.of(36), Set.of(36), 0, 0, true)).isEmpty(),
                    "Active fighting allowed story for " + bossId
            );

            var match = NativeStoryRoutes.select(catalog, bossId, id -> true, id -> true, facts).orElseThrow();
            h.assertTrue(match.family().number() == 36, "Matched family mismatch for " + bossId);

            var data = new EncounterEvidenceData();
            var player = UUID.randomUUID();
            var first = new EncounterEvidenceData.ObservedDeath(UUID.randomUUID(), player, bossId, deathDim, 100L, BlockPos.ZERO.asLong());
            h.assertTrue(data.record(first) && data.reserveStory(first, villageId, 300L, 2, match.family()), "Family 36 story reservation failed for " + bossId);
            UUID circumstance = UUID.randomUUID();
            data.published(first.entity(), circumstance);
            h.assertTrue(!data.reserve(first, villageId + 1, 300L, 2), "Same death allowed generic aftermath too for " + bossId);
            var restored = EncounterEvidenceData.load(data.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
            h.assertTrue(restored.publishedCircumstance(first.entity()).orElseThrow().equals(circumstance), "Family 36 claim lost on reload for " + bossId);
            h.succeed();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void runFamily36BossOfferFixture(GameTestHelper h, String bossId, int offsetX, int offsetZ) {
        var level = h.getLevel();
        long priorDay = level.getDayTime();
        var isolated = h.absolutePos(BlockPos.ZERO).offset(offsetX, 0, offsetZ);
        var forced = new ArrayList<ChunkPos>();
        Runnable release = () -> {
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
            witness.setPos(npc.getX(), npc.getY(), npc.getZ() + 1);
            wrong.setPos(witness.getX(), witness.getY(), witness.getZ());

            var bossEntity = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(bossId)).create(level);
            h.assertTrue(bossEntity instanceof LivingEntity, "Boss entity not instantiable: " + bossId);
            var boss = (LivingEntity) bossEntity;
            if (boss instanceof Mob m) {
                m.setNoAi(true);
            }
            boss.setPos(witness.getX() + 2, witness.getY(), witness.getZ());
            h.assertTrue(level.addFreshEntity(boss), "Could not add actual native boss: " + bossId);
            boss.hurt(level.damageSources().playerAttack(witness), 100000f);
            h.assertTrue(!boss.isAlive(), "Actual native boss death failed: " + bossId);

            var ledger = EncounterEvidenceData.get(level);
            var death = ledger.recent().stream().filter(d -> d.entity().equals(boss.getUUID())).findFirst().orElseThrow();
            boss.discard();

            h.assertTrue(
                    StoryDirector.offerNativeEncounter(level, ledger, death, witness, level.getGameTime(), true) == StoryDirector.NativeOffer.NOT_ROUTED,
                    "A just-killed boss immediately produced a story: " + bossId
            );

            h.runAfterDelay(220, () -> {
                try {
                    long now = level.getGameTime();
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

                    h.runAfterDelay(220, () -> {
                        try {
                            var api = Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                            var all = (java.util.List<?>) api.getMethod("availableOpportunities", net.minecraft.server.MinecraftServer.class).invoke(null, level.getServer());
                            boolean found = false;
                            for (var row : all) {
                                if (circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                        && QUEST_ID.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                        && npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row))) {
                                    found = true;
                                }
                            }
                            h.assertTrue(found, "Native MCA opportunity for " + QUEST_ID + " not found");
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
