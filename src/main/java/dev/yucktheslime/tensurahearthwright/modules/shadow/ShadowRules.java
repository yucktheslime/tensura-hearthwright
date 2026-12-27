package dev.yucktheslime.tensurahearthwright.modules.shadow;

/** The numbers of the Shadow Slime. No Minecraft in here, so they can be checked by themselves. */
public final class ShadowRules {
    private ShadowRules() {}

    /** Where black stands among Tensura's slime colors. */
    public static final int BLACK = 1;
    /** This part of the health or less is the edge of death, and this much or less wakes the hidden strength of the slow path. */
    public static final double BRINK = 0.15, LATENT = 0.30;
    /** What the slow path earns, one step for every fight that nearly killed and was won anyway. */
    public static final int BLADE = 1, SUIT = 2, QUIET = 3, ATOMIC = 4, WHOLE = 5;

    /**
     * The big ones. charge: ticks until it is full. radius: how far it reaches, where no setting says otherwise. factor: how hard it hits.
     * cost: part of the magicules one can hold. rest: seconds before the next one.
     */
    public enum Strike {
        /** Folded small, for the slow path's third step. */
        QUIET(30, 6, 0.35, 0.15, 25),
        ATOMIC(60, 14, 1.0, 0.40, 60),
        /** The same light, turned to healing. */
        RECOVERY(60, 14, 0, 0.35, 90),
        /** All-Range, controlled: a box nobody gets out of, and all of the force stays in it. */
        BOX(80, 16, 4.0, 0.60, 150),
        /** All-Range, full release. */
        BIOME(130, 96, 3.0, 0.90, 600);

        public final int charge, rest;
        public final double radius, factor, cost;

        Strike(int charge, double radius, double factor, double cost, int rest) {
            this.charge = charge;
            this.radius = radius;
            this.factor = factor;
            this.cost = cost;
            this.rest = rest;
        }

        /** These start at the one who does it and go all the way around. */
        public boolean around() { return this == BOX || this == BIOME || this == RECOVERY; }
    }

    /** The dark does not always answer. Every time it stays silent it listens a little closer. */
    public static double chance(double first, int silent) { return first <= 0 ? 0 : Math.min(0.95, first + 0.15 * Math.max(0, silent)); }

    public static boolean brink(double left, double most) { return left <= most * BRINK; }

    private static double root(double maxMagicules) { return Double.isFinite(maxMagicules) ? Math.sqrt(Math.max(0, maxMagicules)) : 0; }

    /** 0 while it was let go too early, then from half to the whole strength. */
    public static double charged(Strike strike, int held) {
        int least = strike.charge / 3;
        return held < least ? 0 : 0.5 + 0.5 * Math.min(1, (held - least) / (double) (strike.charge - least));
    }

    /** What one enemy takes. Tensura's own strongest attacks lie between 300 and 1000. */
    public static double damage(Strike strike, double maxMagicules, double charged, boolean wholeSlowPath) {
        return (200 + 4 * root(maxMagicules)) * strike.factor * charged * (wholeSlowPath ? 1.25 : 1);
    }

    /** How much of the effect a player has: all of it at once with Full Release, little by little and in the end more on the slow path. */
    public static double share(boolean full, int growth) { return full ? 1 : new double[] {0.05, 0.15, 0.35, 0.6, 0.9, 1.3}[Math.max(0, Math.min(WHOLE, growth))]; }

    public static double blade(double maxMagicules, boolean wholeSlowPath) { return Math.min(60, (6 + 0.045 * root(maxMagicules)) * (wholeSlowPath ? 1.2 : 1)); }

    public static double armor(double maxMagicules) { return Math.min(24, 8 + 0.02 * root(maxMagicules)); }

    public static double toughness(double maxMagicules) { return Math.min(12, 3 + 0.01 * root(maxMagicules)); }

    /** How far the edge of a blast has come. t: 0 to 1 over its whole way. */
    public static double front(double t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t); }

    /** Ticks before a blast opens, and ticks its edge needs to get to the end. The pictures use the same numbers. */
    public static int wait(Strike strike) { return switch (strike) { case BOX -> 16; case BIOME -> 26; case RECOVERY -> 12; default -> 13; }; }
    public static int spread(Strike strike) { return switch (strike) { case BOX -> 14; case BIOME -> 84; case RECOVERY -> 16; default -> 13; }; }
}
