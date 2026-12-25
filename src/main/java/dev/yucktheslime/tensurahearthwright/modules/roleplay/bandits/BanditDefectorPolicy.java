package dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Pure, dependency-free policy for the isolated Bandits: Notoriety defector-to-native MCA quest lane.
 *
 * <p>Verified from {@code banditsnotoriety-1.0.0-beta.8.jar} (CurseForge file 9219835,
 * SHA-256 {@code c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810},
 * NeoForge &gt;= 21.1.235).
 *
 * <p>Hard invariants:
 * <ul>
 *   <li>Read-only observation only — zero automatic faction changes, zero native defector mutation.</li>
 *   <li>Zero entity replacements, zero forced spawns/chunks, zero duplicate reward authority.</li>
 *   <li>Fail-closed on absent optional mod, missing native API, dead entity, unregistered entity,
 *       active combat, non-defector state, or hostility at/above parley threshold.</li>
 *   <li>Preserves the live entity UUID verbatim.</li>
 * </ul>
 */
public final class BanditDefectorPolicy {

    public static final String BANDITS_NOTORIETY_MOD_ID = "banditsnotoriety";
    public static final String BANDITS_NOTORIETY_VERSION = "1.0.0-beta.8";
    public static final long BANDITS_NOTORIETY_CURSEFORGE_FILE_ID = 9219835L;
    public static final String BANDITS_NOTORIETY_SHA256 =
            "c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810";

    public static final String CIRCUMSTANCE_ID = "tensura_hearthwright:bandit_defector_report";
    public static final String CATEGORY = "safety";
    public static final int DEFAULT_HOSTILITY_THRESHOLD = 50;

    /**
     * Exact verified entity-type IDs from Bandits: Notoriety 1.0.0-beta.8.
     * Callers MUST still verify presence in {@code BuiltInRegistries.ENTITY_TYPE} at runtime.
     */
    public static final Set<String> VERIFIED_ENTITY_IDS = Set.of(
            "banditsnotoriety:bandit",
            "banditsnotoriety:bandit_leader",
            "banditsnotoriety:bandit_destroyer",
            "banditsnotoriety:bandit_elite"
    );

    private BanditDefectorPolicy() {
    }

    public enum DefectorTier {
        NONE,
        DEFECTOR,
        DEFECTOR_LEADER
    }

    public enum Reason {
        MATCHED_DEFECTOR,
        MATCHED_DEFECTOR_LEADER,
        IGNORED_INVALID_INPUT,
        IGNORED_DEAD_OR_DYING,
        IGNORED_UNREGISTERED_ENTITY,
        IGNORED_UNKNOWN_ENTITY_ID,
        IGNORED_MOD_ABSENT,
        IGNORED_NATIVE_API_UNAVAILABLE,
        IGNORED_IN_COMBAT,
        IGNORED_NOT_DEFECTOR,
        IGNORED_HOSTILE_ABOVE_THRESHOLD
    }

    public record Classification(
            boolean eligible,
            DefectorTier tier,
            Reason reason,
            UUID entityUuid,
            String entityTypeId,
            boolean leader,
            boolean preservesEntityIdentity,
            boolean mutatesFaction,
            boolean secondRewardAuthority
    ) {
        public static Classification ignored(Reason reason, UUID entityUuid, String entityTypeId) {
            return new Classification(
                    false,
                    DefectorTier.NONE,
                    reason,
                    entityUuid,
                    normalize(entityTypeId),
                    false,
                    true,
                    false,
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

    public static boolean isVerifiedEntityId(String entityTypeId) {
        return VERIFIED_ENTITY_IDS.contains(normalize(entityTypeId));
    }

    /**
     * Evaluates a single already-loaded Bandits: Notoriety entity using read-only native flags.
     */
    public static Classification classify(
            UUID entityUuid,
            String entityTypeId,
            boolean registeredAtRuntime,
            boolean alive,
            boolean inCombat,
            int effectiveHostility,
            int hostilityThreshold,
            boolean modLoaded,
            boolean apiAvailable,
            boolean isDefector,
            boolean isLeader
    ) {
        String normalizedId = normalize(entityTypeId);
        if (entityUuid == null || normalizedId.isEmpty()) {
            return Classification.ignored(Reason.IGNORED_INVALID_INPUT, entityUuid, normalizedId);
        }
        if (!alive) {
            return Classification.ignored(Reason.IGNORED_DEAD_OR_DYING, entityUuid, normalizedId);
        }
        if (!registeredAtRuntime) {
            return Classification.ignored(Reason.IGNORED_UNREGISTERED_ENTITY, entityUuid, normalizedId);
        }
        if (!isVerifiedEntityId(normalizedId)) {
            return Classification.ignored(Reason.IGNORED_UNKNOWN_ENTITY_ID, entityUuid, normalizedId);
        }
        if (!modLoaded) {
            return Classification.ignored(Reason.IGNORED_MOD_ABSENT, entityUuid, normalizedId);
        }
        if (!apiAvailable) {
            return Classification.ignored(Reason.IGNORED_NATIVE_API_UNAVAILABLE, entityUuid, normalizedId);
        }
        if (inCombat) {
            return Classification.ignored(Reason.IGNORED_IN_COMBAT, entityUuid, normalizedId);
        }
        if (!isDefector) {
            return Classification.ignored(Reason.IGNORED_NOT_DEFECTOR, entityUuid, normalizedId);
        }
        if (effectiveHostility >= hostilityThreshold) {
            return Classification.ignored(Reason.IGNORED_HOSTILE_ABOVE_THRESHOLD, entityUuid, normalizedId);
        }

        boolean leaderFlag = isLeader; // registry type is not evidence of the current native leader flag
        DefectorTier tier = leaderFlag ? DefectorTier.DEFECTOR_LEADER : DefectorTier.DEFECTOR;
        Reason reason = leaderFlag ? Reason.MATCHED_DEFECTOR_LEADER : Reason.MATCHED_DEFECTOR;
        return new Classification(
                true,
                tier,
                reason,
                entityUuid,
                normalizedId,
                leaderFlag,
                true,
                false,
                false
        );
    }
}
