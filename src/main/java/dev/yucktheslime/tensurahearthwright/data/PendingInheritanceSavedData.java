package dev.yucktheslime.tensurahearthwright.data;

import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Twins/remarriage-safe server SavedData fallback.
 * Primary storage is the 1.21.1 DataComponentType on BabyItem (carrying pendingId),
 * while this table tracks entries by both pendingId UUID AND a per-parent-pair FIFO queue
 * with creation gameTime TTL and an explicit consumed flag so twins/triplets, remarriages,
 * and rapid births never collide or bleed stale data into the next pregnancy.
 */
public final class PendingInheritanceSavedData extends SavedData {
    private static final String DATA_NAME = "tensura_hearthwright_pending_inheritance";
    /** 14 in-game days (~280 real minutes) before unconsumed stale entries expire. */
    public static final long ENTRY_TTL_TICKS = 24000L * 14L;

    private static final class PendingRecord {
        final PendingInheritanceData data;
        final long createdGameTime;
        boolean consumed;

        PendingRecord(PendingInheritanceData data, long createdGameTime, boolean consumed) {
            this.data = data;
            this.createdGameTime = createdGameTime;
            this.consumed = consumed;
        }

        boolean isExpired(long currentGameTime) {
            return currentGameTime >= 0L && createdGameTime >= 0L && (currentGameTime - createdGameTime) > ENTRY_TTL_TICKS;
        }
    }

    private final Map<UUID, PendingRecord> byId = new HashMap<>();
    private final Map<String, Deque<PendingRecord>> byPairQueue = new HashMap<>();

    public PendingInheritanceSavedData() {}

