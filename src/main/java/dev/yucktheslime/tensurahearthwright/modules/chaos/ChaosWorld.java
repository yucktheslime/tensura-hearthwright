package dev.yucktheslime.tensurahearthwright.modules.chaos;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** How many bosses have fallen in this world, in any dimension. Saved with the overworld. */
final class ChaosWorld extends SavedData {
    private int bosses;

    static ChaosWorld get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ChaosWorld::new, ChaosWorld::load), "hearthwright_chaos_world");
    }

    private static ChaosWorld load(CompoundTag tag, HolderLookup.Provider registries) {
        ChaosWorld data = new ChaosWorld();
        data.bosses = tag.getInt("bosses");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("bosses", bosses);
        return tag;
    }

    int bosses() { return bosses; }

    boolean ready() { return ChaosRitualRules.isReady(bosses); }

    /** Returns the new count. */
    int add() {
        bosses = ChaosRitualRules.addBoss(bosses);
        setDirty();
        return bosses;
    }
}
