package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import net.minecraft.world.entity.EntityDimensions;

/** The numbers behind growing up. A baby becomes a young dragon halfway, at the moment both models are the same length. */
public final class DragonGrowth {
    /** Three Minecraft days, an hour of play, the same time the Chaos baby always took. */
    public static final int GROWN = 72000;
    public static final int YOUNG = GROWN / 2;
    /** How often a dragon grows a little, in ticks. */
    public static final int STEP = 100;

    /** A baby model is 5 blocks long and an adult at scale 1 is 28.7, so twice a baby is an adult at 0.35. */
    static final float BABY_END = 2.0f, YOUNG_START = 0.35f;
    static final double BABY_HEALTH = 40, BABY_DAMAGE = 4, YOUNG_HEALTH = 100, YOUNG_DAMAGE = 8;
    /** The smallest adult. At this size and above the hitbox is the full one, so grown dragons don't change. */
    private static final float SMALLEST_ADULT = 1.35f;

    private DragonGrowth() {}

    static float part(int age, int from, int to) { return Math.max(0f, Math.min(1f, (float) (age - from) / (to - from))); }

    static float babyScale(int age) { return 1f + (BABY_END - 1f) * part(age, 0, YOUNG); }
    static double babyHealth(int age) { return BABY_HEALTH + (YOUNG_HEALTH - BABY_HEALTH) * part(age, 0, YOUNG); }
    static double babyDamage(int age) { return BABY_DAMAGE + (YOUNG_DAMAGE - BABY_DAMAGE) * part(age, 0, YOUNG); }

    static float youngScale(int age, float adult) { return YOUNG_START + (adult - YOUNG_START) * part(age, YOUNG, GROWN); }
    static double youngHealth(int age, double adult) { return YOUNG_HEALTH + (adult - YOUNG_HEALTH) * part(age, YOUNG, GROWN); }
    static double youngDamage(int age, double adult) { return YOUNG_DAMAGE + (adult - YOUNG_DAMAGE) * part(age, YOUNG, GROWN); }

    /** The main hitbox of a young dragon. A little roomier than the model so it stays easy to click. */
    public static EntityDimensions size(EntityDimensions full, float visualScale) {
        return visualScale >= SMALLEST_ADULT ? full : full.scale(Math.max(0.3f, visualScale / SMALLEST_ADULT));
    }
}
