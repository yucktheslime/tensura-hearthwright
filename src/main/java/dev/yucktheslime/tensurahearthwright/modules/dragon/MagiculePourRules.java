package dev.yucktheslime.tensurahearthwright.modules.dragon;

/** Pure math for pouring magicules into a dragon, no Minecraft classes. */
public final class MagiculePourRules {
    /** A wyvern's three poured tries to become a True Dragon. Its free 1% roll at Stage 5 comes before these. */
    private static final double[] ASCENSION_CHANCE = {0.15, 0.25, 0.50};
    /** Always left in the player, so pouring can't empty them completely. */
    private static final double KEEP = 0.10;

    private MagiculePourRules() {}

    /** A stronger dragon costs twice the player's magicules, any other dragon a third. */
    public static double cost(double playerMax, double dragonMax) {
        return Math.max(0, playerMax) * (dragonMax > playerMax ? 2.0 : 1.0 / 3.0);
    }

    /** How much goes in now. Twice your magicules can't fit in one go, so the rest is poured after recovering. */
    public static double take(double playerNow, double playerMax, double stillNeeded) {
        return Math.max(0, Math.min(stillNeeded, playerNow - playerMax * KEEP));
    }

    public static int maxTries() { return ASCENSION_CHANCE.length; }

    public static double ascensionChance(int triesUsed) {
        return triesUsed >= 0 && triesUsed < ASCENSION_CHANCE.length ? ASCENSION_CHANCE[triesUsed] : 0;
    }
}
