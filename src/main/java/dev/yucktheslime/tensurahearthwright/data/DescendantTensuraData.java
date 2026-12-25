package dev.yucktheslime.tensurahearthwright.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * Persistent NeoForge AttachmentType stored on spawned VillagerEntityMCA descendants.
 * Uses defensive optionalFieldOf defaults for every field so old/partial saves never fail reload:
 * - 'seeded': one-time flag so EP/Magicule/skill seeding never re-runs on reload, dimension transfer, or zombie cure.
 * - 'reputationApplied': one-time flag set ONLY after an online parent's village reputation carryover runs.
 * - 'lineageTier': persisted snapshot ("NONE", "TRUE_DEMON_LORD", "TRUE_HERO", or "BOTH") refreshed whenever
 *   an online parent is checked so descendants keep their lineage deterrence aura even while parents are offline.
 * - 'appearance': custom parent-blended AppearanceGenetics (subtype, humanoidForm, skin/hair/eye/accent RGB, hairStyle, heightScale).
 * - 'schemaVersion': v0.2.0 upgrade-safe schema marker, default 1 (CURRENT_SCHEMA_VERSION). Saves written before
 *   v0.2.0 have no 'schema_version' field and decode as 1; migrateIfNeeded(...) upgrades any older stored version
 *   in place without touching any other field, MCA family trees or relationships.
 * - 'comingOfAgePlayed': v0.2.0 one-time flag set when the coming-of-age particle/sound moment played, so it never
 *   repeats on chunk reload or server restart.
 */
