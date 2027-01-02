package dev.yucktheslime.tensurahearthwright.client.shadow;

import static dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.*;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

import java.util.ArrayList;
import java.util.List;

/**
 * The world buster of the Shadow Slime. His strings go out to everything around him, pull the energy out of it, each in its own color, and drag all of it
 * up into space. There it is wound into one ball over his head while he speaks; it becomes one point in his hand, and he lets go. Everybody else sees the
 * same from the ground: a star that was not there before, and then it falls. No Minecraft in here.
 */
public final class AlmightyScenes extends GlowPieces {
    /** What the energies look like: leaf, sun, water, fire, air, and his own. */
    private static final int[] TINT = {0x6CFF8A, 0xFFC64E, 0x58D8FF, 0xFF6448, 0xF2F6FF, LILAC};
    /** How high the star stands for those on the ground. */
    private static final double STAR = 112, BALL = 5.9;
    /** Whether the viewer is out there with him. */
    public boolean space;
    /** Whether it is a film for them at all: then a cut goes through white. */
    public boolean film;
    private double[] ex, ez; private double[] earth; private double wait, age;

    public AlmightyScenes(GlowMesh mesh) { super(mesh); }

    public void draw(LegendVfxCue c, Circuit floor, double now) {
        age = now; wait = c.height(); double lead = lead(Strike.WORLD); life = c.life(); if (age < 0 || age >= life) return;
        clock = age; seed = c.seed(); tx = c.tx(); ty = c.ty(); tz = c.tz(); R = Math.max(8, c.radius()); hh = Math.max(.6, c.holderHeight()); fx = Math.cos(Math.toRadians(c.yaw())); fz = Math.sin(Math.toRadians(c.yaw()));
        boolean all = wait > lead + 2; double drop = wait - lead; t = age - wait;
        if (space) { out(all); return; }
        veil(tx, ty, tz, R + 260, .62 * (all ? ease(age / 40) : ease(age / 12)) * (1 - ease((t - 120) / 60)));
        if (all && age < drop + 12) strings(floor, c.points());
        star(all, drop);
        if (t >= 0) opens(floor);
        white(film ? AlmightyCamera.flash(age, wait) : t < 0 ? 0 : .8 * Math.max(0, 1 - t / 6) * clamp(1.6 - dist(p(camX, camY, camZ), p(tx, ty, tz)) / (R * 2)));
    }

