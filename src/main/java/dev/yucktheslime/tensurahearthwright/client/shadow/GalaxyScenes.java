package dev.yucktheslime.tensurahearthwright.client.shadow;

import static dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.*;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

import java.util.ArrayList;
import java.util.List;

/**
 * The galaxy, the biggest of the Shadow Slime's attacks. His strings go out to everything around him, pull the energy out of it, each in its own color, and drag all of it
 * up into space. There it is wound into one ball over his head while he speaks; it becomes one point in his hand, and he lets go. Everybody else sees the
 * same from the ground: a star that was not there before, and then it falls. No Minecraft in here.
 */
public final class GalaxyScenes extends GlowPieces {
    /** What the energies look like: leaf, sun, water, fire, air, and his own. */
    private static final int[] TINT = {0x6CFF8A, 0xFFC64E, 0x58D8FF, 0xFF6448, 0xF2F6FF, LILAC};
    /** His strings, and what runs along them: only his own light. Loose balls in many colors look like spirits. */
    private static final int[] TONE = {VIOLET, LILAC, 0x9A6CFF, PINK, 0xE0B8FF};
    /** Who is caught: x, y, z of the middle, width and height, where they are now. Out there they are drawn at {@link GalaxyCamera#hung}. */
    public double[][] caught = new double[0][];
    /** How high the star stands for those on the ground. */
    private static final double STAR = 112, BALL = 5.9;
    /** Whether the viewer is out there with him. */
    public boolean space;
    /** Whether it is a film for them at all: then a cut goes through white. */
    public boolean film;
    private double[] ex, ez; private double[] earth; private double wait, age;

    public GalaxyScenes(GlowMesh mesh) { super(mesh); }

    public void draw(LegendVfxCue c, Circuit floor, double now) {
        age = now; wait = c.height(); double lead = lead(Strike.GALAXY); life = c.life(); if (age < 0 || age >= life) return;
        clock = age; seed = c.seed(); tx = c.tx(); ty = c.ty(); tz = c.tz(); R = Math.max(8, c.radius()); hh = Math.max(.6, c.holderHeight()); fx = Math.cos(Math.toRadians(c.yaw())); fz = Math.sin(Math.toRadians(c.yaw()));
        boolean all = wait > lead + 2; double drop = wait - lead; t = age - wait;
        if (space) { out(all); return; }
        veil(tx, ty, tz, R + 260, .62 * (all ? ease(age / 40) : ease(age / 12)) * (1 - ease((t - 120) / 60)));
        if (all && age < drop + 12) strings(floor, c.points());
        star(all, drop);
        if (t >= 0) opens();
        white(film ? GalaxyCamera.flash(age, wait) : t < 0 ? 0 : .8 * Math.max(0, 1 - t / 6) * clamp(1.6 - dist(p(camX, camY, camZ), p(tx, ty, tz)) / (R * 2)));
    }

