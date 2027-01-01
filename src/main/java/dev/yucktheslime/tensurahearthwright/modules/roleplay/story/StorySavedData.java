package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.Phase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.function.Predicate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The stories going on in this world, where it has to stay quiet for a while, the truces, and what happened lately. */
final class StorySavedData extends SavedData {
    private static final int TRUCE_RADIUS = 160, EXPIRY_BATCH = 64, EMBER_BATCH = 32;
    private record Cell(int x, int z) {
        static Cell of(BlockPos p) { return new Cell(Math.floorDiv(p.getX(), TRUCE_RADIUS), Math.floorDiv(p.getZ(), TRUCE_RADIUS)); }
    }

    private final List<StoryRecord> live = new ArrayList<>();
    // Insertion order gives maintenance a rotating bounded cursor, including across long-lived saves.
    private final LinkedHashMap<String, Long> rest = new LinkedHashMap<>(), happened = new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos, Long> truces = new LinkedHashMap<>();
    // Exact centers are retained; search adjacent 160-block cells instead of every historical village.
    private final Map<Cell, Set<BlockPos>> truceCells = new HashMap<>();
    /** Fires and cages still standing where a camp has been cleared while nobody was near. */
    private final LinkedHashSet<BlockPos> embers = new LinkedHashSet<>();

