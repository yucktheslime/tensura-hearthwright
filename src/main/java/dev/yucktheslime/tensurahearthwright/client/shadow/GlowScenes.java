package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

/**
 * What the Shadow Slime's powers look like: the world goes dark, thin lines of blue-violet light crawl over the floor like a circuit, everything is
 * drawn into one point, it is quiet for a moment, and then the point opens. Soft light that adds up, nothing blocky. No Minecraft in here, so
 * tools/shadow/GlowPreview.java films exactly this code.
 */
public final class GlowScenes {
    private static final int DEEP = 0x3A1CFF, VIOLET = 0x8A2CFF, LILAC = 0xD07CFF, PINK = 0xFF5CE8, WHITE = 0xFBEFFF;
    // where the pictures sit in glow.png: u, v, size, a little inside so that nothing bleeds in
    private static final double[] DOT = {2, 2, 124}, LINE = {130, 2, 124}, STREAK = {258, 2, 124}, NODE = {386, 2, 124}, FULL = {16, 144, 96}, SHADE = {130, 130, 124};

    private final GlowMesh m;
    /** Camera, and the directions to the right and up of the picture. */
    public double camX, camY, camZ, rx, ry, rz, ux, uy, uz;
    /** Fewer pieces for weak computers and far away; calm: no sudden flash. */
    public double quality = 1;
    public boolean calm;
    private double t, clock, life, hx, hy, hz, hh, tx, ty, tz, fx, fz, R;
    private int seed;

    public GlowScenes(GlowMesh mesh) { m = mesh; }

    // ---- time ----
    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double ease(double v) { v = clamp(v); return v * v * (3 - 2 * v); }
    private double k(double a, double b) { return ease((t - a) / (b - a)); }
    private double out(double a, double b) { double q = 1 - clamp((t - a) / (b - a)); return 1 - q * q * q * q; }
    private double into(double a, double b) { double q = clamp((t - a) / (b - a)); return q * q * q; }
    private double rnd(int i, int salt) { long h = (seed * 31L + i) * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32; return (h & 0xFFFFFF) / (double) 0x1000000; }
    private int many(int n) { return Math.max(1, (int) Math.round(n * quality)); }

    private static int color(int rgb, double a) { return (int) (255 * clamp(a)) << 24 | rgb; }
    private static int mix(int a, int b, double k) {
        k = clamp(k); int o = 0;
        for (int s = 0; s <= 16; s += 8) o |= (int) Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
        return o;
    }

    // ---- pieces ----
    private void quad(int list, double[] pic, double[] a, double[] b, double[] c, double[] d, double u0, double u1, int ca, int cb, int cc, int cd) {
        if (!m.room(list) || (ca >>> 24 | cb >>> 24 | cc >>> 24 | cd >>> 24) == 0) return;
        double s = pic[2] / 512, u = pic[0] / 512, v = pic[1] / 512;
        m.corner(list, 0, a[0] - camX, a[1] - camY, a[2] - camZ, u + s * u0, v, ca);
        m.corner(list, 1, b[0] - camX, b[1] - camY, b[2] - camZ, u + s * u0, v + s, cb);
        m.corner(list, 2, c[0] - camX, c[1] - camY, c[2] - camZ, u + s * u1, v + s, cc);
        m.corner(list, 3, d[0] - camX, d[1] - camY, d[2] - camZ, u + s * u1, v, cd);
        m.done(list);
    }
    private static double[] p(double x, double y, double z) { return new double[] {x, y, z}; }

