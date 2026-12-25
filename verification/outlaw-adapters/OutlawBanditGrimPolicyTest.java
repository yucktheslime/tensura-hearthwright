import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimCatalog;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy;
import java.util.UUID;

/**
 * Dependency-free pure Java 21 contract test for {@link OutlawBanditGrimPolicy} and
 * {@link OutlawBanditGrimCatalog}. No NeoForge or Minecraft classpath required.
 */
public final class OutlawBanditGrimPolicyTest {

    private static int passed = 0;

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError("FAILED: " + label);
        }
        passed++;
    }

    public static void main(String[] args) {
        UUID outlawId = UUID.fromString("00000000-0000-0000-0000-000000000011");
        UUID evokerId = UUID.fromString("00000000-0000-0000-0000-000000000022");
        UUID banditId = UUID.fromString("00000000-0000-0000-0000-000000000033");

        // 1. Metadata & verified IDs
        check("mcaoutlaws".equals(OutlawBanditGrimPolicy.MCA_OUTLAWS_MOD_ID), "mcaoutlaws modId");
        check("0.3.1".equals(OutlawBanditGrimPolicy.MCA_OUTLAWS_VERSION), "mcaoutlaws version");
        check(OutlawBanditGrimPolicy.MCA_OUTLAWS_CURSEFORGE_FILE_ID == 9304115L, "mcaoutlaws CF file ID");
        check("banditsnotoriety".equals(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_MOD_ID), "banditsnotoriety modId");
        check(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_CURSEFORGE_FILE_ID == 9219835L, "banditsnotoriety CF file ID");
        check("c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810"
                .equals(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_SHA256), "banditsnotoriety SHA-256");
        check(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_ENTITY_IDS.size() == 4, "4 verified bandit entity IDs");
        check(OutlawBanditGrimPolicy.isVerifiedBanditEntityId("banditsnotoriety:bandit"), "bandit id");
        check(OutlawBanditGrimPolicy.isVerifiedBanditEntityId("banditsnotoriety:bandit_leader"), "bandit_leader id");
        check(OutlawBanditGrimPolicy.isVerifiedBanditEntityId("banditsnotoriety:bandit_destroyer"), "bandit_destroyer id");
        check(OutlawBanditGrimPolicy.isVerifiedBanditEntityId("banditsnotoriety:bandit_elite"), "bandit_elite id");
        check(!OutlawBanditGrimPolicy.isVerifiedBanditEntityId("banditsnotoriety:fake_bandit"), "rejects fake bandit id");

        // 2. Native MCA Outlaws parley gates
        OutlawBanditGrimPolicy.EncounterMatch validSurrender = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawId, "minecraft:pillager", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, true, false, true, true, true, false)
        );
        check(validSurrender.lane() == OutlawBanditGrimPolicy.Lane.MCA_OUTLAWS, "surrendered pillager lane");
        check(validSurrender.reason() == OutlawBanditGrimPolicy.MatchReason.MATCHED_OUTLAW_UNARMED_PARLEY, "surrendered pillager reason");
        check(validSurrender.preservesEntityIdentity(), "preserves identity");
        check(!validSurrender.secondRewardAuthority(), "no second reward authority");

        OutlawBanditGrimPolicy.EncounterMatch angry = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawId, "minecraft:pillager", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, true, true, true, true, true, false)
        );
        check(angry.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_OUTLAW_ANGRY, "angry outlaw ignored");

        OutlawBanditGrimPolicy.EncounterMatch lastStand = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawId, "minecraft:vindicator", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, true, false, true, true, true, true)
        );
        check(lastStand.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_OUTLAW_LAST_STAND, "last stand ignored");

        OutlawBanditGrimPolicy.EncounterMatch evoker = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                evokerId, "minecraft:evoker", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, true, false, false, true, true, false)
        );
        check(evoker.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_OUTLAW_NOT_SURRENDERED, "evoker never surrenders");

        OutlawBanditGrimPolicy.EncounterMatch missingApi = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawId, "minecraft:pillager", true, true, false, 0, 50, "", true,
                OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable()
        );
        check(missingApi.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_NATIVE_API_UNAVAILABLE, "missing API fails closed");

        // 3. Native Bandits: Notoriety defector gates
        OutlawBanditGrimPolicy.EncounterMatch defector = OutlawBanditGrimPolicy.classifyNativeBanditDefector(
                banditId, "banditsnotoriety:bandit_leader", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeBanditSnapshot(true, true, true)
        );
        check(defector.lane() == OutlawBanditGrimPolicy.Lane.BANDITS_NOTORIETY_RUNTIME, "defector bandit lane");
        check(defector.reason() == OutlawBanditGrimPolicy.MatchReason.MATCHED_BANDIT_DEFECTOR, "defector bandit reason");
        check(OutlawBanditGrimCatalog.HOOK_BANDIT_RUMOR_INVESTIGATION.equals(defector.nativeHookId()), "bandit hook id");
        check(!defector.secondRewardAuthority(), "bandit no second reward authority");

        OutlawBanditGrimPolicy.EncounterMatch nonDefector = OutlawBanditGrimPolicy.classifyNativeBanditDefector(
                banditId, "banditsnotoriety:bandit", true, true, false, 0, 50, "", true,
                new OutlawBanditGrimPolicy.NativeBanditSnapshot(true, false, false)
        );
        check(nonDefector.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_BANDIT_NOT_DEFECTOR, "non-defector bandit rejected");

        OutlawBanditGrimPolicy.EncounterMatch banditMissingApi = OutlawBanditGrimPolicy.classifyNativeBanditDefector(
                banditId, "banditsnotoriety:bandit_elite", true, true, false, 0, 50, "", true,
                OutlawBanditGrimPolicy.NativeBanditSnapshot.unavailable()
        );
        check(banditMissingApi.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_NATIVE_API_UNAVAILABLE, "bandit missing API fails closed");

        // 4. Grim Kingdoms structure guard
        OutlawBanditGrimPolicy.EncounterMatch grimGuard = OutlawBanditGrimPolicy.classify(
                new OutlawBanditGrimPolicy.EncounterObservation(
                        outlawId, "minecraft:pillager", true, true, false, false, 10,
                        "grim_kingdoms:ruined_keep", false, true, false, 100L
                ),
                50
        );
        check(grimGuard.lane() == OutlawBanditGrimPolicy.Lane.GRIM_KINGDOMS_STRUCTURE, "grim keep guard lane");

        // 5. Bounded ledger cooldown & cap
        OutlawBanditGrimPolicy.EncounterLedger ledger = new OutlawBanditGrimPolicy.EncounterLedger(100L, 2);
        check(ledger.tryRecordOffer(outlawId, 10L), "first ledger record");
        check(!ledger.tryRecordOffer(outlawId, 50L), "cooldown blocks repeat");
        check(ledger.tryRecordOffer(outlawId, 120L), "cooldown expiry allows retry");
        check(ledger.tryRecordOffer(evokerId, 130L), "second UUID fills ledger");
        check(ledger.tryRecordOffer(banditId, 140L), "third UUID evicts oldest");
        check(ledger.size() == 2, "ledger stays bounded");

        System.out.println("PASS: " + passed + " assertions");
    }
}
