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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The stories going on in this world, where it has to stay quiet for a while, the truces, and what happened lately. */
final class StorySavedData extends SavedData {
    private record Truce(BlockPos at, long until) {}

    private final List<StoryRecord> live = new ArrayList<>();
    private final Map<String, Long> rest = new HashMap<>(), happened = new HashMap<>();
    private final List<Truce> truces = new ArrayList<>();
    /** Fires and cages still standing where a camp has been cleared while nobody was near. */
    private final Set<BlockPos> embers = new HashSet<>();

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

    boolean resting(int village, String story, long now) { return rest.getOrDefault(village + " " + story, 0L) > now || rest.getOrDefault(village + " *", 0L) > now; }

    void rest(int village, String story, long until, long everyStoryUntil) {
        rest.put(village + " " + story, until);
        rest.merge(village + " *", everyStoryUntil, Math::max);
        setDirty();
    }

    Map<String, Long> happened() { return happened; }
    void happened(String what, long now) { happened.put(what, now); setDirty(); }

    void truce(BlockPos at, long until) { truces.add(new Truce(at.immutable(), until)); setDirty(); }

    boolean truceAt(BlockPos at, long now) {
        if (truces.removeIf(t -> t.until <= now)) setDirty();
        for (Truce t : truces) if (t.at.distToCenterSqr(at.getX(), t.at.getY(), at.getZ()) < 160 * 160) return true;
        return false;
    }

    Set<BlockPos> embers() { return embers; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag stories = new ListTag(), peace = new ListTag(), fires = new ListTag();
        for (StoryRecord r : live) stories.add(r.save());
        for (Truce t : truces) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", t.at.asLong());
            c.putLong("until", t.until);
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
        for (Tag t : tag.getList("truces", Tag.TAG_COMPOUND)) d.truces.add(new Truce(BlockPos.of(((CompoundTag) t).getLong("at")), ((CompoundTag) t).getLong("until")));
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