    /** A soft point of light, always facing the viewer. */
    private void dot(double x, double y, double z, double w, double h, int rgb, double a) {
        if (w <= 0 || a <= .004) return;
        int c = color(rgb, a);
        quad(GlowMesh.LIGHT, DOT, p(x - rx * w + ux * h, y - ry * w + uy * h, z - rz * w + uz * h), p(x - rx * w - ux * h, y - ry * w - uy * h, z - rz * w - uz * h),
            p(x + rx * w - ux * h, y + ry * w - uy * h, z + rz * w - uz * h), p(x + rx * w + ux * h, y + ry * w + uy * h, z + rz * w + uz * h), 0, 1, c, c, c, c);
    }
    /** Flat on the floor. */
    private void flat(int list, double[] pic, double x, double y, double z, double r, int rgb, double a) {
        if (r <= 0 || a <= .004) return;
        int c = color(rgb, a);
        quad(list, pic, p(x - r, y, z - r), p(x - r, y, z + r), p(x + r, y, z + r), p(x + r, y, z - r), 0, 1, c, c, c, c);
    }
    /** A straight piece of light that shows its broad side to the viewer. */
    private void beam(double[] pic, double[] a, double[] b, double w, int rgb, double fadeA, double fadeB) {
        if (w <= 0) return;
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], vx = (a[0] + b[0]) / 2 - camX, vy = (a[1] + b[1]) / 2 - camY, vz = (a[2] + b[2]) / 2 - camZ;
        double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-9) return;
        sx *= w / l; sy *= w / l; sz *= w / l;
        int ca = color(rgb, fadeA), cb = color(rgb, fadeB);
        quad(GlowMesh.LIGHT, pic, p(a[0] + sx, a[1] + sy, a[2] + sz), p(a[0] - sx, a[1] - sy, a[2] - sz), p(b[0] - sx, b[1] - sy, b[2] - sz), p(b[0] + sx, b[1] + sy, b[2] + sz), 0, 1, ca, ca, cb, cb);
    }
    private interface Way { double[] at(double s); }
    private interface Fade { double at(double s); }
    /** A thread of light along a curve: a wide soft one and a thin bright one in it. */
    private void thread(Way way, Fade fade, int n, double w, int rgb) {
        n = Math.max(6, many(n));
        double[] a = way.at(0); double fa = fade.at(0);
        for (int i = 1; i <= n; i++) {
            double s = i / (double) n; double[] b = way.at(s); double fb = fade.at(s);
            if (fa + fb > .01) { beam(LINE, a, b, w * 2.6, rgb, fa * .5, fb * .5); beam(LINE, a, b, w * .8, WHITE, fa * .9, fb * .9); }
            a = b; fa = fb;
        }
    }
    /** A ring lying on the floor, soft on both sides. */
    private void ring(double x, double y, double z, double r, double w, int rgb, double a) {
        if (r < .05 || a <= .004) return;
        int n = Math.max(24, many(72)), c = color(rgb, a);
        for (int i = 0; i < n; i++) {
            double q = Math.PI * 2 * i / n, e = Math.PI * 2 * (i + 1) / n, in = Math.max(0, r - w), o = r + w;
            quad(GlowMesh.LIGHT, LINE, p(x + Math.cos(q) * in, y, z + Math.sin(q) * in), p(x + Math.cos(q) * o, y, z + Math.sin(q) * o), p(x + Math.cos(e) * o, y, z + Math.sin(e) * o), p(x + Math.cos(e) * in, y, z + Math.sin(e) * in), 0, 1, c, c, c, c);
        }
    }
    /** A ball of light, clear in the middle and bright at its edge, with threads of plasma that wander over it. */
    private void ball(double x, double y, double z, double r, int rgb, double rim, double plasma, double fill, double turn) {
        if (r < .05 || rim + plasma + fill < .01) return;
        int n = Math.max(20, many(44)), h = n / 2;
        double[][] pos = new double[(n + 1) * (h + 1)][]; double[] edge = new double[pos.length];
        for (int j = 0; j <= h; j++) for (int i = 0; i <= n; i++) {
            double la = Math.PI * (j / (double) h - .5), lo = Math.PI * 2 * i / n, nx = Math.cos(la) * Math.cos(lo), ny = Math.sin(la), nz = Math.cos(la) * Math.sin(lo);
            double[] q = pos[j * (n + 1) + i] = p(x + nx * r, y + ny * r, z + nz * r);
            double vx = q[0] - camX, vy = q[1] - camY, vz = q[2] - camZ, l = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-9, d = 1 - Math.abs((nx * vx + ny * vy + nz * vz) / l);
            edge[j * (n + 1) + i] = d * d * d;
        }
        for (int j = 0; j < h; j++) for (int i = 0; i < n; i++) {
            int A = (j + 1) * (n + 1) + i, B = j * (n + 1) + i, C = B + 1, D = A + 1;
            if (rim + fill > .01) quad(GlowMesh.LIGHT, FULL, pos[A], pos[B], pos[C], pos[D], 0, 1, color(rgb, fill + rim * edge[A]), color(rgb, fill + rim * edge[B]), color(rgb, fill + rim * edge[C]), color(rgb, fill + rim * edge[D]));
            if (plasma > .01 && m.room(GlowMesh.LIGHT)) { // its own coordinates: the picture repeats and drifts
                double cells = 4, u = i * cells / n * 2 + turn, v = j * cells / h + turn * .37, du = cells / n * 2, dv = cells / h;
                double fu = u - Math.floor(u), fv = v - Math.floor(v);
                fu = Math.min(fu, 1 - du); fv = Math.min(fv, 1 - dv);
                double u0 = (1 + fu * 254) / 512, v0 = (257 + fv * 254) / 512, u1 = u0 + du * 254 / 512, v1 = v0 + dv * 254 / 512;
                int[] id = {A, B, C, D}; double[] us = {u0, u0, u1, u1}, vs = {v1, v0, v0, v1};
                for (int q = 0; q < 4; q++) m.corner(GlowMesh.LIGHT, q, pos[id[q]][0] - camX, pos[id[q]][1] - camY, pos[id[q]][2] - camZ, us[q], vs[q], color(mix(rgb, WHITE, .45), plasma * (.35 + .65 * edge[id[q]])));
                m.done(GlowMesh.LIGHT);
            }
        }
    }
    /** The rest of the world steps back: a dark veil right before the eyes, behind everything that shines. */
    private void veil(double x, double y, double z, double near, double a) {
        double d = Math.sqrt((x - camX) * (x - camX) + (y - camY) * (y - camY) + (z - camZ) * (z - camZ)); a *= 1 - clamp((d - near) / 40);
        if (a < .01) return;
        double lx = uy * rz - uz * ry, ly = uz * rx - ux * rz, lz = ux * ry - uy * rx, s = 3, f = 1; // toward the picture
        double[] c = p(camX + lx * f, camY + ly * f, camZ + lz * f);
        int k = color(0x220C92, a);
        quad(GlowMesh.DARK, FULL, p(c[0] - rx * s + ux * s, c[1] - ry * s + uy * s, c[2] - rz * s + uz * s), p(c[0] - rx * s - ux * s, c[1] - ry * s - uy * s, c[2] - rz * s - uz * s),
            p(c[0] + rx * s - ux * s, c[1] + ry * s - uy * s, c[2] + rz * s - uz * s), p(c[0] + rx * s + ux * s, c[1] + ry * s + uy * s, c[2] + rz * s + uz * s), 0, 1, k, k, k, k);
    }

    /**
     * The lines on the floor. front: how far the light has come. back: up to where it is gone again. flow: which way the pulses run, 1 outward, -1 home.
     */
    private void crawl(Circuit c, double front, double back, double flow, double a, double w) {
        if (c == null || a <= .01) return;
        for (Circuit.Line l : c.lines) {
            float[] q = l.p(), far = l.far(); int n = far.length;
            for (int i = 0; i + 1 < n; i++) {
                double d = (far[i] + far[i + 1]) / 2;
                if (d > front || d < back) continue;
                double head = Math.exp(-(front - d) / 1.3), tail = clamp((d - back) / 1.5), wave = .5 + .5 * Math.sin(d * 1.15 - flow * clock * .42 + l.phase() * 6.28), pulse = Math.pow(wave, 14);
                double bright = a * tail * (.30 + .9 * pulse + 1.1 * head); int rgb = mix(DEEP, LILAC, pulse * .8 + head);
                floor(q, i, w * 2.9, rgb, bright * .55); floor(q, i, w * .75, mix(LILAC, WHITE, pulse + head), bright);
            }
            double end = far[n - 1];
            if (l.node() && end < front && end > back) { double s = clamp((front - end) / 1.2), b = .6 + .4 * Math.sin(clock * .3 + l.phase() * 20); flat(GlowMesh.LIGHT, NODE, q[n * 3 - 3], q[n * 3 - 2] + .05, q[n * 3 - 1], w * (4.2 + 3 * (1 - s)) * s, LILAC, a * b); }
        }
    }
    /** One piece of a line, on the floor or up the side of a block. */
    private void floor(float[] q, int i, double w, int rgb, double a) {
        double x0 = q[i * 3], y0 = q[i * 3 + 1] + .045, z0 = q[i * 3 + 2], x1 = q[i * 3 + 3], y1 = q[i * 3 + 4] + .045, z1 = q[i * 3 + 5], dx = x1 - x0, dz = z1 - z0, l = Math.hypot(dx, dz);
        int c = color(rgb, a);
        if (l < 1e-4) { beam(LINE, p(x0, y0, z0), p(x1, y1, z1), w, rgb, a, a); return; }
        dx /= l; dz /= l; x0 -= dx * .02; z0 -= dz * .02; x1 += dx * .02; z1 += dz * .02;
        quad(GlowMesh.LIGHT, LINE, p(x0 - dz * w, y0, z0 + dx * w), p(x0 + dz * w, y0, z0 - dx * w), p(x1 + dz * w, y1, z1 - dx * w), p(x1 - dz * w, y1, z1 + dx * w), 0, 1, c, c, c, c);
    }
    /** The same lines standing in the air: they climb around a place, straight, with a bend of 45 degrees here and there, and mirror each other. */
    private void climb(double x, double y, double z, double r, double h, int n, double front, double back, double a, double w) {
        n = many(n) / 2 * 2; double step = h / 16;
        for (int i = 0; i < n; i++) {
            int pair = i / 2, side = i % 2 == 0 ? 1 : -1; double g = side * Math.PI * (pair + .25 + .5 * rnd(pair, 41)) / (n / 2.0), d = r * (.75 + .6 * rnd(pair, 42)), at = -rnd(pair, 43) * 3; int lean = 0;
            for (int j = 0; j < 16; j++) {
                double y0 = j * step, y1 = y0 + step; int dice = (int) (rnd(pair * 40 + j, 44) * 10); if (dice < 2) lean = 1; else if (dice < 4) lean = -1; else if (dice < 8) lean = 0;
                double g1 = g + side * lean * step / d, u0 = y0 / h; if (y1 > h * (.45 + .55 * rnd(pair, 45))) break;
                double[] A = p(x + Math.cos(g) * d, y + y0, z + Math.sin(g) * d), B = p(x + Math.cos(g1) * d, y + y1, z + Math.sin(g1) * d); g = g1;
                if (y0 + at > front || y0 < back) continue;
                double pulse = Math.pow(.5 + .5 * Math.sin(y0 * 1.1 - clock * .5 + pair * 2.1), 10), head = Math.exp(-Math.max(0, front - y0 - at) / 1.2), b = a * (1 - u0 * .75) * (.45 + pulse + head);
                beam(LINE, A, B, w * 3, VIOLET, b * .55, b * .55); beam(LINE, A, B, w * .8, mix(PINK, WHITE, pulse + head), b, b);
            }
        }
    }
    /** A circle of runes, lying flat: rings, a star of two squares, small signs between the rings. */
    private void runes(double x, double y, double z, double r, double turn, double a, int rgb) {
        if (r < .1 || a < .01) return;
        double w = .016 * r + .028; ring(x, y, z, r, w * 1.5, rgb, a); ring(x, y, z, r * .82, w, rgb, a * .9); ring(x, y, z, r * .42, w, LILAC, a); ring(x, y, z, r * .30, w * .7, rgb, a * .8);
        for (int s = 0; s < 2; s++) for (int i = 0; i < 4; i++) { double q = turn + s * Math.PI / 4 + i * Math.PI / 2, e = q + Math.PI / 2, o = r * .82; bar(x + Math.cos(q) * o, y, z + Math.sin(q) * o, x + Math.cos(e) * o, z + Math.sin(e) * o, w, rgb, a * .85); }
        int n = many(24); for (int i = 0; i < n; i++) { double q = -turn * 1.5 + Math.PI * 2 * i / n, c = Math.cos(q), v = Math.sin(q), o = r * .91, l = r * .05; int kind = (int) (rnd(i, 51) * 4);
            bar(x + c * (o - l), y, z + v * (o - l), x + c * (o + l), z + v * (o + l), w * .7, LILAC, a); if (kind > 0) bar(x + c * o - v * l * .7, y, z + v * o + c * l * .7, x + c * (o + l) , z + v * (o + l), w * .6, LILAC, a); if (kind > 1) bar(x + c * (o - l) - v * l * .6, y, z + v * (o - l) + c * l * .6, x + c * (o - l) + v * l * .6, z + v * (o - l) - c * l * .6, w * .6, LILAC, a); }
        for (int i = 0; i < 4; i++) { double q = turn + i * Math.PI / 2, c = Math.cos(q), v = Math.sin(q); bar(x + c * r * .30, y, z + v * r * .30, x + c * r * 1.14, z + v * r * 1.14, w * .8, rgb, a); flat(GlowMesh.LIGHT, NODE, x + c * r * 1.14, y, z + v * r * 1.14, w * 5, LILAC, a); }
    }
    /** A solid ring of light in the air. */
    private void halo(double x, double y, double z, double r, double w, double a) {
        if (a < .01) return;
        Way way = q -> p(x + Math.cos(q * 6.2832) * r, y, z + Math.sin(q * 6.2832) * r); int n = Math.max(24, many(56)); double[] A = way.at(0);
        for (int i = 1; i <= n; i++) { double[] B = way.at(i / (double) n); beam(LINE, A, B, w * 4, VIOLET, a * .6, a * .6); beam(LINE, A, B, w * 1.6, PINK, a, a); beam(LINE, A, B, w * .7, WHITE, a, a); A = B; }
    }
    private void bar(double x0, double y, double z0, double x1, double z1, double w, int rgb, double a) {
        double dx = x1 - x0, dz = z1 - z0, l = Math.hypot(dx, dz); if (l < 1e-6) return; dx *= w * 2 / l; dz *= w * 2 / l; int c = color(rgb, a);
        quad(GlowMesh.LIGHT, LINE, p(x0 - dz, y, z0 + dx), p(x0 + dz, y, z0 - dx), p(x1 + dz, y, z1 - dx), p(x1 - dz, y, z1 + dx), 0, 1, c, c, c, c);
    }
    /** Light that burns up from the floor along a circle, in tongues of different height. */
    private void burn(double x, double y, double z, double r, double h, int n, double a) {
        n = many(n); if (r < .1 || a < .01) return;
        for (int i = 0; i < n; i++) { double q = Math.PI * 2 * (i + rnd(i, 61) * .7) / n, d = r * (.93 + .14 * rnd(i, 62)), l = h * (.3 + .7 * rnd(i, 63)) * (.65 + .35 * Math.sin(clock * (.5 + rnd(i, 64) * .5) + i * 2.4)), bx = x + Math.cos(q) * d, bz = z + Math.sin(q) * d;
            beam(STREAK, p(bx, y - l * .8, bz), p(bx + Math.cos(q) * l * .22, y + l, bz + Math.sin(q) * l * .22), r * 8 / n + .06, i % 3 == 0 ? PINK : VIOLET, a * .8, a * .8); if (i % 2 == 0) beam(STREAK, p(bx, y - l * .5, bz), p(bx, y + l * .55, bz), r * 3 / n + .04, WHITE, a * .7, a * .7); }
    }
    /** Threads that wind up around a place and close at the top. */
    private void spiral(double x, double y, double z, double r, double h, int n, double turns, double speed, double w, double a, double close) {
        for (int i = 0; i < n; i++) {
            double start = Math.PI * 2 * i / n + rnd(i, 3), tall = h * (.75 + .5 * rnd(i, 4)), wide = r * (.7 + .5 * rnd(i, 5)); int s = i % 2 == 0 ? 1 : -1; double run = rnd(i, 6);
            thread(q -> { double g = start + s * (q * turns * Math.PI * 2 + clock * speed), d = wide * (1 - close * q * q) * (1 + .12 * Math.sin(q * 9 + clock * .2 + run * 6)); return p(x + Math.cos(g) * d, y + q * tall, z + Math.sin(g) * d); },
                q -> a * Math.sin(Math.PI * clamp(q)) * (.35 + .65 * Math.pow(.5 + .5 * Math.sin(q * 7 - clock * .35 + run * 6.28), 4)), 26, w, i % 3 == 0 ? LILAC : VIOLET);
        }
    }
    /** Motes that rise from the floor and are drawn to one point. */
    private void motes(int n, double r, double px, double py, double pz, double pace, double size, double a) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double q = (clock / pace + rnd(i, 11)) % 1, g = rnd(i, 12) * Math.PI * 2 + q * 1.6, d = r * (.35 + .65 * rnd(i, 13)), e = q * q * q, sx = hx + Math.cos(g) * d, sz = hz + Math.sin(g) * d, y = hy + .1 + q * 1.8 * rnd(i, 14);
            double x = sx + (px - sx) * e, yy = y + (py - y) * e, z = sz + (pz - sz) * e, s = size * (.5 + rnd(i, 15)); dot(x, yy, z, s * 2.6, s * 2.6, i % 3 == 0 ? LILAC : DEEP, a * Math.sin(Math.PI * q));
        }
    }
    /** Fine lines thrown out from a point. */
    private void rays(int n, double x, double y, double z, double from, double to, double start, double dur, double w, double a) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double q = clamp((t - start - rnd(i, 21) * dur * .35) / (dur * .65)); if (q <= 0 || q >= 1) continue;
            double g = rnd(i, 22) * Math.PI * 2, up = Math.asin(rnd(i, 23) * 1.1 - .1), e = 1 - (1 - q) * (1 - q) * (1 - q), d = from + (to - from) * e * (.6 + .4 * rnd(i, 24)), l = (to - from) * .22 * (1 - q), cx = Math.cos(g) * Math.cos(up), cy = Math.sin(up), cz = Math.sin(g) * Math.cos(up);
            double[] A = p(x + cx * Math.max(0, d - l), y + cy * Math.max(0, d - l), z + cz * Math.max(0, d - l)), B = p(x + cx * d, y + cy * d, z + cz * d);
            beam(STREAK, A, B, w * 2.4, VIOLET, a * (1 - q), a * (1 - q)); beam(STREAK, A, B, w * .7, WHITE, a * (1 - q), a * (1 - q));
        }
    }
    /** A pillar of light with soft walls. */
    private void pillar(double x, double y, double z, double w, double h, double a) {
        double[] A = p(x, y, z), B = p(x, y + h, z);
        beam(LINE, A, B, w * 5, DEEP, a * .55, 0); beam(LINE, A, B, w * 2.2, VIOLET, a * .9, a * .1); beam(LINE, A, B, w * .8, WHITE, a, a * .3);
    }

    // ---- the scenes ----
    public void draw(LegendVfxCue c, Circuit floor, double age, double running, double mx, double my, double mz) {
        t = age; clock = running; life = c.life(); seed = c.seed();
        if (!(t >= 0) || t >= life) return;
        hx = c.fx() + mx; hy = c.fy() + my; hz = c.fz() + mz; hh = Math.max(.6, c.holderHeight()); tx = c.tx() + mx; ty = c.ty() + my; tz = c.tz() + mz;
        fx = Math.cos(Math.toRadians(c.yaw())); fz = Math.sin(Math.toRadians(c.yaw())); R = Math.max(1, c.radius());
        switch (c.power()) {
            case "shadow_cocoon" -> cocoon(floor);
            case "shadow_rise" -> rise(floor);
            case "shadow_hush" -> hush(floor);
            case "shadow_latent" -> latent(floor);
            case "shadow_arms" -> arms();
            case "shadow_charge" -> charge(floor);
            case "shadow_atomic" -> { fly(); open(floor, tx, ty, tz, R, 13, 26, 52); }
            case "shadow_all_range" -> open(floor, hx, hy, hz, R, 12, 34, 74);
            case "shadow_quiet" -> { fly(); open(floor, tx, ty, tz, R * .55, 13, 19, 26); }
            case "shadow_cut" -> cut();
            default -> {}
        }
    }

    /** How much floor each scene needs: radius, and the number of lines that leave the middle. */
    public static double floorRadius(LegendVfxCue c) { return switch (c.power()) { case "shadow_charge" -> 8.5; case "shadow_atomic" -> c.radius() * 1.7; case "shadow_all_range" -> c.radius() * 1.25; case "shadow_rise" -> 11; case "shadow_cocoon", "shadow_latent" -> 4.5; case "shadow_hush", "shadow_quiet" -> 6; default -> 0; }; }
    public static int trunks(LegendVfxCue c) { return switch (c.power()) { case "shadow_atomic", "shadow_rise" -> 18; case "shadow_all_range" -> 24; case "shadow_charge" -> 14; default -> 9; }; }
    /** The strikes write on the floor where they land, all others where the player stands. */
    public static boolean atTarget(String power) { return power.equals("shadow_atomic") || power.equals("shadow_quiet"); }

    private double held() { return Math.min(k(0, 7), 1 - k(life - 8, life)); }

    private void charge(Circuit floor) {
        double g = held(), full = clamp(clock / 60), slow = ease(full), px = hx + fx * .45, pz = hz + fz * .45, py = hy + hh * .95 + .5;
        veil(hx, hy, hz, 14, .55 * g * slow);
        crawl(floor, .5 + 11 * slow, 0, -1 - full, g, .028 + .012 * full);
        flat(GlowMesh.LIGHT, DOT, hx, hy + .05, hz, 2.2 + 2.2 * slow, DEEP, .55 * g * slow);
        climb(hx, hy, hz, 5.2, 13, 34, 15 * ease((clock - 14) / 46), 0, g, .026);
        runes(hx, hy + .07, hz, 2.6 * out(0, 9), clock * .03, g * .8, VIOLET);
        double halo = ease((clock - 22) / 16) * g; halo(hx, hy + 3.7, hz, 1.8 + .9 * (1 - halo), .06, halo);
        dot(hx, hy + .4, hz, 8 * slow, 3.2 * slow, PINK, .42 * g * slow); dot(hx, hy + 2.5, hz, 13 * slow, 9 * slow, VIOLET, .40 * g * slow); dot(hx, hy, hz, 5 * slow, 1.3 * slow, WHITE, .35 * g * slow);
        for (int i = 0; i < 5; i++) { double q = rnd(i, 71) * 6.283 + clock * .004, e = q + 2.2 + rnd(i, 72), d = 7; beam(LINE, p(hx + Math.cos(q) * d, hy, hz + Math.sin(q) * d), p(hx + Math.cos(e) * d * .6, hy + 9, hz + Math.sin(e) * d * .6), .05, PINK, .5 * g * slow, .2 * g * slow); }
        burn(hx, hy, hz, 4.8, 1.9 * slow, 90, g * slow * .8);
        spiral(hx, hy + .05, hz, 1.5 - .35 * slow, 2.7, many(5), .8, .07 + .13 * full, .022 + .012 * full, g * (.35 + .65 * slow) * .8, .75);
        motes(46, 3 + 3.5 * slow, px, py, pz, 34 - 14 * full, .022, g * (.4 + .6 * slow));
        double s = (.10 + .30 * slow) * g * (1 + .08 * Math.sin(clock * 1.3)); // the point everything goes into
        dot(px, py, pz, s * 4.5, s * 4.5, DEEP, .8 * g); dot(px, py, pz, s * 1.7, s * 1.7, WHITE, g); dot(px, py, pz, s * 11 * slow, s * .5, LILAC, .8 * g);
        beam(LINE, p(px, py, pz), p(px, py + 7 * slow, pz), .05 + .05 * slow, LILAC, g * slow, 0);
        if (full >= 1) { double q = (clock % 18) / 18; ring(hx, hy + .08, hz, 6 * (1 - q) * (1 - q) + .3, .10, LILAC, g * q); }
    }
    /** The point leaves the blade: a hair of light, there before one can see it move. */
    private void fly() {
        double sx = hx + fx * .5, sy = hy + hh * .75, sz = hz + fz * .5, go = out(0, 4), left = into(6, 13), a = 1 - k(6, 13);
        double[] A = p(sx + (tx - sx) * left, sy + (ty + .6 - sy) * left, sz + (tz - sz) * left), B = p(sx + (tx - sx) * go, sy + (ty + .6 - sy) * go, sz + (tz - sz) * go);
        beam(LINE, A, B, .22, VIOLET, .3 * a, a); beam(LINE, A, B, .05, WHITE, .6 * a, a);
        double s = 1 - k(0, 5); dot(sx, sy, sz, 1.8 * s, 1.8 * s, LILAC, s);
    }
    /** boom: when the point opens. grown: when it has its full size. leave: when it begins to thin out. */
    private void open(Circuit floor, double x, double y, double z, double r, double boom, double grown, double leave) {
        double before = k(2, boom - 1) * (1 - k(boom, boom + 4)), gone = k(leave, life - 1), a = 1 - gone, big = out(boom, grown) , core = big * (1 - k(boom + 3, leave));
        veil(x, y, z, r + 26, .58 * k(0, boom - 2) * (1 - k(leave - 6, life)));
        crawl(floor, floor == null ? 0 : .5 + floor.reach * (.55 * out(2, boom) + .45 * out(boom, grown)), floor == null ? 0 : (floor.reach + 2) * into(leave - 4, life), 2, 1, .034 + r * .0045);
        // the breath before: one point, everything around it pulled in
        dot(x, y + .7, z, .25 + .9 * before, .25 + .9 * before, LILAC, before); dot(x, y + .7, z, r * .9 * before, .10, WHITE, before);
        if (t < boom) { for (int i = 0; i < 3; i++) { double q = clamp((t - 2 - i * 2.5) / (boom - 5)); ring(x, y + .1, z, r * (1 - q) * .9, .06 + r * .006, LILAC, q * (1 - q) * 3); } return; }
        double hot = calm ? .5 : 1, size = r * big * (1 + .05 * gone), cy = y;
        ball(x, cy, z, size, PINK, .85 * a, .55 * a, .07 * a, clock * .012); ball(x, cy, z, size * .9, VIOLET, .5 * a, .6 * a, .10 * a, -clock * .019);
        burn(x, y, z, size, r * .42 * a, 110, a); burn(x, y, z, size * .45, r * .75 * core, 46, core); climb(x, y, z, r * 1.25, r * 1.9, 44, r * 2.1 * out(boom - 5, grown + 4), r * 2 * into(leave, life), a, .02 + r * .003);
        runes(x, y + .09, z, r * .8 * out(3, boom), clock * .03, a, VIOLET); double up = out(boom + 3, grown + 4) * a; runes(x, y + r * 1.35, z, r * .62 * up, -clock * .04, up, PINK); halo(x, y + r * 1.35, z, r * .64 * up, r * .012, up); halo(x, y + r * 1.35, z, r * .27 * up, r * .008, up * .8);
        dot(x, cy + r * .12, z, r * 1.25 * core, r * 1.05 * core, WHITE, core * hot * .9); dot(x, cy, z, r * 2.6 * big, r * 2.6 * big, DEEP, .6 * a * (1 - .5 * gone));
        double wide = out(boom, boom + 9) * (1 - k(leave - 12, life - 6)); pillar(x, y, z, r * .15 * wide, Math.min(90, r * 9) * out(boom, boom + 6), wide);
        double flash = 1 - k(boom, boom + 9); dot(x, cy, z, r * 5 * flash, r * .22 * flash, WHITE, flash * hot); // one flat line of light through everything
        for (int i = 0; i < 3; i++) { double q = clamp((t - boom - i * 5) / (22 + i * 6)), e = 1 - (1 - q) * (1 - q) * (1 - q); if (q > 0 && q < 1) { ring(x, y + .12, z, r * (.3 + (1.7 + .25 * i) * e), r * (.13 - .03 * i) * (1 - q) + .05, i == 1 ? LILAC : VIOLET, (1 - q) * .95); } }
        for (int i = 0; i < 2; i++) { double q = out(boom + 2 + i * 3, grown + 6) * a, g = clock * (i == 0 ? .05 : -.07), tilt = .35 + .4 * i, rr = r * (1.12 + .13 * i) * q; if (q < .05) continue; // two thin orbits
            thread(s -> { double w = s * Math.PI * 2, ox = Math.cos(w) * rr, oz = Math.sin(w) * rr, oy = ox * Math.sin(tilt); ox *= Math.cos(tilt); return p(x + ox * Math.cos(g) - oz * Math.sin(g), cy + r * .15 + oy, z + ox * Math.sin(g) + oz * Math.cos(g)); }, s -> q * (.25 + .75 * Math.pow(.5 + .5 * Math.sin(s * 12.57 + clock * .3), 3)), 60, .02 + r * .006, LILAC); }
        rays(70, x, cy, z, r * .3, r * 2.1, boom, 26, .02 + r * .008, 1);
        for (int i = 0, n = many(60); i < n; i++) { double q = clamp((t - boom - 4 - rnd(i, 31) * 16) / 44); if (q <= 0 || q >= 1) continue; double g = rnd(i, 32) * 6.283 + q, d = r * (.25 + .85 * rnd(i, 33)), s = .05 + r * .012 * rnd(i, 34); dot(x + Math.cos(g) * d, y + .2 + q * r * (.5 + 1.1 * rnd(i, 35)), z + Math.sin(g) * d, s, s, i % 2 == 0 ? LILAC : VIOLET, Math.sin(Math.PI * q)); }
    }
    private void cocoon(Circuit floor) {
        double g = held(), beat = .5 + .5 * Math.sin(clock * .09);
        veil(hx, hy, hz, 8, .5 * g); crawl(floor, .5 + 6 * ease(clock / 40), 0, -1, g * (.6 + .4 * beat), .024);
        spiral(hx, hy, hz, 1.45, 2.9, many(8), .7, .035, .018, g * .8, .55); runes(hx, hy + .08, hz, 2 + .06 * beat, clock * .02, g * (.6 + .3 * beat), VIOLET); climb(hx, hy, hz, 3, 6, 16, 7 * ease(clock / 40), 0, g * .7, .018); motes(22, 3, hx, hy + 1.2, hz, 60, .02, g * .8);
    }
    private void rise(Circuit floor) {
        double a = 1 - k(30, 47), b = out(3, 9) * a;
        veil(hx, hy, hz, 16, .6 * a); crawl(floor, 14 * out(2, 22), 15 * into(26, 48), 2, 1, .036); ball(hx, hy + 1, hz, 3 * out(3, 12), VIOLET, a * (1 - k(8, 22)), .6 * (1 - k(8, 22)), 0, clock * .02);
        pillar(hx, hy, hz, .42 * b, 38 * out(3, 9), b); runes(hx, hy + .08, hz, 4 * out(1, 8), clock * .04, a, VIOLET); climb(hx, hy, hz, 4.2, 12, 34, 13 * out(3, 20), 0, a, .028); burn(hx, hy, hz, 2.6, 1.6 * b, 60, b); { double q = out(8, 16) * a; halo(hx, hy + 3.7, hz, 1.8 * q, .06, q); } spiral(hx, hy, hz, 1.6, 5, many(9), 1, .2, .03, b, .4); rays(40, hx, hy + 1, hz, .5, 8, 3, 22, .05, 1); for (int i = 0; i < 2; i++) { double q = clamp((t - 4 - i * 6) / 20); if (q > 0 && q < 1) ring(hx, hy + .1, hz, 9 * (1 - (1 - q) * (1 - q)), .6 * (1 - q) + .05, i == 0 ? LILAC : VIOLET, 1 - q); }
    }
    private void hush(Circuit floor) {
        double left = 1 - k(4, 22), s = k(12, 22) * (1 - k(24, 33)), y = hy + hh * .62;
        veil(hx, hy, hz, 8, .45 * (1 - k(16, 33))); crawl(floor, .3 + 8 * left, 0, -3, .4 + .6 * left, .026); spiral(hx, hy, hz, 1.8 * left + .1, 2.4, many(6), .8, .3, .02, left, .6); ring(hx, hy + .08, hz, 5 * left, .10, LILAC, left);
        dot(hx, y, hz, .8 * s, .8 * s, LILAC, s); dot(hx, y, hz, 2.4 * s, .06, WHITE, s);
    }
    private void latent(Circuit floor) {
        double g = k(0, 5) * (1 - k(22, 33)); crawl(floor, 7 * out(0, 14), 8 * into(18, 33), 2, 1, .028); spiral(hx, hy, hz, .85, 3, many(9), .55, .22, .026, g, .3); flat(GlowMesh.LIGHT, DOT, hx, hy + .06, hz, 2.6, VIOLET, .7 * g); dot(hx, hy + hh * .5, hz, 1.3, 1.9, DEEP, .55 * g);
        for (int s = -1; s <= 1; s += 2) { double ex = hx + fx * .33 - fz * .11 * s, ez = hz + fz * .33 + fx * .11 * s, y = hy + hh * .9; dot(ex, y, ez, .30 * g, .05 * g, WHITE, g); }
    }
    private void arms() {
        double up = k(0, 15), g = k(0, 4) * (1 - k(16, 23)), y = hy + hh * up; ring(hx, y, hz, .62, .10, LILAC, g); ring(hx, y, hz, .62, .30, DEEP, g); spiral(hx, hy, hz, .7, hh, many(5), 1.1, .25, .018, g, .1);
        double sx = hx + fx * .35 - fz * .42, sz = hz + fz * .35 + fx * .42, l = 1.7 * out(9, 15), a = k(8, 12) * (1 - k(16, 23)); beam(STREAK, p(sx, hy + .7, sz), p(sx + fx * l * .5, hy + .7 + l, sz + fz * l * .5), .13, LILAC, a, a);
    }
    private void cut() {
        double sx = hx + fx * .4, sy = hy + hh * .72, sz = hz + fz * .4, go = out(0, 3), back = into(4, 13), a = 1 - k(5, 13), dx = tx - sx, dy = ty - sy, dz = tz - sz;
        double[] A = p(sx + dx * back * .8, sy + dy * back * .8, sz + dz * back * .8), B = p(sx + dx * go, sy + dy * go, sz + dz * go); beam(STREAK, A, B, .55 * a, DEEP, a, a); beam(STREAK, A, B, .20 * a, LILAC, a, a); beam(STREAK, A, B, .06, WHITE, a, a);
        double l = Math.hypot(dx, dz) + 1e-6, nx = -dz / l, nz = dx / l; // and a wide thin arc where it ends
        thread(q -> { double w = (q - .5) * 2.4, e = Math.cos(w); return p(sx + dx * go + nx * Math.sin(w) * 1.7 - dx / l * (1 - e) * 1.7, sy + dy * go + Math.sin(w) * .5, sz + dz * go + nz * Math.sin(w) * 1.7 - dz / l * (1 - e) * 1.7); }, q -> a * Math.sin(Math.PI * q), 22, .05, LILAC);
    }
}
