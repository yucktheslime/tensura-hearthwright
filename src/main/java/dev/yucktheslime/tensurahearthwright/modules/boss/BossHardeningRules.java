package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.Locale;

/**
 * Pure, server-safe Boss AI hardening rules (frustum culling bounds, suffocation cap,
 * tracking range, action lock minimums, and vehicle trap immunity flags).
 */
public final class BossHardeningRules {
    public static final float MAX_SUFFOCATION_DAMAGE = 0.5f;
    public static final int MIN_ACTION_LOCK_TICKS = 16;
    public static final double BRAIN_TRACKING_RANGE = 96.0;

    private BossHardeningRules() {}

    /** Inflates True Dragon culling box to cover full 25-35 block wingspan & tail. */
    public static double trueDragonCullingInflation(float visualScale) {
        return Math.max(14.0, visualScale * 13.0);
    }

    /** Inflates Secondary Dragon culling box (gale_wyvern wingspan & drake tails). */
    public static double secondaryDragonCullingInflation(String species) {
        if (species == null) return 5.0;
        return "gale_wyvern".equals(species.trim().toLowerCase(Locale.ROOT)) ? 10.0 : 5.0;
    }

    /** Caps IN_WALL suffocation damage on giant True Dragons. */
    public static float capSuffocationDamage(boolean isInWall, float incomingDamage) {
        return isInWall ? Math.min(incomingDamage, MAX_SUFFOCATION_DAMAGE) : incomingDamage;
    }

    /** Adult True Dragons and Secondary Drakes/Wyverns can never be trapped in boats or minecarts. */
    public static boolean allowVehicleRiding() {
        return false;
    }
}
