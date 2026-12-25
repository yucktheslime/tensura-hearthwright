package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.util.List;

/**
 * Pure Java catalog of verified integration lane metadata and native MCA quest hook descriptors
 * for MCA Illagers to Outlaws, Grim Kingdoms, and Bandits: Notoriety.
 *
 * <p>All hooks delegate authoritative quest progression and payouts to Hearthwright/MCA Quests;
 * none create a second reward authority, replace entities, or force spawns/chunks.
 */
public final class OutlawBanditGrimCatalog {

    public static final String HOOK_OUTLAW_PARLEY_REPORT = "tensura_hearthwright:outlaw_parley_report";
    public static final String HOOK_OUTLAW_BOUNTY_FOLLOWUP = "hearthwright:outlaw_bounty_followup";
    public static final String HOOK_GRIM_KEEP_RECON = "hearthwright:grim_keep_recon";
    public static final String HOOK_BANDIT_RUMOR_INVESTIGATION = "hearthwright:bandit_rumor_investigation";

    private OutlawBanditGrimCatalog() {
    }

    public record LaneDescriptor(
            String laneId,
            String displayName,
            String observedPackVersion,
            String modIdOrNamespace,
            boolean modIdVerified,
            boolean entityIdsVerified,
            boolean structureNamespaceVerified,
            String sourceUrl,
            String verificationGap
    ) {
    }

    public record NativeQuestHook(
            String hookId,
            String laneId,
            String nativeEventKey,
            String authoritativeOwner,
            boolean createsSecondRewardAuthority,
            boolean replacesEntity,
            boolean forcesSpawn,
            boolean forcesChunkLoad
    ) {
    }

    public static final List<LaneDescriptor> LANES = List.of(
            new LaneDescriptor(
                    "mca_outlaws",
                    "MCA Illagers to Outlaws",
                    "0.3.1",
                    OutlawBanditGrimPolicy.MCA_OUTLAWS_MOD_ID,
                    true,
                    true,
                    false,
                    "https://www.curseforge.com/minecraft/mc-mods/mca-illagers-to-outlaws",
                    "Verified from mcaoutlaws-neoforge-1.21.1-0.3.1.jar (CF file 9304115): OutlawRules.isSurrendered/isAngry/canBeDisarmed/isUnarmed/looksSurrendered and LastStand.isLastStand. Redemption.redeem is intentionally excluded."
            ),
            new LaneDescriptor(
                    "grim_kingdoms",
                    "Grim Kingdoms: Lost Structures & Ruins",
                    "pack-installed (2 mods; exact JAR versions unverified)",
                    OutlawBanditGrimPolicy.GRIM_KINGDOMS_NAMESPACE,
                    false,
                    true,
                    true,
                    "https://www.curseforge.com/minecraft/mc-mods/grim-kingdoms-lost-structures-ruins",
                    "Structure namespace grim_kingdoms verified; exact local pack JAR filenames, modIds, and versions remain pending."
            ),
            new LaneDescriptor(
                    "bandits_notoriety",
                    "Bandits: Notoriety",
                    "1.0.0-beta.8",
                    OutlawBanditGrimPolicy.BANDITS_NOTORIETY_MOD_ID,
                    true,
                    true,
                    false,
                    "https://www.curseforge.com/minecraft/mc-mods/bandits-notoriety/files/9219835",
                    "Verified from banditsnotoriety-1.0.0-beta.8.jar (CF file 9219835, SHA-256 c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810): 4 entity IDs and read-only BanditEntity.isDefector()/isLeader(). Native defector mutation is intentionally excluded."
            )
    );

    public static final List<NativeQuestHook> HOOKS = List.of(
            new NativeQuestHook(
                    HOOK_OUTLAW_PARLEY_REPORT,
                    "mca_outlaws",
                    "outlaw_parley_sighting",
                    "mca_quests_via_quests_link",
                    false,
                    false,
                    false,
                    false
            ),
            new NativeQuestHook(
                    HOOK_OUTLAW_BOUNTY_FOLLOWUP,
                    "mca_outlaws",
                    "outlaw_patrol_sighting",
                    "hearthwright_story_or_mca_quests",
                    false,
                    false,
                    false,
                    false
            ),
            new NativeQuestHook(
                    HOOK_GRIM_KEEP_RECON,
                    "grim_kingdoms",
                    "grim_keep_recon_sighting",
                    "hearthwright_story_or_mca_quests",
                    false,
                    false,
                    false,
                    false
            ),
            new NativeQuestHook(
                    HOOK_BANDIT_RUMOR_INVESTIGATION,
                    "bandits_notoriety",
                    "bandit_rumor_sighting",
                    "hearthwright_story_or_mca_quests",
                    false,
                    false,
                    false,
                    false
            )
    );
}
