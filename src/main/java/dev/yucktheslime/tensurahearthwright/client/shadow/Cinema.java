package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;

/**
 * Where the one who lets everything go is seen from: close while he speaks, from the side for the lesson, eye to eye in the pause, and then the
 * picture has to run away from the light to keep all of it in view. Places are measured from where he stands. No Minecraft in here.
 */
public final class Cinema {
    private Cinema() {}

    private static double ease(double v) { v = v < 0 ? 0 : v > 1 ? 1 : v; return v * v * (3 - 2 * v); }

    /** x, y, z of the eye and x, y, z of what it looks at. yaw: where he looks, in degrees from the east. wait: ticks until it opens. */
    public static double[] at(double age, double wait, double radius, double yaw) {
        double a = Math.toRadians(yaw), fx = Math.cos(a), fz = Math.sin(a), sx = -fz, sz = fx;
        if (age < wait) {
            if (age < ShadowRules.range(ShadowRules.Strike.BIOME) - 4) { // I... AM...
                double d = 3.9 - 1.1 * ease(age / (ShadowRules.range(ShadowRules.Strike.BIOME) - 4)), s = 1.5;
                return new double[] {fx * d + sx * s, .75, fz * d + sz * s, sx * -.1, 1.75, sz * -.1};
            }
            if (age < ShadowRules.silence(ShadowRules.Strike.BIOME) - 2) { // the all-range...
                double g = a + 1.9 + (age - ShadowRules.range(ShadowRules.Strike.BIOME)) * .006, d = 15 - age * .03;
                return new double[] {Math.cos(g) * d, 5.2, Math.sin(g) * d, 0, 3.4, 0};
            }
            double d = 2.5 - .7 * ease((age - ShadowRules.whisper(ShadowRules.Strike.BIOME) + 3) / 40); // atomic
            return new double[] {fx * d + sx * .35, 1.72, fz * d + sz * .35, 0, 1.68, 0};
        }
        double t = age - wait, front = GlowScenes.pillar(t + ShadowRules.lead(ShadowRules.Strike.BIOME), radius), ahead = GlowScenes.pillar(t + ShadowRules.lead(ShadowRules.Strike.BIOME) + 26, radius);
        double run = .5 * front + .5 * ahead, back = 13 + 1.42 * run + .035 * t, up = 4.5 + .60 * run + .03 * t, g = a + .75 + t * .0016;
        return new double[] {Math.cos(g) * back, up, Math.sin(g) * back, 0, 3 + .20 * front * (1 - ease((t - 230) / 60)) - radius * .10 * ease((t - 230) / 60), 0};
    }
}
