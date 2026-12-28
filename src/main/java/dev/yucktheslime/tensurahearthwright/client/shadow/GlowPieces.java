package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;


/** What the scenes of {@link GlowScenes} are made of: points, threads, rings, balls and walls of light, and a little dark slime. No Minecraft in here. */
abstract class GlowPieces {
    static final int DEEP = 0x3A1CFF, VIOLET = 0x8A2CFF, LILAC = 0xD07CFF, PINK = 0xFF5CE8, WHITE = 0xFBEFFF;
    // where the pictures sit in glow.png: u, v, size, a little inside so that nothing bleeds in
    static final double[] DOT = {2, 2, 124}, LINE = {130, 2, 124}, STREAK = {258, 2, 124}, NODE = {386, 2, 124}, FULL = {16, 144, 96}, SHADE = {130, 130, 124}, PANEL = {257, 257, 254}, PLASMA = {1, 257, 254};

    final GlowMesh m;
    /** Camera, and the directions to the right and up of the picture. */
    public double camX, camY, camZ, rx, ry, rz, ux, uy, uz;
    /** Fewer pieces for weak computers and far away; calm: no sudden flash. */
    public double quality = 1;
    public boolean calm;
    /** Client-only visual cubes; no real blocks, physics or entities. */
    public boolean cosmeticDebris = true;
    public int recoveryRingColor = 0x42FF86;
    double t, clock, life, hx, hy, hz, hh, tx, ty, tz, fx, fz, R;
    int seed;

    GlowPieces(GlowMesh mesh) { m = mesh; }

    // ---- time ----
    static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static double ease(double v) { v = clamp(v); return v * v * (3 - 2 * v); }
    double k(double a, double b) { return ease((t - a) / (b - a)); }
    double out(double a, double b) { double q = 1 - clamp((t - a) / (b - a)); return 1 - q * q * q * q; }
    double into(double a, double b) { double q = clamp((t - a) / (b - a)); return q * q * q; }
    double rnd(int i, int salt) { long h = (seed * 31L + i) * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32; return (h & 0xFFFFFF) / (double) 0x1000000; }
    int many(int n) { return Math.max(1, (int) Math.round(n * quality)); }

    static int color(int rgb, double a) { return (int) (255 * clamp(a)) << 24 | rgb; }
    static int mix(int a, int b, double k) {
        k = clamp(k); int o = 0;
        for (int s = 0; s <= 16; s += 8) o |= (int) Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
        return o;
    }

    // ---- pieces ----
    void quad(int list, double[] pic, double[] a, double[] b, double[] c, double[] d, double u0, double u1, int ca, int cb, int cc, int cd) {
        if (!m.room(list) || (ca >>> 24 | cb >>> 24 | cc >>> 24 | cd >>> 24) == 0) return;
        double s = pic[2] / 512, u = pic[0] / 512, v = pic[1] / 512;
        m.corner(list, 0, a[0] - camX, a[1] - camY, a[2] - camZ, u + s * u0, v, ca);
        m.corner(list, 1, b[0] - camX, b[1] - camY, b[2] - camZ, u + s * u0, v + s, cb);
        m.corner(list, 2, c[0] - camX, c[1] - camY, c[2] - camZ, u + s * u1, v + s, cc);
        m.corner(list, 3, d[0] - camX, d[1] - camY, d[2] - camZ, u + s * u1, v, cd);
        m.done(list);
    }
    static double[] p(double x, double y, double z) { return new double[] {x, y, z}; }

