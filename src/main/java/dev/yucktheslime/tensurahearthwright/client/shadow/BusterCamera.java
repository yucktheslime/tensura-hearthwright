package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/**
 * Where the camera goes in the cutscenes, one for each size of destruction, and one for Gravity Abyss. Annihilation Sphere, for one boss, is close, fast and brutal. White
 * Nova, for a biome, is quiet: the camera stays with a tiny star, and then backs away from it for as long as it can. Abyssal Throne, for a world, looks
 * up at him, and then leaves the world. Plain numbers, no Minecraft in here; the film in tools/diablo uses the same ones.
 */
public final class BusterCamera {
    private BusterCamera() {}
    /** Eye, what it looks at, field of view, roll, and how much of the picture is black bar, white and black. */
    public record Shot(double x, double y, double z, double lx, double ly, double lz, double fov, double roll, double bars, double white, double black) {}

    private static double c(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double e(double v) { v = c(v); return v * v * (3 - 2 * v); }
    private static double k(double t, double a, double b) { return e((t - a) / (b - a)); }
    private static double o(double t, double a, double b) { double q = 1 - c((t - a) / (b - a)); return 1 - q * q * q; }
    private static double l(double a, double b, double q) { return a + (b - a) * q; }

    public static boolean films(Page p) { return p == Page.ANNIHILATION_SPHERE || p == Page.WHITE_NOVA || p == Page.ABYSSAL_THRONE || p == Page.GRAVITY_ABYSS; }
    /** When the film starts after the release. Gravity Abyss first lets the player see the three sigils burst with his own eyes. */
    public static int begin(Page p) { return p == Page.GRAVITY_ABYSS ? CrossReverieAttackProfiles.ABYSS_FILM : 0; }
    /** How long the impact is filmed after the release has run out. */
    public static int after(Page p) { return switch (p) { case ANNIHILATION_SPHERE -> 56; case WHITE_NOVA -> 84; case ABYSSAL_THRONE -> CrossReverieAttackProfiles.THRONE_SHATTER; case GRAVITY_ABYSS -> 26; default -> 0; }; }

    /** age: ticks since the release. a: the caster's feet, b: the target's feet, both x, y, z. r: how far the spell reaches. */
    public static Shot shot(Page p, double age, int ticks, double[] a, double[] b, double fx, double fz, double r) {
        double l = Math.hypot(b[0] - a[0], b[2] - a[2]);
        if (l > 1) { fx = (b[0] - a[0]) / l; fz = (b[2] - a[2]) / l; }
        double end = ticks + after(p), from = begin(p), bars = .105 * o(age, from, from + 8) * (1 - k(age, end - 10, end));
        Shot s = switch (p) { case ANNIHILATION_SPHERE -> boss(age * 80 / ticks, age - ticks, a, b, fx, fz, Math.max(4, l)); case WHITE_NOVA -> nova(age, ticks, a, b, fx, fz, Math.max(8, Math.min(64, r))); case GRAVITY_ABYSS -> gravity(age, a, b, fx, fz); default -> throne(age * 200 / ticks, age - ticks, a, fx, fz, Math.max(8, Math.min(64, r))); };
        return new Shot(s.x, s.y, s.z, s.lx, s.ly, s.lz, s.fov, s.roll, bars, s.white, s.black);
    }
    /** ahead, side and up from a base, for the eye and for what it looks at. */
    private static Shot at(double[] base, double fx, double fz, double f, double s, double u, double[] look, double lf, double ls, double lu, double fov, double roll, double white, double black) {
        return new Shot(base[0] + fx * f - fz * s, base[1] + u, base[2] + fz * f + fx * s, look[0] + fx * lf - fz * ls, look[1] + lu, look[2] + fz * lf + fx * ls, fov, roll, 0, white, black);
    }

    private static Shot boss(double t, double hit, double[] a, double[] b, double fx, double fz, double span) {
        int clash = CrossReverieAttackProfiles.ANNIHILATION_CLASH, pierce = CrossReverieAttackProfiles.ANNIHILATION_PIERCE, ball = CrossReverieAttackProfiles.ANNIHILATION_SPHERE_AT;
        if (hit >= 0) { // black, one line of light, and then far back as it goes off
            double back = o(hit, 3, 40);
            return at(b, fx, fz, -9 - 17 * back, -11 - 19 * back, 2.2 + 3.5 * back, b, 0, 0, 2.6 + 6.5 * back, 62 - 5 * k(hit, 10, 50), -5 + 5 * back, .9 * k(hit, 2.4, 3.4) * (1 - k(hit, 4, 11)), .92 * (1 - k(hit, 1.6, 3)));
        }
        if (t < clash + 3.5) { double q = t / (clash + 3); return at(a, fx, fz, 3.1 - .7 * q, -1.3 + .5 * q, .55 + .25 * q, a, .3, 0, 1.45, 58 - 10 * q, 9 - 12 * q, .55 * k(t, clash - .4, clash + .4) * (1 - k(t, clash + .6, clash + 3)), 0); } // from the floor, up into his face
        if (t < pierce) { double q = c((t - clash - 3.5) / (pierce - clash - 3.5)); return at(a, fx, fz, l(-1.2, span - 4.5, q * q), -2.4, 1.9, b, 1.5, 0, 1.5, 72, 7 * (1 - q), 0, 0); } // along with the beam
        if (t < pierce + 9) { double q = c((t - pierce) / 9); return at(b, fx, fz, 5.2 + 1.2 * q, 2.6, .9, b, 0, 0, 1.5, 50 - 4 * q, -11 + 3 * q, .7 * (1 - c((t - pierce) / 3)), 0); } // from behind it, when it comes out of its back
        if (t < ball + 3) { double q = c((t - pierce - 9) / Math.max(1, ball + 3 - pierce - 9)); return at(b, fx, fz, -5.4, 4.2 - 1.2 * q, .7, b, 0, 0, 2.2 + q, 56, 4, 0, 0); }
        double q = c((t - ball - 3) / (80 - ball - 3)), g = Math.toRadians(l(150, 262, e(q))), d = l(9.5, 15.5, o(q, 0, .8)) - 5.5 * k(t, 73, 80); // once around it while it grows, and in, when it falls into itself
        return at(b, fx, fz, Math.cos(g) * d, Math.sin(g) * d, l(1.3, 4.4, e(q)), b, 0, 0, l(1.8, 3, q), 58 - 14 * k(t, 73, 80), -6 * Math.sin(q * Math.PI), 0, .92 * k(t, 77.5, 79.6));
    }

    /** Where the star is. It comes down a step beside the target, on the camera's side, so that he does not stand in front of it. */
    static double[] star(double age, int ticks, double[] a, double[] b, double fx, double fz) {
        double[] s = CrossReverieAttackProfiles.whiteNovaPath(age, ticks, a[0] + fx * .82 - fz * .40, a[1] + 1.52, a[2] + fz * .82 + fx * .40, b[0], b[1], b[2]); double d = 1.7 * k(age / ticks, .22, .5), f = -.57 * d, side = .82 * d;
        return new double[] {s[0] + fx * f - fz * side, s[1], s[2] + fz * f + fx * side};
    }
    private static Shot nova(double age, int ticks, double[] a, double[] b, double fx, double fz, double r) {
        if (age < ticks) {
            double q = age / ticks; double[] s = star(age, ticks, a, b, fx, fz);
            if (q < .20) { double w = q / .20; return at(s, fx, fz, 2.2, .75, .12 + .1 * w, s, -.6 * (1 - w), .1 * (1 - w), .05 * (1 - w), 44, 0, 0, 0); } // it leaves his hand, and he stays behind and gets small
            if (q < .56) { double w = c((q - .20) / .36), g = Math.toRadians(l(19, 128, e(w))), d = l(2.32, 3.2, w); return at(s, fx, fz, Math.cos(g) * d, Math.sin(g) * d, l(.22, .05, w), s, 0, 0, 0, l(44, 48, w), 3 * Math.sin(Math.PI * w), 0, 0); } // and it floats, and nothing else moves
            double w = c((q - .56) / .44); return at(b, fx, fz, l(-2.0, -3.4, e(w)), l(2.6, 4.9, e(w)), l(1.3, .40, e(w)), new double[] {s[0], l(s[1], b[1] + .5, w * .6), s[2]}, 0, 0, 0, l(50, 34, e(w)), 0, 0, 0); // from the grass: it comes down
        }
        double hit = age - ticks, back = o(hit, 0, 34);
        if (hit < 2.5) return at(b, fx, fz, -3.4, 4.9, .40, b, 0, 0, .5, 34, 0, .85 * k(hit, 1.2, 2.4), 0); // it touches the ground. then it is white
        double in = k(hit, 46, 84); return at(b, fx, fz, -l(r * .8, l(r * 1.72, r * 1.18, in), back), l(r * .25, l(r * .62, r * .42, in), back), l(4, l(r * .44, r * .62, in), back), b, 0, 0, l(r * .30, 0, in) * back + 1, 64 - 10 * k(hit, 30, 84), 2 * (1 - back), .92 * (1 - k(hit, 5, 15)), 0);
    }

    /** Where the well stands, its middle: on the ground before the target, never half in the earth. */
    static double[] well(double[] a, double[] b) { double[] w = CrossReverieAttackProfiles.chainWell(a[0], a[1], a[2], b[0], b[1], b[2]); w[1] = Math.max(w[1] + CrossReverieAttackProfiles.CHAIN_WELL_LIFT, Math.min(a[1], b[1] - 1) + 3.1); return w; }
    /** The head of the arrow on its way out of the arc and down into the well: slow at first, and then it falls. */
    static double[] dive(double T, double[] a, double[] b) {
        double[] g = CrossReverieAttackProfiles.chainGate(a[0], a[1], a[2], b[0], b[2]), w = well(a, b); double q = c((T - CrossReverieAttackProfiles.ABYSS_DIVE) / (CrossReverieAttackProfiles.ABYSS_SWALLOW - (double) CrossReverieAttackProfiles.ABYSS_DIVE)), u = .10 * q + .90 * q * q * q, bow = Math.sin(Math.PI * u) * .9;
        return new double[] {l(g[0], w[0], u), l(g[1] - .4, w[1], u) + bow, l(g[2], w[2], u)};
    }
    private static Shot gravity(double t, double[] a, double[] b, double fx, double fz) {
        double[] w = well(a, b); double far = Math.hypot(w[0] - a[0], w[2] - a[2]); int dive = CrossReverieAttackProfiles.ABYSS_DIVE, in = CrossReverieAttackProfiles.ABYSS_SWALLOW, beam = CrossReverieAttackProfiles.MULTIPLEX_BEAM, stab = CrossReverieAttackProfiles.CHAIN_EFFECT;
        if (t < CrossReverieAttackProfiles.ABYSS_FILM) return at(a, fx, fz, -5.5, 2.6, 2.6, a, 5, 0, 2.6, 70, 0, 0, 0); // not filmed, only for looking at it outside the game
        if (t < dive + 7) { double q = e((t - CrossReverieAttackProfiles.ABYSS_FILM) / (dive + 7 - CrossReverieAttackProfiles.ABYSS_FILM)); return at(a, fx, fz, l(4.4, 3.4, q), l(-3.4, -2.6, q), l(.35, .9, q), a, 0, 0, l(3.1, 4.4, q), l(66, 56, q), 8 * (1 - q), 0, 0); } // from the ground, past him, up into the arc: something is coming back out
        if (t < in) { // and down with it, right behind it
            double[] p = dive(t, a, b), n = dive(Math.min(in, t + 1), a, b); double q = c((t - dive - 7) / (in - dive - 7.0)), back = l(5.2, 7.4, e(q)); double dx = w[0] - p[0], dy = w[1] - p[1], dz = w[2] - p[2], d = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy + dz * dz)); if (d < 1.5) { dx = fx; dy = -.25; dz = fz; d = 1.03; }
            double top = CrossReverieAttackProfiles.chainGate(a[0], a[1], a[2], b[0], b[2])[1] - 1.7; // always under the arc, or it hides everything
            return new Shot(p[0] - dx / d * back - fz * 1.9, Math.max(Math.min(p[1] - dy / d * back + .5, top), a[1] + .8), p[2] - dz / d * back + fx * 1.9, l(p[0], w[0], .6), l(p[1], w[1], .6), l(p[2], w[2], .6), l(64, 78, q * q), -7 * Math.sin(Math.PI * q), 0, 0, 0);
        }
        if (t < beam) { double q = (t - in) / (beam - in); return at(w, fx, fz, l(-1.5, -.6, e(q)), l(9.5, 7.6, e(q)), -1.2, w, l(.6, .9, q), 0, .1, l(52, 42, e(q)), 0, .95 * k(t, beam - .8, beam - .1), 0); } // it closes around it. for a moment there is nothing
        if (t < beam + 10) { double q = (t - beam) / 10; return at(b, fx, fz, l(8.5, 12, o(q, 0, 1)), l(5.2, 6.4, q), l(.1, .7, q), w, 1.5, 0, -.3, l(80, 70, q), -6 + 3 * q, .95 * (1 - k(t, beam + .6, beam + 5)), 0); } // from behind the target, into the light
        if (t < stab - 6) { double q = o((t - beam - 10) / (stab - 6.0 - beam - 10), 0, 1); return at(w, fx, fz, l(4, 8, q), l(-13, -19, q), l(1.5, 6, q), w, l(8, 11, q), 0, -1, 64, 2 * (1 - q), 0, 0); } // the whole line of it
        double q = c((t - stab + 6) / 30); return at(b, fx, fz, l(-5.0, -7.6, e(q)), l(3.2, 4.6, e(q)), l(-.7, .6, e(q)), b, 0, 0, l(.1, .8, e(q)), l(50, 60, e(q)), 0, 0, 0); // and who is still standing
    }

    private static Shot throne(double t, double hit, double[] a, double fx, double fz, double r) {
        if (hit >= 0) { double q = c(hit / 76); return at(a, fx, fz, l(8, 12.5, e(q)), l(2.6, 3.8, q), l(.6, 1.7, q), a, -3, 0, l(6.4, 2.6, e(q * 1.15 - .15)), l(80, 66, q), 0, 0, 0); } // the sky falls behind him, and he just stands there
        if (t < 24) { double q = t / 24; return at(a, fx, fz, 2.6 - .5 * q, -.7, .28 + .5 * q, a, 0, 0, 1.2 + .45 * q, 56 - 12 * q, 7 * (1 - q), 0, 0); } // one step, and the ground breaks
        if (t < CrossReverieAttackProfiles.THRONE_LOCK) { double q = e((t - 24) / (CrossReverieAttackProfiles.THRONE_LOCK - 24.0)); return at(a, fx, fz, l(5, r * .52, q), l(-2, -r * .12, q), l(.9, 2.2, q), a, -r * .12 * q, 0, l(2.4, r * .27, q), l(58, 72, q), -4 * (1 - q), 0, 0); } // back, and back, until the throne fits into the picture
        if (t < 86) { double q = (t - CrossReverieAttackProfiles.THRONE_LOCK) / (86.0 - CrossReverieAttackProfiles.THRONE_LOCK); return at(a, fx, fz, l(-3, -1, q), l(7, 4, q), l(9, 6.5, q), a, 11, 0, 1.2, 60 - 8 * q, 5, 0, 0); } // over his shoulder, down on those in chains
        if (t < CrossReverieAttackProfiles.THRONE_SPACE) { double q = (t - 86) / (CrossReverieAttackProfiles.THRONE_SPACE - 86.0); return at(a, fx, fz, l(3.6, 1.15, e(q)), l(-.5, -.1, e(q)), 1.66, a, 0, 0, 1.66, 44 - 12 * q, 0, 0, k(t, 97, 99.8)); } // his eyes
        if (t < CrossReverieAttackProfiles.THRONE_VERDICT) return at(a, fx, fz, 0, 0, 400, a, 10, 0, 400, 66, 0, k(t, 172, 175.6), 1 - k(t, 100, 104));
        double q = c((t - CrossReverieAttackProfiles.THRONE_VERDICT) / 24.0); return at(a, fx, fz, r * .70 - 4 * q, r * .10, r * .16, a, -r * .1, 0, r * .18, 74, 0, 1 - k(t, 176, 184), 0);
    }
}
