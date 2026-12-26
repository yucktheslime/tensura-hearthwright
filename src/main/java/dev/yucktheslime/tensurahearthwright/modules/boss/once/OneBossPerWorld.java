package dev.yucktheslime.tensurahearthwright.modules.boss.once;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bosses of other mods that may come into the world by themselves only once, dead or alive. The list is the setting onePerWorldBosses.
 * What a player brings in with an egg, a command or a summoning item is never counted and never stopped.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class OneBossPerWorld {
    private static final String HOME = "@spawner";

    private OneBossPerWorld() {}

    /** 0 = not on the list, 1 = once, 2 = once and only from its own spawner. */
    static int rule(List<? extends String> list, String id) {
        if (list.contains(id)) return 1;
        return list.contains(id + HOME) ? 2 : 0;
    }

    static boolean byItself(MobSpawnType type) {
        if (type == null) return false;
        return switch (type) {
            case SPAWN_EGG, COMMAND, DISPENSER, BUCKET, MOB_SUMMONED, CONVERSION, BREEDING -> false;
            default -> true;
        };
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        int rule = rule(SuperPatchConfig.ONE_PER_WORLD_BOSSES.get(), id.toString());
        MobSpawnType how = mob.getSpawnType();
        if (rule == 0 || !byItself(how)) return;
        // Coming back from the save. Only those made together with new land are new although they are loaded.
        if (event.loadedFromDisk() && how != MobSpawnType.CHUNK_GENERATION) {
            Seen.get(level.getServer()).claim(id.toString(), mob.getUUID());
            return;
        }
        boolean home = rule == 1 || how == MobSpawnType.SPAWNER || how == MobSpawnType.TRIAL_SPAWNER;
        if (home && Seen.get(level.getServer()).claim(id.toString(), mob.getUUID())) return;
        event.setCanceled(true);
        if (how == MobSpawnType.SPAWNER) removeSpawner(level, mob.blockPosition(), id.getNamespace());
    }

    /** Its spawner would try again every tick for as long as somebody stands there. */
    private static void removeSpawner(ServerLevel level, BlockPos at, String mod) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -2, -1), at.offset(1, 3, 1))) {
            ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock());
            if (block.getNamespace().equals(mod) && block.getPath().contains("spawner")) level.removeBlock(p.immutable(), false);
        }
    }

    /** Which one of each kind was the first. Saved with the overworld, and kept when it dies. */
    static final class Seen extends SavedData {
        private final Map<String, UUID> first = new HashMap<>();

        static Seen get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Seen::new, Seen::load), "hearthwright_one_boss_per_world");
        }

        /** True for the first one, and for the same one again. */
        boolean claim(String kind, UUID who) {
            UUID before = first.putIfAbsent(kind, who);
            if (before == null) setDirty();
            return before == null || before.equals(who);
        }

        private static Seen load(CompoundTag tag, HolderLookup.Provider registries) {
            Seen s = new Seen();
            for (String k : tag.getAllKeys()) if (tag.hasUUID(k)) s.first.put(k, tag.getUUID(k));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            first.forEach(tag::putUUID);
            return tag;
        }
    }
}