    static StorySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(StorySavedData::new, StorySavedData::load, null), "tensura_hearthwright_stories");
    }

    List<StoryRecord> live() { return live; }

    StoryRecord find(UUID id) {
        for (StoryRecord r : live) if (r.id.equals(id)) return r;
        return null;
    }

    /** The story this player has taken. */
    StoryRecord of(UUID player, String story) {
        for (StoryRecord r : live) if (r.phase == Phase.RUNNING && r.story.equals(story) && player.equals(r.player)) return r;
        return null;
    }

    /** The story this villager is asking for help with. */
    StoryRecord offeredBy(Entity villager) {
        for (StoryRecord r : live) if (r.phase == Phase.OFFERED && r.giver.equals(villager.getUUID())) return r;
        return null;
    }

    boolean busy(int village) {
        for (StoryRecord r : live) if (r.village == village) return true;
        return false;
    }

    void add(StoryRecord r) { live.add(r); setDirty(); }
    void remove(StoryRecord r) { live.remove(r); setDirty(); }

    /** For a story a player has called up: not the quiet days after any story, but this one's own rest, and half a day to breathe after the last. */
    boolean restingOnly(int village, String story, long now) { return rest.getOrDefault(village + " " + story, 0L) > now || rest.getOrDefault(village + " +", 0L) > now; }

    boolean resting(int village, String story, long now) { return restingOnly(village, story, now) || rest.getOrDefault(village + " *", 0L) > now; }

    void breathe(int village, long until) { rest.put(village + " +", until); setDirty(); }

    void rest(int village, String story, long until, long everyStoryUntil) {
        rest.put(village + " " + story, until);
        rest.merge(village + " *", everyStoryUntil, Math::max);
        setDirty();
    }

    Map<String, Long> happened() { return happened; }
    void happened(String what, long now) { happened.put(what, now); setDirty(); }

    void truce(BlockPos at, long until) {
        if (putTruce(at.immutable(), until)) setDirty();
    }

    private boolean putTruce(BlockPos at, long until) {
        Long old = truces.get(at);
        if (old != null && old >= until) return false;
        if (old == null) truceCells.computeIfAbsent(Cell.of(at), k -> new HashSet<>()).add(at);
        truces.put(at, until);
        return true;
    }

    private void unindexTruce(BlockPos at) {
        Cell cell = Cell.of(at);
        Set<BlockPos> points = truceCells.get(cell);
        if (points != null && points.remove(at) && points.isEmpty()) truceCells.remove(cell);
    }

    boolean truceAt(BlockPos at, long now) {
        Cell cell = Cell.of(at);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            Set<BlockPos> points = truceCells.get(new Cell(cell.x + x, cell.z + z));
            if (points == null) continue;
            for (BlockPos p : points) {
                // Same strict, three-dimensional distance and expiration test as the old full scan.
                if (truces.getOrDefault(p, 0L) > now
                    && p.distToCenterSqr(at.getX(), at.getY(), at.getZ()) < TRUCE_RADIUS * TRUCE_RADIUS) return true;
            }
        }
        return false;
    }

    /** Only bounded work each maintenance cycle; move still-relevant entries behind the cursor. */
    void pruneExpired(long now) {
        boolean dirty = expireBatch(rest, until -> until <= now, k -> {});
        dirty |= expireBatch(happened, at -> at < now - StoryRules.REMEMBER, k -> {});
        dirty |= expireBatch(truces, until -> until <= now, this::unindexTruce);
        if (dirty) setDirty();
    }

    private static <K> boolean expireBatch(LinkedHashMap<K, Long> map, LongPredicate expired, Consumer<K> removed) {
        int count = Math.min(EXPIRY_BATCH, map.size());
        boolean dirty = false;
        List<Map.Entry<K, Long>> keep = new ArrayList<>(count);
        var cursor = map.entrySet().iterator();
        for (int i = 0; i < count; i++) {
            Map.Entry<K, Long> entry = cursor.next();
            K key = entry.getKey(); long value = entry.getValue();
            cursor.remove();
            if (expired.test(value)) { removed.accept(key); dirty = true; }
            else keep.add(Map.entry(key, value));
        }
        for (Map.Entry<K, Long> entry : keep) map.put(entry.getKey(), entry.getValue());
        return dirty;
    }

    int emberCount() { return embers.size(); }
    void queueEmber(BlockPos at) { if (embers.add(at.immutable())) setDirty(); }
    void cleanedEmber(BlockPos at) { if (embers.remove(at)) setDirty(); }

    /** Check at most 32 positions; unloaded/unavailable sites rotate to the back and are never dropped. */
    int sweepEmbers(Predicate<BlockPos> cleaner) {
        int count = Math.min(EMBER_BATCH, embers.size());
        for (int i = 0; i < count; i++) {
            var cursor = embers.iterator();
            BlockPos at = cursor.next();
            cursor.remove();
            boolean cleaned = false;
            try {
                cleaned = cleaner.test(at);
            } finally {
                if (cleaned) setDirty();
                else embers.add(at);
            }
        }
        return count;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag stories = new ListTag(), peace = new ListTag(), fires = new ListTag();
        for (StoryRecord r : live) stories.add(r.save());
        for (Map.Entry<BlockPos, Long> t : truces.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", t.getKey().asLong());
            c.putLong("until", t.getValue());
            peace.add(c);
        }
        for (BlockPos p : embers) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", p.asLong());
            fires.add(c);
        }
        tag.putInt("schema", 1);
        tag.put("stories", stories);
        tag.put("truces", peace);
        tag.put("embers", fires);
        tag.put("rest", times(rest));
        tag.put("happened", times(happened));
        return tag;
    }

    static StorySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        StorySavedData d = new StorySavedData();
        for (Tag t : tag.getList("stories", Tag.TAG_COMPOUND)) {
            try {
                d.live.add(StoryRecord.load((CompoundTag) t));
            } catch (RuntimeException ex) {
                TensuraHearthwrightMod.LOGGER.warn("[Stories] a saved story is damaged and was left out: {}", ex.toString());
            }
        }
        for (Tag t : tag.getList("truces", Tag.TAG_COMPOUND)) d.putTruce(BlockPos.of(((CompoundTag) t).getLong("at")), ((CompoundTag) t).getLong("until"));
        for (Tag t : tag.getList("embers", Tag.TAG_COMPOUND)) d.embers.add(BlockPos.of(((CompoundTag) t).getLong("at")));
        read(tag.getCompound("rest"), d.rest);
        read(tag.getCompound("happened"), d.happened);
        return d;
    }

    private static CompoundTag times(Map<String, Long> from) {
        CompoundTag t = new CompoundTag();
        from.forEach(t::putLong);
        return t;
    }

    private static void read(CompoundTag t, Map<String, Long> into) { for (String key : t.getAllKeys()) into.put(key, t.getLong(key)); }
}
