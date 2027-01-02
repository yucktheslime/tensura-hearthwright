package dev.yucktheslime.tensurahearthwright.client.shadow;

import static dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.*;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;

/**
 * From where the world buster is seen, and how he holds his arms in it. First on the ground between the strings, then up with the light, then out there
 * with him and the world under his feet, and in the end back down to see what it does. Places are measured from where he stood. No Minecraft in here.
 */
public final class AlmightyCamera {
    private AlmightyCamera() {}

    /** So high over the ground he is while he speaks, far over every cloud, and so long the world is seen from out there after it was hit. */
    public static final double HIGH = 480;
    public static final int STRUCK = 34;
    /** So long after it opened the film lets go of him: the light goes out, and with his own eyes he sees what is left, hanging in the middle of it. */
    public static final int BACK = 126;
    /** The world under him: how deep its middle is, and half its width. */
    static final double DEEP = 37, HALF = 15;

    /** x, y, z of the eye, x, y, z of what it looks at, the angle of view, and how far the picture leans. */
    public record Shot(double x, double y, double z, double lx, double ly, double lz, double fov, double roll) {}

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double ease(double v) { v = clamp(v); return v * v * (3 - 2 * v); }
    private static double go(double age, double from, double to) { return ease((age - from) / (to - from)); }

    /** Whether the one who watches the film is out there now. wait: ticks until it opens. */
    public static boolean space(double age, double wait) { return wait > ShadowRules.lead(Strike.WORLD) + 2 && (age >= WORLD_SPACE && age < WORLD_DROP + 16 || age >= wait && age < wait + STRUCK); }

    /** yaw: where he looks, in degrees from the east. */
    public static Shot at(double age, double wait, double radius, double yaw) {
        double a = Math.toRadians(yaw), fx = Math.cos(a), fz = Math.sin(a), sx = -fz, sz = fx;
        if (age < WORLD_PULL) { double q = go(age, 0, WORLD_PULL), d = 3.4 + 2.6 * q; return shot(fx, fz, sx, sz, d, 1.1 + .5 * q, 1.7, 0, 1.55, 0, 58, 0); }
        if (age < WORLD_RISE) { double q = go(age, WORLD_PULL, WORLD_RISE); return shot(fx, fz, sx, sz, -11 - 5 * q, 5.5 + 3.5 * q, 5 - 3 * q, 7, 2.2, 0, 66, 0); }
        if (age < WORLD_SPACE) { double q = clamp((age - WORLD_RISE) / (WORLD_SPACE - WORLD_RISE)), up = 3 + 230 * q * q * q; return shot(fx, fz, sx, sz, -13 + 2 * q, up, 2, 0, up + 9 + 20 * q, 0, 66 + 12 * q, 7 * q); }
        if (age < WORLD_DROP + 16) {
            double h = HIGH;
            if (age < WORLD_LINES[1]) { double q = go(age, WORLD_SPACE - 20, WORLD_LINES[1]); return shot(fx, fz, sx, sz, 33 - 12 * q, h + 7 - 3 * q, 19 - 7 * q, 0, h - 13 + 8 * q, 0, 66, -4 + 3 * q); }
            if (age < WORLD_LINES[2]) { double q = go(age, WORLD_LINES[1] - 15, WORLD_LINES[2] + 15); return shot(fx, fz, sx, sz, 6.4 - .8 * q, h - .2, -2.4 + 2.2 * q, 0, h + 3.5, 0, 62, 0); }
            if (age < WORLD_I) { double q = go(age, WORLD_LINES[2] - 15, WORLD_I + 15); return shot(fx, fz, sx, sz, -7.5 + .8 * q, h + 5.0, 3.4 - 1.8 * q, 6, h - 5.5, 0, 64, 2 - 2 * q); }
            if (age < WORLD_HUSH) { double q = clamp((age - WORLD_I) / (WORLD_HUSH - WORLD_I)); return shot(fx, fz, sx, sz, 5.6 - 1.9 * q, h + 1.1 + .2 * q, 1.0 - .7 * q, 0, h + 1.95 - .2 * q, 0, 56, 0); }
            if (age < WORLD_DROP) { double q = go(age, WORLD_HUSH - 8, WORLD_DROP + 4); return shot(fx, fz, sx, sz, 2.9 - .5 * q, h + 1.60, .75, 0, h + 1.52, 0, 50, 0); }
            double q = go(age, WORLD_DROP - 4, WORLD_DROP + 18); return shot(fx, fz, sx, sz, -3.6, h + 3.4 + .6 * q, 1.5, 1.6, h - 2 - 7 * q, 0, 66, 0);
        }
        if (age < wait) { double q = go(age, WORLD_DROP + 16, wait); return shot(fx, fz, sx, sz, 30, 2.6, 12, 0, 24 - 14 * q, 0, 74, 0); }
        double t = age - wait;
        if (t < STRUCK) { double q = clamp(t / STRUCK); return shot(fx, fz, sx, sz, -9 - 5 * q, HIGH + 7 + 3 * q, 7 + 2 * q, 2, HIGH - 20 + 2 * q, 0, 62, 3 * q); }
        double front = radius * front(Strike.WORLD, t / spread(Strike.WORLD)), g = a + 2.4 + t * .0034, back = 24 + .98 * front + .04 * t;
        return new Shot(Math.cos(g) * back, 4 + .07 * front + .02 * t, Math.sin(g) * back, 0, 6 + .36 * front, 0, 64, 0);
    }