    public static PendingInheritanceSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PendingInheritanceSavedData::new, PendingInheritanceSavedData::load, null),
            DATA_NAME
        );
    }

    public static String pairKey(UUID a, UUID b) {
        if (a == null || b == null) return "";
        String sa = a.toString();
        String sb = b.toString();
        return sa.compareTo(sb) <= 0 ? sa + "|" + sb : sb + "|" + sa;
    }

    public void put(PendingInheritanceData data, long currentGameTime) {
        if (data == null) return;
        prune(currentGameTime);

        PendingInheritanceData withId = (data.pendingId() == null || data.pendingId().equals(PendingInheritanceData.ZERO_UUID))
            ? data.withFreshId()
            : data;

        PendingRecord record = new PendingRecord(withId, currentGameTime, false);
        byId.put(withId.pendingId(), record);

        String key = pairKey(withId.motherUuid(), withId.fatherUuid());
        if (!key.isEmpty()) {
            byPairQueue.computeIfAbsent(key, k -> new ArrayDeque<>()).addLast(record);
        }
        setDirty();
    }

    /**
     * Exact consumption by pendingId (used when BabyItem still carries our DataComponent).
     */
    public Optional<PendingInheritanceData> consumeById(UUID pendingId, long currentGameTime) {
        prune(currentGameTime);
        if (pendingId == null || pendingId.equals(PendingInheritanceData.ZERO_UUID)) {
            return Optional.empty();
        }
        PendingRecord record = byId.remove(pendingId);
        if (record == null || record.consumed || record.isExpired(currentGameTime)) {
            return Optional.empty();
        }
        record.consumed = true;
        removeFromQueue(record);
        setDirty();
        return Optional.of(record.data);
    }

    /**
     * Marks a pendingId consumed without needing its payload (when BabyItem's own DataComponent was used directly).
     */
    public void markConsumed(UUID pendingId, long currentGameTime) {
        consumeById(pendingId, currentGameTime);
    }

    /**
     * FIFO fallback consumption by parent UUID pair when an external mod recreated a BabyItem
     * without preserving custom DataComponents.
     */
    public Optional<PendingInheritanceData> consumeNextForPair(UUID mother, UUID father, long currentGameTime) {
        prune(currentGameTime);
        String key = pairKey(mother, father);
        if (key.isEmpty()) return Optional.empty();

        Deque<PendingRecord> queue = byPairQueue.get(key);
        if (queue == null || queue.isEmpty()) return Optional.empty();

        while (!queue.isEmpty()) {
            PendingRecord head = queue.pollFirst();
            if (head == null) continue;
            byId.remove(head.data.pendingId());
            if (!head.consumed && !head.isExpired(currentGameTime)) {
                head.consumed = true;
                if (queue.isEmpty()) {
                    byPairQueue.remove(key);
                }
                setDirty();
                return Optional.of(head.data);
            }
        }
        byPairQueue.remove(key);
        setDirty();
        return Optional.empty();
    }

    private void removeFromQueue(PendingRecord record) {
        String key = pairKey(record.data.motherUuid(), record.data.fatherUuid());
        if (key.isEmpty()) return;
        Deque<PendingRecord> queue = byPairQueue.get(key);
        if (queue != null) {
            queue.remove(record);
            if (queue.isEmpty()) {
                byPairQueue.remove(key);
            }
        }
    }

    private void prune(long currentGameTime) {
        boolean changed = false;
        Iterator<Map.Entry<UUID, PendingRecord>> idIt = byId.entrySet().iterator();
        while (idIt.hasNext()) {
            PendingRecord rec = idIt.next().getValue();
            if (rec.consumed || rec.isExpired(currentGameTime)) {
                idIt.remove();
                changed = true;
            }
        }
        Iterator<Map.Entry<String, Deque<PendingRecord>>> qIt = byPairQueue.entrySet().iterator();
        while (qIt.hasNext()) {
            Deque<PendingRecord> q = qIt.next().getValue();
            if (q.removeIf(rec -> rec.consumed || rec.isExpired(currentGameTime))) {
                changed = true;
            }
            if (q.isEmpty()) {
                qIt.remove();
                changed = true;
            }
        }
        if (changed) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Deque<PendingRecord> queue : byPairQueue.values()) {
            for (PendingRecord rec : queue) {
                if (rec.consumed) continue;
                DataResult<Tag> encoded = PendingInheritanceData.CODEC.encodeStart(NbtOps.INSTANCE, rec.data);
                encoded.result().ifPresent(encodedTag -> {
                    CompoundTag entryTag = new CompoundTag();
                    entryTag.put("data", encodedTag);
                    entryTag.putLong("created_game_time", rec.createdGameTime);
                    entryTag.putBoolean("consumed", rec.consumed);
                    list.add(entryTag);
                });
            }
        }
        tag.put("records", list);
        return tag;
    }

    public static PendingInheritanceSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        PendingInheritanceSavedData saved = new PendingInheritanceSavedData();

        // New FIFO records format
        if (tag.contains("records", Tag.TAG_LIST)) {
            ListTag list = tag.getList("records", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entryTag = list.getCompound(i);
                boolean consumed = entryTag.getBoolean("consumed");
                if (consumed) continue;
                long created = entryTag.getLong("created_game_time");
                Tag rawData = entryTag.get("data");
                if (rawData != null) {
                    PendingInheritanceData.CODEC.parse(NbtOps.INSTANCE, rawData)
                        .result()
                        .ifPresent(parsed -> {
                            PendingInheritanceData withId = parsed.pendingId().equals(PendingInheritanceData.ZERO_UUID)
                                ? parsed.withFreshId()
                                : parsed;
                            PendingRecord rec = new PendingRecord(withId, created, false);
                            saved.byId.put(withId.pendingId(), rec);
                            String key = pairKey(withId.motherUuid(), withId.fatherUuid());
                            if (!key.isEmpty()) {
                                saved.byPairQueue.computeIfAbsent(key, k -> new ArrayDeque<>()).addLast(rec);
                            }
                        });
                }
            }
            return saved;
        }

        // Legacy Phase 2 map migration ("entries")
        if (tag.contains("entries", Tag.TAG_COMPOUND)) {
            CompoundTag mapTag = tag.getCompound("entries");
            for (String key : mapTag.getAllKeys()) {
                Tag raw = mapTag.get(key);
                if (raw != null) {
                    PendingInheritanceData.CODEC.parse(NbtOps.INSTANCE, raw)
                        .result()
                        .ifPresent(parsed -> {
                            PendingInheritanceData withId = parsed.pendingId().equals(PendingInheritanceData.ZERO_UUID)
                                ? parsed.withFreshId()
                                : parsed;
                            PendingRecord rec = new PendingRecord(withId, 0L, false);
                            saved.byId.put(withId.pendingId(), rec);
                            String pair = pairKey(withId.motherUuid(), withId.fatherUuid());
                            if (!pair.isEmpty()) {
                                saved.byPairQueue.computeIfAbsent(pair, k -> new ArrayDeque<>()).addLast(rec);
                            }
                        });
                }
            }
        }
        return saved;
    }
}
