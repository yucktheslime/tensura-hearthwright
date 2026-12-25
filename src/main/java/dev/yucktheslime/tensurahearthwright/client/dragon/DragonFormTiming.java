package dev.yucktheslime.tensurahearthwright.client.dragon;

/** Pure math for the form change: the dragon shrinks away, then the person stands there, or the other way round. */
final class DragonFormTiming {
    static final float TICKS = 40f;
    private static final float SWAP = 0.8f;

    private DragonFormTiming() {}

    /** p: 0 = dragon, 1 = person. */
    static boolean showsHuman(float p) { return p >= SWAP; }

    static float dragonScale(float p) {
        float u = Math.max(0f, Math.min(1f, p / SWAP));
        return 1f - 0.9f * u * u * (3f - 2f * u);
    }

    static float humanScale(float p) {
        float u = Math.max(0f, Math.min(1f, (p - SWAP) / (1f - SWAP)));
        return 0.6f + 0.4f * u * (2f - u);
    }
}