public record DescendantTensuraData(
    boolean seeded,
    boolean adopted,
    String motherRaceId,
    String fatherRaceId,
    double seededEp,
    double seededMagicules,
    List<String> inheritedSkillIds,
    boolean reputationApplied,
    String lineageTier,
    AppearanceGenetics appearance,
    int schemaVersion,
    boolean comingOfAgePlayed
) {
    /** Schema written by v0.2.0 and later. */
    public static final int CURRENT_SCHEMA_VERSION = 1;
    /** Lowest schema value ever stored. */
    public static final int LEGACY_SCHEMA_VERSION = 0;

    public static final String LINEAGE_NONE = "NONE";
    public static final String LINEAGE_TRUE_DEMON_LORD = "TRUE_DEMON_LORD";
    public static final String LINEAGE_TRUE_HERO = "TRUE_HERO";
    public static final String LINEAGE_BOTH = "BOTH";

    public static final DescendantTensuraData EMPTY = new DescendantTensuraData(
        false, false, "", "", 0.0, 0.0, List.of(), false, LINEAGE_NONE, AppearanceGenetics.DEFAULT
    );

    private DescendantTensuraData copy(boolean reputation, String tier, AppearanceGenetics app, int schema, boolean comingOfAge) {
        return new DescendantTensuraData(
            seeded, adopted, motherRaceId, fatherRaceId, seededEp, seededMagicules, inheritedSkillIds,
            reputation, tier, app, schema, comingOfAge
        );
    }

    public DescendantTensuraData {
        appearance = (appearance == null) ? AppearanceGenetics.DEFAULT : appearance;
        lineageTier = (lineageTier == null || lineageTier.isBlank()) ? LINEAGE_NONE : lineageTier;
        inheritedSkillIds = (inheritedSkillIds == null) ? List.of() : inheritedSkillIds;
        schemaVersion = Math.max(LEGACY_SCHEMA_VERSION, schemaVersion);
    }

    /** v0.2.0-rc compatible 10-field constructor: new data is written at the current schema version. */
    public DescendantTensuraData(
        boolean seeded,
        boolean adopted,
        String motherRaceId,
        String fatherRaceId,
        double seededEp,
        double seededMagicules,
        List<String> inheritedSkillIds,
        boolean reputationApplied,
        String lineageTier,
        AppearanceGenetics appearance
    ) {
        this(seeded, adopted, motherRaceId, fatherRaceId, seededEp, seededMagicules, inheritedSkillIds,
            reputationApplied, lineageTier, appearance, CURRENT_SCHEMA_VERSION, false);
    }

    public DescendantTensuraData(
        boolean seeded,
        boolean adopted,
        String motherRaceId,
        String fatherRaceId,
        double seededEp,
        double seededMagicules,
        List<String> inheritedSkillIds
    ) {
        this(seeded, adopted, motherRaceId, fatherRaceId, seededEp, seededMagicules, inheritedSkillIds, false, LINEAGE_NONE, AppearanceGenetics.DEFAULT);
    }

    public DescendantTensuraData(
        boolean seeded,
        boolean adopted,
        String motherRaceId,
        String fatherRaceId,
        double seededEp,
        double seededMagicules,
        List<String> inheritedSkillIds,
        boolean reputationApplied
    ) {
        this(seeded, adopted, motherRaceId, fatherRaceId, seededEp, seededMagicules, inheritedSkillIds, reputationApplied, LINEAGE_NONE, AppearanceGenetics.DEFAULT);
    }

    public DescendantTensuraData(
        boolean seeded,
        boolean adopted,
        String motherRaceId,
        String fatherRaceId,
        double seededEp,
        double seededMagicules,
        List<String> inheritedSkillIds,
        boolean reputationApplied,
        String lineageTier
    ) {
        this(seeded, adopted, motherRaceId, fatherRaceId, seededEp, seededMagicules, inheritedSkillIds, reputationApplied, lineageTier, AppearanceGenetics.DEFAULT);
    }

    public DescendantTensuraData withReputationApplied() {
        return copy(true, lineageTier, appearance, schemaVersion, comingOfAgePlayed);
    }

    public DescendantTensuraData withLineageTier(String newLineageTier) {
        String safe = (newLineageTier == null || newLineageTier.isBlank()) ? LINEAGE_NONE : newLineageTier;
        return copy(reputationApplied, safe, appearance, schemaVersion, comingOfAgePlayed);
    }

    public DescendantTensuraData withAppearance(AppearanceGenetics newAppearance) {
        return copy(reputationApplied, lineageTier,
            newAppearance == null ? AppearanceGenetics.DEFAULT : newAppearance, schemaVersion, comingOfAgePlayed);
    }

    public DescendantTensuraData withComingOfAgePlayed(boolean played) {
        return copy(reputationApplied, lineageTier, appearance, schemaVersion, played);
    }

    public DescendantTensuraData withSchemaVersion(int version) {
        return copy(reputationApplied, lineageTier, appearance, version, comingOfAgePlayed);
    }

    /** True when this data carries an older stored schema version than the current one. */
    public boolean needsMigration() {
        return schemaVersion < CURRENT_SCHEMA_VERSION;
    }

    /**
     * Upgrade-safe migration: legacy (pre-v0.2.0) data is stamped with the current schema version and every
     * other field is preserved exactly. Returns this instance unchanged when already current.
     */
    public DescendantTensuraData migrateIfNeeded() {
        return needsMigration() ? withSchemaVersion(CURRENT_SCHEMA_VERSION) : this;
    }

    public static final Codec<DescendantTensuraData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("seeded", false).forGetter(DescendantTensuraData::seeded),
        Codec.BOOL.optionalFieldOf("adopted", false).forGetter(DescendantTensuraData::adopted),
        Codec.STRING.optionalFieldOf("mother_race_id", "").forGetter(DescendantTensuraData::motherRaceId),
        Codec.STRING.optionalFieldOf("father_race_id", "").forGetter(DescendantTensuraData::fatherRaceId),
        Codec.DOUBLE.optionalFieldOf("seeded_ep", 0.0).forGetter(DescendantTensuraData::seededEp),
        Codec.DOUBLE.optionalFieldOf("seeded_magicules", 0.0).forGetter(DescendantTensuraData::seededMagicules),
        Codec.STRING.listOf().optionalFieldOf("inherited_skill_ids", List.of()).forGetter(DescendantTensuraData::inheritedSkillIds),
        Codec.BOOL.optionalFieldOf("reputation_applied", false).forGetter(DescendantTensuraData::reputationApplied),
        Codec.STRING.optionalFieldOf("lineage_tier", LINEAGE_NONE).forGetter(DescendantTensuraData::lineageTier),
        AppearanceGenetics.CODEC.optionalFieldOf("appearance", AppearanceGenetics.DEFAULT).forGetter(DescendantTensuraData::appearance),
        Codec.INT.optionalFieldOf("schema_version", CURRENT_SCHEMA_VERSION).forGetter(DescendantTensuraData::schemaVersion),
        Codec.BOOL.optionalFieldOf("coming_of_age_played", false).forGetter(DescendantTensuraData::comingOfAgePlayed)
    ).apply(instance, DescendantTensuraData::new));
}
