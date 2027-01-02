package dev.yucktheslime.tensurahearthwright.client.shadow;

import static dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.*;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;

/**
 * From where the world buster is seen, and how he holds his arms in it. First on the ground between the strings, then up with the light, then out there
 * with him and the world under his feet, and in the end back down to see what it does. Places are measured from where he stood. No Minecraft in here.
 */
public final class GalaxyCamera {
    private GalaxyCamera() {}

    /** So high over the ground he is while he speaks, far over every cloud, and so long the world is seen from out there after it was hit. */
    public static final double HIGH = AlmightyCamera.HIGH;
    public static final int SPENT = 58;
    /** So long after it opened the film lets go of him: he stands where he stood, not a blade of grass is bent, and nobody is left. */
    public static final int BACK = 112;
    /** The world under him: how deep its middle is, and half its width. */
    static final double DEEP = 37, HALF = 15;

    /** x, y, z of the eye, x, y, z of what it looks at, the angle of view, and how far the picture leans. */

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double ease(double v) { v = clamp(v); return v * v * (3 - 2 * v); }
    private static double go(double age, double from, double to) { return ease((age - from) / (to - from)); }

    /** Whether the one who watches the film is out there now. wait: ticks until it opens. */
    public static boolean space(double age, double wait) { return wait > ShadowRules.lead(Strike.GALAXY) + 2 && age >= GALAXY_SPACE && age < wait + BACK; }
    /** Whether it is the whole galaxy that is seen, and he only a point in it. */
    public static boolean away(double age, double wait) { return age >= GALAXY_FAR && age < wait + SPENT; }

    /** yaw: where he looks, in degrees from the east. */
    public static AlmightyCamera.Shot at(double age, double wait, double radius, double yaw) {
        double a = Math.toRadians(yaw), fx = Math.cos(a), fz = Math.sin(a), sx = -fz, sz = fx;
        if (age < GALAXY_PULL) { double q = go(age, 0, GALAXY_PULL), d = 3.4 + 2.6 * q; return shot(fx, fz, sx, sz, d, 1.1 + .5 * q, 1.7, 0, 1.55, 0, 58, 0); }
        if (age < GALAXY_RISE) { double q = go(age, GALAXY_PULL, GALAXY_RISE); return shot(fx, fz, sx, sz, -11 - 5 * q, 5.5 + 3.5 * q, 5 - 3 * q, 7, 2.2, 0, 66, 0); }
        if (age < GALAXY_SPACE) { double q = clamp((age - GALAXY_RISE) / (GALAXY_SPACE - GALAXY_RISE)), up = 3 + 230 * q * q * q; return shot(fx, fz, sx, sz, -13 + 2 * q, up, 2, 0, up + 9 + 20 * q, 0, 66 + 12 * q, 7 * q); }
        if (age < wait) {
            double h = HIGH;
            if (age < GALAXY_LINES[1] - 2) { double q = go(age, GALAXY_SPACE - 20, GALAXY_LINES[1]); return shot(fx, fz, sx, sz, 33 - 12 * q, h + 7 - 3 * q, 19 - 7 * q, 0, h - 13 + 8 * q, 0, 66, -4 + 3 * q); }
            if (age < GALAXY_LINES[1] + 110) { double q = go(age, GALAXY_LINES[1] - 15, GALAXY_LINES[2] + 15); return shot(fx, fz, sx, sz, -7.2 + 1.2 * q, h + 1.2, -2.8 + 1.2 * q, 30, h + 6.5, 4, 70, 1.5 - 3 * q); } // he looks at what he names
            if (age >= GALAXY_LINES[2] + 26 && age < GALAXY_LINES[3] - 2) { double q = go(age, GALAXY_LINES[2] + 20, GALAXY_LINES[3] + 10); return shot(fx, fz, sx, sz, 6.4 - .8 * q, h - .2, -2.4 + 2.2 * q, 0, h + 3.5, 0, 62, 0); }
            if (age >= GALAXY_LINES[3] - 2 && age < GALAXY_I) { double q = go(age, GALAXY_LINES[3] - 12, GALAXY_I + 10); return shot(fx, fz, sx, sz, 3.3 - .9 * q, h + 1.62, -.9 + .5 * q, 0, h + 1.58, 0, 50, 0); } // it is him
            if (age < GALAXY_I) { double q = go(age, GALAXY_LINES[2] - 45, GALAXY_LINES[2] + 40); return shot(fx, fz, sx, sz, -7.5 + .8 * q, h + 5.0, 3.4 - 1.8 * q, 6, h - 5.5, 0, 64, 2 - 2 * q); }
            if (age < GALAXY_HUSH) { double q = clamp((age - GALAXY_I) / (GALAXY_HUSH - GALAXY_I)); return shot(fx, fz, sx, sz, 5.6 - 1.9 * q, h + 1.1 + .2 * q, 1.0 - .7 * q, 0, h + 1.95 - .2 * q, 0, 56, 0); }
            if (age < GALAXY_BURST) { double q = go(age, GALAXY_HUSH - 8, GALAXY_BURST + 4); return shot(fx, fz, sx, sz, 2.9 - .5 * q, h + 1.60, .75, 0, h + 1.52, 0, 50, 0); }
            if (age < GALAXY_FAR) { double q = (age - GALAXY_BURST) / (GALAXY_FAR - GALAXY_BURST); return shot(fx, fz, sx, sz, 2.6 + 13 * q * q, h + 1.5 + 2.2 * q * q, .7 + 2 * q * q, 0, h + 1.4, 0, 54 + 14 * q, 0); }
            double q = clamp((age - GALAXY_FAR) / (GALAXY_OPENS - GALAXY_FAR)); return shot(fx, fz, sx, sz, 24, h + 4, 4, 0, h + 1, 0, 60, -5 + 9 * q); // the galaxy itself is drawn around the eye, see GalaxyScenes
        }
        double t = age - wait;
        if (t < SPENT) return shot(fx, fz, sx, sz, 24, HIGH + 4, 4, 0, HIGH + 1, 0, 60, 4 + 2 * t / SPENT);
        double q = clamp((t - SPENT) / (BACK - SPENT)); return shot(fx, fz, sx, sz, -5.4 - 3.5 * q, HIGH + 2.4 + 1.6 * q, 2.2, 5, HIGH - 4.5, 0, 64, 2 - 2 * q); // the world under him is still there
    }

