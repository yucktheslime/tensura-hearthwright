package dev.yucktheslime.tensurahearthwright.modules.shadow;

/** The numbers of the Shadow Slime. No Minecraft in here, so they can be checked by themselves. */
public final class ShadowRules {
    private ShadowRules() {}

    /** Where black stands among Tensura's slime colors. */
    public static final int BLACK = 1;
    /** This part of the health or less is the edge of death, and this much or less wakes the hidden strength of the quiet path. */
    public static final double BRINK = 0.15, LATENT = 0.30;
    /** What the quiet path earns, one step for every fight that nearly killed and was won anyway. */
    public static final int BLADE = 1, SUIT = 2, QUIET = 3, ATOMIC = 4, WHOLE = 5;

    /** charge: ticks until it is full. cost: part of the magicules one can hold. rest: seconds before the next one. */
    public enum Strike {
        QUIET(30, 5, 0.5, 0.15, 25), ATOMIC(60, 9, 1.0, 0.40, 60), ALL_RANGE(100, 24, 1.5, 0.70, 180), UNSEALED(140, 24, 1.8, 0.90, 600);

        public final int charge, rest;
        public final double radius, factor, cost;

        Strike(int charge, double radius, double factor, double cost, int rest) {
            this.charge = charge;
            this.radius = radius;
            this.factor = factor;
            this.cost = cost;
            this.rest = rest;
        }

        /** Both of these start at the one who does it and go all the way around. */
        public boolean around() { return this == ALL_RANGE || this == UNSEALED; }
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

    /** What one enemy takes. The quiet path was slower, so what it becomes in the end is stronger. */
    public static double damage(Strike strike, double maxMagicules, double charged, boolean wholeQuietPath) {
        return (40 + 1.2 * root(maxMagicules)) * strike.factor * charged * (wholeQuietPath ? 1.25 : 1);
    }

    public static double blade(double maxMagicules, boolean wholeQuietPath) { return Math.min(60, (6 + 0.045 * root(maxMagicules)) * (wholeQuietPath ? 1.2 : 1)); }

    public static double armor(double maxMagicules) { return Math.min(24, 8 + 0.02 * root(maxMagicules)); }

    public static double toughness(double maxMagicules) { return Math.min(12, 3 + 0.01 * root(maxMagicules)); }
}
