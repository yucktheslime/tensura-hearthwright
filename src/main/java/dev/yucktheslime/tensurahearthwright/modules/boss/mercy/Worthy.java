package dev.yucktheslime.tensurahearthwright.modules.boss.mercy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Whom the Sword Saint found worthy of his Dragon Sword. Kept through death. The add-on "tensura_blade" asks here through DragonSwordWorthMixin. */
public final class Worthy {
    private static final String KEY = "hearthwright_sword_worthy";

    private Worthy() {}

    static CompoundTag kept(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean is(Player p) { return p != null && p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(KEY); }

    public static void set(Player p, boolean worthy) {
        if (worthy) kept(p).putBoolean(KEY, true);
        else kept(p).remove(KEY);
    }
}