    // ---- small things ----
    private static double[] add(double[] a, double[] d, double k) { return p(a[0] + d[0] * k, a[1] + d[1] * k, a[2] + d[2] * k); }
    private static double[] mixed(double[] a, double[] b, double k) { return p(a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k); }
    private static double dist(double[] a, double[] b) { return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])); }
    private static double[] unit(double x, double y, double z) { double l = Math.sqrt(x * x + y * y + z * z) + 1e-12; return p(x / l, y / l, z / l); }
    private int tint(int i) { return TINT[(int) (rnd(i, 7) * TINT.length) % TINT.length]; }
    /** One string with its own color: wide and soft outside, a hair of white inside. */
    private void cord(Way way, Fade fade, int n, double w, int rgb) {
        double[] a = way.at(0); double fa = fade.at(0); for (int i = 1; i <= n; i++) { double s = i / (double) n; double[] b = way.at(s); double fb = fade.at(s); if (fa + fb > .01) { beam(LINE, a, b, w * 3, rgb, fa * .55, fb * .55); beam(LINE, a, b, w, mix(rgb, WHITE, .7), fa, fb); } a = b; fa = fb; }
    }
    /** The whole picture becomes light. */
    private void white(double a) {
        if (a < .01) return; if (calm) a *= .5; double lx = uy * rz - uz * ry, ly = uz * rx - ux * rz, lz = ux * ry - uy * rx, s = 3; double[] c = p(camX + lx, camY + ly, camZ + lz); int k = color(0xF4E8FF, a);
        quad(GlowMesh.LIGHT, FULL, p(c[0] - rx * s + ux * s, c[1] - ry * s + uy * s, c[2] - rz * s + uz * s), p(c[0] - rx * s - ux * s, c[1] - ry * s - uy * s, c[2] - rz * s - uz * s), p(c[0] + rx * s - ux * s, c[1] + ry * s - uy * s, c[2] + rz * s - uz * s), p(c[0] + rx * s + ux * s, c[1] + ry * s + uy * s, c[2] + rz * s + uz * s), 0, 1, k, k, k, k);
    }
    private void slit(double[] C, double wide, double thin, int rgb, double a) { dot(C[0], C[1], C[2], wide, thin * 3, rgb, a * .7); dot(C[0], C[1], C[2], wide * .8, thin, WHITE, a); dot(C[0], C[1], C[2], thin * 9, thin * 9, rgb, a * .7); }

    // ---- on the ground ----
    /** Where the strings hold on: everybody he takes from first, then wherever a line of light ends on the real ground. */
    private double[][] holds(Circuit floor, double[] foes) {
        List<double[]> out = new ArrayList<>(); for (int i = 0; i + 2 < foes.length; i += 3) out.add(p(foes[i], foes[i + 1], foes[i + 2])); int most = many(64);
        int sides = Math.max(12, most - out.size()); double[][] best = new double[sides][]; double[] how = new double[sides]; // one on every side, as far as there is a line
        if (floor != null) for (Circuit.Line l : floor.lines) { float[] q = l.p(); for (int j = 0; j < l.far().length; j += 2) { double x = q[j * 3] - tx, z = q[j * 3 + 2] - tz, d = Math.hypot(x, z); int k = (int) ((Math.atan2(z, x) / 6.2832 + 1) * sides) % sides; double off = 1 / (1 + Math.abs(d - 7 - 46 * rnd(k, 21))); if (d > 4 && off > how[k]) { how[k] = off; best[k] = p(q[j * 3], q[j * 3 + 1], q[j * 3 + 2]); } } }
        for (int k = 0; k < sides; k++) if (best[k] != null) out.add(best[k]); else { double g = (k + rnd(k, 22)) * 6.2832 / sides, d = 6 + 12 * rnd(k, 23); out.add(p(tx + Math.cos(g) * d, ty + .1, tz + Math.sin(g) * d)); }
        return out.toArray(new double[0][]);
    }
    private void strings(Circuit floor, double[] foes) {
        double drop = wait - lead(Strike.WORLD), cut = 1 - ease((age - WORLD_HUSH) / 10), tight = ease((age - WORLD_PULL + 6) / 12), lift = ease((age - WORLD_RISE) / 24), al = cut * (calm ? .7 : 1); if (al <= 0) return; double[][] at = holds(floor, foes);
        double top = (STAR - 1.5) * lift + 1.5; double[][] hand = {p(tx - fz * .95, ty + hh * .80, tz + fx * .95), p(tx + fz * .95, ty + hh * .80, tz - fx * .95)}; double[] star = p(tx, ty + STAR, tz);
        crawl(floor, 1 + 60 * ease(age / 40), 0, -1, .55 * al, .04);
        for (int i = 0; i < at.length; i++) {
            double[] A = at[i], H = hand[(A[0] - tx) * -fz + (A[2] - tz) * fx > 0 ? 0 : 1]; double d = Math.hypot(A[0] - tx, A[2] - tz), g = Math.atan2(A[2] - tz, A[0] - tx), come = ease((age - 3 - d * .30 - 7 * rnd(i, 24)) / 9); if (come <= 0) continue; int rgb = tint(i), id = i; boolean foe = i * 3 + 2 < foes.length;
            double sag = (1.6 + d * .22) * (1 - .93 * tight) * (.6 + .8 * rnd(i, 25)), hum = .05 * tight * (1 - lift) * Math.sin(clock * 2.6 + i), turn = (i % 2 == 0 ? 1 : -1) * (.6 + 1.8 * rnd(i, 26));
            Way way = s -> { // from the hand to where it holds; later from the star down to the same place
                double[] q = mixed(H, A, s); q[1] += Math.sin(Math.PI * s) * (sag + hum); if (lift <= 0) return q; double e = 1 - s, r = d * Math.pow(s, 2.1) * (1 - .35 * lift * e) + .5 * e, w = g + turn * e * 1.5 + clock * .012 * e; double[] o = p(tx + Math.cos(w) * r, A[1] + (ty + top - A[1]) * Math.pow(e, .62 + .25 * rnd(id, 27)), tz + Math.sin(w) * r); return mixed(q, o, ease(lift * 2)); };
            double beat = tight * .5 + .5; cord(way, s -> s > come ? 0 : al * beat * (.34 + .66 * Math.pow(.5 + .5 * Math.sin(s * 14 + clock * .6 + id), 4)), 20, .022 + .0009 * d + .03 * lift + (foe ? .014 : 0), mix(VIOLET, rgb, .25 + .65 * tight));
            if (come >= 1) { dot(A[0], A[1] + .1, A[2], .9, .5, rgb, al * (.4 + .5 * tight)); flat(GlowMesh.LIGHT, NODE, A[0], A[1] + .07, A[2], .55, rgb, al * .8); if (foe) { double o = .9 + .25 * Math.sin(clock * .5 + i); dot(A[0], A[1], A[2], o * 1.3, o * 1.7, rgb, al * tight * .7); } }
            if (tight > .1) for (int j = 0; j < 5; j++) { double u = (clock * (.020 + .03 * lift) * (1 + .4 * rnd(i, 30 + j)) + rnd(i, 40 + j)) % 1; double[] P = way.at(1 - u * u * .98); double s = (.10 + .010 * d * (1 - lift) + .30 * lift) * (1 + .5 * rnd(i, 50 + j)); dot(P[0], P[1], P[2], s * 2.2, s * 2.2, rgb, al * tight * .7); dot(P[0], P[1], P[2], s * .8, s * .8, WHITE, al * tight); }
        }
        // what is pulled out of the ground, everywhere, not only where a string is
        for (int i = 0, n = many(170); i < n; i++) { double e = (clock * (.012 + .012 * rnd(i, 61)) + rnd(i, 62)) % 1, g = rnd(i, 63) * 6.2832 + e, d = 4 + 56 * Math.sqrt(rnd(i, 64)) * (1 - .3 * e * lift), y = e * (3 + 9 * rnd(i, 65)) * (1 + 7 * lift), s = .06 + .0032 * d; dot(tx + Math.cos(g) * d, ty + .2 + y, tz + Math.sin(g) * d, s * 1.8, s * (1.8 + 5 * lift), TINT[i % TINT.length], al * tight * Math.sin(Math.PI * e) * .9); }
        for (int s = 0; s < 2; s++) { double k = al * ease(age / 8) * (1 - lift); dot(hand[s][0], hand[s][1], hand[s][2], .7, .7, VIOLET, k); dot(hand[s][0], hand[s][1], hand[s][2], .25, .25, WHITE, k); }
        runes(tx, ty + .09, tz, 6.5 * ease(age / 16), clock * .02, al * .9, VIOLET); ring(tx, ty + .1, tz, 3 + 50 * clamp(1 - (age % 22) / 22), .22, LILAC, al * tight * (1 - lift) * .55);
        if (lift > 0) { double w = .6 + 1.3 * lift; beam(LINE, p(tx, ty + 2, tz), p(tx, ty + top, tz), w * 2.4, VIOLET, al * lift * .4, al * lift * .7); beam(LINE, p(tx, ty + 2, tz), p(tx, ty + top, tz), w * .5, WHITE, al * lift * .5, al * lift); }
    }
    /** What those on the ground see of it: a star over the clouds, and then it comes down. */
    private void star(boolean all, double drop) {
        double come = all ? ease((age - WORLD_RISE - 14) / 40) : ease(age / 6), small = ease((age - (all ? WORLD_HUSH : drop - 2)) / 12), fall = clamp((age - drop - 6) / (wait - drop - 6)), al = calm ? .6 : 1; if (come <= 0 || t >= 0) return;
        double y = ty + STAR - (STAR - .5) * Math.pow(fall, 2.4), r = 6.5 * come * (1 - .88 * small), beat = 1 + .05 * Math.sin(clock * .4);
        if (small < .9) { ball(tx, y, tz, r * beat, LILAC, al * (1 - small), al * .9 * (1 - small), .22 * al, clock * .02); for (int i = 0; i < 5; i++) ringed(p(tx, y, tz), r * (1.15 + .12 * i), i, TINT[i], al * come * (1 - small), .09); }
        dot(tx, y, tz, r * 3.2, r * 3.2, VIOLET, al * .6 * come); dot(tx, y, tz, r * 1.1 + .6, r * 1.1 + .6, WHITE, al * come); dot(tx, y, tz, 26 * come, .5, LILAC, al * come * .8); dot(tx, y, tz, .5, 18 * come, LILAC, al * come * .6);
        if (fall > 0) { double[] P = p(tx, y, tz), Q = p(tx, ty + STAR * (1 - .2 * fall), tz); beam(LINE, P, Q, 1.3, VIOLET, al, 0); beam(LINE, P, Q, .34, WHITE, al, 0); double lit = fall * fall; flat(GlowMesh.LIGHT, DOT, tx, ty + .1, tz, 34 * lit, LILAC, al * lit); ring(tx, ty + .12, tz, 26 * (1 - fall) + .3, .3, WHITE, al * fall); }
    }
    /** A ring that is wound around something, in its own plane. */
    private void ringed(double[] C, double r, int i, int rgb, double a, double w) {
        double ax = rnd(i, 81) * 6.2832, tilt = Math.acos(1 - 2 * ((i * .618 + .31) % 1)), spin = clock * (.02 + .03 * rnd(i, 82)) * (i % 2 == 0 ? 1 : -1), ux0 = Math.cos(ax + spin), uz0 = Math.sin(ax + spin), vx = -uz0 * Math.cos(tilt), vy = Math.sin(tilt), vz = ux0 * Math.cos(tilt);
        cord(s -> { double g = s * 6.2832, c = Math.cos(g) * r, d = Math.sin(g) * r; return p(C[0] + ux0 * c + vx * d, C[1] + vy * d, C[2] + uz0 * c + vz * d); }, s -> a * (.25 + .75 * Math.pow(.5 + .5 * Math.sin(s * 12.57 - clock * .35 + i), 3)), 40, w, rgb);
    }

    // ---- it opens ----
    private void opens(Circuit floor) {
        int spread = spread(Strike.WORLD); double front = R * front(Strike.WORLD, (t + 1) / spread), leave = spread + 14, a = 1 - ease((t - leave) / 44), hot = calm ? .5 : 1, flash = 1 - ease((t - 2) / 22), push = 1 - ease((t - 20) / (spread - 20.0)), near = Math.sqrt((camX - tx) * (camX - tx) + (camY - ty) * (camY - ty) + (camZ - tz) * (camZ - tz)), in = clamp((front - near) / 12), thin = 1 - .75 * in;
        if (floor != null) crawl(floor, front + R * .28, front * .98, 2, 1.1 * (1 - ease((t - spread + 12) / 14)), .06 + R * .0022); // only ahead of it: behind it there is no ground any more
        torn(front, spread, leave);
        if (a > 0) {
            double full = a * thin, clear = full * (1 - .82 * ease((t - 26) / 44)); // it clears, so that one sees what hangs in it
            ball(tx, ty - R * .04, tz, front, LILAC, .95 * full, .25 * full + .6 * clear, .05 * clear, clock * .010); ball(tx, ty - R * .04, tz, front * .86, VIOLET, .8 * clear, .9 * clear, .07 * clear, -clock * .016); ball(tx, ty - R * .04, tz, front * .55, PINK, .5 * clear, .6 * clear, .10 * clear, clock * .022);
            // the same strings, now around it: they hold it for a moment, and it grows through them
            for (int i = 0, n = many(16); i < n; i++) ringed(p(tx, ty - R * .04, tz), front * (1.012 + .004 * (i % 3)), i, TINT[i % TINT.length], a * .95, .10 + R * .0028);
            dot(tx, ty + front * .2, tz, front * 1.3 + 4, front * .9 + 4, WHITE, .62 * hot * (1 - ease((t - 50) / 70)) * thin); dot(tx, ty, tz, front * 2.1, front * .8, VIOLET, .5 * a * thin);
            burn(tx, ty, tz, front, front * .08 + 3, 140, a); wave(tx, ty, tz, front * 1.01, (1.5 + R * .06) * push * a, 3 + R * .07, a * clamp(push * 1.5));
        }
        double up = (1 - ease((t - 60) / 80)) * hot; double[] F = p(tx, ty - 2, tz), T = p(tx, ty + 420, tz); beam(LINE, F, T, 2 + front * .30, VIOLET, up, up * .5); beam(LINE, F, T, .8 + front * .09, WHITE, up, up * .6);
        slit(p(tx, ty + 2, tz), 130 * flash + 1, 2.2 * flash, LILAC, hot * flash);
        for (int i = 0; i < 4; i++) { double e = clamp((t - i * 20) / 54), o = 1 - (1 - e) * (1 - e) * (1 - e); if (e <= 0 || e >= 1) continue; ring(tx, ty + 1, tz, R * (.2 + 1.5 * o), R * .05 * (1 - e) + .3, i % 2 == 0 ? LILAC : WHITE, (1 - e) * .9); halo(tx, ty + 26 + 34 * i, tz, R * (.12 + (1.25 - .14 * i) * o), .4 + R * .006 * (1 - e), 1 - e); }
        for (int i = 0, n = many(170); cosmeticDebris && i < n; i++) { double at = .08 + .9 * Math.sqrt(rnd(i, 91)), e = t - born(at) * spread; if (e < 0 || e > 76) continue; double g = rnd(i, 92) * 6.2832, d = R * at + (.3 + .8 * rnd(i, 93)) * (.5 + R / 140) * e, y = ty + (.7 + .9 * rnd(i, 94)) * (.6 + R / 150) * e - .021 * e * e; if (y > ty - 6) block(tx + Math.cos(g) * d, y, tz + Math.sin(g) * d, (.7 + 1.9 * rnd(i, 95)) * (.6 + R / 150), e * .09 + i, e * .07, i % 3 == 0 ? 0x4A3A2C : i % 3 == 1 ? 0x55504E : 0x3A5A2A, Math.min(1, (76 - e) / 14)); }
        // what was taken comes down again, in all its colors, on what is left
        for (int i = 0, n = many(260); i < n; i++) { double e = (t - leave + 34 - 46 * rnd(i, 96)) / (62 + 30 * rnd(i, 97)); if (e <= 0 || e >= 1) continue; double g = rnd(i, 98) * 6.2832 + .5 * e, d = R * Math.sqrt(rnd(i, 99)), y = ty + 70 * (1 - e) * (.4 + .6 * rnd(i, 100)) - R * .08, s = .35 + R * .013 * rnd(i, 101), k = Math.sin(Math.PI * e); beam(STREAK, p(tx + Math.cos(g) * d, y, tz + Math.sin(g) * d), p(tx + Math.cos(g) * d, y + 9 * s, tz + Math.sin(g) * d), s * .3, TINT[i % TINT.length], k * .8, 0); dot(tx + Math.cos(g) * d, y, tz + Math.sin(g) * d, s, s, TINT[i % TINT.length], k); dot(tx + Math.cos(g) * d, y, tz + Math.sin(g) * d, s * .35, s * .35, WHITE, k); }
    }
    /** Whole pieces of the land come loose where it passes and hang on his strings; when it ends, they become light as well. */
    private void torn(double front, int spread, double leave) {
        if (!cosmeticDebris) return; double high = R * 1.5, hot = calm ? .7 : 1;
        for (int i = 0; i < 26; i++) {
            double at = .22 + .72 * Math.sqrt((i + .5) / 26), g = i * 2.39996 + .5 * rnd(i, 151), e = t - born(at) * spread; if (e < 0) continue; double go = 1 - Math.pow(1 - clamp(e / 95), 2.2), left = 1 - ease((t - leave - 14 * rnd(i, 152)) / 26); if (left <= 0) continue;
            double d = R * at * (1 + .10 * go), y = ty + go * R * (.22 + .50 * rnd(i, 153)) + .6 * Math.sin(clock * .05 + i), spin = .3 * i + e * .010 * (rnd(i, 154) - .5) * 4, size = (1.0 + R * .016 * (.6 + .8 * rnd(i, 155))) * left, x = tx + Math.cos(g) * d, z = tz + Math.sin(g) * d, cs = Math.cos(spin), sn = Math.sin(spin); int rgb = TINT[i % TINT.length];
            for (int j = 0; j < 9; j++) { int a = j % 3 - 1, b = j / 3 - 1, deep = 1 + (int) (2.4 * rnd(i * 9 + j, 156)) + (a == 0 && b == 0 ? 1 : 0); if (a != 0 && b != 0 && rnd(i * 9 + j, 157) < .45) continue; for (int q = 0; q < deep; q++) { double u = a * size, w = b * size; block(x + u * cs + w * sn, y - q * size, z - u * sn + w * cs, size, spin, 0, mix(q == 0 ? 0x5C9A3C : q == 1 ? 0x7A5638 : 0x77757A, rgb, .10 + .7 * (1 - left)), 1); } }
            double[] P = p(x, y + size * .5, z), T = p(tx + Math.cos(g) * d * .12, ty + high, tz + Math.sin(g) * d * .12); int id = i; cord(s -> { double[] q = mixed(P, T, s); q[1] -= Math.sin(Math.PI * s) * 4; return q; }, s -> hot * left * clamp(e / 8) * (1 - .6 * s) * (.4 + .6 * Math.pow(.5 + .5 * Math.sin(s * 18 - clock * .5 + id), 3)), 14, .07 + R * .0016, rgb); dot(x, y - size, z, size * 4, size * 3, rgb, hot * .45 * left);
        }
    }
    private static double born(double part) { double lo = 0, hi = 1; for (int i = 0; i < 12; i++) { double m = (lo + hi) / 2; if (front(Strike.WORLD, m) < part) lo = m; else hi = m; } return hi; }

    // ---- out there ----
    private void out(boolean all) {
        double[] me = p(tx, ty + AlmightyCamera.HIGH, tz); earth = p(tx, me[1] - AlmightyCamera.DEEP, tz); ex = p(Math.cos(.62), 0, Math.sin(.62)); ez = p(-Math.sin(.62), 0, Math.cos(.62)); double al = calm ? .65 : 1;
        sky(); world();
        double[] back = unit(me[0] - camX, me[1] + 1 - camY, me[2] - camZ); double[] halo = add(p(me[0], me[1] + 1.1, me[2]), back, 1.2); dot(halo[0], halo[1], halo[2], 2.6, 3.1, VIOLET, .55 * al); dot(halo[0], halo[1], halo[2], 1.1, 1.7, LILAC, .5 * al); // so that one sees him before the black
        double drop = wait - lead(Strike.WORLD), cut = 1 - ease((age - WORLD_HUSH) / 9), small = ease((age - WORLD_HUSH) / 13), full = ease((age - WORLD_SPACE + 26) / 110), s = AlmightyCamera.HALF; double[] Q = add(me, p(0, 1, 0), BALL), top = add(earth, p(0, 1, 0), s);
        if (t < 0) {
            if (cut > 0) for (int i = 0, n = many(46); i < n; i++) { // the whole world hangs on them
                double g = i * 2.39996, h = 1 - 1.15 * (i + .5) / n; double[] P = on(unit(Math.cos(g) * Math.sqrt(Math.max(.02, 1 - h * h)), h, Math.sin(g) * Math.sqrt(Math.max(.02, 1 - h * h))), 1.005); double come = ease((age - WORLD_SPACE + 12 - 20 * rnd(i, 24)) / 14), bow = 5 + 9 * rnd(i, 25); int rgb = tint(i), id = i; double ox = (P[0] - tx), oz = (P[2] - tz), l = Math.hypot(ox, oz) + 1e-6;
                Way way = k -> { double[] q = mixed(P, Q, k); double o = Math.sin(Math.PI * Math.pow(k, .8)) * bow * (1 - k * .55), w = .8 * k * (id % 2 == 0 ? 1 : -1); q[0] += (ox * Math.cos(w) - oz * Math.sin(w)) / l * o; q[2] += (ox * Math.sin(w) + oz * Math.cos(w)) / l * o; return q; };
                cord(way, k -> k > come ? 0 : hidden(way.at(k)) ? 0 : al * cut * (.30 + .70 * Math.pow(.5 + .5 * Math.sin(k * 16 - clock * .55 + id), 4)), 22, .07 * (.6 + .6 * rnd(i, 26)), mix(rgb, LILAC, .2));
                for (int j = 0; j < 4; j++) { double u = (clock * .022 * (1 + .5 * rnd(i, 30 + j)) + rnd(i, 40 + j)) % 1; if (u > come) continue; double[] B = way.at(u); if (hidden(B)) continue; double z = .16 * (1.4 - .9 * u); dot(B[0], B[1], B[2], z * 2.4, z * 2.4, rgb, al * cut * .8); dot(B[0], B[1], B[2], z * .8, z * .8, WHITE, al * cut); }
                if (!hidden(P)) dot(P[0], P[1], P[2], .7, .7, rgb, al * cut * come * .8);
            }
            double fly = clamp((age - drop) / 17), r = (.5 + 2.6 * full) * (1 - .955 * small), beat = 1 + .03 * Math.sin(clock * .7), say = 0; for (int at : new int[] {WORLD_I, WORLD_AM, WORLD_NAME}) say = Math.max(say, Math.exp(-Math.max(0, age - at) / 5) * (age >= at ? 1 : 0));
            double[] hand = p(me[0] + fx * .80 - fz * .28, me[1] + 1.42, me[2] + fz * .80 + fx * .28), C = mixed(Q, hand, ease((age - WORLD_HUSH - 6) / 10)); if (fly > 0) C = mixed(hand, top, Math.pow(fly, 2.2));
            if (small < .97) { int n = 5 + (int) (20 * full); ball(C[0], C[1], C[2], r * beat, LILAC, al * .8, al * .9, .10 * al, clock * .025); ball(C[0], C[1], C[2], r * .72, TINT[(int) (clock / 9) % 5], .25 * al, .8 * al, .10 * al, -clock * .04); for (int i = 0; i < n; i++) ringed(C, r * (1.03 + .05 * rnd(i, 83)) * (1 + .22 * say), i, TINT[i % TINT.length], al * (1 - small * .5), .022 + .016 * r * .4); }
            dot(C[0], C[1], C[2], r * 2.3 + .25, r * 2.3 + .25, VIOLET, al * .55); dot(C[0], C[1], C[2], r * .8 + .10, r * .8 + .10, WHITE, al * .9); dot(C[0], C[1], C[2], r * (3.2 + 5 * say) + 1.4 * small, .05 + .10 * r, LILAC, al * (.6 + .4 * say));
            if (say > .02) { double q = 1 - say; halo(C[0], C[1], C[2], r * (1.2 + 5 * q), .03 + .05 * say, al * say); halo(me[0], me[1] + .05, me[2], 1 + 7 * q, .03 + .05 * say, al * say); }
            runes(me[0], me[1] - .12, me[2], 2.3 * ease((age - WORLD_SPACE) / 18), clock * .025, al * .8, VIOLET);
            if (fly > 0) { beam(LINE, C, hand, .30 + .5 * fly, VIOLET, al, al * (1 - fly)); beam(LINE, C, hand, .08 + .14 * fly, WHITE, al, al * (1 - fly)); dot(C[0], C[1], C[2], 1.2 + 2 * fly, 1.2 + 2 * fly, LILAC, al); }
        } else {
            double q = clamp(t / AlmightyCamera.STRUCK), o = 1 - Math.pow(1 - q, 3), w = 1 - q, r = 2 + 11 * o; beam(LINE, top, add(me, p(0, 1, 0), 60), 1.6 * w + .2, VIOLET, al, al * .3); beam(LINE, top, add(me, p(0, 1, 0), 60), .5 * w + .06, WHITE, al, al * .4);
            ball(top[0], top[1], top[2], r, LILAC, al, al, .10 * al, clock * .03, (nx, ny, nz) -> ny < 0 ? 0 : 99); ball(top[0], top[1], top[2], r * .7, PINK, al * .7, al * .8, .16 * al, -clock * .04, (nx, ny, nz) -> ny < 0 ? 0 : 99); dot(top[0], top[1] + r * .3, top[2], r * 1.9, r * 1.3, WHITE, al * (.35 + .6 * w)); dot(top[0], top[1], top[2], 40 * w + 9, 24 * w + 6, VIOLET, al * .6);
            slit(top, 46 * w, .9 * w, LILAC, al * w); for (int i = 0; i < 4; i++) { double e = clamp((t - i * 7) / 30); if (e > 0 && e < 1) halo(top[0], top[1] + .6 + 1.5 * i, top[2], 3 + 27 * (1 - (1 - e) * (1 - e)), .12 + .30 * (1 - e), al * (1 - e)); }
            for (int i = 0; i < 15; i++) rift(i, 2.9 * ease(t / 34), al); for (int i = 0, n = many(70); i < n; i++) { double g = rnd(i, 111) * 6.2832, h = .15 + .9 * rnd(i, 112), v = t * (.35 + .55 * rnd(i, 113)); double[] D = unit(Math.cos(g), h, Math.sin(g)), A = add(top, D, v), B = add(top, D, v + 2.2); beam(STREAK, A, B, .22, TINT[i % TINT.length], 0, al * w); }
            runes(me[0], me[1] - .12, me[2], 2.3, clock * .025, al * .7 * w, VIOLET);
        }
        white(AlmightyCamera.flash(age, wait));
    }
    /** A crack of light that runs from where it was hit over the edge and down the sides. d: how far, in halves of the world. */
    private void rift(int i, double far, double al) {
        double g = i * 6.2832 / 15 + .3 * rnd(i, 121), d = .12; double[] last = null; for (int j = 0; j < 17 && d < far; j++) { double x = Math.cos(g) * d, z = Math.sin(g) * d, over = Math.max(0, Math.max(Math.abs(x), Math.abs(z)) - 1); double[] P = local(Math.max(-1, Math.min(1, x)) * 1.006, 1.006 - over, Math.max(-1, Math.min(1, z)) * 1.006); if (over > 1.9) return;
            if (last != null && !hidden(last) && !hidden(P)) { double k = al * (1 - .28 * d); beam(LINE, last, P, .75, VIOLET, k, k); beam(LINE, last, P, .22, WHITE, k, k); if (rnd(i * 31 + j, 122) < .45) { double b = g + (rnd(i * 31 + j, 123) < .5 ? 1 : -1) * .8, e = d + .30; double[] S = local(Math.max(-1, Math.min(1, x + Math.cos(b) * .3)) * 1.006, 1.006 - over - (over > 0 ? .25 : 0), Math.max(-1, Math.min(1, z + Math.sin(b) * .3)) * 1.006); if (!hidden(S)) beam(LINE, P, S, .34, LILAC, k, k * .2); } }
            last = P; d += .17; g += (rnd(i * 31 + j, 124) - .5) * .55 / Math.max(.5, d); }
    }
    private double[] local(double x, double y, double z) { double s = AlmightyCamera.HALF; return p(earth[0] + (ex[0] * x + ez[0] * z) * s, earth[1] + y * s, earth[2] + (ex[2] * x + ez[2] * z) * s); }
    /** Where that direction leaves the cube. */
    private double[] on(double[] d, double k) { double x = d[0] * ex[0] + d[2] * ex[2], z = d[0] * ez[0] + d[2] * ez[2], m = k / Math.max(Math.abs(d[1]), Math.max(Math.abs(x), Math.abs(z))); return local(x * m, d[1] * m, z * m); }
    /** Whether the world is in front of it. */
    private boolean hidden(double[] P) {
        double lo = 0, hi = .996; double[] o = p(camX - earth[0], camY - earth[1], camZ - earth[2]), d = p(P[0] - camX, P[1] - camY, P[2] - camZ); double[][] ax = {ex, p(0, 1, 0), ez};
        for (double[] n : ax) { double a = o[0] * n[0] + o[1] * n[1] + o[2] * n[2], b = d[0] * n[0] + d[1] * n[1] + d[2] * n[2], s = AlmightyCamera.HALF * .998; if (Math.abs(b) < 1e-9) { if (Math.abs(a) > s) return false; continue; } double u = (-s - a) / b, v = (s - a) / b; lo = Math.max(lo, Math.min(u, v)); hi = Math.min(hi, Math.max(u, v)); }
        return lo < hi;
    }
    /** Black, and a lot of stars. */
    private void sky() {
        double[] E = p(camX, camY, camZ); int black = color(0x030208, 1); double r = 92;
        for (int j = 0; j < 8; j++) for (int i = 0; i < 16; i++) { double f = Math.PI * (j / 8.0 - .5), g = Math.PI * ((j + 1) / 8.0 - .5), u = i * Math.PI / 8, v = (i + 1) * Math.PI / 8; quad(GlowMesh.SOLID, FULL, globe(E, r, f, u), globe(E, r, g, u), globe(E, r, g, v), globe(E, r, f, v), 0, 1, black, black, black, black); }
        for (int i = 0, n = Math.max(360, many(900)); i < n; i++) { double g = rnd(i, 131) * 6.2832, h = rnd(i, 132) * 2 - 1; if (i % 3 == 0) h = .35 * Math.sin(g + .8) + .16 * h; double k = Math.sqrt(1 - h * h), w = .07 + .30 * Math.pow(rnd(i, 133), 5); double[] P = add(E, p(Math.cos(g) * k, h, Math.sin(g) * k), r * .96); int c = color(mix(0x0C0A18, i % 7 == 0 ? 0xFFD8B0 : i % 5 == 0 ? 0xC8B0FF : 0xF4F6FF, (.45 + .55 * rnd(i, 134)) * (.85 + .15 * Math.sin(clock * .3 + i))), 1);
            quad(GlowMesh.SOLID, FULL, add(add(P, p(rx, ry, rz), -w), p(ux, uy, uz), w), add(add(P, p(rx, ry, rz), -w), p(ux, uy, uz), -w), add(add(P, p(rx, ry, rz), w), p(ux, uy, uz), -w), add(add(P, p(rx, ry, rz), w), p(ux, uy, uz), w), 0, 1, c, c, c, c); }
        for (int i = 0; i < 26; i++) { double g = i * 6.2832 / 26, h = .35 * Math.sin(g + .8) + .10 * (rnd(i, 135) - .5), k = Math.sqrt(1 - h * h); double[] P = add(E, p(Math.cos(g) * k, h, Math.sin(g) * k), r * .9); if (hidden(P)) continue; double w = 15 + 13 * rnd(i, 136); dot(P[0], P[1], P[2], w * 1.5, w * .8, i % 3 == 0 ? 0x5A3CC8 : i % 3 == 1 ? 0x3A58C8 : 0xA04890, .13); }
    }
    private static double[] globe(double[] c, double r, double f, double g) { return p(c[0] + Math.cos(g) * Math.cos(f) * r, c[1] + Math.sin(f) * r, c[2] + Math.sin(g) * Math.cos(f) * r); }
    /** The world as it would look from out there in this game: a cube. Land, sea, ice and clouds; where the strings pull, its colors pale. */
    private void world() {
        int n = 18; double s = AlmightyCamera.HALF, pale = .55 * ease((age - WORLD_SPACE) / 150) * (t < 0 ? 1 : 0), red = t < 0 ? 0 : ease(t / 40); double[] sun = unit(.45, .80, .40); double[][] ax = {ex, p(0, 1, 0), ez}; double[] cam = p(camX - earth[0], camY - earth[1], camZ - earth[2]);
        for (int layer = 0; layer < 2; layer++) for (int f = 0; f < 6; f++) { int k = f / 2; double sign = f % 2 == 0 ? 1 : -1, big = layer == 0 ? 1 : 1.035; double[] N = ax[k]; if ((cam[0] * N[0] + cam[1] * N[1] + cam[2] * N[2]) * sign <= s * big) continue; double lit = .38 + .72 * Math.max(0, (N[0] * sun[0] + N[1] * sun[1] + N[2] * sun[2]) * sign);
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) { double u = (i + .5) / n * 2 - 1, v = (j + .5) / n * 2 - 1; double[] q = new double[3]; q[k] = sign; q[(k + 1) % 3] = u; q[(k + 2) % 3] = v; double g = rnd(f * 700 + i * 26 + j, 141), h = BusterScenes.wave3(q[0] * 1.15 + .9, q[1] * 1.1 + .35, q[2] * 1.15 - .7, 3) + .22; int c;
                if (layer == 1) { if (BusterScenes.wave3(q[0] * 1.5 + clock * .004, q[1] * 1.9, q[2] * 1.5, 9) < .62) continue; c = 0xFFFFFF; }
                else c = q[1] < -.88 ? 0xF0F6FA : h > .34 ? h > 1.05 ? mix(0x8A8A86, 0xA09A90, g) : h > .50 ? mix(0x4E8A34, 0x6AA844, g) : mix(0xD8C88A, 0xE4D69C, g) : h < -.7 ? mix(0x1E46A0, 0x2450AE, g) : mix(0x2C66C8, 0x3A78D8, g);
                if (pale > 0) { int grey = (int) ((c >> 16 & 255) * .3 + (c >> 8 & 255) * .55 + (c & 255) * .15); c = mix(c, grey << 16 | grey << 8 | grey, pale); } double near = Math.hypot(u, v) * (k == 1 && sign > 0 ? 1 : 9); if (red > 0 && near < 1.3 * red) c = mix(c, 0x1A0A2A, clamp((1.3 * red - near) * 4));
                int w = color(mix(0x04040C, c, Math.min(1, lit * (.90 + .14 * g))), layer == 0 ? 1 : .85); double a0 = -1 + 2.0 * i / n, a1 = -1 + 2.0 * (i + 1) / n, b0 = -1 + 2.0 * j / n, b1 = -1 + 2.0 * (j + 1) / n; quad(GlowMesh.SOLID, FULL, cell(k, sign, a0, b0, big), cell(k, sign, a1, b0, big), cell(k, sign, a1, b1, big), cell(k, sign, a0, b1, big), 0, 1, w, w, w, w); } }
    }
    private double[] cell(int k, double sign, double a, double b, double big) { double[] q = new double[3]; q[k] = sign * big; q[(k + 1) % 3] = a * big; q[(k + 2) % 3] = b * big; return local(q[0], q[1], q[2]); }
}
