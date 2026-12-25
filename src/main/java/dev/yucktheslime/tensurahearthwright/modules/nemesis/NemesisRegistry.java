package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Overworld SavedData persisting Nemeses across world reloads and dimension changes,
 * keyed by persistent {@code nemesisId} and tracking {@code activeEntityUuid} separately
 * to prevent duplicate entity spawns.
 */
public final class NemesisRegistry extends SavedData {
    private static final String DATA_NAME = "tensura_hearthwright_nemesis_registry";

    private final Map<UUID, NemesisRecord> records = new LinkedHashMap<>();

    public static NemesisRegistry get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(NemesisRegistry::new, NemesisRegistry::load, null),
            DATA_NAME
        );
    }

    public void addEscaped(NemesisRecord record) {
        if (record == null) return;
        records.put(record.nemesisId(), record.withEscapedState(true));
        setDirty();
    }

    public void markActive(UUID nemesisId, UUID activeEntityUuid, int newReturnCount) {
        if (nemesisId == null) return;
        NemesisRecord existing = records.get(nemesisId);
        if (existing != null) {
            records.put(nemesisId, existing.withActiveEntity(activeEntityUuid, newReturnCount));
            setDirty();
        }
    }

    public Optional<NemesisRecord> get(UUID nemesisId) {
        if (nemesisId == null) return Optional.empty();
        return Optional.ofNullable(records.get(nemesisId));
    }

    public List<NemesisRecord> getEscapedRecords() {
        return records.values().stream().filter(NemesisRecord::escaped).toList();
    }

    public List<NemesisRecord> getAllRecords() {
        return List.copyOf(records.values());
    }

    /** Count of currently escaped/waiting Nemeses. */
    public int count() {
        int c = 0;
        for (NemesisRecord r : records.values()) {
            if (r.escaped()) c++;
        }
        return c;
    }

    /** Total tracked Nemeses (both escaped/missing and currently active in world). */
    public int totalTracked() {
        return records.size();
    }

    public boolean remove(UUID nemesisId) {
        if (records.remove(nemesisId) != null) {
            setDirty();
            return true;
        }
        return false;
    }

    public Optional<NemesisRecord> popReadyReturn(UUID playerId, long gameTime, long cooldownTicks) {
        if (playerId == null) return Optional.empty();
        for (Map.Entry<UUID, NemesisRecord> e : records.entrySet()) {
            NemesisRecord rec = e.getValue();
            if (rec.escaped() && playerId.equals(rec.grudgeTargetPlayerId()) && (gameTime - rec.escapeTick()) >= cooldownTicks) {
                NemesisRecord popped = rec.withEscapedState(false);
                records.put(e.getKey(), popped);
                setDirty();
                return Optional.of(rec);
            }
        }
        return Optional.empty();
    }

    public Optional<NemesisRecord> popNextForPlayer(UUID playerId) {
        if (playerId != null) {
            for (Map.Entry<UUID, NemesisRecord> e : records.entrySet()) {
                NemesisRecord rec = e.getValue();
                if (rec.escaped() && playerId.equals(rec.grudgeTargetPlayerId())) {
                    records.put(e.getKey(), rec.withEscapedState(false));
                    setDirty();
                    return Optional.of(rec);
                }
            }
        }
        for (Map.Entry<UUID, NemesisRecord> e : records.entrySet()) {
            NemesisRecord rec = e.getValue();
            if (rec.escaped()) {
                records.put(e.getKey(), rec.withEscapedState(false));
                setDirty();
                return Optional.of(rec);
            }
        }
        return Optional.empty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (NemesisRecord rec : records.values()) {
            list.add(rec.toTag());
        }
        tag.put("escaped", list);
        return tag;
    }

    public static NemesisRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        NemesisRegistry reg = new NemesisRegistry();
        if (tag.contains("escaped", Tag.TAG_LIST)) {
            ListTag list = tag.getList("escaped", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                NemesisRecord rec = NemesisRecord.fromTag(list.getCompound(i));
                reg.records.put(rec.nemesisId(), rec);
            }
        }
        return reg;
    }
}
