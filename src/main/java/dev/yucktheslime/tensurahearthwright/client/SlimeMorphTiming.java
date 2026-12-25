package dev.yucktheslime.tensurahearthwright.client;

/** Pure math for the slime transformation, with no Minecraft classes. */
public final class SlimeMorphTiming {
    /** Once per window (60 seconds) each slime villager rolls whether to be a slime for that window. */
    public static final int WINDOW_TICKS = 1200;
    public static final int SLIME_PERCENT = 35;
    /** Length of one transformation: into a puddle, up to person height, pop. */
    public static final int MORPH_TICKS = 60;
    /** When it pops into the new shape, and when it splashes down, as parts of the whole change. */
    public static final float POP = 0.74f, SPLASH_FROM_SLIME = 0.27f, SPLASH_FROM_PERSON = 0.36f, SHOOTS_UP = 0.44f;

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
    private static float seg(float u, float a, float b) { return clamp((u - a) / (b - a)); }
    private static float mix(float a, float b, float k) { return a + (b - a) * k; }

    /**
     * One moment of the change. Slime width and height are 1 at rest, and a height of 4 is about as tall as a person. {@code pull} is how far
     * it is drawn out into a column. {@code melt} is how far the person has sunk, 0 standing to 1 flat. {@code gel} is how much of the person,
     * from the feet up, has turned to gel. {@code bodyWidth} and {@code bodyHeight} are the bounce after the pop.
     */
    public record Frame(boolean slime, float width, float height, float pull, boolean body, float melt, float gel, float bodyWidth, float bodyHeight) {}

    /** u: 0 to 1 over the whole change. */
    public static Frame frame(float u, boolean toPerson) {
        u = clamp(u);
        float w, h, pull = 0f, since = (u - POP) * MORPH_TICKS / 20f;
        if (u >= POP) {
            if (toPerson) {
                float k = (float) Math.exp(-since * 7f), c = (float) Math.cos(since * 20f);
                return new Frame(false, 0f, 0f, 0f, true, 0f, 1f - clamp(since / 0.55f), 1f - c * k * 0.14f, 1f + c * k * 0.16f);
            }
            float k = (float) Math.exp(-since * 5.5f) * (1f - smooth(seg(u, 0.93f, 1f))), c = (float) Math.cos(since * 19f);
            return new Frame(true, 1f - c * k * 0.38f, 1f + c * k * 1.1f, 0f, false, 1f, 1f, 1f, 1f);
        }
        if (toPerson) {
            float e = smooth(seg(u, 0f, 0.1f)) * (1f - smooth(seg(u, 0.1f, 0.16f))), d = seg(u, 0.14f, 0.28f);
            w = mix(1f - 0.12f * e, 2.1f, smooth(d));
            h = mix(1f + 0.3f * e, 0.05f, d * d);
        } else {
            float c = smooth(seg(u, 0.26f, 0.4f));
            w = 2.1f * c;
            h = 0.05f * c;
        }
        float up = seg(u, 0.42f, 0.66f);
        if (up > 0f) {
            float o = smooth(up), s = seg(u, 0.66f, POP);
            pull = smooth(seg(u, 0.44f, 0.6f));
            w = mix(2.1f, 0.74f, smooth(up * 1.3f)) * (1f + 0.16f * s * s);
            h = mix(0.05f, 4.05f, o * o * (1.6f - 0.6f * o)) * (1f - 0.05f * s * s);
        }
        boolean body = !toPerson && u < 0.38f;
        return new Frame(w > 0.02f, w, h, pull, body, seg(u, 0.17f, 0.37f), body ? seg(u, 0f, 0.17f) : 1f, 1f, 1f);
    }

    /** Where a point of the sinking person goes. f is its height as a part of the whole, 0 at the feet to 1 at the top. */
    public static float meltHeight(float melt) { return mix(1f, 0.03f, melt * melt * (2f - melt)); }
    public static float meltWidth(float melt, float f) { return mix(1f, 1.9f, smooth(melt * 1.7f - f * 0.9f)); }

    /** Width of the pulled-up slime at height f: a wide foot, a thin waist. */
    public static float pullWidth(float pull, float f) {
        f = clamp(f);
        return 1f - pull * (0.42f * (float) Math.sin(Math.PI * Math.min(1f, f * 1.15f)) - 0.45f * (1f - f) * (1f - f));
    }
}
