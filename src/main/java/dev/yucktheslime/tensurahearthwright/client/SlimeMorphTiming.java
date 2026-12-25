package dev.yucktheslime.tensurahearthwright.client;

/** Pure math for the slime transformation, with no Minecraft classes. */
public final class SlimeMorphTiming {
    /** Once per window (60 seconds) each slime villager rolls whether to be a slime for that window. */
    public static final int WINDOW_TICKS = 1200;
    public static final int SLIME_PERCENT = 35;
    /** Length of one transformation. */
    public static final int MORPH_TICKS = 24;

    private SlimeMorphTiming() {}

    /** Same answer on every client, because game time and the UUID are shared. */
    public static boolean wantsSlime(long seed, long gameTime) {
        long window = Math.floorDiv(gameTime + Math.floorMod(seed, (long) WINDOW_TICKS), (long) WINDOW_TICKS);
        long h = seed ^ (window * 0x9E3779B97F4A7C15L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return Math.floorMod(h, 100L) < SLIME_PERCENT;
    }

    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float smooth(float v) { v = clamp(v); return v * v * (3f - 2f * v); }

    /** p: 0 = villager, 1 = slime. The villager melts down, and is gone from 0.7 on. */
    public static boolean bodyVisible(float p) { return p < 0.7f; }
    public static float bodyHeight(float p) { return 1f - 0.86f * smooth(p / 0.7f); }
    public static float bodyWidth(float p) { return 1f - 0.18f * smooth(p / 0.7f); }

    /** The slime grows from the feet, overshoots a little, and settles at exactly 1. */
    public static boolean blobVisible(float p) { return p > 0.2f; }
    public static float blobWidth(float p) {
        float q = clamp((p - 0.2f) / 0.8f) - 1f;
        return Math.max(0.01f, 1f + 2.2f * q * q * q + 1.2f * q * q);
    }
    public static float blobHeight(float p) {
        float q = clamp((p - 0.2f) / 0.8f);
        return Math.max(0.01f, blobWidth(p) * (1f + 0.30f * (float) Math.sin(q * Math.PI * 2.0) * (1f - q)));
    }
}
