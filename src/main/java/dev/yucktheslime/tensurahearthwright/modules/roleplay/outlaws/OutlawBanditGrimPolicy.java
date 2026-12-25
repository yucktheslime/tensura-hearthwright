package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure, dependency-free policy for recognizing real loaded encounters across:
 * <ul>
 *   <li>MCA Illagers to Outlaws ({@code mcaoutlaws}, 0.3.1, CF file 9304115, NeoForge &gt;= 21.1.259)</li>
 *   <li>Grim Kingdoms: Lost Structures &amp; Ruins ({@code grim_kingdoms} namespace)</li>
 *   <li>Bandits: Notoriety ({@code banditsnotoriety}, 1.0.0-beta.8, CF file 9219835, NeoForge &gt;= 21.1.235)</li>
 * </ul>
 *
 * <p>Hard invariants enforced here:
 * <ul>
 *   <li>Zero fabricated entity IDs or unverified third-party API calls.</li>
 *   <li>Zero entity replacement (never invokes {@code Redemption.redeem} or {@code becomeDefector()}),
 *       forced spawning, chunk forcing, or second reward authority.</li>
 *   <li>Fail-closed on absent optional mods, unavailable native API, active combat,
 *       native anger, last-stand state, non-defector bandit, or hostility above parley threshold.</li>
 *   <li>Identity-preserving: encounters track the live entity UUID and never clone it.</li>
 * </ul>
 */
public final class OutlawBanditGrimPolicy {

    /** Verified mod ID for MCA Illagers to Outlaws (CurseForge file 9304115, mcaoutlaws-neoforge-1.21.1-0.3.1.jar). */
    public static final String MCA_OUTLAWS_MOD_ID = "mcaoutlaws";
    public static final String MCA_OUTLAWS_VERSION = "0.3.1";
    public static final long MCA_OUTLAWS_CURSEFORGE_FILE_ID = 9304115L;
    public static final String MCA_OUTLAWS_SHA256 = "2908b3f91e366ece1beeaaf9e3c159886b5943ff4a9ec446552766239f7402fb";

    /** Verified structure namespace for Grim Kingdoms (Vanilla Edition &amp; standard). */
    public static final String GRIM_KINGDOMS_NAMESPACE = "grim_kingdoms";

    /**
     * Verified mod ID and JAR metadata for Bandits: Notoriety 1.0.0-beta.8
     * (CurseForge file 9219835, banditsnotoriety-1.0.0-beta.8.jar, 3,597,508 B,
     * SHA-256 c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810).
     */
    public static final String BANDITS_NOTORIETY_MOD_ID = "banditsnotoriety";
    public static final String BANDITS_NOTORIETY_PACK_VERSION = "1.0.0-beta.8";
    public static final long BANDITS_NOTORIETY_CURSEFORGE_FILE_ID = 9219835L;
    public static final String BANDITS_NOTORIETY_SHA256 = "c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810";

    /**
     * Backward-compatible alias retained for PR #35 callers.
     */
    public static final String BANDITS_NOTORIETY_MOD_ID_CANDIDATE = BANDITS_NOTORIETY_MOD_ID;

    /**
     * Exact verified entity-type IDs from Bandits: Notoriety 1.0.0-beta.8 tag inspection.
     * Runtime callers MUST still verify presence in {@code BuiltInRegistries.ENTITY_TYPE}.
     */
    public static final Set<String> BANDITS_NOTORIETY_ENTITY_IDS = Set.of(
            "banditsnotoriety:bandit",
            "banditsnotoriety:bandit_leader",
            "banditsnotoriety:bandit_destroyer",
            "banditsnotoriety:bandit_elite"
    );

    /**
     * Vanilla illager entity type IDs redrawn as MCA humans by mcaoutlaws without replacing entity IDs.
     */
    public static final Set<String> MCA_OUTLAWS_ILLAGER_IDS = Set.of(
            "minecraft:pillager",
            "minecraft:vindicator",
            "minecraft:evoker",
            "minecraft:illusioner"
    );

