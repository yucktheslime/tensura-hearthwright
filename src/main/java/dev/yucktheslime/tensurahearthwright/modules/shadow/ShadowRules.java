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
        ATOMIC(50, 14, 1.0, 0.40, 60),
        /** The same light, turned to healing. */
        RECOVERY(110, 14, 0, 0.35, 90),
        /** All-Range, controlled: a box nobody gets out of, and all of the force stays in it. */
        BOX(60, 16, 4.0, 0.60, 150),
        /** All-Range, full release: a pillar of light that grows and grows until the land around it is gone. */
        BIOME(80, 96, 3.0, 0.90, 600),
        /** The world buster: his strings draw every energy around him up into space, he says who he is, and lets all of it fall. */
        WORLD(100, 120, 4.5, 0.95, 900),
        /** The one that is worth the long way: out in space, through the whole galaxy. Every enemy takes it, and not one block of the ground he stands on. */
        GALAXY(120, 120, 6.5, 0.98, 1200);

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
        public boolean around() { return this == BOX || this == BIOME || this == RECOVERY || this == WORLD || this == GALAXY; }
        /** These take the land itself, and leave their master hanging in the air over what is left. */
        public boolean land() { return this == BIOME || this == WORLD; }
        /** These are seen like in a film by whoever lets them go. */
        public boolean grand() { return land() || this == GALAXY; }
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

    // ---- the order of things after the key was let go, in ticks. Server, pictures, sounds and the words on the screen all follow it. ----

    /** All speech stages follow the exact user-recorded separate cue lengths at 20 ticks/s. */
    public static final int I = 0;
    public static boolean allRange(Strike s) { return s == Strike.BOX || s == Strike.BIOME; }
    /**
     * The world buster, in ticks: the strings go out, they pull, all of it rises, he is up there with it, three lines, and then who he is. At DROP he lets go.
     */
    public static final int WORLD_PULL = 44, WORLD_RISE = 84, WORLD_SPACE = 116, WORLD_I = 240, WORLD_AM = 252, WORLD_NAME = 276, WORLD_HUSH = 302, WORLD_WHISPER = 308, WORLD_DROP = 332, WORLD_OPENS = 362;
    /** When each line of the speech begins, and how long it stays. */
    public static final int[] WORLD_LINES = {126, 163, 200};
    public static final int WORLD_LINE = 36;
    /** What the energy of one enemy adds to the blast, and the most that all of them add. What they lose of their own. */
    public static final double WORLD_EACH = 0.04, WORLD_MOST = 0.5, WORLD_TAKES = 0.25;
    public static double gathered(int foes) { return 1 + Math.min(WORLD_MOST, WORLD_EACH * Math.max(0, foes)); }
    /**
     * The galaxy, in ticks: the strings take hold, lift, and carry everybody up; four lines, and then who he is: "I" and "AM" drawn out, "the Almighty"
     * quite calm, and the last word yelled at BURST, when lines of light run out of his hand; from FAR on the whole galaxy is seen; at OPENS it lights up.
     */
    public static final int GALAXY_PULL = 44, GALAXY_RISE = 84, GALAXY_SPACE = 116, GALAXY_VOICE = 40, GALAXY_ME = 440, GALAXY_I = 464, GALAXY_AM = 488, GALAXY_NAME = 552, GALAXY_HUSH = 576, GALAXY_BURST = 608, GALAXY_FAR = 632, GALAXY_DROP = 672, GALAXY_OPENS = 702;
    /** When each line of the speech begins, and how long it stays. */
    public static final int[] GALAXY_LINES = {42, 152, 296, 403}, GALAXY_LASTS = {84, 106, 76, 56};
    /** How far each line is written while the user's own recording says it: ticks since the line began, and then the part of the picture's width. */
    public static final double[][] GALAXY_SAID = {{0, .086, 19, .301, 39, .301, 74, .915}, {0, .125, 19, .324, 35, .324, 52, .535, 66, .535, 93, .876}, {0, .101, 13, .360, 27, .360, 60, .900}, {0, .296, 18, .577, 37, .577, 46, .705}};
    public static double said(int line, double since) {
        double[] k = GALAXY_SAID[line];
        for (int i = 2; i < k.length; i += 2) if (since < k[i]) return k[i - 1] + (k[i + 1] - k[i - 1]) * Math.max(0, since - k[i - 2]) / (k[i] - k[i - 2]);
        return 1;
    }
    /** In the second line he names three things, and each of them is there when he does. */
    public static final int[] GALAXY_NAMED = {152, 187, 218};
    /** The strings take hold of the enemies themselves: so many, from so far, and so high over the ground they hang until he lets go. */
    public static final int GALAXY_CATCH = 16;
    public static final double GALAXY_REACH = 48, GALAXY_HANG = 9;
    /** How high they have been lifted at that tick. */
    public static double hang(double age) { double q = Math.max(0, Math.min(1, (age - GALAXY_PULL) / (double) (GALAXY_RISE - GALAXY_PULL + 8))); return GALAXY_HANG * q * q * (3 - 2 * q); }
    public static int am(Strike s) { return allRange(s) ? 16 : s == Strike.ATOMIC ? 10 : 14; }
    public static int range(Strike s) { return allRange(s) ? 39 : s == Strike.RECOVERY ? 42 : -1; }
    public static int compression(Strike s) { return s == Strike.GALAXY ? GALAXY_HUSH : s == Strike.WORLD ? WORLD_HUSH : allRange(s) ? 89 : s == Strike.RECOVERY ? 89 : 29; }
    /** Visual contraction; the sound bed is ducked under speech but never wholly muted. */
    public static int silence(Strike s) { return s == Strike.QUIET ? 1 : compression(s); }
    public static int whisper(Strike s) { return s == Strike.GALAXY ? GALAXY_BURST : s == Strike.WORLD ? WORLD_WHISPER : s == Strike.QUIET ? 3 : allRange(s) ? 96 : s == Strike.RECOVERY ? 96 : 36; }
    public static boolean speaks(Strike s) { return s == Strike.ATOMIC || allRange(s) || s == Strike.RECOVERY || s == Strike.WORLD || s == Strike.GALAXY; }
    public static int firstDuration(Strike s) { return allRange(s) ? 9 : s == Strike.RECOVERY ? 14 : 10; }
    public static int amDuration(Strike s) { return allRange(s) ? 16 : s == Strike.RECOVERY ? 15 : 13; }
    public static int middleDuration(Strike s) { return allRange(s) ? 50 : s == Strike.RECOVERY ? 21 : 0; }
    /** Charging audibly persists, ducked by a speech envelope, from the start until the impact. */
    public static double bedGain(Strike s, double age) {
        if (age < 0 || age >= wait(s,true)) return 0;
        if (age >= whisper(s)-1) return .25;
        if (age < firstDuration(s) || age >= am(s)-1 && age < am(s)+amDuration(s)
              || range(s)>=0 && age>=range(s)-1 && age<range(s)+middleDuration(s)) return .48;
        return .76;
    }
    /** The part of the picture that belongs to the blast itself starts this long before it opens. */
    public static int lead(Strike s) { return switch (s) { case BOX -> 16; case BIOME -> 26; case WORLD -> WORLD_OPENS - WORLD_DROP; case GALAXY -> GALAXY_OPENS - GALAXY_DROP; case RECOVERY -> 12; default -> 13; }; }
    /** From letting go until it opens; fixed sound asset lengths end just before impact. */
    public static int wait(Strike s, boolean speech) { return !speech ? lead(s) : s == Strike.GALAXY ? GALAXY_OPENS : s == Strike.WORLD ? WORLD_OPENS : s == Strike.QUIET ? 26 : allRange(s) ? 116 : s == Strike.RECOVERY ? 124 : 58; }

    /** Ticks its edge needs to get to the end. */
    public static int spread(Strike strike) { return switch (strike) { case BOX -> 14; case BIOME -> 200; case WORLD -> 110; case GALAXY -> 10; case RECOVERY -> 16; default -> 13; }; }

    /** When each of the three surges of the full release begins, as part of its whole way. */
    public static final double[] SURGE = {0, 0.28, 0.60};
    private static final double[] LASTS = {0.34, 0.40, 0.40}, MORE = {0.16, 0.29, 0.55};

    /** How far the edge of a blast has come. t: 0 to 1 over its whole way. The full release gets bigger, and bigger, and bigger. */
    public static double front(Strike strike, double t) {
        t = Math.max(0, Math.min(1, t));
        if (strike == Strike.WORLD) return 1 - Math.pow(1 - t, 1.7); // one breath, never stopping
        if (strike != Strike.BIOME) return 1 - (1 - t) * (1 - t);
        double far = 0;
        for (int i = 0; i < SURGE.length; i++) {
            double q = Math.max(0, Math.min(1, (t - SURGE[i]) / LASTS[i]));
            far += MORE[i] * (0.8 * (1 - Math.pow(1 - q, 2.6)) + 0.2 * q);
        }
        return far;
    }
}
