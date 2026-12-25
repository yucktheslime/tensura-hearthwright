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
 *   <li>MCA Illagers to Outlaws ({@code mcaoutlaws}, 0.3.1, NeoForge 1.21.1)</li>
 *   <li>Grim Kingdoms: Lost Structures &amp; Ruins ({@code grim_kingdoms} namespace)</li>
 *   <li>Bandits: Notoriety (observed pack version {@code 1.0.0-beta.8}; runtime-queried only)</li>
 * </ul>
 *
 * <p>Hard invariants enforced here:
 * <ul>
 *   <li>Zero fabricated entity IDs or unverified third-party API calls.</li>
 *   <li>Zero entity replacement, forced spawning, chunk forcing, or second reward authority.</li>
 *   <li>Fail-closed on absent optional mods, active combat, or hostility above parley threshold.</li>
 *   <li>Identity-preserving: encounters track the live entity UUID and never clone it.</li>
 * </ul>
 */
public final class OutlawBanditGrimPolicy {

    /** Verified mod ID for MCA Illagers to Outlaws (CurseForge file mcaoutlaws-neoforge-1.21.1-0.3.1.jar). */
    public static final String MCA_OUTLAWS_MOD_ID = "mcaoutlaws";
    public static final String MCA_OUTLAWS_VERSION = "0.3.1";

    /** Verified structure namespace for Grim Kingdoms (Vanilla Edition &amp; standard). */
    public static final String GRIM_KINGDOMS_NAMESPACE = "grim_kingdoms";

    /**
     * Unverified runtime mod ID candidate for Bandits: Notoriety (derived from jar prefix only).
     * Exact neoforge.mods.toml modId and entity IDs MUST be verified from the pack JAR before hardcoding.
     */
    public static final String BANDITS_NOTORIETY_MOD_ID_CANDIDATE = "banditsnotoriety";
    public static final String BANDITS_NOTORIETY_PACK_VERSION = "1.0.0-beta.8";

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
        IGNORED_INVALID_INPUT,
        IGNORED_DEAD_OR_DYING,
        IGNORED_MOD_ABSENT,
        IGNORED_UNREGISTERED_ENTITY,
        IGNORED_NOT_IN_SCOPE,
        IGNORED_IN_COMBAT,
        IGNORED_HOSTILE_ABOVE_THRESHOLD,
        IGNORED_COOLDOWN_ACTIVE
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
     * Bandits: Notoriety entity IDs are NOT hardcoded because exact 1.0.0-beta.8 registry IDs
     * have not been verified from the pack JAR. Runtime callers MUST pass registeredAtRuntime=true
     * after confirming the key exists in BuiltInRegistries.ENTITY_TYPE.
     */
    public static boolean isRuntimeBanditCandidate(String entityTypeId, boolean banditsNotorietyLoaded, boolean registeredAtRuntime) {
        if (!banditsNotorietyLoaded || !registeredAtRuntime) {
            return false;
        }
        String normalized = normalize(entityTypeId);
        return normalized.startsWith(BANDITS_NOTORIETY_MOD_ID_CANDIDATE + ":")
                && normalized.length() > (BANDITS_NOTORIETY_MOD_ID_CANDIDATE.length() + 1)
                && !normalized.contains(" ");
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

        // Priority 1: Runtime-verified Bandits: Notoriety entity (no hardcoded fake IDs).
        if (entityId.startsWith(BANDITS_NOTORIETY_MOD_ID_CANDIDATE + ":")) {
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
