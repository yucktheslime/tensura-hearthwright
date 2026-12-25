import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimCatalog;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy.EncounterLedger;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy.EncounterMatch;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy.EncounterObservation;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy.Lane;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy.MatchReason;

import java.util.UUID;

/**
 * Standalone pure-Java contract tests for {@link OutlawBanditGrimPolicy} and {@link OutlawBanditGrimCatalog}.
 * Run with Java 21:
 *   javac -d /tmp/outlaw_test \
 *     src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws/OutlawBanditGrimCatalog.java \
 *     src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws/OutlawBanditGrimPolicy.java \
 *     verification/outlaw-adapters/OutlawBanditGrimPolicyTest.java
 *   java -cp /tmp/outlaw_test OutlawBanditGrimPolicyTest
 */
public final class OutlawBanditGrimPolicyTest {

    private static int passed = 0;

    private static void check(boolean cond, String name) {
        if (!cond) {
            throw new AssertionError("FAILED: " + name);
        }
        passed++;
    }

    public static void main(String[] args) {
        UUID id1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID id2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID id3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
        int threshold = OutlawBanditGrimPolicy.DEFAULT_PARLEY_HOSTILITY_THRESHOLD;

        // 1. Fail-closed when mcaoutlaws is absent
        EncounterMatch absentOutlaw = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "minecraft:pillager", true, true, false, true, 10, "", false, false, false, 100L),
                threshold
        );
        check(absentOutlaw.lane() == Lane.NONE && absentOutlaw.reason() == MatchReason.IGNORED_MOD_ABSENT, "absent mcaoutlaws fails closed");

        // 2. Unarmed pillager with mcaoutlaws loaded -> surrender/parley eligible
        EncounterMatch unarmedPillager = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "minecraft:pillager", true, true, false, true, 60, "", true, false, false, 100L),
                threshold
        );
        check(unarmedPillager.lane() == Lane.MCA_OUTLAWS
                && unarmedPillager.reason() == MatchReason.MATCHED_OUTLAW_UNARMED_PARLEY
                && unarmedPillager.surrenderEligible()
                && !unarmedPillager.secondRewardAuthority()
                && unarmedPillager.preservesEntityIdentity(), "unarmed pillager matches parley");

        // 3. Evoker never surrenders even if unarmed
        check(!OutlawBanditGrimPolicy.canSurrenderReadOnly("minecraft:evoker", true, true), "evoker never surrenders");

        // 4. Active combat blocks quest offer
        EncounterMatch inCombat = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "minecraft:vindicator", true, true, true, false, 0, "", true, false, false, 100L),
                threshold
        );
        check(inCombat.lane() == Lane.NONE && inCombat.reason() == MatchReason.IGNORED_IN_COMBAT, "in-combat blocks offer");

        // 5. Armed outlaw above hostility threshold skips dialogue
        EncounterMatch hostileArmed = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "minecraft:pillager", true, true, false, false, 80, "", true, false, false, 100L),
                threshold
        );
        check(hostileArmed.lane() == Lane.NONE && hostileArmed.reason() == MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, "hostile armed skipped");

        // 6. Grim Kingdoms structure guard matches when loaded and structure namespace verified
        EncounterMatch grimGuard = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "minecraft:pillager", true, true, false, false, 10, "grim_kingdoms:blackridge_watch", false, true, false, 100L),
                threshold
        );
        check(grimGuard.lane() == Lane.GRIM_KINGDOMS_STRUCTURE
                && grimGuard.reason() == MatchReason.MATCHED_GRIM_STRUCTURE_GUARD
                && grimGuard.nativeHookId().equals(OutlawBanditGrimCatalog.HOOK_GRIM_KEEP_RECON), "grim kingdoms guard matches");

        // 7. Bandits: Notoriety runtime candidate fails closed if unregistered or mod absent
        EncounterMatch unregBandit = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "banditsnotoriety:runtime_test_probe", false, true, false, false, 0, "", false, false, true, 100L),
                threshold
        );
        check(unregBandit.lane() == Lane.NONE && unregBandit.reason() == MatchReason.IGNORED_UNREGISTERED_ENTITY, "unregistered bandit rejected");

        EncounterMatch regBandit = OutlawBanditGrimPolicy.classify(
                new EncounterObservation(id1, "banditsnotoriety:runtime_test_probe", true, true, false, false, 10, "", false, false, true, 100L),
                threshold
        );
        check(regBandit.lane() == Lane.BANDITS_NOTORIETY_RUNTIME
                && regBandit.reason() == MatchReason.MATCHED_BANDIT_RUNTIME_CANDIDATE, "runtime-registered bandit matches");

        // 8. Bounded cooldown & dedup ledger
        EncounterLedger ledger = new EncounterLedger(1000L, 2);
        check(ledger.tryRecordOffer(id1, 100L), "first offer allowed");
        check(!ledger.tryRecordOffer(id1, 500L), "cooldown blocks repeat");
        check(ledger.tryRecordOffer(id1, 1100L), "offer allowed after cooldown");
        check(ledger.tryRecordOffer(id2, 1200L), "second entity recorded");
        check(ledger.tryRecordOffer(id3, 1300L), "third entity evicts oldest");
        check(ledger.size() == 2, "ledger stays bounded at maxEntries=2");

        // 9. Catalog invariants: zero second reward authority, zero replacements, zero forced spawns/chunks
        for (OutlawBanditGrimCatalog.NativeQuestHook hook : OutlawBanditGrimCatalog.HOOKS) {
            check(!hook.createsSecondRewardAuthority(), "no second reward authority: " + hook.hookId());
            check(!hook.replacesEntity(), "no entity replacement: " + hook.hookId());
            check(!hook.forcesSpawn(), "no forced spawns: " + hook.hookId());
            check(!hook.forcesChunkLoad(), "no forced chunks: " + hook.hookId());
        }

        System.out.println("PASS: " + passed + " OutlawBanditGrimPolicy contract checks");
    }
}
