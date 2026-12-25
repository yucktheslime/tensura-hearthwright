package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistent record of a Nemesis stored in Overworld SavedData ({@link NemesisRegistry}).
 * Separates persistent {@code nemesisId} from {@code activeEntityUuid} so returning Nemeses
 * never collide on entity UUID and escaped Nemeses stay tracked as alive/missing rather than dead.
 */
public record NemesisRecord(
    UUID nemesisId,
    Optional<UUID> activeEntityUuid,
    String displayName,
    String raceId,
    NemesisRank rank,
    String allegianceBossName,
    UUID grudgeTargetPlayerId,
    int resentment,
    int reawakeningTier,
    List<CompoundTag> stolenItemTags,
    long escapeTick,
    int returnCount,
    boolean escaped
) {
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public NemesisRecord {
        nemesisId = (nemesisId == null || nemesisId.equals(ZERO_UUID)) ? UUID.randomUUID() : nemesisId;
        activeEntityUuid = activeEntityUuid == null ? Optional.empty() : activeEntityUuid;
        displayName = displayName == null || displayName.isBlank() ? "Nemesis" : displayName;
        raceId = raceId == null ? "" : raceId;
        rank = rank == null ? NemesisRank.NONE : rank;
        allegianceBossName = allegianceBossName == null ? "" : allegianceBossName;
        grudgeTargetPlayerId = grudgeTargetPlayerId == null ? ZERO_UUID : grudgeTargetPlayerId;
        resentment = NemesisData.clampResentment(resentment);
        reawakeningTier = Math.max(0, Math.min(2, reawakeningTier));
        stolenItemTags = stolenItemTags == null ? List.of() : stolenItemTags.stream().map(CompoundTag::copy).toList();
        escapeTick = Math.max(0L, escapeTick);
        returnCount = Math.max(0, returnCount);
    }

    /** Legacy 11-arg convenience constructor (treats originalUuid as persistent nemesisId, escaped=true). */
    public NemesisRecord(
        UUID originalUuid,
        String displayName,
        String raceId,
        NemesisRank rank,
        String allegianceBossName,
        UUID grudgeTargetPlayerId,
        int resentment,
        int reawakeningTier,
        List<CompoundTag> stolenItemTags,
        long escapeTick,
        int returnCount
    ) {
        this(originalUuid, Optional.empty(), displayName, raceId, rank, allegianceBossName,
            grudgeTargetPlayerId, resentment, reawakeningTier, stolenItemTags, escapeTick, returnCount, true);
    }

    /** Legacy alias for {@link #nemesisId()}. */
    public UUID originalUuid() {
        return nemesisId;
    }

    public NemesisRecord withActiveEntity(UUID entityUuid, int newReturnCount) {
        return new NemesisRecord(
            nemesisId,
            Optional.ofNullable(entityUuid),
            displayName,
            raceId,
            rank,
            allegianceBossName,
            grudgeTargetPlayerId,
            resentment,
            reawakeningTier,
            stolenItemTags,
            escapeTick,
            newReturnCount,
            false
        );
    }

    public NemesisRecord withEscapedState(boolean isEscaped) {
        return new NemesisRecord(
            nemesisId,
            isEscaped ? Optional.empty() : activeEntityUuid,
            displayName,
            raceId,
            rank,
            allegianceBossName,
            grudgeTargetPlayerId,
            resentment,
            reawakeningTier,
            stolenItemTags,
            escapeTick,
            returnCount,
            isEscaped
        );
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("nemesis_id", nemesisId.toString());
        tag.putString("original_uuid", nemesisId.toString());
        tag.putString("active_entity_uuid", activeEntityUuid.map(UUID::toString).orElse(""));
        tag.putBoolean("escaped", escaped);
        tag.putString("display_name", displayName);
        tag.putString("race_id", raceId);
        tag.putString("rank", rank.getSerializedName());
        tag.putString("allegiance_boss_name", allegianceBossName);
        tag.putString("grudge_target_player_id", grudgeTargetPlayerId.toString());
        tag.putInt("resentment", resentment);
        tag.putInt("reawakening_tier", reawakeningTier);
        ListTag items = new ListTag();
        for (CompoundTag item : stolenItemTags) {
            items.add(item.copy());
        }
        tag.put("stolen_items", items);
        tag.putLong("escape_tick", escapeTick);
        tag.putInt("return_count", returnCount);
        return tag;
    }

    public static NemesisRecord fromTag(CompoundTag tag) {
        UUID id = NemesisData.parseUuid(tag.getString("nemesis_id"))
            .or(() -> NemesisData.parseUuid(tag.getString("original_uuid")))
            .orElseGet(UUID::randomUUID);
        Optional<UUID> activeUuid = NemesisData.parseUuid(tag.getString("active_entity_uuid"));
        boolean isEscaped = !tag.contains("escaped") || tag.getBoolean("escaped");
        UUID target = NemesisData.parseUuid(tag.getString("grudge_target_player_id")).orElse(ZERO_UUID);
        List<CompoundTag> items = new ArrayList<>();
        if (tag.contains("stolen_items", Tag.TAG_LIST)) {
            ListTag list = tag.getList("stolen_items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                items.add(list.getCompound(i).copy());
            }
        }
        return new NemesisRecord(
            id,
            activeUuid,
            tag.getString("display_name"),
            tag.getString("race_id"),
            NemesisRank.fromString(tag.getString("rank")),
            tag.getString("allegiance_boss_name"),
            target,
            tag.getInt("resentment"),
            tag.getInt("reawakening_tier"),
            items,
            tag.getLong("escape_tick"),
            tag.getInt("return_count"),
            isEscaped
        );
    }
}
