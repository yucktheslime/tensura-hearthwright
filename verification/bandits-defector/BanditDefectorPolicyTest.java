import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.BanditDefectorPolicy;
import java.util.UUID;

/**
 * Pure Java 21 contract test for {@link BanditDefectorPolicy}.
 * Requires no NeoForge or Minecraft classpath.
 */
public final class BanditDefectorPolicyTest {

    private static int passed = 0;

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError("FAILED: " + label);
        }
        passed++;
    }

    public static void main(String[] args) {
        UUID banditId = UUID.fromString("00000000-0000-0000-0000-00000000d001");

        // 1. Verified metadata & entity IDs
        check("banditsnotoriety".equals(BanditDefectorPolicy.BANDITS_NOTORIETY_MOD_ID), "modId");
        check("1.0.0-beta.8".equals(BanditDefectorPolicy.BANDITS_NOTORIETY_VERSION), "version");
        check(BanditDefectorPolicy.BANDITS_NOTORIETY_CURSEFORGE_FILE_ID == 9219835L, "CF file ID");
        check("c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810"
                .equals(BanditDefectorPolicy.BANDITS_NOTORIETY_SHA256), "SHA-256");
        check(BanditDefectorPolicy.VERIFIED_ENTITY_IDS.size() == 4, "4 verified IDs");
        check(BanditDefectorPolicy.isVerifiedEntityId("banditsnotoriety:bandit"), "bandit");
        check(BanditDefectorPolicy.isVerifiedEntityId("banditsnotoriety:bandit_leader"), "bandit_leader");
        check(BanditDefectorPolicy.isVerifiedEntityId("banditsnotoriety:bandit_destroyer"), "bandit_destroyer");
        check(BanditDefectorPolicy.isVerifiedEntityId("banditsnotoriety:bandit_elite"), "bandit_elite");
        check(!BanditDefectorPolicy.isVerifiedEntityId("banditsnotoriety:invented"), "rejects invented ID");

        // 2. Ordinary defector
        BanditDefectorPolicy.Classification regular = BanditDefectorPolicy.classify(
                banditId, "banditsnotoriety:bandit", true, true, false, 0, 50, true, true, true, false
        );
        check(regular.eligible(), "regular defector eligible");
        check(regular.tier() == BanditDefectorPolicy.DefectorTier.DEFECTOR, "regular tier");
        check(regular.reason() == BanditDefectorPolicy.Reason.MATCHED_DEFECTOR, "regular reason");
        check(!regular.leader(), "regular not leader");
        check(regular.preservesEntityIdentity(), "preserves identity");
        check(!regular.mutatesFaction(), "no faction mutation");
        check(!regular.secondRewardAuthority(), "no duplicate reward");

        // 3. Leader defector only from the actual native leader flag
        BanditDefectorPolicy.Classification leaderByFlag = BanditDefectorPolicy.classify(
                banditId, "banditsnotoriety:bandit_elite", true, true, false, 0, 50, true, true, true, true
        );
        check(leaderByFlag.eligible(), "leader flag eligible");
        check(leaderByFlag.tier() == BanditDefectorPolicy.DefectorTier.DEFECTOR_LEADER, "leader tier by flag");
        check(leaderByFlag.leader(), "leader flag set");

        BanditDefectorPolicy.Classification leaderById = BanditDefectorPolicy.classify(
                banditId, "banditsnotoriety:bandit_leader", true, true, false, 0, 50, true, true, true, false
        );
        check(leaderById.eligible(), "leader id eligible");
        check(leaderById.tier() == BanditDefectorPolicy.DefectorTier.DEFECTOR && !leaderById.leader(), "entity type alone cannot invent current leader flag");

        // 4. Fail-closed rejections
        check(BanditDefectorPolicy.classify(null, "banditsnotoriety:bandit", true, true, false, 0, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_INVALID_INPUT, "null UUID rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, false, false, 0, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_DEAD_OR_DYING, "dead rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", false, true, false, 0, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_UNREGISTERED_ENTITY, "unregistered rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:fake", true, true, false, 0, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_UNKNOWN_ENTITY_ID, "unknown ID rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, true, false, 0, 50, false, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_MOD_ABSENT, "absent mod rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, true, false, 0, 50, true, false, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_NATIVE_API_UNAVAILABLE, "missing API rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, true, true, 0, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_IN_COMBAT, "in-combat rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, true, false, 0, 50, true, true, false, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_NOT_DEFECTOR, "non-defector rejected");
        check(BanditDefectorPolicy.classify(banditId, "banditsnotoriety:bandit", true, true, false, 50, 50, true, true, true, false)
                .reason() == BanditDefectorPolicy.Reason.IGNORED_HOSTILE_ABOVE_THRESHOLD, "hostility threshold rejected");

        System.out.println("PASS: " + passed + " assertions");
    }
}