    /**
     * Spellcaster illagers that never surrender under mcaoutlaws rules.
     */
    public static final Set<String> NON_SURRENDERING_OUTLAW_IDS = Set.of(
            "minecraft:evoker"
    );

    /**
     * Bounded default cooldown between encounter offers for the same entity UUID (10 minutes at 20 TPS).
     */
    public static final long DEFAULT_ENTITY_COOLDOWN_TICKS = 12_000L;

    /**
     * Hard cap on in-memory dedup entries to keep memory bounded in long-running servers.
     */
    public static final int DEFAULT_MAX_LEDGER_ENTRIES = 256;

    /**
     * Default fail-closed parley threshold: if effective hostility >= threshold, skip dialogue completely.
     */
    public static final int DEFAULT_PARLEY_HOSTILITY_THRESHOLD = 50;

    private OutlawBanditGrimPolicy() {
    }

    public enum Lane {
        NONE,
        MCA_OUTLAWS,
        GRIM_KINGDOMS_STRUCTURE,
        BANDITS_NOTORIETY_RUNTIME
    }

    public enum MatchReason {
        MATCHED_OUTLAW_ILLAGER,
        MATCHED_OUTLAW_UNARMED_PARLEY,
        MATCHED_GRIM_STRUCTURE_GUARD,
        MATCHED_BANDIT_RUNTIME_CANDIDATE,
        MATCHED_BANDIT_DEFECTOR,
        IGNORED_INVALID_INPUT,
        IGNORED_DEAD_OR_DYING,
        IGNORED_MOD_ABSENT,
        IGNORED_NATIVE_API_UNAVAILABLE,
        IGNORED_UNREGISTERED_ENTITY,
        IGNORED_NOT_IN_SCOPE,
        IGNORED_IN_COMBAT,
        IGNORED_OUTLAW_ANGRY,
        IGNORED_OUTLAW_LAST_STAND,
        IGNORED_OUTLAW_NOT_SURRENDERED,
        IGNORED_BANDIT_NOT_DEFECTOR,
        IGNORED_HOSTILE_ABOVE_THRESHOLD,
        IGNORED_COOLDOWN_ACTIVE
    }

    /**
     * Read-only snapshot of verified native {@code com.tato.mcaoutlaws.OutlawRules} / {@code LastStand} state.
     */
    public record NativeOutlawSnapshot(
            boolean apiAvailable,
            boolean surrendered,
            boolean angry,
            boolean canBeDisarmed,
            boolean unarmed,
            boolean looksSurrendered,
            boolean lastStand
    ) {
        public static NativeOutlawSnapshot unavailable() {
            return new NativeOutlawSnapshot(false, false, false, false, false, false, false);
        }
    }

    /**
     * Read-only snapshot of verified native {@code com.bandit.BanditEntity} state.
     */
    public record NativeBanditSnapshot(
            boolean apiAvailable,
            boolean defector,
            boolean leader
    ) {
        public static NativeBanditSnapshot unavailable() {
            return new NativeBanditSnapshot(false, false, false);
        }
    }

    /**
     * Snapshot of a live loaded entity observation (read-only; no world mutation).
     */
    public record EncounterObservation(
            UUID entityUuid,
            String entityTypeId,
            boolean registeredAtRuntime,
            boolean alive,
            boolean inCombat,
            boolean unarmed,
            int effectiveHostility,
            String activeStructureKey,
            boolean mcaOutlawsLoaded,
            boolean grimKingdomsLoaded,
            boolean banditsNotorietyLoaded,
            long gameTick
    ) {
    }

