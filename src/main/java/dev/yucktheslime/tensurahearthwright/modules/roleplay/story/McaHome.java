package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

/** The village an MCA villager lives in, by reflection. */
record McaHome(int id, String name, BlockPos center, Object village) {
    /** Null for somebody without a home village. */
    static McaHome of(Entity villager) {
        try {
            Object residency = villager.getClass().getMethod("getResidency").invoke(villager);
            Optional<?> home = (Optional<?>) residency.getClass().getMethod("getHomeVillage").invoke(residency);
            if (home.isEmpty()) return null;
            Object v = home.get();
            int id = (int) v.getClass().getMethod("getId").invoke(v);
            String name = (String) v.getClass().getMethod("getName").invoke(v);
            return id < 0 ? null : new McaHome(id, name, new BlockPos((Vec3i) v.getClass().getMethod("getCenter").invoke(v)), v);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return null;
        }
    }

    boolean contains(BlockPos pos, int margin) {
        try {
            return (boolean) village.getClass().getMethod("isWithinBorder", BlockPos.class, int.class).invoke(village, pos, margin);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return center.closerThan(pos, 32 + margin);
        }
    }
}
