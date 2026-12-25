package dev.yucktheslime.tensurahearthwright.verification.bandits;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.BanditDefectorData;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.BanditDefectorPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.BanditDefectorQuestBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits.BanditDefectorTrigger;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.BanditsNotorietyNativeBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Native NeoForge GameTest harness for the isolated Bandits: Notoriety defector quest lane.
 * Covers persisted dedup/expiry/reload, explicit-null release, fail-closed policy checks,
 * optional-mod absence behavior, and entity UUID preservation.
 */
@GameTestHolder(TensuraHearthwrightMod.MOD_ID)
public final class BanditDefectorGameTest {

    private BanditDefectorGameTest() {
    }

    @GameTest(template = "empty")
    public static void ledgerPersistsLeaderClaimAndEnforcesCooldown(GameTestHelper helper) {
        BanditDefectorData data = new BanditDefectorData();
        UUID banditUuid = UUID.fromString("00000000-0000-0000-0000-00000000d101");
        UUID circumstanceUuid = UUID.fromString("00000000-0000-0000-0000-00000000e101");

        helper.assertTrue(data.reserve(banditUuid, 9, 1_000L, true, BanditDefectorData.DEFAULT_WORLD_CAP), "initial reserve succeeds");
        helper.assertFalse(data.reserve(banditUuid, 9, 1_001L, true, BanditDefectorData.DEFAULT_WORLD_CAP), "duplicate UUID rejected");
        helper.assertFalse(data.reserve(UUID.randomUUID(), 9, 2_000L, false, BanditDefectorData.DEFAULT_WORLD_CAP), "village cooldown blocks repeat");

        data.published(banditUuid, circumstanceUuid);
        CompoundTag saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        BanditDefectorData reloaded = BanditDefectorData.load(saved, helper.getLevel().registryAccess());

        helper.assertTrue(reloaded.claimed(banditUuid), "reloaded ledger preserves claim");
        BanditDefectorData.Claim claim = reloaded.claimFor(banditUuid);
        helper.assertTrue(claim != null && claim.leader(), "reloaded claim preserves leader flag");
        helper.assertTrue(claim != null && circumstanceUuid.equals(claim.circumstanceId()), "reloaded claim preserves circumstance UUID");
        helper.assertTrue(claim != null && claim.villageId() == 9, "reloaded claim preserves village id");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rejectedReservationReleasesSlotAndExpiryPrunes(GameTestHelper helper) {
        BanditDefectorData data = new BanditDefectorData();
        UUID first = UUID.fromString("00000000-0000-0000-0000-00000000d102");
        UUID second = UUID.fromString("00000000-0000-0000-0000-00000000d103");

        helper.assertTrue(data.reserve(first, 4, 500L, false, 1), "reserve succeeds");
        data.rejected(first);
        helper.assertFalse(data.claimed(first), "explicit null rejection releases reservation");
        helper.assertTrue(data.reserve(first, 4, 501L, false, 1), "slot reusable after rejection");

        long afterRetention = 501L + BanditDefectorData.CLAIM_RETENTION + 1L;
        helper.assertTrue(data.reserve(second, 4, afterRetention, true, 1), "expired entry pruned before new reserve");
        helper.assertFalse(data.claimed(first), "expired claim removed");
        helper.assertTrue(data.claimed(second), "new claim recorded");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void failClosedOnNonDefectorAndMissingOptionalMod(GameTestHelper helper) {
        UUID banditUuid = UUID.fromString("00000000-0000-0000-0000-00000000d104");

        BanditDefectorPolicy.Classification nonDefector = BanditDefectorPolicy.classify(
                banditUuid, "banditsnotoriety:bandit", true, true, false, 0, 50, true, true, false, false
        );
        helper.assertTrue(nonDefector.reason() == BanditDefectorPolicy.Reason.IGNORED_NOT_DEFECTOR, "non-defector rejected");
        helper.assertFalse(nonDefector.mutatesFaction(), "never mutates faction");

        BanditDefectorPolicy.Classification absent = BanditDefectorPolicy.classify(
                banditUuid, "banditsnotoriety:bandit_leader", true, true, false, 0, 50, false, false, true, true
        );
        helper.assertTrue(absent.reason() == BanditDefectorPolicy.Reason.IGNORED_MOD_ABSENT, "absent mod fails closed");

        // Trigger rejects non-bandit entity & null witness without mutating or replacing entity.
        ServerLevel level = helper.getLevel();
        Pillager nonBandit = helper.spawnWithNoFreeWill(EntityType.PILLAGER, 2, 2, 2);
        UUID originalUuid = nonBandit.getUUID();
        OutlawBanditGrimPolicy.NativeBanditSnapshot snap = BanditsNotorietyNativeBridge.read(nonBandit);
        helper.assertFalse(snap.apiAvailable() && snap.defector(), "non-bandit never reports as bandit defector");
        helper.assertTrue(BanditDefectorTrigger.offerFor(level, BanditDefectorData.get(level), nonBandit, null, level.getGameTime()) == null,
                "null witness fails closed");
        helper.assertTrue(nonBandit.isAlive() && originalUuid.equals(nonBandit.getUUID()), "entity alive and UUID preserved");
        helper.assertTrue(BanditDefectorQuestBridge.CIRCUMSTANCE_ID.equals(BanditDefectorTrigger.QUEST), "quest ID wired");
        helper.succeed();
    }
}
