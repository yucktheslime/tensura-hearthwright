package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.UUID;

/**
 * Module J attachment on VillagerEntityMCA: tracks persistent nemesisId (separated from entity UUID),
 * hidden allegiance, resentment (0..100), visible lead-up warning state, betrayal target, and escape count.
 */
public record NemesisData(
    Optional<UUID> nemesisId,
    Optional<UUID> allegianceBossId,
    String allegianceBossName,
    NemesisRank rank,
    int resentment,
    boolean betrayalWarned,
    Optional<UUID> betrayedPlayerId,
    int escapedCount,
    String grudgeReason
) {
    public static final int MIN_RESENTMENT = 0;
    public static final int MAX_RESENTMENT = 100;

    public static final NemesisData EMPTY = new NemesisData(
        Optional.empty(), Optional.empty(), "", NemesisRank.NONE, 0, false, Optional.empty(), 0, ""
    );

    public static final Codec<NemesisData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("nemesis_id", "").forGetter(d -> d.nemesisId.map(UUID::toString).orElse("")),
        Codec.STRING.optionalFieldOf("allegiance_boss_id", "").forGetter(d -> d.allegianceBossId.map(UUID::toString).orElse("")),
        Codec.STRING.optionalFieldOf("allegiance_boss_name", "").forGetter(NemesisData::allegianceBossName),
        Codec.STRING.optionalFieldOf("rank", "none").forGetter(d -> d.rank.getSerializedName()),
        Codec.INT.optionalFieldOf("resentment", 0).forGetter(NemesisData::resentment),
        Codec.BOOL.optionalFieldOf("betrayal_warned", false).forGetter(NemesisData::betrayalWarned),
        Codec.STRING.optionalFieldOf("betrayed_player_id", "").forGetter(d -> d.betrayedPlayerId.map(UUID::toString).orElse("")),
        Codec.INT.optionalFieldOf("escaped_count", 0).forGetter(NemesisData::escapedCount),
        Codec.STRING.optionalFieldOf("grudge_reason", "").forGetter(NemesisData::grudgeReason)
    ).apply(instance, (nemIdStr, bossIdStr, bossName, rankStr, res, warned, betrayedStr, escaped, reason) ->
        new NemesisData(
            parseUuid(nemIdStr),
            parseUuid(bossIdStr),
            bossName,
            NemesisRank.fromString(rankStr),
            res,
            warned,
            parseUuid(betrayedStr),
            escaped,
            reason
        )
    ));

    public NemesisData {
        nemesisId = nemesisId == null ? Optional.empty() : nemesisId;
        allegianceBossId = allegianceBossId == null ? Optional.empty() : allegianceBossId;
        allegianceBossName = allegianceBossName == null ? "" : allegianceBossName;
        rank = rank == null ? NemesisRank.NONE : rank;
        resentment = clampResentment(resentment);
        betrayedPlayerId = betrayedPlayerId == null ? Optional.empty() : betrayedPlayerId;
        escapedCount = Math.max(0, escapedCount);
        grudgeReason = grudgeReason == null ? "" : grudgeReason;
    }

    /** Legacy 8-arg constructor for backward compatibility. */
    public NemesisData(
        Optional<UUID> allegianceBossId,
        String allegianceBossName,
        NemesisRank rank,
        int resentment,
        boolean betrayalWarned,
        Optional<UUID> betrayedPlayerId,
        int escapedCount,
        String grudgeReason
    ) {
        this(Optional.empty(), allegianceBossId, allegianceBossName, rank, resentment, betrayalWarned, betrayedPlayerId, escapedCount, grudgeReason);
    }

    public static int clampResentment(int value) {
        return Math.max(MIN_RESENTMENT, Math.min(MAX_RESENTMENT, value));
    }

    public static Optional<UUID> parseUuid(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(raw.trim()));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    public boolean isBetrayed() {
        return betrayedPlayerId.isPresent();
    }

    public boolean isBetrayedAgainst(UUID playerId) {
        return playerId != null && betrayedPlayerId.map(playerId::equals).orElse(false);
    }

    public NemesisData withNemesisId(UUID id) {
        return new NemesisData(Optional.ofNullable(id), allegianceBossId, allegianceBossName, rank, resentment, betrayalWarned, betrayedPlayerId, escapedCount, grudgeReason);
    }

    public NemesisData withAllegiance(Optional<UUID> bossId, String bossName, NemesisRank newRank) {
        return new NemesisData(nemesisId, bossId, bossName, newRank, resentment, betrayalWarned, betrayedPlayerId, escapedCount, grudgeReason);
    }

    public NemesisData withResentment(int newResentment) {
        return new NemesisData(nemesisId, allegianceBossId, allegianceBossName, rank, clampResentment(newResentment), betrayalWarned, betrayedPlayerId, escapedCount, grudgeReason);
    }

    public NemesisData withResentmentDelta(int delta) {
        return withResentment(resentment + delta);
    }

    public NemesisData withWarningSent() {
        return new NemesisData(nemesisId, allegianceBossId, allegianceBossName, rank, resentment, true, betrayedPlayerId, escapedCount, grudgeReason);
    }

    public NemesisData withBetrayal(UUID playerId, String reason) {
        Optional<UUID> resolvedId = nemesisId.isPresent() ? nemesisId : Optional.of(UUID.randomUUID());
        return new NemesisData(resolvedId, allegianceBossId, allegianceBossName, rank, Math.max(resentment, 85), true, Optional.ofNullable(playerId), escapedCount, reason == null ? "" : reason);
    }

    public NemesisData withEscaped() {
        Optional<UUID> resolvedId = nemesisId.isPresent() ? nemesisId : Optional.of(UUID.randomUUID());
        return new NemesisData(resolvedId, allegianceBossId, allegianceBossName, rank, resentment, betrayalWarned, betrayedPlayerId, escapedCount + 1, grudgeReason);
    }

    public NemesisData withGrudgeReason(String reason) {
        return new NemesisData(nemesisId, allegianceBossId, allegianceBossName, rank, resentment, betrayalWarned, betrayedPlayerId, escapedCount, reason == null ? "" : reason);
    }
}
