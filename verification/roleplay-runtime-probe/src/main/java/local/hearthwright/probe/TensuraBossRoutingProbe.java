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
import net.minecraft.server.level.ServerLevel;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Isolated native GameTest probes for Tensura: Reincarnated 2.0.1.5 story families:
 * - Family 30: tensura:charybdis -> tensura_hearthwright:megalodon_charybdis (day, site 48..96)
 * - Family 32: tensura:orc_lord / tensura:orc_disaster -> tensura_hearthwright:orc_lord_famine_march (day, site 64..108)
 *
 * Tests existing NativeStoryRoutes production mappings without modifying routing code.
 * Never fabricates death events: if a native boss lifecycle self-removes or rejects
 * spawning in the GameTest environment, the test fails clearly with diagnostic context.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class TensuraBossRoutingProbe {
    private static final String CHARYBDIS_ID = "tensura:charybdis";
    private static final String ORC_LORD_ID = "tensura:orc_lord";
    private static final String ORC_DISASTER_ID = "tensura:orc_disaster";

    private static final String STORY_CHARYBDIS = "megalodon_charybdis";
    private static final String STORY_ORC_MARCH = "orc_lord_famine_march";
    private static final String QUEST_CHARYBDIS = "tensura_hearthwright:megalodon_charybdis";
    private static final String QUEST_ORC_MARCH = "tensura_hearthwright:orc_lord_famine_march";

    private static final long DAYTIME_TICK = 6000L;
    private static final int DELAY_AFTER_MIN_AGE = 220;

    @GameTest(template = "floor", timeoutTicks = 120, batch = "tensura_boss_contract")
    public static void tensuraRouteContractAndFailClosed(GameTestHelper h) {
        try {
            var catalog = WorldEventRouting.bundled();

            // Positive family 30 routing (tensura:charybdis -> megalodon_charybdis)
            var skyFacts = new WorldEventRouting.Evidence(Set.of(30), Set.of(30), 0, 0, false);
            var charybdisMatch = NativeEncounterRouting.storyCandidate(CHARYBDIS_ID, skyFacts).orElseThrow();
            h.assertTrue(
                charybdisMatch.family().number() == 30 && charybdisMatch.binding().story().equals(STORY_CHARYBDIS),
                "tensura:charybdis not mapped to family 30 megalodon_charybdis"
            );

            // Positive family 32 routing (tensura:orc_lord / tensura:orc_disaster -> orc_lord_famine_march)
            var famineFacts = new WorldEventRouting.Evidence(Set.of(32), Set.of(32), 0, 0, false);
            var orcLordMatch = NativeEncounterRouting.storyCandidate(ORC_LORD_ID, famineFacts).orElseThrow();
            h.assertTrue(
                orcLordMatch.family().number() == 32 && orcLordMatch.binding().story().equals(STORY_ORC_MARCH),
                "tensura:orc_lord not mapped to family 32 orc_lord_famine_march"
            );
            var orcDisasterMatch = NativeEncounterRouting.storyCandidate(ORC_DISASTER_ID, famineFacts).orElseThrow();
            h.assertTrue(
                orcDisasterMatch.family().number() == 32 && orcDisasterMatch.binding().story().equals(STORY_ORC_MARCH),
                "tensura:orc_disaster not mapped to family 32 orc_lord_famine_march"
            );

            // Negative cross-family checks
            h.assertTrue(
                NativeStoryRoutes.select(catalog, CHARYBDIS_ID, id -> true, id -> true, famineFacts).isEmpty(),
                "tensura:charybdis wrongly routed to family 32 famine march"
            );
            h.assertTrue(
                NativeStoryRoutes.select(catalog, ORC_LORD_ID, id -> true, id -> true, skyFacts).isEmpty(),
                "tensura:orc_lord wrongly routed to family 30 sky wake"
            );
            h.assertTrue(
                NativeStoryRoutes.select(catalog, ORC_DISASTER_ID, id -> true, id -> true, skyFacts).isEmpty(),
                "tensura:orc_disaster wrongly routed to family 30 sky wake"
            );

            // Fail-closed: missing story definition or missing entity/mod predicate
            h.assertTrue(
                NativeStoryRoutes.select(catalog, CHARYBDIS_ID, id -> false, id -> true, skyFacts).isEmpty(),
                "Absent story definition allowed family 30 routing"
            );
            h.assertTrue(
                NativeStoryRoutes.select(catalog, ORC_LORD_ID, id -> true, id -> false, famineFacts).isEmpty(),
                "Absent entity/mod predicate allowed family 32 routing"
            );

            // Fail-closed: world story cap and active fighting
            h.assertTrue(
                NativeEncounterRouting.storyCandidate(CHARYBDIS_ID, new WorldEventRouting.Evidence(Set.of(30), Set.of(30), 6, 0, false)).isEmpty(),
                "World story cap ignored for family 30"
            );
            h.assertTrue(
                NativeEncounterRouting.storyCandidate(ORC_LORD_ID, new WorldEventRouting.Evidence(Set.of(32), Set.of(32), 6, 0, false)).isEmpty(),
                "World story cap ignored for family 32"
            );
            h.assertTrue(
                NativeEncounterRouting.storyCandidate(CHARYBDIS_ID, new WorldEventRouting.Evidence(Set.of(30), Set.of(30), 0, 0, true)).isEmpty(),
                "Active fighting allowed family 30 story"
            );
            h.assertTrue(
                NativeEncounterRouting.storyCandidate(ORC_DISASTER_ID, new WorldEventRouting.Evidence(Set.of(32), Set.of(32), 0, 0, true)).isEmpty(),
                "Active fighting allowed family 32 story"
            );

            // NBT persistence, generic-aftermath exclusion, and family-settlement cooldown
            var data = new EncounterEvidenceData();
            var player = UUID.randomUUID();
            var charybdisDeath = new EncounterEvidenceData.ObservedDeath(
                UUID.randomUUID(), player, CHARYBDIS_ID, "minecraft:overworld", 100L, BlockPos.ZERO.asLong()
            );
            h.assertTrue(data.record(charybdisDeath) && data.reserveStory(charybdisDeath, 30, 300L, 2, charybdisMatch.family()),
                "Family 30 story reservation failed");
            UUID charybdisCircumstance = UUID.randomUUID();
            data.published(charybdisDeath.entity(), charybdisCircumstance);
            h.assertTrue(!data.reserve(charybdisDeath, 31, 300L, 2),
                "Family 30 death allowed generic aftermath too");

            var orcDeath = new EncounterEvidenceData.ObservedDeath(
                UUID.randomUUID(), player, ORC_LORD_ID, "minecraft:overworld", 101L, BlockPos.ZERO.asLong()
            );
            h.assertTrue(data.record(orcDeath) && data.reserveStory(orcDeath, 32, 300L, 2, orcLordMatch.family()),
                "Family 32 story reservation failed");
            UUID orcCircumstance = UUID.randomUUID();
            data.published(orcDeath.entity(), orcCircumstance);
            h.assertTrue(!data.reserve(orcDeath, 33, 300L, 2),
                "Family 32 death allowed generic aftermath too");

            var restored = EncounterEvidenceData.load(
                data.save(new CompoundTag(), h.getLevel().registryAccess()),
                h.getLevel().registryAccess()
            );
            h.assertTrue(restored.publishedCircumstance(charybdisDeath.entity()).orElseThrow().equals(charybdisCircumstance),
                "Family 30 story claim lost on save/reload");
            h.assertTrue(restored.publishedCircumstance(orcDeath.entity()).orElseThrow().equals(orcCircumstance),
                "Family 32 story claim lost on save/reload");

            var secondCharybdis = new EncounterEvidenceData.ObservedDeath(
                UUID.randomUUID(), player, CHARYBDIS_ID, "minecraft:overworld", 102L, new BlockPos(20, 64, 10).asLong()
            );
            h.assertTrue(restored.record(secondCharybdis) && !restored.cooledForStory(secondCharybdis, charybdisMatch.family(), 30, 400L),
                "Family 30 settlement cooldown lost on reload");
            h.assertTrue(restored.cooledForStory(secondCharybdis, charybdisMatch.family(), 31, 400L),
                "Unrelated settlement family 30 cooldown was blocked");
            h.assertTrue(restored.cooledForStory(secondCharybdis, charybdisMatch.family(), 30, 300L + charybdisMatch.family().cooldownTicks()),
                "Family 30 cooldown never expires");

            var secondOrc = new EncounterEvidenceData.ObservedDeath(
                UUID.randomUUID(), player, ORC_DISASTER_ID, "minecraft:overworld", 103L, new BlockPos(20, 64, 10).asLong()
            );
            h.assertTrue(restored.record(secondOrc) && !restored.cooledForStory(secondOrc, orcDisasterMatch.family(), 32, 400L),
                "Family 32 settlement cooldown lost on reload");
            h.assertTrue(restored.cooledForStory(secondOrc, orcDisasterMatch.family(), 33, 400L),
                "Unrelated settlement family 32 cooldown was blocked");
            h.assertTrue(restored.cooledForStory(secondOrc, orcDisasterMatch.family(), 32, 300L + orcDisasterMatch.family().cooldownTicks()),
                "Family 32 cooldown never expires");

            System.out.println("[TENSURA_BOSS_PROBE] Contract checks passed for families 30 (charybdis) and 32 (orc_lord, orc_disaster)");
            h.succeed();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @GameTest(template = "floor", timeoutTicks = 900, batch = "tensura_charybdis_offer")
    public static void charybdisDeathOffersAuthoredStory(GameTestHelper h) {
        // megalodon_charybdis.json: when.time="day", site.near=48, site.far=96
        runBossDeathOfferTest(h, CHARYBDIS_ID, QUEST_CHARYBDIS, 30, 2048, 2048, 72);
    }

    @GameTest(template = "floor", timeoutTicks = 900, batch = "tensura_orc_lord_offer")
    public static void orcLordDeathOffersAuthoredStory(GameTestHelper h) {
        // orc_lord_famine_march.json: when.time="day", site.near=64, site.far=108
        runBossDeathOfferTest(h, ORC_LORD_ID, QUEST_ORC_MARCH, 32, 3072, 2048, 86);
    }

    @GameTest(template = "floor", timeoutTicks = 900, batch = "tensura_orc_disaster_offer")
    public static void orcDisasterDeathOffersAuthoredStory(GameTestHelper h) {
        // orc_lord_famine_march.json: when.time="day", site.near=64, site.far=108
        runBossDeathOfferTest(h, ORC_DISASTER_ID, QUEST_ORC_MARCH, 32, 4096, 2048, 86);
    }

    private static void runBossDeathOfferTest(
        GameTestHelper h,
        String entityId,
        String expectedQuestId,
        int expectedFamily,
        int offsetX,
        int offsetZ,
        int siteRingRadius
    ) {
        ServerLevel level = h.getLevel();
        long priorDay = level.getDayTime();
        BlockPos isolated = h.absolutePos(BlockPos.ZERO).offset(offsetX, 0, offsetZ);
        List<ChunkPos> forced = new ArrayList<>();
        Runnable release = () -> {
            for (ChunkPos chunk : forced) {
                level.setChunkForced(chunk.x, chunk.z, false);
            }
            forced.clear();
        };
        try {
            ResourceLocation bossKey = ResourceLocation.parse(entityId);
            h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(bossKey),
                "Tensura boss entity type not registered: " + entityId);

            ChunkPos homeChunk = new ChunkPos(isolated);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    ChunkPos chunk = new ChunkPos(homeChunk.x + x, homeChunk.z + z);
                    if (level.setChunkForced(chunk.x, chunk.z, true)) {
                        forced.add(chunk);
                    }
                    level.getChunk(chunk.x, chunk.z);
                }
            }

            // Genuine native MCA enclosed home and adult resident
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
            BlockPos door = isolated.offset(4, 1, 1);
            level.setBlockAndUpdate(door, Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(door.above(), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            BlockPos bed = isolated.offset(3, 1, 4);
            level.setBlockAndUpdate(bed, Blocks.WHITE_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.EAST)
                .setValue(BedBlock.PART, BedPart.FOOT));
            level.setBlockAndUpdate(bed.east(), Blocks.WHITE_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.EAST)
                .setValue(BedBlock.PART, BedPart.HEAD));

            Class<?> vmCls = Class.forName("net.conczin.mca.server.world.data.VillageManager");
            Object manager = vmCls.getMethod("get", ServerLevel.class).invoke(null, level);
            vmCls.getMethod("processBuilding", BlockPos.class).invoke(manager, bed);

            AgeableMob npc = (AgeableMob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(npc != null, "MCA resident fixture missing");
            npc.setAge(0);
            BlockPos pos = isolated.offset(4, 1, 3);
            npc.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            h.assertTrue(level.addFreshEntity(npc), "MCA resident could not be added");
            npc.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed.east()));
            Object residency = npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            Optional<?> home = (Optional<?>) residency.getClass().getMethod("getHomeVillage").invoke(residency);
            h.assertTrue(home.isPresent(), "Real MCA village not recognized for " + entityId);

            FakePlayer witness = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TensuraWitness_" + expectedFamily));
            FakePlayer wrong = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherWitness_" + expectedFamily));
            witness.setPos(npc.getX(), npc.getY(), npc.getZ() + 1);
            wrong.setPos(witness.getX(), witness.getY(), witness.getZ());

            LivingEntity boss = (LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(bossKey).create(level);
            h.assertTrue(boss != null, "Could not instantiate native Tensura boss: " + entityId);
            if (boss instanceof Mob mob) {
                mob.setNoAi(true);
            }
            boss.setPos(witness.getX() + 2, witness.getY(), witness.getZ());
            h.assertTrue(level.addFreshEntity(boss), "Could not add native Tensura boss to level: " + entityId);
            // Honest lifecycle guard: Tensura race/entity lifecycle hooks may self-remove in test fixtures.
            h.assertTrue(!boss.isRemoved() && boss.isAlive(),
                "Native Tensura boss self-removed or failed lifecycle check before kill: " + entityId);

            boss.hurt(level.damageSources().playerAttack(witness), 100000f);
            h.assertTrue(!boss.isAlive(), "Actual native death failed for " + entityId);

            EncounterEvidenceData ledger = EncounterEvidenceData.get(level);
            EncounterEvidenceData.ObservedDeath death = ledger.recent().stream()
                .filter(d -> d.entity().equals(boss.getUUID()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Native death event not recorded for " + entityId));
            boss.discard();

            // Must NOT immediately trigger before MIN_AGE (200 ticks)
            h.assertTrue(
                StoryDirector.offerNativeEncounter(level, ledger, death, witness, level.getGameTime(), true) == StoryDirector.NativeOffer.NOT_ROUTED,
                "Just-killed " + entityId + " immediately produced a story before MIN_AGE"
            );

            h.runAfterDelay(DELAY_AFTER_MIN_AGE, () -> {
                try {
                    long now = level.getGameTime();
                    level.setDayTime(DAYTIME_TICK);

                    // Preload genuinely loaded outer terrain ring covering authored site.near..site.far
                    for (int a = 0; a < 12; a++) {
                        double angle = Math.PI * 2 * a / 12;
                        BlockPos at = pos.offset(
                            (int) Math.round(Math.cos(angle) * siteRingRadius),
                            0,
                            (int) Math.round(Math.sin(angle) * siteRingRadius)
                        );
                        for (int x = -7; x <= 7; x += 7) {
                            for (int z = -7; z <= 7; z += 7) {
                                level.getChunkAt(at.offset(x, 0, z));
                            }
                        }
                    }

                    // Wrong witness rejected; ready=false waits
                    h.assertTrue(
                        StoryDirector.offerNativeEncounter(level, ledger, death, wrong, now, true) == StoryDirector.NativeOffer.NOT_ROUTED,
                        "Wrong witness allowed for " + entityId
                    );
                    h.assertTrue(
                        StoryDirector.offerNativeEncounter(level, ledger, death, witness, now, false) == StoryDirector.NativeOffer.WAIT,
                        "Native story did not wait when ready=false for " + entityId
                    );

                    StoryDirector.NativeOffer offer = StoryDirector.NativeOffer.WAIT;
                    for (int i = 0; i < 4 && offer == StoryDirector.NativeOffer.WAIT; i++) {
                        offer = StoryDirector.offerNativeEncounter(level, ledger, death, witness, now, true);
                    }
                    h.assertTrue(
                        offer == StoryDirector.NativeOffer.STARTED,
                        "Actual " + entityId + " death did not open authored village story " + expectedQuestId + ": " + offer
                    );

                    UUID circumstance = ledger.publishedCircumstance(death.entity()).orElseThrow();
                    h.assertTrue(!ledger.reserve(death, 99, now, 2),
                        "Generic aftermath allowed after native story claim for " + entityId);

                    h.runAfterDelay(DELAY_AFTER_MIN_AGE, () -> {
                        try {
                            Class<?> api = Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                            List<?> all = (List<?>) api.getMethod("availableOpportunities", net.minecraft.server.MinecraftServer.class)
                                .invoke(null, level.getServer());
                            boolean found = false;
                            for (Object row : all) {
                                if (circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                                    && expectedQuestId.equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                                    && npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row))) {
                                    found = true;
                                }
                            }
                            h.assertTrue(found,
                                "Native MCA opportunity for exact authored " + expectedQuestId + " not found (entity=" + entityId + ")");
                            System.out.println("[TENSURA_BOSS_PROBE] " + entityId + " -> family #" + expectedFamily
                                + " -> " + expectedQuestId + " verified; generic duplicate refused");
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