    /** f, s: in front of him and to his right, in blocks. */
    private static AlmightyCamera.Shot shot(double fx, double fz, double sx, double sz, double f, double y, double s, double lf, double ly, double ls, double fov, double roll) {
        return new AlmightyCamera.Shot(fx * f + sx * s, y, fz * f + sz * s, fx * lf + sx * ls, ly, fz * lf + sz * ls, fov, roll);
    }

    /** A cut goes through white, a breath long. */
    public static double flash(double age, double wait) {
        double a = 0; for (double at : new double[] {GALAXY_SPACE, wait + SPENT, wait + BACK}) { double d = age - at; a = Math.max(a, d < 0 ? ease(1 + d / 9) : 1 - ease(d / 11)); }
        boolean out = wait > ShadowRules.lead(Strike.GALAXY) + 2; a = Math.max(a, out ? .7 * Math.max(0, 1 - Math.abs(age - GALAXY_FAR) / 5) : 0);
        return Math.max(a, age < wait ? out ? Math.pow(clamp((age - wait + 17) / 15), 2) : 0 : 1 - ease((age - wait - 6) / 20)); // and then the big one
    }

    /**
     * Where an enemy hangs on the strings out there, measured from his feet: x, y, z and how it is turned. Never before his face. They come up with the
     * light, hang around him while he speaks, and when he closes his hand the strings let them fall back to the world.
     */
    public static double[] hung(int i, int n, double age, double yaw) {
        double part = (i + .5) / Math.max(1, n), side = i % 2 == 0 ? 1 : -1, g = Math.toRadians(yaw) + side * (1.12 + .78 * part) + .05 * Math.sin(age * .03 + i), r = 4.6 + 1.7 * (i % 3) + 1.6 * part;
        double come = ease((age - GALAXY_SPACE + 14 - 1.2 * i) / 26), fall = Math.max(0, age - GALAXY_HUSH - .5 * i);
        return new double[] {Math.cos(g) * r, -.9 + 2.1 * ((i * .618) % 1) + .18 * Math.sin(age * .07 + i * 2) - 17 * (1 - come) - .035 * fall * fall, Math.sin(g) * r, age * (i % 2 == 0 ? .9 : -.7) + i * 73};
    }

    /** How he holds his arms: forward and up (x) and out to the side (z) of the right one, the same of the left one, and how much of it counts. */
    public static double[] pose(double age, double wait) {
        boolean all = wait > ShadowRules.lead(Strike.GALAXY) + 2; if (!all) age += GALAXY_OPENS - wait;
        double pull = go(age, 0, 9), up = go(age, GALAXY_RISE - 10, GALAXY_RISE + 12), near = go(age, GALAXY_HUSH - 2, GALAXY_HUSH + 8), down = ease((age - GALAXY_BURST) / 7), over = go(age, GALAXY_OPENS, GALAXY_OPENS + 14), gone = go(age, GALAXY_OPENS + 104, GALAXY_OPENS + 124), strain = .05 * Math.sin(age * 1.9) * pull * (1 - up);
        double rx = -.35 * pull, rz = 1.45 * pull + strain, lx = rx, lz = rz;
        rx += (-2.95 - rx) * up; rz += (.42 - rz) * up; lx += (-.10 - lx) * up; lz += (.55 - lz) * up;
        rx += (-1.30 - rx) * near; rz += (.06 - rz) * near; lz += (.22 - lz) * near;
        rx += (-.45 - rx) * down; rz += (1.30 - rz) * down; lx += (-.45 - lx) * down; lz += (1.30 - lz) * down;
        rx += (-.25 - rx) * over; rz += (1.05 - rz) * over; lx += (-.25 - lx) * over; lz += (1.05 - lz) * over;
        return new double[] {rx, rz, lx, lz, age < 0 ? 0 : pull * (1 - gone)};
    }
}