    /** f, s: in front of him and to his right, in blocks. */
    private static Shot shot(double fx, double fz, double sx, double sz, double f, double y, double s, double lf, double ly, double ls, double fov, double roll) {
        return new Shot(fx * f + sx * s, y, fz * f + sz * s, fx * lf + sx * ls, ly, fz * lf + sz * ls, fov, roll);
    }

    /** A cut goes through white, a breath long. */
    public static double flash(double age, double wait) {
        double a = 0; for (double at : new double[] {WORLD_SPACE, wait + STRUCK, wait + BACK}) { double d = age - at; a = Math.max(a, d < 0 ? ease(1 + d / 9) : 1 - ease(d / 11)); }
        return Math.max(a, age < wait ? 0 : Math.max(0, 1 - (age - wait) / 5) * .9);
    }

    /** How he holds his arms: forward and up (x) and out to the side (z) of the right one, the same of the left one, and how much of it counts. */
    public static double[] pose(double age, double wait) {
        boolean all = wait > ShadowRules.lead(Strike.WORLD) + 2; if (!all) age += WORLD_OPENS - wait;
        double pull = go(age, 0, 9), up = go(age, WORLD_RISE - 10, WORLD_RISE + 12), near = go(age, WORLD_HUSH - 2, WORLD_HUSH + 8), down = ease((age - WORLD_DROP) / 5), over = go(age, WORLD_OPENS, WORLD_OPENS + 14), gone = go(age, WORLD_OPENS + 160, WORLD_OPENS + 196), strain = .05 * Math.sin(age * 1.9) * pull * (1 - up);
        double rx = -.35 * pull, rz = 1.45 * pull + strain, lx = rx, lz = rz;
        rx += (-2.95 - rx) * up; rz += (.42 - rz) * up; lx += (-.10 - lx) * up; lz += (.55 - lz) * up;
        rx += (-1.30 - rx) * near; rz += (.06 - rz) * near; lz += (.22 - lz) * near;
        rx += (-.55 - rx) * down; rz += (.10 - rz) * down;
        rx += (-.25 - rx) * over; rz += (1.05 - rz) * over; lx += (-.25 - lx) * over; lz += (1.05 - lz) * over;
        return new double[] {rx, rz, lx, lz, age < 0 ? 0 : pull * (1 - gone)};
    }
}