    /** A soft point of light, always facing the viewer. */
    void dot(double x, double y, double z, double w, double h, int rgb, double a) {
        if (w <= 0 || a <= .004) return;
        int c = color(rgb, a);
        quad(GlowMesh.LIGHT, DOT, p(x - rx * w + ux * h, y - ry * w + uy * h, z - rz * w + uz * h), p(x - rx * w - ux * h, y - ry * w - uy * h, z - rz * w - uz * h),
            p(x + rx * w - ux * h, y + ry * w - uy * h, z + rz * w - uz * h), p(x + rx * w + ux * h, y + ry * w + uy * h, z + rz * w + uz * h), 0, 1, c, c, c, c);
    }
    /** Flat on the floor. */
    void flat(int list, double[] pic, double x, double y, double z, double r, int rgb, double a) {
        if (r <= 0 || a <= .004) return;
        int c = color(rgb, a);
        quad(list, pic, p(x - r, y, z - r), p(x - r, y, z + r), p(x + r, y, z + r), p(x + r, y, z - r), 0, 1, c, c, c, c);
    }
    /** A straight piece of light that shows its broad side to the viewer. */
    void beam(double[] pic, double[] a, double[] b, double w, int rgb, double fadeA, double fadeB) {
        if (w <= 0) return;
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], vx = (a[0] + b[0]) / 2 - camX, vy = (a[1] + b[1]) / 2 - camY, vz = (a[2] + b[2]) / 2 - camZ;
        double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-9) return;
        sx *= w / l; sy *= w / l; sz *= w / l;
        int ca = color(rgb, fadeA), cb = color(rgb, fadeB);
        quad(GlowMesh.LIGHT, pic, p(a[0] + sx, a[1] + sy, a[2] + sz), p(a[0] - sx, a[1] - sy, a[2] - sz), p(b[0] - sx, b[1] - sy, b[2] - sz), p(b[0] + sx, b[1] + sy, b[2] + sz), 0, 1, ca, ca, cb, cb);
    }
    interface Way { double[] at(double s); }
    interface Fade { double at(double s); }
    /** A thread of light along a curve: a wide soft one and a thin bright one in it. */
    void thread(Way way, Fade fade, int n, double w, int rgb) {
        n = Math.max(6, many(n));
        double[] a = way.at(0); double fa = fade.at(0);
        for (int i = 1; i <= n; i++) {
            double s = i / (double) n; double[] b = way.at(s); double fb = fade.at(s);
            if (fa + fb > .01) { beam(LINE, a, b, w * 2.6, rgb, fa * .5, fb * .5); beam(LINE, a, b, w * .8, WHITE, fa * .9, fb * .9); }
            a = b; fa = fb;
        }
    }
    /** A ring lying on the floor, soft on both sides. */
    void ring(double x, double y, double z, double r, double w, int rgb, double a) {
        if (r < .05 || a <= .004) return;
        int n = Math.max(24, many(72)), c = color(rgb, a);
        for (int i = 0; i < n; i++) {
            double q = Math.PI * 2 * i / n, e = Math.PI * 2 * (i + 1) / n, in = Math.max(0, r - w), o = r + w;
            quad(GlowMesh.LIGHT, LINE, p(x + Math.cos(q) * in, y, z + Math.sin(q) * in), p(x + Math.cos(q) * o, y, z + Math.sin(q) * o), p(x + Math.cos(e) * o, y, z + Math.sin(e) * o), p(x + Math.cos(e) * in, y, z + Math.sin(e) * in), 0, 1, c, c, c, c);
        }
    }
    /** How far a ball may reach that way before something holds it. */
    interface Wall { double at(double nx, double ny, double nz); }
    void ball(double x, double y, double z, double r, int rgb, double rim, double plasma, double fill, double turn) { ball(x, y, z, r, rgb, rim, plasma, fill, turn, null); }
    /** A ball of light, clear in the middle and bright at its edge, with threads of plasma that wander over it. */
    void ball(double x, double y, double z, double r, int rgb, double rim, double plasma, double fill, double turn, Wall wall) {
        if (r < .05 || rim + plasma + fill < .01) return;
        int n = Math.max(20, many(44 + (int) Math.min(24, r * .3))), h = n / 2;
        double[][] pos = new double[(n + 1) * (h + 1)][]; double[] edge = new double[pos.length];
        for (int j = 0; j <= h; j++) for (int i = 0; i <= n; i++) {
            double la = Math.PI * (j / (double) h - .5), lo = Math.PI * 2 * i / n, nx = Math.cos(la) * Math.cos(lo), ny = Math.sin(la), nz = Math.cos(la) * Math.sin(lo);
            double o = wall == null ? r : Math.min(r, wall.at(nx, ny, nz)); double[] q = pos[j * (n + 1) + i] = p(x + nx * o, y + ny * o, z + nz * o);
            double vx = q[0] - camX, vy = q[1] - camY, vz = q[2] - camZ, l = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-9, d = 1 - Math.abs((nx * vx + ny * vy + nz * vz) / l);
            edge[j * (n + 1) + i] = d * d * d;
        }
        for (int j = r > 40 ? h * 2 / 5 : 0; j < h; j++) for (int i = 0; i < n; i++) { // most of the lower half of a huge one is under the ground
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
    void veil(double x, double y, double z, double near, double a) {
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
    void crawl(Circuit c, double front, double back, double flow, double a, double w) {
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
    void floor(float[] q, int i, double w, int rgb, double a) {
        double x0 = q[i * 3], y0 = q[i * 3 + 1] + .045, z0 = q[i * 3 + 2], x1 = q[i * 3 + 3], y1 = q[i * 3 + 4] + .045, z1 = q[i * 3 + 5], dx = x1 - x0, dz = z1 - z0, l = Math.hypot(dx, dz);
        int c = color(rgb, a);
        if (l < 1e-4) { beam(LINE, p(x0, y0, z0), p(x1, y1, z1), w, rgb, a, a); return; }
        dx /= l; dz /= l; x0 -= dx * .02; z0 -= dz * .02; x1 += dx * .02; z1 += dz * .02;
        quad(GlowMesh.LIGHT, LINE, p(x0 - dz * w, y0, z0 + dx * w), p(x0 + dz * w, y0, z0 - dx * w), p(x1 + dz * w, y1, z1 - dx * w), p(x1 - dz * w, y1, z1 + dx * w), 0, 1, c, c, c, c);
    }
    /** The same lines standing in the air: they climb around a place, straight, with a bend of 45 degrees here and there, and mirror each other. */
    void climb(double x, double y, double z, double r, double h, int n, double front, double back, double a, double w) {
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
    void runes(double x, double y, double z, double r, double turn, double a, int rgb) {
        if (r < .1 || a < .01) return;
        double w = .016 * r + .028; ring(x, y, z, r, w * 1.5, rgb, a); ring(x, y, z, r * .82, w, rgb, a * .9); ring(x, y, z, r * .42, w, LILAC, a); ring(x, y, z, r * .30, w * .7, rgb, a * .8);
        for (int s = 0; s < 2; s++) for (int i = 0; i < 4; i++) { double q = turn + s * Math.PI / 4 + i * Math.PI / 2, e = q + Math.PI / 2, o = r * .82; bar(x + Math.cos(q) * o, y, z + Math.sin(q) * o, x + Math.cos(e) * o, z + Math.sin(e) * o, w, rgb, a * .85); }
        int n = many(24); for (int i = 0; i < n; i++) { double q = -turn * 1.5 + Math.PI * 2 * i / n, c = Math.cos(q), v = Math.sin(q), o = r * .91, l = r * .05; int kind = (int) (rnd(i, 51) * 4);
            bar(x + c * (o - l), y, z + v * (o - l), x + c * (o + l), z + v * (o + l), w * .7, LILAC, a); if (kind > 0) bar(x + c * o - v * l * .7, y, z + v * o + c * l * .7, x + c * (o + l) , z + v * (o + l), w * .6, LILAC, a); if (kind > 1) bar(x + c * (o - l) - v * l * .6, y, z + v * (o - l) + c * l * .6, x + c * (o - l) + v * l * .6, z + v * (o - l) - c * l * .6, w * .6, LILAC, a); }
        for (int i = 0; i < 4; i++) { double q = turn + i * Math.PI / 2, c = Math.cos(q), v = Math.sin(q); bar(x + c * r * .30, y, z + v * r * .30, x + c * r * 1.14, z + v * r * 1.14, w * .8, rgb, a); flat(GlowMesh.LIGHT, NODE, x + c * r * 1.14, y, z + v * r * 1.14, w * 5, LILAC, a); }
    }
    /** A solid ring of light in the air. */
    void halo(double x, double y, double z, double r, double w, double a) {
        halo(x, y, z, r, w, a, VIOLET, PINK);
    }
    void halo(double x, double y, double z, double r, double w, double a, int outer, int inner) {
        if (a < .01) return;
        Way way = q -> p(x + Math.cos(q * 6.2832) * r, y, z + Math.sin(q * 6.2832) * r); int n = Math.max(24, many(56)); double[] A = way.at(0);
        for (int i = 1; i <= n; i++) { double[] B = way.at(i / (double) n); beam(LINE, A, B, w * 4, outer, a * .6, a * .6); beam(LINE, A, B, w * 1.6, inner, a, a); beam(LINE, A, B, w * .7, WHITE, a, a); A = B; }
    }
    void bar(double x0, double y, double z0, double x1, double z1, double w, int rgb, double a) {
        double dx = x1 - x0, dz = z1 - z0, l = Math.hypot(dx, dz); if (l < 1e-6) return; dx *= w * 2 / l; dz *= w * 2 / l; int c = color(rgb, a);
        quad(GlowMesh.LIGHT, LINE, p(x0 - dz, y, z0 + dx), p(x0 + dz, y, z0 - dx), p(x1 + dz, y, z1 - dx), p(x1 - dz, y, z1 + dx), 0, 1, c, c, c, c);
    }
    /** Light that burns up from the floor along a circle, in tongues of different height. */
    void burn(double x, double y, double z, double r, double h, int n, double a) {
        n = many(n); if (r < .1 || a < .01) return;
        for (int i = 0; i < n; i++) { double q = Math.PI * 2 * (i + rnd(i, 61) * .7) / n, d = r * (.93 + .14 * rnd(i, 62)), l = h * (.3 + .7 * rnd(i, 63)) * (.65 + .35 * Math.sin(clock * (.5 + rnd(i, 64) * .5) + i * 2.4)), bx = x + Math.cos(q) * d, bz = z + Math.sin(q) * d;
            beam(STREAK, p(bx, y - l * .8, bz), p(bx + Math.cos(q) * l * .22, y + l, bz + Math.sin(q) * l * .22), r * 8 / n + .06, i % 3 == 0 ? PINK : VIOLET, a * .8, a * .8); if (i % 2 == 0) beam(STREAK, p(bx, y - l * .5, bz), p(bx, y + l * .55, bz), r * 3 / n + .04, WHITE, a * .7, a * .7); }
    }
    /** Threads that wind up around a place and close at the top. */
    void spiral(double x, double y, double z, double r, double h, int n, double turns, double speed, double w, double a, double close) {
        for (int i = 0; i < n; i++) {
            double start = Math.PI * 2 * i / n + rnd(i, 3), tall = h * (.75 + .5 * rnd(i, 4)), wide = r * (.7 + .5 * rnd(i, 5)); int s = i % 2 == 0 ? 1 : -1; double run = rnd(i, 6);
            thread(q -> { double g = start + s * (q * turns * Math.PI * 2 + clock * speed), d = wide * (1 - close * q * q) * (1 + .12 * Math.sin(q * 9 + clock * .2 + run * 6)); return p(x + Math.cos(g) * d, y + q * tall, z + Math.sin(g) * d); },
                q -> a * Math.sin(Math.PI * clamp(q)) * (.35 + .65 * Math.pow(.5 + .5 * Math.sin(q * 7 - clock * .35 + run * 6.28), 4)), 26, w, i % 3 == 0 ? LILAC : VIOLET);
        }
    }
    /** Motes that rise from the floor and are drawn to one point. */
    void motes(int n, double r, double px, double py, double pz, double pace, double size, double a) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double q = (clock / pace + rnd(i, 11)) % 1, g = rnd(i, 12) * Math.PI * 2 + q * 1.6, d = r * (.35 + .65 * rnd(i, 13)), e = q * q * q, sx = hx + Math.cos(g) * d, sz = hz + Math.sin(g) * d, y = hy + .1 + q * 1.8 * rnd(i, 14);
            double x = sx + (px - sx) * e, yy = y + (py - y) * e, z = sz + (pz - sz) * e, s = size * (.5 + rnd(i, 15)); dot(x, yy, z, s * 2.6, s * 2.6, i % 3 == 0 ? LILAC : DEEP, a * Math.sin(Math.PI * q));
        }
    }
    /** Fine lines thrown out from a point. */
    void rays(int n, double x, double y, double z, double from, double to, double start, double dur, double w, double a) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double q = clamp((t - start - rnd(i, 21) * dur * .35) / (dur * .65)); if (q <= 0 || q >= 1) continue;
            double g = rnd(i, 22) * Math.PI * 2, up = Math.asin(rnd(i, 23) * 1.1 - .1), e = 1 - (1 - q) * (1 - q) * (1 - q), d = from + (to - from) * e * (.6 + .4 * rnd(i, 24)), l = (to - from) * .22 * (1 - q), cx = Math.cos(g) * Math.cos(up), cy = Math.sin(up), cz = Math.sin(g) * Math.cos(up);
            double[] A = p(x + cx * Math.max(0, d - l), y + cy * Math.max(0, d - l), z + cz * Math.max(0, d - l)), B = p(x + cx * d, y + cy * d, z + cz * d);
            beam(STREAK, A, B, w * 2.4, VIOLET, a * (1 - q), a * (1 - q)); beam(STREAK, A, B, w * .7, WHITE, a * (1 - q), a * (1 - q));
        }
    }
    /** A pillar of light with soft walls. */
    void pillar(double x, double y, double z, double w, double h, double a) {
        double[] A = p(x, y, z), B = p(x, y + h, z);
        beam(LINE, A, B, w * 5, DEEP, a * .55, 0); beam(LINE, A, B, w * 2.2, VIOLET, a * .9, a * .1); beam(LINE, A, B, w * .8, WHITE, a, a * .3);
    }

    // ---- the pillar ----
    /** A standing tube of light, bright at its sides like glass, with something that climbs in its wall. White at the foot. */
    void tube(double x, double y, double z, double r, double h, int rgb, double[] pic, double rim, double veins, double fill, double climb, double turn) {
        if (r < .05 || rim + veins + fill < .01) return;
        int n = quality < .6 ? 48 : 72, rows = 14; double tile = Math.max(6, Math.PI * 2 * r / 8), white = Math.min(60, r * .5 + 5), pu = pic[0] / 512, pv = pic[1] / 512, s = pic[2] / 512;
        double[][] low = null; double[] lowEdge = null; double lowUp = 0, lowFade = 0; int lowColor = 0;
        for (int j = 0; j <= rows; j++) {
            double q = j / (double) rows, up = h * q * q * (.35 + .65 * q), fade = Math.pow(1 - q, .7); double[][] ring = new double[n + 1][]; double[] edge = new double[n + 1]; int c = mix(WHITE, rgb, up / white);
            for (int i = 0; i <= n; i++) { double g = Math.PI * 2 * i / n + turn, nx = Math.cos(g), nz = Math.sin(g); ring[i] = p(x + nx * r, y + up, z + nz * r); double vx = ring[i][0] - camX, vz = ring[i][2] - camZ, l = Math.hypot(vx, vz) + 1e-9, d = 1 - Math.abs((nx * vx + nz * vz) / l); edge[i] = d * d; }
            if (low != null) for (int i = 0; i < n; i++) {
                double[][] v = {ring[i], low[i], low[i + 1], ring[i + 1]}; double[] e = {edge[i], lowEdge[i], lowEdge[i + 1], edge[i + 1]}, f = {fade, lowFade, lowFade, fade}; int[] k = {c, lowColor, lowColor, c};
                if (rim + fill > .01) quad(GlowMesh.LIGHT, FULL, v[0], v[1], v[2], v[3], 0, 1, color(k[0], (fill + rim * e[0]) * f[0]), color(k[1], (fill + rim * e[1]) * f[1]), color(k[2], (fill + rim * e[2]) * f[2]), color(k[3], (fill + rim * e[3]) * f[3]));
                if (veins > .01 && m.room(GlowMesh.LIGHT)) {
                    double dv = Math.min(1, (up - lowUp) / tile), v0 = lowUp / tile - climb, u0 = (i % 9) / 9.0, u1 = u0 + 1 / 9.0; v0 = Math.min(v0 - Math.floor(v0), 1 - dv); double[] us = {u0, u0, u1, u1}, vs = {v0 + dv, v0, v0, v0 + dv};
                    for (int o = 0; o < 4; o++) m.corner(GlowMesh.LIGHT, o, v[o][0] - camX, v[o][1] - camY, v[o][2] - camZ, pu + s * us[o], pv + s * (1 - vs[o]), color(mix(k[o], WHITE, .35), veins * (.4 + .6 * e[o]) * f[o]));
                    m.done(GlowMesh.LIGHT);
                }
            }
            low = ring; lowEdge = edge; lowUp = up; lowFade = fade; lowColor = c;
        }
    }

    // ---- the earth ----
    static final int[] EARTH = {0x5B4430, 0x4A3A2C, 0x6E6E74, 0x57575E, 0x3F5A2C, 0x3A3A40};
    /** A block that was torn out and tumbles. */
    void block(double x, double y, double z, double size, double spin, double tip, int rgb, double a) {
        if (a < .02 || size < .02) return;
        double cs = Math.cos(spin), sn = Math.sin(spin), ct = Math.cos(tip), st = Math.sin(tip), s = size / 2; double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) { double px = (i & 1) == 0 ? -s : s, py = (i & 2) == 0 ? -s : s, pz = (i & 4) == 0 ? -s : s, qy = py * ct - pz * st, qz = py * st + pz * ct; c[i] = p(x + px * cs - qz * sn, y + qy, z + px * sn + qz * cs); }
        int[][] f = {{2, 6, 7, 3}, {0, 1, 5, 4}, {0, 2, 3, 1}, {5, 7, 6, 4}, {4, 6, 2, 0}, {1, 3, 7, 5}}; double[] shade = {1, .45, .8, .8, .62, .62};
        for (int i = 0; i < 6; i++) slime(c[f[i][0]], c[f[i][1]], c[f[i][2]], c[f[i][3]], mix(0, rgb, shade[i]), a, a);
    }
    /** The ground itself, pushed up and outward in front of the light. */
    void wave(double x, double y, double z, double r, double high, double wide, double a) {
        if (r < 1 || high < .05 || a < .02) return;
        int n = 72; double[][] top = new double[n + 1][], out = new double[n + 1][], in = new double[n + 1][];
        for (int i = 0; i <= n; i++) { int e = i % n; double g = Math.PI * 2 * e / n, c = Math.cos(g), s = Math.sin(g), h = high * (.55 + .9 * rnd(e, 17)) * (.85 + .15 * Math.sin(clock * .9 + e)), w = wide * (.8 + .4 * rnd(e, 18)); top[i] = p(x + c * (r + wide * .12), y + h, z + s * (r + wide * .12)); out[i] = p(x + c * (r + w), y - .6, z + s * (r + w)); in[i] = p(x + c * r * .99, y - .6, z + s * r * .99); }
        for (int i = 0; i < n; i++) { int dirt = EARTH[(int) (rnd(i, 19) * 4)]; slime(top[i], out[i], out[i + 1], top[i + 1], mix(0, dirt, .75), a, a); slime(in[i], top[i], top[i + 1], in[i + 1], mix(0, dirt, .45), a, a); beam(LINE, top[i], top[i + 1], .10 + r * .004, LILAC, a, a); }
    }

    // ---- walls ----
    interface Glow { double at(double u, double v); }
    /** A wall of circuits from o along a and b, in fields of four or five blocks so that waves of light can run through it. */
    void wall(double[] o, double[] a, double[] b, int rgb, Glow glow) {
        double la = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]), lb = Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
        int n = Math.max(1, (int) Math.round(la / 4.5)), k = Math.max(1, (int) Math.round(lb / 4.5)); if (lb < .05 || la < .05) return;
        double s = PANEL[2] / 512, pu = PANEL[0] / 512, pv = PANEL[1] / 512;
        for (int i = 0; i < n; i++) for (int j = 0; j < k && m.room(GlowMesh.LIGHT); j++) {
            int[] di = {0, 0, 1, 1}, dj = {0, 1, 1, 0}; int c = 0; double[][] q = new double[4][]; int[] col = new int[4];
            for (int e = 0; e < 4; e++) { double u = (i + di[e]) / (double) n, v = (j + dj[e]) / (double) k; q[e] = p(o[0] + a[0] * u + b[0] * v, o[1] + a[1] * u + b[1] * v, o[2] + a[2] * u + b[2] * v); double g = glow.at(u, v); col[e] = color(mix(rgb, WHITE, (g - .7) * .9), g); c |= col[e] >>> 24; }
            if (c == 0) continue;
            for (int e = 0; e < 4; e++) m.corner(GlowMesh.LIGHT, e, q[e][0] - camX, q[e][1] - camY, q[e][2] - camZ, pu + s * ((i & 1) + di[e]) * .5, pv + s * ((j & 1) + 1 - dj[e]) * .5, col[e]);
            m.done(GlowMesh.LIGHT);
        }
    }
    /** An edge of light, straight, with a soft glow around it. */
    void edge(double[] a, double[] b, double w, int rgb, double bright) { beam(LINE, a, b, w * 3.4, rgb, bright * .6, bright * .6); beam(LINE, a, b, w, WHITE, bright, bright); }

    // ---- slime ----
    static final int SLIME = 0x0C0816;
    /** A flat piece of dark slime. */
    void slime(double[] a, double[] b, double[] c, double[] d, int rgb, double a0, double a1) { int q = color(rgb, a0), r = color(rgb, a1); quad(GlowMesh.SOLID, FULL, a, b, c, d, 0, 1, q, q, r, r); }
    /** A small bar of dark slime between two places; side says which way its broad side lies. */
    void link(double[] a, double[] b, double wide, double thin, int side, double alpha) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9; dx /= l; dy /= l; dz /= l;
        double sx = -dz, sy = 0, sz = dx, q = Math.hypot(sx, sz); if (q < .05) { sx = 1; sz = 0; } else { sx /= q; sz /= q; }
        double ox = dy * sz - dz * sy, oy = dz * sx - dx * sz, oz = dx * sy - dy * sx, u = side == 0 ? wide : thin, v = side == 0 ? thin : wide;
        double[][] c = new double[8][]; for (int i = 0; i < 8; i++) { double[] e = i < 4 ? a : b; int k = i % 4; double s = k == 0 || k == 3 ? -u : u, t = k < 2 ? -v : v; c[i] = p(e[0] + sx * s + ox * t, e[1] + sy * s + oy * t, e[2] + sz * s + oz * t); }
        for (int k = 0; k < 4; k++) { int g = k == 1 || k == 3 ? 0x1A1030 : 0x261845; int e = (k + 1) % 4; slime(c[k], c[e], c[4 + e], c[4 + k], g, alpha, alpha); }
        slime(c[0], c[1], c[2], c[3], 0x30205A, alpha, alpha); slime(c[4], c[5], c[6], c[7], 0x30205A, alpha, alpha);
    }
    /** A chain that has come so far from a to b. */
    void chain(double[] a, double[] b, double come, double size, double alpha) {
        double l = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2])); int n = Math.max(2, (int) Math.round(l / (size * 2.1)));
        for (int i = 0; i < n; i++) { double s = i / (double) n, e = s + 1.25 / n; if (s > come) break; e = Math.min(1, e); link(lerp(a, b, s), lerp(a, b, e), size * .52, size * .17, i & 1, alpha); }
        double[] end = lerp(a, b, come); beam(LINE, a, end, size * .9, VIOLET, alpha * .22, alpha * .5);
    }
    static double[] lerp(double[] a, double[] b, double k) { return p(a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k); }
}