    // ---- small things ----
    private static double[] add(double[] a, double[] d, double k) { return p(a[0] + d[0] * k, a[1] + d[1] * k, a[2] + d[2] * k); }
    private static double[] mixed(double[] a, double[] b, double k) { return p(a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k); }
    private static double dist(double[] a, double[] b) { return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])); }
    private static double[] unit(double x, double y, double z) { double l = Math.sqrt(x * x + y * y + z * z) + 1e-12; return p(x / l, y / l, z / l); }
    private int tint(int i) { return TONE[(int) (rnd(i, 7) * TONE.length) % TONE.length]; }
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
        List<double[]> out = new ArrayList<>(); for (double[] q : caught) for (int j = 0; j < STRINGS; j++) { double g = j * 6.2832 / STRINGS + 1.1 * rnd(j, 28), h = ((j + .5) / STRINGS - .5) * .8; out.add(p(q[0] + Math.cos(g) * q[3] * .52, q[1] + h * q[4], q[2] + Math.sin(g) * q[3] * .52)); } int most = out.size() + many(caught.length > 0 ? 14 : 40);
        int sides = Math.max(8, most - out.size()); double[][] best = new double[sides][]; double[] how = new double[sides]; // one on every side, as far as there is a line
        if (floor != null) for (Circuit.Line l : floor.lines) { float[] q = l.p(); for (int j = 0; j < l.far().length; j += 2) { double x = q[j * 3] - tx, z = q[j * 3 + 2] - tz, d = Math.hypot(x, z); int k = (int) ((Math.atan2(z, x) / 6.2832 + 1) * sides) % sides; double off = 1 / (1 + Math.abs(d - 7 - 46 * rnd(k, 21))); if (d > 4 && off > how[k]) { how[k] = off; best[k] = p(q[j * 3], q[j * 3 + 1], q[j * 3 + 2]); } } }
        for (int k = 0; k < sides; k++) if (best[k] != null) out.add(best[k]); else { double g = (k + rnd(k, 22)) * 6.2832 / sides, d = 6 + 12 * rnd(k, 23); out.add(p(tx + Math.cos(g) * d, ty + .1, tz + Math.sin(g) * d)); }
        return out.toArray(new double[0][]);
    }
    private void strings(Circuit floor, double[] foes) {
        double drop = wait - lead(Strike.GALAXY), cut = 1 - ease((age - GALAXY_HUSH) / 10), tight = ease((age - GALAXY_PULL + 6) / 12), lift = ease((age - GALAXY_RISE) / 24), al = cut * (calm ? .7 : 1); if (al <= 0) return; double[][] at = holds(floor, foes);
        double top = (STAR - 1.5) * lift + 1.5; double[][] hand = {p(tx - fz * .95, ty + hh * .80, tz + fx * .95), p(tx + fz * .95, ty + hh * .80, tz - fx * .95)}; double[] star = p(tx, ty + STAR, tz);
        crawl(floor, 1 + 60 * ease(age / 40), 0, -1, .55 * al, .04);
        for (int i = 0; i < at.length; i++) {
            double[] A = at[i], H = hand[(A[0] - tx) * -fz + (A[2] - tz) * fx > 0 ? 0 : 1]; double d = Math.hypot(A[0] - tx, A[2] - tz), g = Math.atan2(A[2] - tz, A[0] - tx), come = ease((age - 3 - Math.min(20, d * .30) - 7 * rnd(i, 24)) / 9); if (come <= 0) continue; int rgb = tint(i), id = i; boolean foe = i < caught.length * STRINGS;
            double sag = (1.6 + d * .22) * (1 - .93 * tight) * (.6 + .8 * rnd(i, 25)), hum = .05 * tight * (1 - lift) * Math.sin(clock * 2.6 + i), turn = (i % 2 == 0 ? 1 : -1) * (.6 + 1.8 * rnd(i, 26));
            Way way = s -> { // from the hand to where it holds; later from the star down to the same place
                double[] q = mixed(H, A, s); q[1] += Math.sin(Math.PI * s) * (sag + hum); if (lift <= 0) return q; double e = 1 - s, r = d * Math.pow(s, 2.1) * (1 - .35 * lift * e) + .5 * e, w = g + turn * e * 1.5 + clock * .012 * e; double[] o = p(tx + Math.cos(w) * r, A[1] + (ty + top - A[1]) * Math.pow(e, .62 + .25 * rnd(id, 27)), tz + Math.sin(w) * r); return mixed(q, o, ease(lift * 2)); };
            double beat = tight * .5 + .5; cord(way, s -> s > come ? 0 : al * beat * (.34 + .66 * Math.pow(.5 + .5 * Math.sin(s * 14 + clock * .6 + id), 4)), 20, .022 + .0009 * d + (foe ? .03 * lift + .012 : .008 * lift), rgb);
            if (come >= 1 && !foe) flat(GlowMesh.LIGHT, NODE, A[0], A[1] + .07, A[2], .45, rgb, al * .6);
            if (tight > .1) for (int j = 0; j < (foe ? 3 : 1); j++) { double u = (clock * (.020 + .03 * lift) * (1 + .4 * rnd(i, 30 + j)) + rnd(i, 40 + j)) % 1, k = 1 - u * u * .98; double w = (.035 + .003 * d * (1 - lift) + .07 * lift), b = al * tight * Math.sin(Math.PI * Math.min(1, u * 1.1)); double[] P = way.at(k), Q = way.at(Math.min(1, k + .07)); beam(STREAK, P, Q, w * 3.2, rgb, b, 0); beam(STREAK, P, Q, w, WHITE, b, 0); }
        }
        for (int i = 0; i < caught.length; i++) { double d = Math.hypot(caught[i][0] - tx, caught[i][2] - tz); bound(p(caught[i][0], caught[i][1], caught[i][2]), caught[i][3], caught[i][4], i, al * ease((age - 14 - Math.min(20, d * .30)) / 10), .020 + .0006 * d); }
        // what is pulled out of the ground: thin lines that go up, nothing that flies around
        for (int i = 0, n = many(90); i < n; i++) { double e = (clock * (.012 + .012 * rnd(i, 61)) + rnd(i, 62)) % 1, g = rnd(i, 63) * 6.2832 + e, d = 4 + 56 * Math.sqrt(rnd(i, 64)) * (1 - .3 * e * lift), y = e * (3 + 9 * rnd(i, 65)) * (1 + 7 * lift), s = .03 + .0011 * d; double[] P = p(tx + Math.cos(g) * d, ty + .2 + y, tz + Math.sin(g) * d); beam(STREAK, P, p(P[0], P[1] + 1.2 + 5 * lift, P[2]), s, TONE[i % TONE.length], 0, al * tight * Math.sin(Math.PI * e) * .7); }
        for (int s = 0; s < 2; s++) { double k = al * ease(age / 8) * (1 - lift); dot(hand[s][0], hand[s][1], hand[s][2], .7, .7, VIOLET, k); dot(hand[s][0], hand[s][1], hand[s][2], .25, .25, WHITE, k); }
        runes(tx, ty + .09, tz, 6.5 * ease(age / 16), clock * .02, al * .9, VIOLET); ring(tx, ty + .1, tz, 3 + 50 * clamp(1 - (age % 22) / 22), .22, LILAC, al * tight * (1 - lift) * .55);
        if (lift > 0) { double w = .6 + 1.3 * lift; beam(LINE, p(tx, ty + 2, tz), p(tx, ty + top, tz), w * 2.4, VIOLET, al * lift * .4, al * lift * .7); beam(LINE, p(tx, ty + 2, tz), p(tx, ty + top, tz), w * .5, WHITE, al * lift * .5, al * lift); }
    }
    private static final int STRINGS = 5;
    /** Strings wound tight around somebody: they go around the body from the feet to the head, both ways, and cut in a little with every beat. */
    private void bound(double[] C, double wide, double high, int i, double a, double w) {
        if (a <= .01) return; double r = Math.max(.35, wide * .62) * (1 - .05 * Math.sin(clock * .6 + i)), h = Math.max(.5, high * .84);
        for (int q = 0; q < 2; q++) { double way = q == 0 ? 1 : -1, at = rnd(i, 161 + q) * 6.2832; cord(s -> { double g = at + way * (s * 6.2832 * 2.6 + clock * .03); return p(C[0] + Math.cos(g) * r, C[1] + (s - .5) * h, C[2] + Math.sin(g) * r); }, s -> a * (.45 + .55 * Math.pow(.5 + .5 * Math.sin(s * 15 - clock * .5 + i), 3)), 38, w, q == 0 ? LILAC : VIOLET); }
    }
    /** What those on the ground see of it: a star over the clouds, and then it comes down. */
    private void star(boolean all, double drop) {
        double come = all ? ease((age - GALAXY_RISE - 14) / 40) : ease(age / 6), small = ease((age - (all ? GALAXY_HUSH : drop - 2)) / 12), fall = 0, al = calm ? .6 : 1; if (come <= 0 || t >= 0) return;
        double y = ty + STAR - (STAR - .5) * Math.pow(fall, 2.4), r = 6.5 * come * (1 - .88 * small), beat = 1 + .05 * Math.sin(clock * .4);
        if (small < .9) { ball(tx, y, tz, r * beat, LILAC, al * (1 - small), al * .9 * (1 - small), .22 * al, clock * .02); for (int i = 0; i < 5; i++) ringed(p(tx, y, tz), r * (1.15 + .12 * i), i, TINT[i], al * come * (1 - small), .09); }
        dot(tx, y, tz, r * 3.2, r * 3.2, VIOLET, al * .6 * come); dot(tx, y, tz, r * 1.1 + .6, r * 1.1 + .6, WHITE, al * come); dot(tx, y, tz, 26 * come, .5, LILAC, al * come * .8); dot(tx, y, tz, .5, 18 * come, LILAC, al * come * .6);
        if (all && age > GALAXY_BURST) { double b = ease((age - GALAXY_BURST) / 4); net(p(tx, ty + STAR, tz), p(1, 0, 0), p(0, 0, 1), p(0, 1, 0), 9, 330 * Math.pow(clamp((age - GALAXY_BURST) / 48), 1.3), .12, al * b, .30, 64); } // his lines run over the whole sky
        if (fall > 0) { double[] P = p(tx, y, tz), Q = p(tx, ty + STAR * (1 - .2 * fall), tz); beam(LINE, P, Q, 1.3, VIOLET, al, 0); beam(LINE, P, Q, .34, WHITE, al, 0); double lit = fall * fall; flat(GlowMesh.LIGHT, DOT, tx, ty + .1, tz, 34 * lit, LILAC, al * lit); ring(tx, ty + .12, tz, 26 * (1 - fall) + .3, .3, WHITE, al * fall); }
    }
    /** A ring that is wound around something, in its own plane. */
    private void ringed(double[] C, double r, int i, int rgb, double a, double w) {
        double ax = rnd(i, 81) * 6.2832, tilt = Math.acos(1 - 2 * ((i * .618 + .31) % 1)), spin = clock * (.02 + .03 * rnd(i, 82)) * (i % 2 == 0 ? 1 : -1), ux0 = Math.cos(ax + spin), uz0 = Math.sin(ax + spin), vx = -uz0 * Math.cos(tilt), vy = Math.sin(tilt), vz = ux0 * Math.cos(tilt);
        cord(s -> { double g = s * 6.2832, c = Math.cos(g) * r, d = Math.sin(g) * r; return p(C[0] + ux0 * c + vx * d, C[1] + vy * d, C[2] + uz0 * c + vz * d); }, s -> a * (.25 + .75 * Math.pow(.5 + .5 * Math.sin(s * 12.57 - clock * .35 + i), 3)), 40, w, rgb);
    }

    // ---- it opens ----
    /** Nothing falls and nothing breaks: the whole sky lights up, and the light comes down on the land like rain. */
    private void opens() {
        double al = calm ? .5 : 1, flash = 1 - ease((t - 4) / 34), y = ty + STAR; double[] S = p(tx, y, tz); slit(S, 260 * flash + 1, 5 * flash, LILAC, al * flash); dot(tx, y, tz, 120 * flash, 90 * flash, VIOLET, al * flash); dot(tx, y, tz, 46 * flash, 40 * flash, WHITE, al * flash);
        net(S, p(1, 0, 0), p(0, 0, 1), p(0, 1, 0), 9, 330, .12, al * (1 - ease((t - 6) / 40)), .42, 64);
        for (int i = 0; i < 4; i++) { double e = clamp((t - i * 9) / 56), o = 1 - (1 - e) * (1 - e) * (1 - e); if (e > 0 && e < 1) halo(tx, y + 6 * i, tz, 12 + 250 * o, 1.6 * (1 - e) + .2, al * (1 - e)); }
        for (int i = 0, n = many(260); i < n; i++) { double e = (t - 16 - 70 * rnd(i, 96)) / (60 + 30 * rnd(i, 97)); if (e <= 0 || e >= 1) continue; double g = rnd(i, 98) * 6.2832 + .4 * e, d = 84 * Math.sqrt(rnd(i, 99)), h = ty + 64 * (1 - e) * (.5 + .5 * rnd(i, 100)), q = .10 + .012 * d, k = al * Math.sin(Math.PI * e); double[] P = p(tx + Math.cos(g) * d, h, tz + Math.sin(g) * d); beam(STREAK, P, p(P[0], h + 9 * q, P[2]), q * .5, TONE[i % TONE.length], k, 0); beam(STREAK, P, p(P[0], h + 5 * q, P[2]), q * .18, WHITE, k, 0); }
    }

    // ---- out there ----
    private void out(boolean all) {
        double[] me = p(tx, ty + GalaxyCamera.HIGH, tz); earth = p(tx, me[1] - GalaxyCamera.DEEP, tz); ex = p(Math.cos(.62), 0, Math.sin(.62)); ez = p(-Math.sin(.62), 0, Math.cos(.62)); double al = calm ? .65 : 1;
        sky(); if (all && GalaxyCamera.away(age, wait)) { galaxy(al); white(GalaxyCamera.flash(age, wait)); return; } if (t < 0 && all) named(me, al); world();
        double[] back = unit(me[0] - camX, me[1] + 1 - camY, me[2] - camZ); double[] halo = add(p(me[0], me[1] + 1.1, me[2]), back, 1.2); dot(halo[0], halo[1], halo[2], 2.6, 3.1, VIOLET, .55 * al); dot(halo[0], halo[1], halo[2], 1.1, 1.7, LILAC, .5 * al); // so that one sees him before the black
        double drop = wait - lead(Strike.GALAXY), cut = 1 - ease((age - GALAXY_HUSH) / 9), small = ease((age - GALAXY_HUSH) / 13), full = ease((age - GALAXY_SPACE + 26) / 210), s = GalaxyCamera.HALF; double[] Q = add(me, p(0, 1, 0), BALL), top = add(earth, p(0, 1, 0), s);
        if (t < 0) {
            if (cut > 0) for (int i = 0, n = many(46); i < n; i++) { // the whole world hangs on them
                double g = i * 2.39996, h = 1 - 1.15 * (i + .5) / n; double[] P = on(unit(Math.cos(g) * Math.sqrt(Math.max(.02, 1 - h * h)), h, Math.sin(g) * Math.sqrt(Math.max(.02, 1 - h * h))), 1.005); double still = 1 - .72 * ease((age - GALAXY_LINES[1]) / 8) * (1 - ease((age - GALAXY_LINES[2]) / 8)), come = ease((age - GALAXY_SPACE + 12 - 20 * rnd(i, 24)) / 14), bow = 5 + 9 * rnd(i, 25); int rgb = tint(i), id = i; double ox = (P[0] - tx), oz = (P[2] - tz), l = Math.hypot(ox, oz) + 1e-6;
                Way way = k -> { double[] q = mixed(P, Q, k); double o = Math.sin(Math.PI * Math.pow(k, .8)) * bow * (1 - k * .55), w = .8 * k * (id % 2 == 0 ? 1 : -1); q[0] += (ox * Math.cos(w) - oz * Math.sin(w)) / l * o; q[2] += (ox * Math.sin(w) + oz * Math.cos(w)) / l * o; return q; };
                cord(way, k -> k > come ? 0 : hidden(way.at(k)) ? 0 : al * still * cut * (.30 + .70 * Math.pow(.5 + .5 * Math.sin(k * 16 - clock * .55 + id), 4)), 22, .07 * (.6 + .6 * rnd(i, 26)), mix(rgb, LILAC, .2));
                for (int j = 0; j < 4; j++) { double u = (clock * .022 * (1 + .5 * rnd(i, 30 + j)) + rnd(i, 40 + j)) % 1; if (u > come) continue; double[] B = way.at(u); if (hidden(B)) continue; double z = .05 * (1.4 - .9 * u); double[] D = way.at(Math.max(0, u - .05)); beam(STREAK, B, D, z * 3, rgb, al * still * cut * .9, 0); beam(STREAK, B, D, z, WHITE, al * cut, 0); }
            }
            for (int i = 0; i < caught.length; i++) { // everybody he caught hangs around him, and what they have goes up into the ball
                double[] o = GalaxyCamera.hung(i, caught.length, age, Math.toDegrees(Math.atan2(fz, fx))); double high = Math.min(3.4, caught[i][4]), wide = caught[i][3] * high / Math.max(.1, caught[i][4]); double[] C = p(me[0] + o[0], me[1] + o[1] + high / 2, me[2] + o[2]); if (age > GALAXY_BURST || hidden(C)) continue; double al2 = al * (age < GALAXY_HUSH ? 1 : 1 - ease((age - GALAXY_HUSH) / 16)); bound(C, wide, high, i, al2, .020);
                for (int j = 0; j < 4 && cut > 0; j++) { double g = j * 1.5708 + i, h = (j / 3.0 - .5) * high * .8; double[] A = p(C[0] + Math.cos(g) * wide * .6, C[1] + h, C[2] + Math.sin(g) * wide * .6); int id = i * 7 + j; double bow = .5 + .5 * rnd(id, 163); Way way = k -> { double[] q = mixed(A, Q, k); double b = Math.sin(Math.PI * k) * bow; q[0] += Math.cos(g) * b; q[2] += Math.sin(g) * b; return q; };
                    cord(way, k -> al * cut * (.35 + .65 * Math.pow(.5 + .5 * Math.sin(k * 11 - clock * .6 + id), 4)), 14, .020, tint(id)); double u = (clock * .035 + rnd(id, 164)) % 1; beam(STREAK, way.at(Math.min(1, u + .10)), way.at(u), .10, LILAC, al * cut, 0); beam(STREAK, way.at(Math.min(1, u + .10)), way.at(u), .035, WHITE, al * cut, 0); }
            }
            double fly = 0, r = (.5 + 2.6 * full) * (1 - .955 * small), beat = 1 + .03 * Math.sin(clock * .7), say = 0; for (int at : new int[] {GALAXY_I, GALAXY_AM, GALAXY_NAME}) say = Math.max(say, Math.exp(-Math.max(0, age - at) / 5) * (age >= at ? 1 : 0));
            double[] hand = p(me[0] + fx * .80 - fz * .28, me[1] + 1.42, me[2] + fz * .80 + fx * .28), C = mixed(Q, hand, ease((age - GALAXY_HUSH - 6) / 10)); if (fly > 0) C = mixed(hand, top, Math.pow(fly, 2.2));
            if (small < .97) { int n = 5 + (int) (20 * full); ball(C[0], C[1], C[2], r * beat, LILAC, al * .8, al * .9, .10 * al, clock * .025); ball(C[0], C[1], C[2], r * .72, TINT[(int) (clock / 9) % 5], .25 * al, .8 * al, .10 * al, -clock * .04); for (int i = 0; i < n; i++) ringed(C, r * (1.03 + .05 * rnd(i, 83)) * (1 + .22 * say), i, TINT[i % TINT.length], al * (1 - small * .5), .022 + .016 * r * .4); }
            dot(C[0], C[1], C[2], r * 2.3 + .25, r * 2.3 + .25, VIOLET, al * .55); dot(C[0], C[1], C[2], r * .8 + .10, r * .8 + .10, WHITE, al * .9); dot(C[0], C[1], C[2], r * (3.2 + 5 * say) + 1.4 * small, .05 + .10 * r, LILAC, al * (.6 + .4 * say));
            if (say > .02) { double q = 1 - say; halo(C[0], C[1], C[2], r * (1.2 + 5 * q), .03 + .05 * say, al * say); halo(me[0], me[1] + .05, me[2], 1 + 7 * q, .03 + .05 * say, al * say); }
            runes(me[0], me[1] - .12, me[2], 2.3 * ease((age - GALAXY_SPACE) / 18), clock * .025, al * .8, VIOLET);
            if (age > GALAXY_BURST - 1) { double go = Math.pow(clamp((age - GALAXY_BURST + 1) / 15), 1.6) * 88, b = ease((age - GALAXY_BURST + 1) / 3); net(C, p(1, 0, 0), p(0, 0, 1), p(0, 1, 0), 2.6, go, .75, al * b, .035, 90); dot(C[0], C[1], C[2], 4 * b, 4 * b, LILAC, al * b); slit(C, 16 * b, .10, LILAC, al * b); }
            if (fly > 0) { beam(LINE, C, hand, .30 + .5 * fly, VIOLET, al, al * (1 - fly)); beam(LINE, C, hand, .08 + .14 * fly, WHITE, al, al * (1 - fly)); dot(C[0], C[1], C[2], 1.2 + 2 * fly, 1.2 + 2 * fly, LILAC, al); }
        } else { // it is done. the last lines go out, and under him the world is as it was
            double left = 1 - ease((t - GalaxyCamera.SPENT) / 40); net(add(me, p(0, 1, 0), 1.3), p(1, 0, 0), p(0, 0, 1), p(0, 1, 0), 2.6, 80, .5, al * left * .8, .03, 60); runes(me[0], me[1] - .12, me[2], 2.3, clock * .025, al * (.3 + .5 * left), VIOLET);
            for (int i = 0, n = many(120); i < n; i++) { double g = rnd(i, 111) * 6.2832, d = 3 + 26 * rnd(i, 112), y = me[1] + 14 - ((clock * (.05 + .05 * rnd(i, 113)) + 30 * rnd(i, 114)) % 30); double[] P = p(me[0] + Math.cos(g) * d, y, me[2] + Math.sin(g) * d); if (!hidden(P)) beam(STREAK, P, add(P, p(0, 1, 0), .7), .035, TONE[i % TONE.length], al * .9, 0); }
        }
        white(GalaxyCamera.flash(age, wait));
    }
    /** What he names stands out there in the dark: a black hole, a dying star, a burst of gamma rays. When it turns out to be him, his light takes them too. */
    private void named(double[] me, double al) {
        double taken = ease((age - GALAXY_LINES[3] - 2) / 20); if (age < GALAXY_NAMED[0] || taken >= 1) return; double[] Q = add(me, p(0, 1, 0), BALL), E = p(camX, camY, camZ); double sx = -fz, sz = fx, small = 1 - taken; double[][] at = {{60, 7, -30}, {62, 15, 20}, {56, 20, 46}};
        for (int i = 0; i < 3; i++) {
            double e = age - GALAXY_NAMED[i]; if (e < 0) continue; double come = ease(e / 7); double[] C = mixed(p(me[0] + fx * at[i][0] + sx * at[i][2], me[1] + at[i][1], me[2] + fz * at[i][0] + sz * at[i][2]), Q, taken), L = unit(E[0] - C[0], E[1] - C[1], E[2] - C[2]), U = unit(L[2], 0, -L[0]), V = unit(L[1] * U[2] - L[2] * U[1], L[2] * U[0] - L[0] * U[2], L[0] * U[1] - L[1] * U[0]); double flash = Math.exp(-e / 4) * al; if (hidden(C)) continue;
            if (i == 0) { double r = 8.5 * come * small; int ink = color(0x000002, 1); for (int j = 0; j < 40; j++) { double g = j * 6.2832 / 40, h = (j + 1) * 6.2832 / 40; double[] A = add(add(C, U, Math.cos(g) * r), V, Math.sin(g) * r), B = add(add(C, U, Math.cos(h) * r), V, Math.sin(h) * r); quad(GlowMesh.SOLID, FULL, C, A, B, C, 0, 1, ink, ink, ink, ink); beam(LINE, add(C, U, Math.cos(g) * r * 1.05), add(C, U, Math.cos(g) * r * 1.05), 0, WHITE, 0, 0); double[] a1 = add(add(C, U, Math.cos(g) * r * 1.06), V, Math.sin(g) * r * 1.06), b1 = add(add(C, U, Math.cos(h) * r * 1.06), V, Math.sin(h) * r * 1.06); beam(LINE, a1, b1, r * .16, 0xFFB060, al * .8, al * .8); beam(LINE, a1, b1, r * .05, 0xFFF4E0, al, al); }
                double[] D = unit(V[0] * .30 + L[0] * .95, V[1] * .30 + L[1] * .95, V[2] * .30 + L[2] * .95); for (int b = 0; b < 9; b++) { double d = r * (1.35 + .19 * b); int c = mix(0xFFF0D0, b % 2 == 0 ? 0xFF7A30 : 0xB040C0, b / 8.0); double[] last = null; for (int j = 0; j <= 44; j++) { double g = j * 6.2832 / 44; double[] P = add(add(C, U, Math.cos(g) * d), D, Math.sin(g) * d); boolean back = Math.sin(g) < 0 && Math.abs(Math.cos(g)) * d < r * 1.02; if (last != null && !back) { double k = al * (.35 + .65 * Math.pow(.5 + .5 * Math.sin(g * 2 - clock * .22 * (1.6 - b * .1) + b * 1.7), 2)) * (1 - b * .07); beam(LINE, last, P, r * .07, c, k, k); } last = back ? null : P; } } dot(C[0], C[1], C[2], r * 4.2, r * 2, 0xFF8040, al * .22); }
            else if (i == 1) { double o = 1 - Math.exp(-e / 26), r = (2 + 15 * o) * small; ball(C[0], C[1], C[2], r, 0xFF9A60, al * .85, al * .9, .05 * al, clock * .01); ball(C[0], C[1], C[2], r * .72, 0x70B8FF, al * .6, al * .8, .05 * al, -clock * .014); ball(C[0], C[1], C[2], r * .42, 0xFF70B0, al * .5, al * .8, .10 * al, clock * .02);
                for (int j = 0; j < many(40); j++) { double g = rnd(j, 201) * 6.2832, h = rnd(j, 202) * 2 - 1, k = Math.sqrt(1 - h * h), d = r * (.5 + .9 * rnd(j, 203)); double[] D = p(Math.cos(g) * k, h, Math.sin(g) * k); beam(STREAK, add(C, D, d * .55), add(C, D, d), .16 * small, j % 3 == 0 ? 0x90C8FF : 0xFFC890, 0, al * .8); } dot(C[0], C[1], C[2], 3.4 * small, 3.4 * small, WHITE, al * .9); dot(C[0], C[1], C[2], 15 * small, .30, 0xFFE0C0, al * .8); dot(C[0], C[1], C[2], 46, 34, 0xFFE8D8, flash); }
            else { double[] J = unit(.42 * U[0] + .90 * V[0], .42 * U[1] + .90 * V[1], .42 * U[2] + .90 * V[2]); double far = 62 * ease(e / 5) * small, beat = .75 + .25 * Math.sin(clock * 1.9); for (int s = -1; s <= 1; s += 2) { double[] T = add(C, J, s * far); beam(LINE, C, T, 2.6 * beat * small, 0x4A7CFF, al * .9, 0); beam(LINE, C, T, .8 * beat * small, 0xE8F4FF, al, al * .1); for (int j = 0; j < 4; j++) { double q = (clock * .05 + j * .25) % 1; double[] M = add(C, J, s * far * q); dot(M[0], M[1], M[2], 1.5 * (1 - q) * small, 1.5 * (1 - q) * small, 0x80B0FF, al * (1 - q)); } } dot(C[0], C[1], C[2], 5 * beat * small, 5 * beat * small, 0x5A80FF, al * .8); dot(C[0], C[1], C[2], 1.6 * small, 1.6 * small, WHITE, al); dot(C[0], C[1], C[2], 40, 30, 0xC8DCFF, flash); }
        }
    }
    /**
     * Lines of light that run out from one place, straight, with a bend of 45 degrees here and there, like the ones on the ground around him, but through space.
     * U and V: the plane they run in, N: out of it. step: how long a piece is. reach: how far they have come. tall: how much they leave the plane.
     */
    private void net(double[] O, double[] U, double[] V, double[] N, double step, double reach, double tall, double a, double w, int count) {
        if (a < .01) return;
        for (int i = 0, n = many(count); i < n; i++) {
            double g = (i + .6 * rnd(i, 171)) * 6.2832 / n, rise = (rnd(i, 172) - .5) * 2 * tall, gone = 0, end = reach * (.55 + .45 * rnd(i, 173)); double[] P = O; int lean = 0;
            for (int j = 0; j < 26 && gone < end; j++) {
                double l = step * (.7 + 1.5 * rnd(i * 40 + j, 174)) * (1 + j * .22), m = Math.min(l, end - gone); int dice = (int) (rnd(i * 40 + j, 175) * 10); lean = j == 0 ? 0 : dice < 2 ? Math.min(1, lean + 1) : dice < 4 ? Math.max(-1, lean - 1) : dice < 7 ? 0 : lean; double h = g + lean * .7854;
                double[] Q = add(add(add(P, U, Math.cos(h) * m), V, Math.sin(h) * m), N, rise * m); boolean head = gone + l >= end; double k = a * (head ? 1 : .38 + .5 * Math.pow(.5 + .5 * Math.sin(gone * .35 / step * 2.6 - clock * .8 + i), 6)); int rgb = TONE[i % TONE.length];
                beam(LINE, P, Q, w * 3.4, rgb, k * .7, k * .7); beam(LINE, P, Q, w, WHITE, k * (head ? .5 : .8), k); if (head) dot(Q[0], Q[1], Q[2], w * 7, w * 7, rgb, a); else if (rnd(i * 40 + j, 176) < .3) dot(Q[0], Q[1], Q[2], w * 5, w * 5, rgb, a * .7); P = Q; gone += l;
            }
        }
    }
    /** So far away that he is one point in it: the whole galaxy, and his lines run through every arm of it, until all of it lights up. */
    private void galaxy(double al) {
        double q = clamp((age - GALAXY_FAR) / (GALAXY_OPENS - GALAXY_FAR - 8)), zoom = Math.exp(3.1 * Math.pow(1 - clamp(q * 1.35), 2)), turn = .5 + clock * .0035; double[] E = p(camX, camY, camZ), X = p(rx, ry, rz), Y = p(ux, uy, uz), Z = unit(uy * rz - uz * ry, uz * rx - ux * rz, ux * ry - uy * rx);
        double[] O = add(add(add(E, Z, 58), X, -9 + 7 * q), Y, -3), U = unit(X[0] + .18 * Y[0], X[1] + .18 * Y[1], X[2] + .18 * Y[2]), V = unit(.52 * Y[0] + .86 * Z[0], .52 * Y[1] + .86 * Z[1], .52 * Y[2] + .86 * Z[2]), N = unit(U[1] * V[2] - U[2] * V[1], U[2] * V[0] - U[0] * V[2], U[0] * V[1] - U[1] * V[0]);
        double away = 15 * zoom; double[] M = add(add(O, U, Math.cos(.35) * away), V, Math.sin(.35) * away); double lit = t < 0 ? ease((q - .30) / .55) : 1 - .55 * ease(t / 50), blow = t < 0 ? 0 : 1 - Math.pow(1 - clamp(t / GalaxyCamera.SPENT), 2.4), dim = 1 - .55 * blow;
        for (int i = 0, n = Math.max(900, many(2600)); i < n; i++) { // its stars: a bright heart and two arms that wind around it
            double f = Math.pow(rnd(i, 181), .62), d = f * 36, side = (i % 2) * Math.PI, wild = (rnd(i, 182) + rnd(i, 183) - 1) * (.95 - .45 * f), g = side + Math.log(1 + d * .55) * 1.75 + wild + turn, high = (rnd(i, 184) - .5) * 2.4 * Math.exp(-d / 12); if (i % 5 == 0) { d = 7 * Math.pow(rnd(i, 185), 1.4); g = rnd(i, 186) * 6.2832 + turn; high *= 1.6; }
            double[] P = add(add(add(M, U, Math.cos(g) * d * zoom), V, Math.sin(g) * d * zoom), N, high * zoom); if (blow > 0) { double push = blow * (.35 + 1.5 * rnd(i, 191)); P = add(P, p(P[0] - O[0], P[1] - O[1], P[2] - O[2]), push); } double dx = P[0] - E[0], dy = P[1] - E[1], dz = P[2] - E[2], far = dx * Z[0] + dy * Z[1] + dz * Z[2]; if (far < 4) continue; if (far > 88) { double k = 88 / far; P = p(E[0] + dx * k, E[1] + dy * k, E[2] + dz * k); } double w = (.055 + .17 * Math.pow(rnd(i, 187), 6)) * (.8 + .2 * Math.sin(clock * .4 + i)); int c = mix(d < 8 ? 0xFFE2B8 : i % 4 == 0 ? 0xB49CFF : i % 7 == 0 ? 0xFF9CD8 : 0xDCE4FF, WHITE, lit * .6); c = color(mix(0x08060F, c, (.45 + .55 * rnd(i, 188)) * dim), 1);
            quad(GlowMesh.SOLID, FULL, add(add(P, X, -w), Y, w), add(add(P, X, -w), Y, -w), add(add(P, X, w), Y, -w), add(add(P, X, w), Y, w), 0, 1, c, c, c, c);
        }
        for (int i = 0, n = many(120); i < n; i++) { double f = (i + .5) / n, d = f * 34, g = (i % 2) * Math.PI + Math.log(1 + d * .55) * 1.75 + turn + .25 * (rnd(i, 189) - .5); double[] P = add(add(M, U, Math.cos(g) * d * zoom), V, Math.sin(g) * d * zoom); double w = (2.2 + 3.4 * rnd(i, 190)) * Math.min(zoom, 3); if (inFront(P, E, Z)) dot(P[0], P[1], P[2], w * 1.5, w * .8, i % 3 == 0 ? 0x7A3CFF : i % 3 == 1 ? 0x4A58E0 : 0xB048D0, al * (.13 + .22 * lit) * (1 - .8 * blow)); }
        if (inFront(M, E, Z)) { double w = 6 * Math.min(zoom, 3); dot(M[0], M[1], M[2], w * 1.7, w, 0xFFC890, al * .50 * (1 - blow)); dot(M[0], M[1], M[2], w * .7, w * .45, 0xFFF0D8, al * .8 * (1 - blow)); }
        double run = Math.pow(clamp(q * 1.25), 1.25) * 84; net(O, U, V, N, 1.9, run, .10, al * (1 - blow), .060, 120); net(O, U, V, N, 2.6, run * .8, 1.1, al * .6 * (1 - blow), .034, 50);
        if (blow > 0) { double r0 = 4 + 66 * blow, k = al * (1 - ease((t - 30) / 26)); ball(O[0], O[1], O[2], r0 * .55, LILAC, k, k * .9, .05 * k, clock * .01); ball(O[0], O[1], O[2], r0 * .34, PINK, k * .8, k * .9, .10 * k, -clock * .014); for (int i = 0; i < 7; i++) ringed(O, r0 * (.58 + .03 * i), i, TONE[i % TONE.length], k, .14); }
        double b = 1 + .25 * Math.sin(clock * .9); if (t >= 0) lit = Math.max(0, 1 - t / 34); dot(O[0], O[1], O[2], 1.6 * b + 16 * lit * lit, 1.6 * b + 12 * lit * lit, VIOLET, al * .8); dot(O[0], O[1], O[2], .5 * b + 7 * lit * lit, .5 * b + 7 * lit * lit, WHITE, al); slit(O, 9 + 62 * lit * lit, .10 + .5 * lit * lit, LILAC, al);
        for (int i = 0; i < 3; i++) { double e = clamp((q - .12 - .2 * i) / .5); if (e <= 0 || e >= 1) continue; double r = 52 * (1 - (1 - e) * (1 - e)); double[] last = null; for (int j = 0; j <= 60; j++) { double g = j * 6.2832 / 60; double[] P = add(add(O, U, Math.cos(g) * r), V, Math.sin(g) * r); if (last != null && inFront(P, E, Z) && inFront(last, E, Z)) { beam(LINE, last, P, .5, VIOLET, al * (1 - e) * .7, al * (1 - e) * .7); beam(LINE, last, P, .13, WHITE, al * (1 - e), al * (1 - e)); } last = P; } }
    }
    private static boolean inFront(double[] P, double[] E, double[] Z) { return (P[0] - E[0]) * Z[0] + (P[1] - E[1]) * Z[1] + (P[2] - E[2]) * Z[2] > 3; }
    private double[] local(double x, double y, double z) { double s = GalaxyCamera.HALF; return p(earth[0] + (ex[0] * x + ez[0] * z) * s, earth[1] + y * s, earth[2] + (ex[2] * x + ez[2] * z) * s); }
    /** Where that direction leaves the cube. */
    private double[] on(double[] d, double k) { double x = d[0] * ex[0] + d[2] * ex[2], z = d[0] * ez[0] + d[2] * ez[2], m = k / Math.max(Math.abs(d[1]), Math.max(Math.abs(x), Math.abs(z))); return local(x * m, d[1] * m, z * m); }
    /** Whether the world is in front of it. */
    private boolean hidden(double[] P) {
        double lo = 0, hi = .996; double[] o = p(camX - earth[0], camY - earth[1], camZ - earth[2]), d = p(P[0] - camX, P[1] - camY, P[2] - camZ); double[][] ax = {ex, p(0, 1, 0), ez};
        for (double[] n : ax) { double a = o[0] * n[0] + o[1] * n[1] + o[2] * n[2], b = d[0] * n[0] + d[1] * n[1] + d[2] * n[2], s = GalaxyCamera.HALF * .998; if (Math.abs(b) < 1e-9) { if (Math.abs(a) > s) return false; continue; } double u = (-s - a) / b, v = (s - a) / b; lo = Math.max(lo, Math.min(u, v)); hi = Math.min(hi, Math.max(u, v)); }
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
        int n = 18; double s = GalaxyCamera.HALF, pale = .55 * ease((age - GALAXY_SPACE) / 150) * (t < 0 ? 1 : 1 - ease((t - GalaxyCamera.SPENT) / 30)), red = 0; double[] sun = unit(.45, .80, .40); double[][] ax = {ex, p(0, 1, 0), ez}; double[] cam = p(camX - earth[0], camY - earth[1], camZ - earth[2]);
        for (int layer = 0; layer < 2; layer++) for (int f = 0; f < 6; f++) { int k = f / 2; double sign = f % 2 == 0 ? 1 : -1, big = layer == 0 ? 1 : 1.035; double[] N = ax[k]; if ((cam[0] * N[0] + cam[1] * N[1] + cam[2] * N[2]) * sign <= s * big) continue; double lit = .38 + .72 * Math.max(0, (N[0] * sun[0] + N[1] * sun[1] + N[2] * sun[2]) * sign);
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) { double u = (i + .5) / n * 2 - 1, v = (j + .5) / n * 2 - 1; double[] q = new double[3]; q[k] = sign; q[(k + 1) % 3] = u; q[(k + 2) % 3] = v; double g = rnd(f * 700 + i * 26 + j, 141), h = BusterScenes.wave3(q[0] * 1.15 + .9, q[1] * 1.1 + .35, q[2] * 1.15 - .7, 3) + .22; int c;
                if (layer == 1) { if (BusterScenes.wave3(q[0] * 1.5 + clock * .004, q[1] * 1.9, q[2] * 1.5, 9) < .62) continue; c = 0xFFFFFF; }
                else c = q[1] < -.88 ? 0xF0F6FA : h > .34 ? h > 1.05 ? mix(0x8A8A86, 0xA09A90, g) : h > .50 ? mix(0x4E8A34, 0x6AA844, g) : mix(0xD8C88A, 0xE4D69C, g) : h < -.7 ? mix(0x1E46A0, 0x2450AE, g) : mix(0x2C66C8, 0x3A78D8, g);
                if (pale > 0) { int grey = (int) ((c >> 16 & 255) * .3 + (c >> 8 & 255) * .55 + (c & 255) * .15); c = mix(c, grey << 16 | grey << 8 | grey, pale); } double near = Math.hypot(u, v) * (k == 1 && sign > 0 ? 1 : 9); if (red > 0 && near < 1.3 * red) c = mix(c, 0x1A0A2A, clamp((1.3 * red - near) * 4));
                int w = color(mix(0x04040C, c, Math.min(1, lit * (.90 + .14 * g))), layer == 0 ? 1 : .85); double a0 = -1 + 2.0 * i / n, a1 = -1 + 2.0 * (i + 1) / n, b0 = -1 + 2.0 * j / n, b1 = -1 + 2.0 * (j + 1) / n; quad(GlowMesh.SOLID, FULL, cell(k, sign, a0, b0, big), cell(k, sign, a1, b0, big), cell(k, sign, a1, b1, big), cell(k, sign, a0, b1, big), 0, 1, w, w, w, w); } }
    }
    private double[] cell(int k, double sign, double a, double b, double big) { double[] q = new double[3]; q[k] = sign * big; q[(k + 1) % 3] = a * big; q[(k + 2) % 3] = b * big; return local(q[0], q[1], q[2]); }
}
