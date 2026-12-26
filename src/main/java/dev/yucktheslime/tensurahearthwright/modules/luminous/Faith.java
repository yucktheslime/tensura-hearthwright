package dev.yucktheslime.tensurahearthwright.modules.luminous;

import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKingEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

/** How much a player believes in Luminous, from 0 to 100. Kept with the player, also after death. */
public final class Faith {
    public static final int FOLLOWER = 20, FAITHFUL = 50, CHOSEN = 80, DAY = 24000;
    private static final String TAG = "tensura_hearthwright_luminous";

    private Faith() {}

    private static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData(), kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag t = kept.getCompound(TAG);
        kept.put(TAG, t);
        return t;
    }

    public static int of(Player p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG).getInt("faith"); }

    public static void set(Player p, int faith) { data(p).putInt("faith", Math.max(0, Math.min(100, faith))); }

    private static long today(Player p) { return p.level().getServer().overworld().getDayTime() / DAY + 1; }

    /** Once in a Minecraft day. True when it counted. */
    static boolean once(Player p, String what) {
        CompoundTag t = data(p);
        if (t.getLong(what) == today(p)) return false;
        t.putLong(what, today(p));
        return true;
    }

    static boolean done(Player p, String what) { return data(p).getLong(what) == today(p); }

    /** 0 stranger, 1 follower, 2 faithful, 3 chosen. */
    public static int rank(int faith) { return faith >= CHOSEN ? 3 : faith >= FAITHFUL ? 2 : faith >= FOLLOWER ? 1 : 0; }

    /** What is left of a blow under her protection. The dead and creatures of the dark get less through. Her protection is slight on purpose. */
    static float shielded(float amount, int level, boolean undead) {
        float off = undead ? 0.20f + 0.10f * level : 0.05f + 0.025f * level;
        return amount * (1 - Math.min(0.4f, off));
    }

    /** One day of protection; stronger the more the player believes. */
    static void bless(Player p) { p.addEffect(new MobEffectInstance(GoblinKingEffects.LUMINOUS_BLESSING, DAY, Math.max(0, rank(of(p)) - 1), true, false, true)); }
}
