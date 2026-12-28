package dev.yucktheslime.tensurahearthwright.modules.evolution;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One real starter sword, on the same MCA actor, at its first valid Skeleton Warrior stage.
 * Existing equipment always wins. Even when already equipped, the opportunity is consumed:
 * unequipping, gifts, saving/loading, and subsequent evolutions cannot produce more gear.
 * Other races, clients and juvenile villagers never enter this path. No armor is supplied.
 */
public final class SkeletonWarriorStarter {
    public static final String RACE = "ascension:skeleton_warrior";
    public static final String DONE = "hearthwright_skeleton_warrior_starter_done";
    private SkeletonWarriorStarter() {}

    /** @return true only when the real starter stack was equipped. */
    public static boolean consider(LivingEntity npc) {
        if (npc == null || npc.level().isClientSide || !npc.isAlive()
                || !McaBridge.isMcaVillagerAdult(npc) || !RACE.equals(NativeNpcEvolution.current(npc))) return false;
        var persistent = npc.getPersistentData();
        if (persistent.getBoolean(DONE)) return false;
        // Consume exactly once on the authoritative same native entity, including actors already
        // carrying gifts/gear. Check both hands to avoid issuing competing starter equipment.
        persistent.putBoolean(DONE, true);
        if (!npc.getMainHandItem().isEmpty() || !npc.getOffhandItem().isEmpty()) return false;
        npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        return npc.getMainHandItem().is(Items.STONE_SWORD);
    }
}
