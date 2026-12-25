package dev.yucktheslime.tensurahearthwright.modules.chaos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Remembers how many bosses each Ender Dragon Egg placed in this dimension has absorbed. A block can't store that itself. */
final class ChaosPlacedEggs extends SavedData {
    private static final String NAME = "hearthwright_chaos_eggs";
    private final Map<Long, Integer> bosses = new HashMap<>();

    static ChaosPlacedEggs get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ChaosPlacedEggs::new, ChaosPlacedEggs::load), NAME);
    }

    private static ChaosPlacedEggs load(CompoundTag tag, HolderLookup.Provider registries) {
        ChaosPlacedEggs data = new ChaosPlacedEggs();
        long[] at = tag.getLongArray("pos");
        int[] n = tag.getIntArray("bosses");
        for (int i = 0; i < Math.min(at.length, n.length); i++) data.bosses.put(at[i], n[i]);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("pos", bosses.keySet().stream().mapToLong(Long::longValue).toArray());
        tag.putIntArray("bosses", bosses.values().stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    void set(BlockPos pos, int count) {
        if (count <= 0) bosses.remove(pos.asLong()); else bosses.put(pos.asLong(), count);
        setDirty();
    }

    void remove(BlockPos pos) {
        if (bosses.remove(pos.asLong()) != null) setDirty();
    }

    /**
     * Count for an egg at this spot. Dragon eggs teleport and fall, so an egg without a record takes over the nearest record
     * that no longer has an egg.
     */
    int countAt(BlockPos pos, Predicate<BlockPos> eggStillThere) {
        Integer known = bosses.get(pos.asLong());
        return known != null ? known : takeLost(pos, 20, eggStillThere);
    }

    int takeLost(BlockPos pos, int sideways, Predicate<BlockPos> eggStillThere) {
        long best = 0L;
        double bestDistance = Double.MAX_VALUE;
        for (long key : bosses.keySet()) {
            BlockPos old = BlockPos.of(key);
            int dx = Math.abs(old.getX() - pos.getX()), dz = Math.abs(old.getZ() - pos.getZ());
            if (dx > sideways || dz > sideways || eggStillThere.test(old)) continue;
            double d = old.distSqr(pos);
            if (d < bestDistance) { bestDistance = d; best = key; }
        }
        if (bestDistance == Double.MAX_VALUE) return 0;
        setDirty();
        return bosses.remove(best);
    }
}
