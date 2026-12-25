package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.Arrays;

/**
 * Rolling 20-tick (1-second) per-second DPS soft cap for True Dragons.
 * Prevents multi-hit spell/DoT bursts from one-shotting bosses while explicitly
 * exempting /kill and void damage (DamageTypeTags.BYPASSES_INVULNERABILITY).
 */
public final class RollingDpsCap {
    public static final int WINDOW_TICKS = 20;

    private final double[] tickBuckets = new double[WINDOW_TICKS];
    private long lastGameTick = Long.MIN_VALUE;

    public float applyCap(long gameTick, float incomingDamage, double maxHealth,
                          double maxFractionPerSecond, boolean bypassesInvulnerability) {
        if (incomingDamage <= 0.0f) return 0.0f;
        if (bypassesInvulnerability) return incomingDamage;
        if (maxHealth <= 0.0 || maxFractionPerSecond <= 0.0 || maxFractionPerSecond >= 1.0) {
            return incomingDamage;
        }

        advanceWindow(gameTick);
        double budget = maxHealth * maxFractionPerSecond;
        double used = getWindowDamageTotal();
        double remaining = Math.max(0.0, budget - used);
        float allowed = (float) Math.min(incomingDamage, remaining);
        if (allowed > 0.0f) {
            int slot = (int) Math.floorMod(gameTick, WINDOW_TICKS);
            tickBuckets[slot] += allowed;
        }
        return allowed;
    }

    public double getWindowDamageTotal() {
        double sum = 0.0;
        for (double v : tickBuckets) {
            sum += v;
        }
        return sum;
    }

    public void reset() {
        Arrays.fill(tickBuckets, 0.0);
        lastGameTick = Long.MIN_VALUE;
    }

    private void advanceWindow(long gameTick) {
        if (lastGameTick == Long.MIN_VALUE) {
            lastGameTick = gameTick;
            return;
        }
        long delta = gameTick - lastGameTick;
        if (delta <= 0) {
            return;
        }
        if (delta >= WINDOW_TICKS) {
            Arrays.fill(tickBuckets, 0.0);
        } else {
            for (long t = lastGameTick + 1; t <= gameTick; t++) {
                tickBuckets[(int) Math.floorMod(t, WINDOW_TICKS)] = 0.0;
            }
        }
        lastGameTick = gameTick;
    }
}
