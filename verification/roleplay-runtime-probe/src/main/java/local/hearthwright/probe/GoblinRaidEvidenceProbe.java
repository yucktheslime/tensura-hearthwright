package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Isolated native GameTest probe verifying that GOBLIN_RAID story evidence is
 * recorded only when at least one real native raid actor is added (total() > 0).
 *
 * Uses exact verified signatures from Astra's 640cf01c patch contract:
 * - NativeTensuraGoblinSociety.spawnNativeRaid(ServerLevel, BlockPos) [public]
 * - NativeTensuraGoblinSociety.recordRaidEvidence(ServerLevel, NativeRaidResult) [package-private]
 * - NativeRaidResult(List<Mob>, List<Mob>, List<Mob>, Mob) with .total() and .all()
 * - StorySavedData.get(ServerLevel) and .happened():Map<String,Long> [package-private]
 * - StoryDirector.GOBLIN_RAID
 *
 * Never forces production chunks/spawns or replaces entities. Discards only
 * test-created actors returned by raid.all().
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class GoblinRaidEvidenceProbe {
    private static final String STORY_SAVED_DATA_CLASS =
        "dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StorySavedData";

    @GameTest(template = "floor", timeoutTicks = 120, batch = "goblin_raid_evidence_empty")
    public static void emptyOrNullRaidDoesNotRecordEvidence(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        try {
            Method recordMethod = findRecordRaidEvidenceMethod();
            Class<?> resultType = recordMethod.getParameterTypes()[1];

            Long before = readGoblinRaidTimestamp(level);

            // Case 1: null NativeRaidResult must NOT record GOBLIN_RAID
            boolean recordedNull = (boolean) recordMethod.invoke(null, level, null);
            h.assertTrue(!recordedNull, "recordRaidEvidence(level, null) returned true");
            Long afterNull = readGoblinRaidTimestamp(level);
            h.assertTrue(Objects.equals(before, afterNull),
                "null raid mutated GOBLIN_RAID timestamp: before=" + before + ", after=" + afterNull);

            // Case 2: empty NativeRaidResult (total() == 0) must NOT record GOBLIN_RAID
            Constructor<?> ctor = resultType.getDeclaredConstructor(List.class, List.class, List.class, Mob.class);
            ctor.setAccessible(true);
            Object emptyResult = ctor.newInstance(List.of(), List.of(), List.of(), null);
            int emptyTotal = (int) resultType.getMethod("total").invoke(emptyResult);
            h.assertTrue(emptyTotal == 0, "Empty NativeRaidResult total() was not 0: " + emptyTotal);

            boolean recordedEmpty = (boolean) recordMethod.invoke(null, level, emptyResult);
            h.assertTrue(!recordedEmpty, "recordRaidEvidence(level, empty) returned true");
            Long afterEmpty = readGoblinRaidTimestamp(level);
            h.assertTrue(Objects.equals(before, afterEmpty),
                "empty raid mutated GOBLIN_RAID timestamp: before=" + before + ", after=" + afterEmpty);

            System.out.println("[GOBLIN_RAID_EVIDENCE_PROBE] null & empty raids refused; GOBLIN_RAID timestamp unchanged");
            h.succeed();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Failed to verify empty/null GOBLIN_RAID evidence contract", ex);
        }
    }

    @GameTest(template = "floor", timeoutTicks = 200, batch = "goblin_raid_evidence_live")
    public static void nativeRaidRecordsEvidenceOnlyWhenActorsAdded(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<Mob> spawned = List.of();
        try {
            Method recordMethod = findRecordRaidEvidenceMethod();
            Long before = readGoblinRaidTimestamp(level);
            BlockPos anchor = h.absolutePos(BlockPos.ZERO).above();
            // Keep the 3.5-block native squad offsets within one loaded test chunk.
            BlockPos spawnPos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            h.assertTrue(level.isLoaded(spawnPos), "Native raid fixture chunk is not loaded");

            Object raid = NativeTensuraGoblinSociety.spawnNativeRaid(level, spawnPos);
            h.assertTrue(raid != null, "spawnNativeRaid returned null instead of NativeRaidResult");

            Class<?> resultType = raid.getClass();
            int total = (int) resultType.getMethod("total").invoke(raid);
            @SuppressWarnings("unchecked")
            List<Mob> all = (List<Mob>) resultType.getMethod("all").invoke(raid);
            spawned = all != null ? all : List.of();

            boolean tensuraLoaded = ModList.get().isLoaded("tensura");
            if (!tensuraLoaded) {
                // Minimal / no-mod case: must spawn 0 actors and record NO evidence
                h.assertTrue(total == 0,
                    "Expected 0 native raid actors without tensura loaded, got " + total);
                boolean recorded = (boolean) recordMethod.invoke(null, level, raid);
                h.assertTrue(!recorded, "recordRaidEvidence returned true without tensura loaded");
                Long after = readGoblinRaidTimestamp(level);
                h.assertTrue(Objects.equals(before, after),
                    "Absent-tensura raid mutated GOBLIN_RAID timestamp: before=" + before + ", after=" + after);
                System.out.println("[GOBLIN_RAID_EVIDENCE_PROBE] Minimal/no-tensura case: total=0, no evidence recorded");
                h.succeed();
                return;
            }

            // Real Tensura case: must add live actors with distinct UUIDs and record GOBLIN_RAID once
            h.assertTrue(total > 0, "Expected total() > 0 for live native Tensura raid, got " + total);
            h.assertTrue(!spawned.isEmpty(), "Expected raid.all() non-empty when total() > 0");

            Set<UUID> seenIds = new HashSet<>();
            for (Mob mob : spawned) {
                h.assertTrue(mob != null && mob.isAlive() && !mob.isRemoved(),
                    "Native raid actor is null, dead, or removed before evidence recording: " + mob);
                h.assertTrue(seenIds.add(mob.getUUID()),
                    "Duplicate UUID detected in raid.all(): " + mob.getUUID());
            }

            long beforeGameTime = level.getGameTime();
            boolean recorded = (boolean) recordMethod.invoke(null, level, raid);
            h.assertTrue(recorded, "recordRaidEvidence returned false for live raid with total()=" + total);

            Long after = readGoblinRaidTimestamp(level);
            h.assertTrue(after != null && after > 0L,
                "Expected positive GOBLIN_RAID timestamp after live raid, got " + after);
            h.assertTrue(before == null || after >= before,
                "GOBLIN_RAID timestamp moved backwards: before=" + before + ", after=" + after);
            h.assertTrue(after >= beforeGameTime,
                "GOBLIN_RAID timestamp predates live call: after=" + after + ", gameTime=" + beforeGameTime);

            System.out.println("[GOBLIN_RAID_EVIDENCE_PROBE] Live native raid total=" + total
                + ", uniqueActors=" + seenIds.size() + ", timestamp=" + after);
            h.succeed();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Failed to verify live GOBLIN_RAID evidence contract", ex);
        } finally {
            for (Mob mob : spawned) {
                if (mob != null && !mob.isRemoved()) {
                    mob.discard();
                }
            }
        }
    }

    private static Method findRecordRaidEvidenceMethod() throws ReflectiveOperationException {
        for (Method method : NativeTensuraGoblinSociety.class.getDeclaredMethods()) {
            if ("recordRaidEvidence".equals(method.getName()) && method.getParameterCount() == 2) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException("NativeTensuraGoblinSociety.recordRaidEvidence(ServerLevel, NativeRaidResult)");
    }

    @SuppressWarnings("unchecked")
    private static Long readGoblinRaidTimestamp(ServerLevel level) throws ReflectiveOperationException {
        Class<?> savedDataCls = Class.forName(STORY_SAVED_DATA_CLASS);
        Method getMethod = savedDataCls.getDeclaredMethod("get", ServerLevel.class);
        getMethod.setAccessible(true);
        Object data = getMethod.invoke(null, level);
        Method happenedMethod = savedDataCls.getDeclaredMethod("happened");
        happenedMethod.setAccessible(true);
        Map<String, Long> map = (Map<String, Long>) happenedMethod.invoke(data);
        return map.get(StoryDirector.GOBLIN_RAID);
    }
}