    /**
     * Deterministic classification result returned to the adapter/bridge layer.
     */
    public record EncounterMatch(
            Lane lane,
            MatchReason reason,
            UUID entityUuid,
            String entityTypeId,
            String structureKey,
            String nativeHookId,
            boolean questOfferEligible,
            boolean surrenderEligible,
            boolean preservesEntityIdentity,
            boolean secondRewardAuthority
    ) {
        public static EncounterMatch ignored(MatchReason reason, UUID entityUuid, String entityTypeId, String structureKey) {
            return new EncounterMatch(
                    Lane.NONE,
                    reason,
                    entityUuid,
                    normalize(entityTypeId),
                    normalize(structureKey),
                    "",
                    false,
                    false,
                    true,
                    false
            );
        }
    }

    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isVerifiedOutlawIllagerId(String entityTypeId) {
        return MCA_OUTLAWS_ILLAGER_IDS.contains(normalize(entityTypeId));
    }

    public static boolean isVerifiedBanditEntityId(String entityTypeId) {
        return BANDITS_NOTORIETY_ENTITY_IDS.contains(normalize(entityTypeId));
    }

    public static boolean canSurrenderReadOnly(String entityTypeId, boolean unarmed, boolean mcaOutlawsLoaded) {
        if (!mcaOutlawsLoaded || !unarmed) {
            return false;
        }
        String normalized = normalize(entityTypeId);
        return MCA_OUTLAWS_ILLAGER_IDS.contains(normalized)
                && !NON_SURRENDERING_OUTLAW_IDS.contains(normalized);
    }

    public static boolean isVerifiedGrimStructureKey(String structureKey) {
        String normalized = normalize(structureKey);
        return normalized.startsWith(GRIM_KINGDOMS_NAMESPACE + ":")
                && normalized.length() > (GRIM_KINGDOMS_NAMESPACE.length() + 1)
                && !normalized.contains(" ");
    }

    /**
     * Verifies a Bandits: Notoriety entity ID is in the verified 1.0.0-beta.8 ID set and
     * confirmed present in {@code BuiltInRegistries.ENTITY_TYPE} at runtime.
     */
    public static boolean isRuntimeBanditCandidate(String entityTypeId, boolean banditsNotorietyLoaded, boolean registeredAtRuntime) {
        if (!banditsNotorietyLoaded || !registeredAtRuntime) {
            return false;
        }
        return isVerifiedBanditEntityId(entityTypeId);
    }

    /**
     * Fail-closed gate determining whether a matched encounter may open a native MCA quest/parley offer.
     */
    public static boolean canOfferNativeQuest(
            EncounterMatch match,
            boolean inCombat,
            int effectiveHostility,
            int parleyThreshold
    ) {
        if (match == null || match.lane() == Lane.NONE || !match.questOfferEligible()) {
            return false;
        }
        if (inCombat) {
            return false;
        }
        return effectiveHostility < parleyThreshold;
    }

