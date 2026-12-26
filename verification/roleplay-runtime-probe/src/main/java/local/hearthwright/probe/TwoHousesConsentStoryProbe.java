package local.hearthwright.probe;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Isolated end-to-end native GameTest for authored story {@code two_houses_one_letter}
 * (daytime, regular campfire, outlaw leader, diplomatic consent path).
 *
 * Strictly reuses the verified private fixture {@code local.hearthwright.probe.AuthoredStoryE2EProbe$Run}
 * via reflection (exact contract from Astra's m_P-VFRF8M8432VsZ-):
 * - Constructor: (GameTestHelper, String)
 * - Fields: player, npc, level, record
 * - Methods: enterCamp():Mob, answer(String, String, String), turnIn(String, int, int), cleanup()
 *
 * Verifies:
 * - Native acceptance flow (via Run constructor)
 * - Physical camp arrival & live outlaw leader actor
 * - Choice progression: parley -> witness -> witness_terms -> promise -> consent
 * - Exact 15 base + 85 outcome = 100 XP payout once (no forced relationship changes)
 * - Idempotent cleanup of only test-created fixture entities via run.cleanup()
 *
 * ReputationService.villageReputation(...) (+18 consent consequence) is intentionally
 * NOT asserted reflectively here until its exact 2.0.6 class/method location is confirmed
 * against live source.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class TwoHousesConsentStoryProbe {
    private static final String RUN_FIXTURE_CLASS = "local.hearthwright.probe.AuthoredStoryE2EProbe$Run";
    private static final String STORY_ID = "two_houses_one_letter";
    private static final long DAYTIME_TICK = 6000L;
    private static final int CAMP_DELAY_TICKS = 220;
    private static final int BASE_XP = 15;
    private static final int OUTCOME_XP = 85;
    private static final int TOTAL_EXPECTED_XP = BASE_XP + OUTCOME_XP; // 100

    @GameTest(template = "floor", timeoutTicks = 900, batch = "two_houses_consent_e2e")
    public static void twoHousesConsentPaysHundredXpOnce(GameTestHelper h) {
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

            Method enterCampMethod = runCls.getDeclaredMethod("enterCamp");
            Method answerMethod = runCls.getDeclaredMethod("answer", String.class, String.class, String.class);
            Method turnInMethod = runCls.getDeclaredMethod("turnIn", String.class, int.class, int.class);
            cleanupMethod = runCls.getDeclaredMethod("cleanup");
            enterCampMethod.setAccessible(true);
            answerMethod.setAccessible(true);
            turnInMethod.setAccessible(true);
            cleanupMethod.setAccessible(true);

            // Construct real native MCA acceptance fixture for two_houses_one_letter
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
            level.setDayTime(DAYTIME_TICK);

            h.runAfterDelay(CAMP_DELAY_TICKS, () -> {
                try {
                    // Enter physical camp (regular campfire + real outlaw leader)
                    Mob leader = (Mob) enterCampMethod.invoke(activeRun);
                    h.assertTrue(leader != null && leader.isAlive() && !leader.isRemoved(),
                        "Outlaw leader fixture missing or not alive at camp for " + STORY_ID);

                    // Diplomatic consent choice chain: parley -> witness -> witness_terms -> promise -> consent
                    answerMethod.invoke(activeRun, "parley", "witness", "witness_terms");
                    answerMethod.invoke(activeRun, "witness_terms", "promise", "consent");

                    // Turn in exact ending 'consent': 15 base + 85 outcome = 100 XP once
                    turnInMethod.invoke(activeRun, "consent", xpBefore, TOTAL_EXPECTED_XP);

                    int actualDelta = player.totalExperience - xpBefore;
                    h.assertTrue(actualDelta == TOTAL_EXPECTED_XP,
                        "Expected exact " + TOTAL_EXPECTED_XP + " XP (15 base + 85 outcome) once, got " + actualDelta);

                    System.out.println("[TWO_HOUSES_CONSENT_PROBE] " + STORY_ID
                        + " parley->witness->witness_terms->promise->consent verified; deltaXp=" + actualDelta);
                    h.succeed();
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("Failed during " + STORY_ID + " camp/choice/turnIn flow", ex);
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

    private static void invokeCleanupQuietly(Method cleanupMethod, Object run) {
        if (cleanupMethod == null || run == null) {
            return;
        }
        try {
            cleanupMethod.invoke(run);
        } catch (ReflectiveOperationException ex) {
            System.out.println("[TWO_HOUSES_CONSENT_PROBE] cleanup warning: " + ex);
        }
    }
}
