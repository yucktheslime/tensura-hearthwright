package dev.yucktheslime.tensurahearthwright.verification.outlaws;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.McaOutlawsNativeBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawMcaQuestBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawParleyData;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawParleyTrigger;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Native NeoForge GameTest harness for the MCA Outlaws parley trigger, world-local persistence,
 * fail-closed state gates, and UUID identity preservation.
 *
 * <p>Run by Astra on the NeoForge 21.1.268 runtime alongside MCA 7.7, MCA: Quests 2.0.6,
 * and MCA Illagers to Outlaws 0.3.1.
 */
@GameTestHolder(TensuraHearthwrightMod.MOD_ID)
public final class OutlawParleyGameTest {

    private OutlawParleyGameTest() {
    }

    @GameTest(template = "empty")
    public static void ledgerPersistsClaimsAndEnforcesDedup(GameTestHelper helper) {
        OutlawParleyData data = new OutlawParleyData();
        UUID outlawUuid = UUID.fromString("00000000-0000-0000-0000-00000000a001");
        UUID circumstanceUuid = UUID.fromString("00000000-0000-0000-0000-00000000b001");

        helper.assertTrue(data.reserve(outlawUuid, 7, 1_000L, OutlawParleyData.DEFAULT_WORLD_CAP), "initial reserve succeeds");
        helper.assertFalse(data.reserve(outlawUuid, 7, 1_001L, OutlawParleyData.DEFAULT_WORLD_CAP), "duplicate UUID rejected");
        helper.assertFalse(data.reserve(UUID.randomUUID(), 7, 2_000L, OutlawParleyData.DEFAULT_WORLD_CAP), "village cooldown blocks second offer");

        data.published(outlawUuid, circumstanceUuid);
        CompoundTag saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        OutlawParleyData reloaded = OutlawParleyData.load(saved, helper.getLevel().registryAccess());

        helper.assertTrue(reloaded.claimed(outlawUuid), "reloaded ledger preserves claim");
        OutlawParleyData.Claim claim = reloaded.claimFor(outlawUuid);
        helper.assertTrue(claim != null && circumstanceUuid.equals(claim.circumstanceId()), "reloaded claim preserves circumstance UUID");
        helper.assertTrue(claim != null && claim.villageId() == 7, "reloaded claim preserves village id");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rejectedReservationReleasesSlot(GameTestHelper helper) {
        OutlawParleyData data = new OutlawParleyData();
        UUID outlawUuid = UUID.fromString("00000000-0000-0000-0000-00000000a002");

        helper.assertTrue(data.reserve(outlawUuid, 3, 500L, 1), "reserve succeeds");
        data.rejected(outlawUuid);
        helper.assertFalse(data.claimed(outlawUuid), "explicit null rejection releases reservation");
        helper.assertTrue(data.reserve(outlawUuid, 3, 501L, 1), "slot can be reserved again after explicit rejection");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void failClosedWhenAngryOrUnarmedNonSurrendered(GameTestHelper helper) {
        UUID outlawUuid = UUID.fromString("00000000-0000-0000-0000-00000000a003");

        OutlawBanditGrimPolicy.EncounterMatch angry = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawUuid,
                "minecraft:pillager",
                true,
                true,
                false,
                0,
                OutlawBanditGrimPolicy.DEFAULT_PARLEY_HOSTILITY_THRESHOLD,
                "",
                true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, true, true, true, true, true, false)
        );
        helper.assertTrue(angry.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_OUTLAW_ANGRY, "angry outlaw must be rejected");

        OutlawBanditGrimPolicy.EncounterMatch unarmedNotSurrendered = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlawUuid,
                "minecraft:pillager",
                true,
                true,
                false,
                0,
                OutlawBanditGrimPolicy.DEFAULT_PARLEY_HOSTILITY_THRESHOLD,
                "",
                true,
                new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true, false, false, true, true, false, false)
        );
        helper.assertTrue(
                unarmedNotSurrendered.reason() == OutlawBanditGrimPolicy.MatchReason.IGNORED_OUTLAW_NOT_SURRENDERED,
                "unarmed but non-surrendered outlaw must be rejected"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void outlawEntityIdentityPreservedWithoutReplacement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Pillager pillager = helper.spawnWithNoFreeWill(EntityType.PILLAGER, 2, 2, 2);
        UUID originalUuid = pillager.getUUID();

        // Read-only probe must never replace or remove the entity.
        OutlawBanditGrimPolicy.NativeOutlawSnapshot snapshot = McaOutlawsNativeBridge.read(pillager);
        helper.assertTrue(pillager.isAlive(), "outlaw remains alive after native read");
        helper.assertTrue(originalUuid.equals(pillager.getUUID()), "outlaw UUID preserved");
        helper.assertTrue(!snapshot.apiAvailable() || McaOutlawsNativeBridge.isModLoaded(), "apiAvailable implies mod loaded");

        // Trigger fails closed when no witness player / eligible MCA resident exists.
        OutlawParleyData ledger = OutlawParleyData.get(level);
        UUID opened = OutlawParleyTrigger.offerFor(level, ledger, pillager, null, level.getGameTime());
        helper.assertTrue(opened == null, "null player fails closed without opening circumstance");
        helper.assertTrue(originalUuid.equals(pillager.getUUID()), "outlaw UUID unchanged after trigger check");
        helper.assertTrue(OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID.equals(OutlawParleyTrigger.QUEST), "quest id stays wired");
        helper.succeed();
    }
}
