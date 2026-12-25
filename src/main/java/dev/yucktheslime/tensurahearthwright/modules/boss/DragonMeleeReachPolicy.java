package dev.yucktheslime.tensurahearthwright.modules.boss;

/** Pure geometry policy for dragon-form physical melee. Scale is the runtime rendering scale. */
public final class DragonMeleeReachPolicy {
    private DragonMeleeReachPolicy() {}

    public static boolean isPhysical(String action) {
        return switch (action) {
            case "BITE_LUNGE", "CLAW_SWIPE", "TAIL_WHIP_GUARD_BREAK", "WING_BUFFET" -> true;
            default -> false;
        };
    }

    public static double horizontalReach(String action, double scale) {
        if (!Double.isFinite(scale) || scale <= 0) return 0;
        scale = Math.min(3.5, Math.max(0.5, scale));
        return scale * switch(action) {
            case "BITE_LUNGE" -> 11.5; // approved jaw extends about 15 blocks at 1.35
            case "CLAW_SWIPE" -> 7.5;
            case "TAIL_WHIP_GUARD_BREAK" -> 13.5;
            case "WING_BUFFET" -> 10.5;
            default -> 0.0;
        };
    }

    /** Uses horizontal and vertical overlap plus the authored action's physical sector. */
    public static boolean canHit(String action, double scale, double forward, double side,
            double targetRadius, double relativeMinY, double relativeMaxY) {
        if (!Double.isFinite(scale) || scale <= 0 || !Double.isFinite(forward)
                || !Double.isFinite(side) || !Double.isFinite(targetRadius)
                || !Double.isFinite(relativeMinY) || !Double.isFinite(relativeMaxY)
                || relativeMinY > relativeMaxY || !isPhysical(action)) return false;
        scale = Math.min(3.5, Math.max(0.5, scale));
        targetRadius = Math.max(0.0, Math.min(4.0, targetRadius));
        double reach = horizontalReach(action, scale);
        if (Math.hypot(forward, side) - targetRadius > reach) return false;
        // No floor-through strikes or target above the intended physical strike volume.
        double high = "WING_BUFFET".equals(action) ? 9.0 : 6.0;
        if (relativeMaxY < -1.5 * scale || relativeMinY > high * scale) return false;
        return switch (action) {
            case "BITE_LUNGE" -> forward + targetRadius >= 0.0
                    && Math.abs(side) <= (2.3 * scale + Math.max(0.0, forward) * 0.42 + targetRadius);
            case "CLAW_SWIPE" -> forward + targetRadius >= -0.7 * scale
                    && Math.abs(side) <= (4.2 * scale + Math.max(0.0, forward) * 0.55 + targetRadius);
            case "TAIL_WHIP_GUARD_BREAK" -> forward - targetRadius <= 6.0 * scale;
            case "WING_BUFFET" -> true;
            default -> false;
        };
    }

    /** Keep existing brain score thresholds, without shrinking magic/flight distances. */
    public static double effectiveDistance(String action, double scale, double horizontal) {
        double reach = horizontalReach(action, scale);
        if (reach <= 0 || !Double.isFinite(horizontal)) return Double.POSITIVE_INFINITY;
        double reference = switch(action) {
            case "BITE_LUNGE", "CLAW_SWIPE" -> 5.5;
            case "TAIL_WHIP_GUARD_BREAK" -> 7.0;
            case "WING_BUFFET" -> 8.5;
            default -> 0.0;
        };
        return Math.max(0.0, horizontal) / reach * reference;
    }
}