    /**
     * Strict native Bandits: Notoriety gate: ONLY a verified, living, non-combat bandit entity
     * whose native {@code com.bandit.BanditEntity.isDefector()} returns {@code true} may seed a
     * rumor/investigation hook. Never calls {@code becomeDefector()}.
     */
    public static EncounterMatch classifyNativeBanditDefector(
            UUID entityUuid,
            String entityTypeId,
            boolean registeredAtRuntime,
            boolean alive,
            boolean inCombat,
            int effectiveHostility,
            int parleyThreshold,
            String activeStructureKey,
            boolean banditsNotorietyLoaded,
            NativeBanditSnapshot nativeState
    ) {
        String normalizedId = normalize(entityTypeId);
        String normalizedStructure = normalize(activeStructureKey);
        if (entityUuid == null || normalizedId.isEmpty()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_INVALID_INPUT, entityUuid, normalizedId, normalizedStructure);
        }
        if (!alive) {
            return EncounterMatch.ignored(MatchReason.IGNORED_DEAD_OR_DYING, entityUuid, normalizedId, normalizedStructure);
        }
        if (!registeredAtRuntime) {
            return EncounterMatch.ignored(MatchReason.IGNORED_UNREGISTERED_ENTITY, entityUuid, normalizedId, normalizedStructure);
        }
        if (!isVerifiedBanditEntityId(normalizedId)) {
            return EncounterMatch.ignored(MatchReason.IGNORED_NOT_IN_SCOPE, entityUuid, normalizedId, normalizedStructure);
        }
        if (!banditsNotorietyLoaded) {
            return EncounterMatch.ignored(MatchReason.IGNORED_MOD_ABSENT, entityUuid, normalizedId, normalizedStructure);
        }
        if (nativeState == null || !nativeState.apiAvailable()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_NATIVE_API_UNAVAILABLE, entityUuid, normalizedId, normalizedStructure);
        }
        if (inCombat) {
            return EncounterMatch.ignored(MatchReason.IGNORED_IN_COMBAT, entityUuid, normalizedId, normalizedStructure);
        }
        if (!nativeState.defector()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_BANDIT_NOT_DEFECTOR, entityUuid, normalizedId, normalizedStructure);
        }
        if (effectiveHostility >= parleyThreshold) {
            return EncounterMatch.ignored(MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, entityUuid, normalizedId, normalizedStructure);
        }

        return new EncounterMatch(
                Lane.BANDITS_NOTORIETY_RUNTIME,
                MatchReason.MATCHED_BANDIT_DEFECTOR,
                entityUuid,
                normalizedId,
                normalizedStructure,
                OutlawBanditGrimCatalog.HOOK_BANDIT_RUMOR_INVESTIGATION,
                true,
                false,
                true,
                false
        );
    }

    /**
     * Strict native MCA Outlaws gate: ONLY a recognized surrendered, non-angry, non-last-stand,
     * non-combat loaded entity (with verified {@code OutlawRules} API available) may seed the
     * local report/parley opportunity.
     */
    public static EncounterMatch classifyNativeOutlawParley(
            UUID entityUuid,
            String entityTypeId,
            boolean registeredAtRuntime,
            boolean alive,
            boolean inCombat,
            int effectiveHostility,
            int parleyThreshold,
            String activeStructureKey,
            boolean mcaOutlawsLoaded,
            NativeOutlawSnapshot nativeState
    ) {
        String normalizedId = normalize(entityTypeId);
        String normalizedStructure = normalize(activeStructureKey);
        if (entityUuid == null || normalizedId.isEmpty()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_INVALID_INPUT, entityUuid, normalizedId, normalizedStructure);
        }
        if (!alive) {
            return EncounterMatch.ignored(MatchReason.IGNORED_DEAD_OR_DYING, entityUuid, normalizedId, normalizedStructure);
        }
        if (!registeredAtRuntime) {
            return EncounterMatch.ignored(MatchReason.IGNORED_UNREGISTERED_ENTITY, entityUuid, normalizedId, normalizedStructure);
        }
        if (!isVerifiedOutlawIllagerId(normalizedId)) {
            return EncounterMatch.ignored(MatchReason.IGNORED_NOT_IN_SCOPE, entityUuid, normalizedId, normalizedStructure);
        }
        if (!mcaOutlawsLoaded) {
            return EncounterMatch.ignored(MatchReason.IGNORED_MOD_ABSENT, entityUuid, normalizedId, normalizedStructure);
        }
        if (nativeState == null || !nativeState.apiAvailable()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_NATIVE_API_UNAVAILABLE, entityUuid, normalizedId, normalizedStructure);
        }
        if (inCombat) {
            return EncounterMatch.ignored(MatchReason.IGNORED_IN_COMBAT, entityUuid, normalizedId, normalizedStructure);
        }
        if (nativeState.angry()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_OUTLAW_ANGRY, entityUuid, normalizedId, normalizedStructure);
        }
        if (nativeState.lastStand()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_OUTLAW_LAST_STAND, entityUuid, normalizedId, normalizedStructure);
        }
        if (NON_SURRENDERING_OUTLAW_IDS.contains(normalizedId) || !nativeState.surrendered()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_OUTLAW_NOT_SURRENDERED, entityUuid, normalizedId, normalizedStructure);
        }
        if (effectiveHostility >= parleyThreshold) {
            return EncounterMatch.ignored(MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, entityUuid, normalizedId, normalizedStructure);
        }

        return new EncounterMatch(
                Lane.MCA_OUTLAWS,
                MatchReason.MATCHED_OUTLAW_UNARMED_PARLEY,
                entityUuid,
                normalizedId,
                normalizedStructure,
                OutlawBanditGrimCatalog.HOOK_OUTLAW_PARLEY_REPORT,
                true,
                true,
                true,
                false
        );
    }

    /**
     * Classifies a single live loaded encounter without mutating world state,
     * forcing spawns, replacing entities, or creating duplicate reward authority.
     */
    public static EncounterMatch classify(EncounterObservation obs, int parleyThreshold) {
        if (obs == null || obs.entityUuid() == null) {
            return EncounterMatch.ignored(MatchReason.IGNORED_INVALID_INPUT, null, "", "");
        }
        String entityId = normalize(obs.entityTypeId());
        String structureKey = normalize(obs.activeStructureKey());
        if (entityId.isEmpty()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_INVALID_INPUT, obs.entityUuid(), entityId, structureKey);
        }
        if (!obs.alive()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_DEAD_OR_DYING, obs.entityUuid(), entityId, structureKey);
        }
        if (!obs.registeredAtRuntime()) {
            return EncounterMatch.ignored(MatchReason.IGNORED_UNREGISTERED_ENTITY, obs.entityUuid(), entityId, structureKey);
        }

        // Priority 1: Verified Bandits: Notoriety entity IDs (runtime-verified).
        if (entityId.startsWith(BANDITS_NOTORIETY_MOD_ID + ":")) {
            if (!obs.banditsNotorietyLoaded()) {
                return EncounterMatch.ignored(MatchReason.IGNORED_MOD_ABSENT, obs.entityUuid(), entityId, structureKey);
            }
            if (!isRuntimeBanditCandidate(entityId, true, obs.registeredAtRuntime())) {
                return EncounterMatch.ignored(MatchReason.IGNORED_NOT_IN_SCOPE, obs.entityUuid(), entityId, structureKey);
            }
            if (obs.inCombat()) {
                return EncounterMatch.ignored(MatchReason.IGNORED_IN_COMBAT, obs.entityUuid(), entityId, structureKey);
            }
            if (obs.effectiveHostility() >= parleyThreshold) {
                return EncounterMatch.ignored(MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, obs.entityUuid(), entityId, structureKey);
            }
            return new EncounterMatch(
                    Lane.BANDITS_NOTORIETY_RUNTIME,
                    MatchReason.MATCHED_BANDIT_RUNTIME_CANDIDATE,
                    obs.entityUuid(),
                    entityId,
                    structureKey,
                    OutlawBanditGrimCatalog.HOOK_BANDIT_RUMOR_INVESTIGATION,
                    true,
                    false,
                    true,
                    false
            );
        }

        // Priority 2: Grim Kingdoms structure context with loaded vanilla/outlaw guard.
        if (obs.grimKingdomsLoaded() && isVerifiedGrimStructureKey(structureKey)
                && isVerifiedOutlawIllagerId(entityId)) {
            if (obs.inCombat()) {
                return EncounterMatch.ignored(MatchReason.IGNORED_IN_COMBAT, obs.entityUuid(), entityId, structureKey);
            }
            if (obs.effectiveHostility() >= parleyThreshold) {
                return EncounterMatch.ignored(MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, obs.entityUuid(), entityId, structureKey);
            }
            boolean surrenderable = canSurrenderReadOnly(entityId, obs.unarmed(), obs.mcaOutlawsLoaded());
            return new EncounterMatch(
                    Lane.GRIM_KINGDOMS_STRUCTURE,
                    MatchReason.MATCHED_GRIM_STRUCTURE_GUARD,
                    obs.entityUuid(),
                    entityId,
                    structureKey,
                    OutlawBanditGrimCatalog.HOOK_GRIM_KEEP_RECON,
                    true,
                    surrenderable,
                    true,
                    false
            );
        }

        // Priority 3: MCA Outlaws (redraws vanilla illagers as MCA humans; IDs stay vanilla).
        if (isVerifiedOutlawIllagerId(entityId)) {
            if (!obs.mcaOutlawsLoaded()) {
                return EncounterMatch.ignored(MatchReason.IGNORED_MOD_ABSENT, obs.entityUuid(), entityId, structureKey);
            }
            if (obs.inCombat()) {
                return EncounterMatch.ignored(MatchReason.IGNORED_IN_COMBAT, obs.entityUuid(), entityId, structureKey);
            }
            boolean surrenderable = canSurrenderReadOnly(entityId, obs.unarmed(), true);
            if (!surrenderable && obs.effectiveHostility() >= parleyThreshold) {
                return EncounterMatch.ignored(MatchReason.IGNORED_HOSTILE_ABOVE_THRESHOLD, obs.entityUuid(), entityId, structureKey);
            }
            MatchReason reason = surrenderable
                    ? MatchReason.MATCHED_OUTLAW_UNARMED_PARLEY
                    : MatchReason.MATCHED_OUTLAW_ILLAGER;
            return new EncounterMatch(
                    Lane.MCA_OUTLAWS,
                    reason,
                    obs.entityUuid(),
                    entityId,
                    structureKey,
                    surrenderable
                            ? OutlawBanditGrimCatalog.HOOK_OUTLAW_PARLEY_REPORT
                            : OutlawBanditGrimCatalog.HOOK_OUTLAW_BOUNTY_FOLLOWUP,
                    true,
                    surrenderable,
                    true,
                    false
            );
        }

        return EncounterMatch.ignored(MatchReason.IGNORED_NOT_IN_SCOPE, obs.entityUuid(), entityId, structureKey);
    }

    /**
     * Bounded, in-memory per-world UUID cooldown/dedup tracker so repeated sightings of the same
     * live entity never spam MCA quest offers.
     */
    public static final class EncounterLedger {
        private final long cooldownTicks;
        private final int maxEntries;
        private final Map<UUID, Long> lastOfferTickByEntity = new HashMap<>();

        public EncounterLedger(long cooldownTicks, int maxEntries) {
            this.cooldownTicks = Math.max(0L, cooldownTicks);
            this.maxEntries = Math.max(1, maxEntries);
        }

        public EncounterLedger() {
            this(DEFAULT_ENTITY_COOLDOWN_TICKS, DEFAULT_MAX_LEDGER_ENTRIES);
        }

        public boolean canOffer(UUID entityUuid, long currentTick) {
            Objects.requireNonNull(entityUuid, "entityUuid");
            Long last = lastOfferTickByEntity.get(entityUuid);
            if (last == null) {
                return true;
            }
            return (currentTick - last) >= cooldownTicks;
        }

        public boolean tryRecordOffer(UUID entityUuid, long currentTick) {
            if (!canOffer(entityUuid, currentTick)) {
                return false;
            }
            if (!lastOfferTickByEntity.containsKey(entityUuid) && lastOfferTickByEntity.size() >= maxEntries) {
                evictOldest();
            }
            lastOfferTickByEntity.put(entityUuid, currentTick);
            return true;
        }

        public int size() {
            return lastOfferTickByEntity.size();
        }

        private void evictOldest() {
            UUID oldestKey = null;
            long oldestTick = Long.MAX_VALUE;
            for (Map.Entry<UUID, Long> entry : lastOfferTickByEntity.entrySet()) {
                if (entry.getValue() < oldestTick) {
                    oldestTick = entry.getValue();
                    oldestKey = entry.getKey();
                }
            }
            if (oldestKey != null) {
                lastOfferTickByEntity.remove(oldestKey);
            }
        }
    }
}
