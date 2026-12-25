package dev.yucktheslime.tensurahearthwright.entity.dragon;

/** Pure tsunami math shared by the server and the client, so the water you see is the water that hits you. */
public final class TsunamiShape {
    /** The curling cross-section, forward and up, as parts of the wave's height. From the back foot over the lip to the front foot. */
    private static final double[][] CURL = {{-1.10, 0}, {-0.80, 0.16}, {-0.52, 0.42}, {-0.28, 0.74}, {-0.05, 0.95}, {0.17, 1.00}, {0.36, 0.94}, {0.46, 0.82},
        {0.42, 0.72}, {0.30, 0.70}, {0.19, 0.60}, {0.14, 0.44}, {0.17, 0.26}, {0.28, 0.10}, {0.42, 0}};
    public static final int RISE = 35, FALL = 25;

    private TsunamiShape() {}

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    private static double smooth(double v) { v = clamp(v); return v * v * (3 - 2 * v); }

    /** 0 to 1: how much of its full height the wave has. */
    public static double strength(double age, double life) { return Math.min(smooth(age / RISE), smooth((life - age) / FALL)); }

    /** 0 is a round swell, 1 a curling wave about to break. */
    public static double curl(double age) { return smooth((age - 15) / 30); }

    /** Blocks per tick. It stands while it rises, which is the time to run. */
    public static double speed(double age, double top) { return top * smooth((age - 28) / 22); }

    /** Height at a place along the wave, side from -1 to 1. It is lower at both ends and never quite even. */
    public static double along(double side, double age) {
        double edge = Math.abs(side) >= 1 ? 0 : 1 - Math.pow(Math.abs(side), 3);
        return edge * (0.94 + 0.06 * Math.sin(side * 9 + age * 0.11));
    }

    /** Forward and up for v from 0 to 1 across the wave, as parts of its height. */
    public static double[] point(double v, double curl) {
        v = clamp(v);
        double at = v * (CURL.length - 1);
        int i = Math.min((int) at, CURL.length - 2);
        double f = at - i, cx = CURL[i][0] + (CURL[i + 1][0] - CURL[i][0]) * f, cy = CURL[i][1] + (CURL[i + 1][1] - CURL[i][1]) * f;
        double sx = -1.10 + 1.52 * v, sy = Math.pow(Math.sin(Math.PI * v), 1.3);
        return new double[] {sx + (cx - sx) * curl, sy + (cy - sy) * curl};
    }

    /** Is something at this place inside the water? Forward and side are blocks from the middle of the wave, up is blocks above its foot. */
    public static boolean inside(double forward, double side, double up, double height, double width, double age, double life) {
        double tall = height * strength(age, life) * along(side / (width / 2), age);
        return tall > 0.8 && up > -4 && up < tall * 0.95 && forward > -tall * 0.45 && forward < tall * 0.44;
    }
}
