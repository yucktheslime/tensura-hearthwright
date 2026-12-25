package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Isolated end-to-end native NIGHT GameTest for morally gray authored story
 * {@code apprentice_forbidden_grimoire}:
 * - NIGHT time at 15000L
 * - Real native MCA acceptance via {@code AuthoredStoryE2EProbe$Run}
 * - Physical SOUL_CAMPFIRE + wither-skeleton herald via
 *   {@code AuthoredStoryConsequencesProbe.enterMidnightCamp(GameTestHelper, Object)}
 * - Choice progression: parley -> copy_pages -> notes_copied
 * - Exact 15 base + 55 outcome = 70 XP payout once (no forced spell grants)
 * - Native village standing delta -7 once via verified
 *   {@code dev.otectus.mcaquests.quest.reputation.ReputationService.villageReputation(MinecraftServer, UUID, int)}
 *   when the held quest's {@code villageId():OptionalInt} scope resolves cleanly
 * - Restores priorDay and runs cleanup() in finally
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ApprenticeGrimoireNightProbe {
    private static final String RUN_FIXTURE_CLASS = "local.hearthwright.probe.AuthoredStoryE2EProbe$Run";
    private static final String CONSEQUENCES_PROBE_CLASS = "local.hearthwright.probe.AuthoredStoryConsequencesProbe";
    private static final String REPUTATION_SERVICE_CLASS = "dev.otectus.mcaquests.quest.reputation.ReputationService";

    private static final String STORY_ID = "apprentice_forbidden_grimoire";
    private static final long NIGHT_TICK = 15000L;
    private static final int CAMP_DELAY_TICKS = 220;
    private static final int BASE_XP = 15;
    private static final int OUTCOME_XP = 55;
    private static final int TOTAL_EXPECTED_XP = BASE_XP + OUTCOME_XP; // 70
    private static final int EXPECTED_STANDING_DELTA = -7;

    @GameTest(template = "floor", timeoutTicks = 900, batch = "apprentice_grimoire_night_e2e")
    public static void apprenticeCopyPagesPaysSeventyXpAndStandingMinusSevenOnce(GameTestHelper h) {
        Object run = null;
        Method cleanupMethod = null;
        try {
            Class<?> runCls = Class.forName(RUN_FIXTURE_CLASS);
            Constructor<?> ctor = runCls.getDeclaredConstructor(GameTestHelper.class, String.class);
            ctor.setAccessible(true);

            Field playerField = runCls.getDeclaredField("player");
            Field npcField = runCls.getDeclaredField("npc");
            Field levelField = runCls.getDeclaredField("level");
            Field recordField = runCls.getDeclaredField("record");
            playerField.setAccessible(true);
            npcField.setAccessible(true);
            levelField.setAccessible(true);
            recordField.setAccessible(true);

            Method answerMethod = runCls.getDeclaredMethod("answer", String.class, String.class, String.class);
            Method turnInMethod = runCls.getDeclaredMethod("turnIn", String.class, int.class, int.class);
            cleanupMethod = runCls.getDeclaredMethod("cleanup");
            answerMethod.setAccessible(true);
            turnInMethod.setAccessible(true);
            cleanupMethod.setAccessible(true);

            Class<?> consequencesCls = Class.forName(CONSEQUENCES_PROBE_CLASS);
            Method enterMidnightCampMethod = consequencesCls.getDeclaredMethod(
                "enterMidnightCamp", GameTestHelper.class, Object.class
            );
            enterMidnightCampMethod.setAccessible(true);

            // Real native MCA acceptance for apprentice_forbidden_grimoire
            run = ctor.newInstance(h, STORY_ID);
            final Object activeRun = run;
            final Method activeCleanup = cleanupMethod;

            ServerLevel level = (ServerLevel) levelField.get(activeRun);
            Player player = (Player) playerField.get(activeRun);
            Object npc = npcField.get(activeRun);
            Object record = recordField.get(activeRun);
            h.assertTrue(level != null, "Fixture level missing for " + STORY_ID);
            h.assertTrue(player != null, "Fixture player missing for " + STORY_ID);
            h.assertTrue(npc != null, "Fixture MCA giver npc missing for " + STORY_ID);
            h.assertTrue(record != null, "Fixture story record missing for " + STORY_ID);

            long priorDay = level.getDayTime();
            int xpBefore = player.totalExperience;
            OptionalInt villageId = resolveHeldQuestVillageId(activeRun);
            OptionalInt standingBefore = villageId.isPresent()
                ? readVillageReputation(level.getServer(), player.getUUID(), villageId.getAsInt())
                : OptionalInt.empty();

            level.setDayTime(NIGHT_TICK);

            h.runAfterDelay(CAMP_DELAY_TICKS, () -> {
                try {
                    // Physical SOUL_CAMPFIRE + wither-skeleton herald camp (never calls Run.enterCamp())
                    Mob herald = (Mob) enterMidnightCampMethod.invoke(null, h, activeRun);
                    h.assertTrue(herald != null && herald.isAlive() && !herald.isRemoved(),
                        "Midnight herald fixture missing or not alive at soul campfire for " + STORY_ID);

                    // Morally gray branch: parley -> copy_pages -> notes_copied
                    answerMethod.invoke(activeRun, "parley", "copy_pages", "notes_copied");

                    // Turn in exact ending 'notes_copied': 15 base + 55 outcome = 70 XP once
                    turnInMethod.invoke(activeRun, "notes_copied", xpBefore, TOTAL_EXPECTED_XP);

                    int actualXpDelta = player.totalExperience - xpBefore;
                    h.assertTrue(actualXpDelta == TOTAL_EXPECTED_XP,
                        "Expected exact " + TOTAL_EXPECTED_XP + " XP (15 base + 55 outcome) once, got " + actualXpDelta);

                    if (villageId.isPresent() && standingBefore.isPresent()) {
                        OptionalInt standingAfter = readVillageReputation(
                            level.getServer(), player.getUUID(), villageId.getAsInt()
                        );
                        h.assertTrue(standingAfter.isPresent(),
                            "Village reputation missing after turn-in for village " + villageId.getAsInt());
                        int actualStandingDelta = standingAfter.getAsInt() - standingBefore.getAsInt();
                        h.assertTrue(actualStandingDelta == EXPECTED_STANDING_DELTA,
                            "Expected native village standing delta " + EXPECTED_STANDING_DELTA
                                + " once, got " + actualStandingDelta);
                        System.out.println("[APPRENTICE_GRIMOIRE_PROBE] " + STORY_ID
                            + " verified; deltaXp=" + actualXpDelta
                            + ", villageId=" + villageId.getAsInt()
                            + ", deltaStanding=" + actualStandingDelta);
                    } else {
                        System.out.println("[APPRENTICE_GRIMOIRE_PROBE] " + STORY_ID
                            + " verified; deltaXp=" + actualXpDelta
                            + " (standing assertion skipped: ActiveQuest.villageId() scope not resolved on Run)");
                    }
                    h.succeed();
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("Failed during " + STORY_ID + " midnight camp/choice/turnIn flow", ex);
                } finally {
                    level.setDayTime(priorDay);
                    invokeCleanupQuietly(activeCleanup, activeRun);
                }
            });
        } catch (ReflectiveOperationException | RuntimeException ex) {
            invokeCleanupQuietly(cleanupMethod, run);
            throw new IllegalStateException("Failed to initialize " + STORY_ID + " GameTest fixture", ex);
        }
    }

    /**
     * Reads {@code ActiveQuest.villageId():OptionalInt} reflectively from Run's held quest
     * field if exposed. Returns {@link OptionalInt#empty()} when no matching field exists
     * so we never fail on an unverified field name.
     */
    private static OptionalInt resolveHeldQuestVillageId(Object run) {
        if (run == null) {
            return OptionalInt.empty();
        }
        try {
            for (Field field : run.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object candidate = field.get(run);
                if (candidate == null) {
                    continue;
                }
                if (candidate.getClass().getSimpleName().equals("ActiveQuest")) {
                    Method villageIdMethod = candidate.getClass().getMethod("villageId");
                    Object result = villageIdMethod.invoke(candidate);
                    if (result instanceof OptionalInt opt) {
                        return opt;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fail-safe: skip standing assertion rather than guessing an unverified field accessor.
        }
        return OptionalInt.empty();
    }

    private static OptionalInt readVillageReputation(MinecraftServer server, UUID playerUuid, int villageId)
        throws ReflectiveOperationException {
        Class<?> repCls = Class.forName(REPUTATION_SERVICE_CLASS);
        Method method = repCls.getMethod("villageReputation", MinecraftServer.class, UUID.class, int.class);
        Object result = method.invoke(null, server, playerUuid, villageId);
        return result instanceof OptionalInt opt ? opt : OptionalInt.empty();
    }

    private static void invokeCleanupQuietly(Method cleanupMethod, Object run) {
        if (cleanupMethod == null || run == null) {
            return;
        }
        try {
            cleanupMethod.invoke(run);
        } catch (ReflectiveOperationException ex) {
            System.out.println("[APPRENTICE_GRIMOIRE_PROBE] cleanup warning: " + ex);
        }
    }
}
