package dev.yucktheslime.tensurahearthwright.client.weapon;

import static dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxCells.*;

/**
 * 3D brushes on top of {@link LegendVfxMesh}, made to build effects the way Tensura's are built: low-sided shells, rings and pillars that turn
 * against each other, tumbling cubes, big flat-colored cuts and hard little pixels. World coordinates in, camera-relative quads out. No Minecraft classes.
 */
class LegendVfxBrush {
    final LegendVfxMesh m;
    double camX, camY, camZ;
    /** 1 = all particles, less for far away effects or Minecraft's own "fewer particles" setting. */
    float quality = 1f;
    /** Minecraft's "hide lightning flashes" setting: bolts hold still. */
    boolean calm;
    int seed;
    /** age drives start and end and can be held back while a power keeps hitting; clock always runs, so nothing that turns ever jumps. */
    float age, clock;
    /** Size of the whole effect at its end (Tensura's effects shrink away, they do not fade), and see-through for the quiet held looks. */
    float solid = 1f;
    private int pal, rgb = 0xFFFFFF;
    private float al = 1f;

    LegendVfxBrush(LegendVfxMesh mesh) { m = mesh; }

    // ---- color
    /** Palette for everything that follows. */
    LegendVfxBrush in(int palette) { pal = palette; al = solid; rgb = 0xFFFFFF; return this; }
    LegendVfxBrush in(int palette, double alpha) { pal = palette; al = clamp((float) alpha) * solid; rgb = 0xFFFFFF; return this; }
    LegendVfxBrush shade(double s) { int v = (int) (255 * clamp((float) s)); rgb = v << 16 | v << 8 | v; return this; }

    // ---- time and chance
    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float ease(float v) { v = clamp(v); return v * v * (3 - 2 * v); }
    /** 0 before t0, 1 after t1, smooth between. */
    float k(double t0, double t1) { return ease((float) ((age - t0) / (t1 - t0))); }
    /** Fast start, slow end: shockwaves, bursts. */
    float out(double t0, double t1) { float t = 1 - clamp((float) ((age - t0) / (t1 - t0))); return 1 - t * t * t; }
    /** Slow start, fast end: things that fall or bite. */
    float into(double t0, double t1) { float t = clamp((float) ((age - t0) / (t1 - t0))); return t * t * t; }
    /** Springs up a little too far and settles, as Tensura's effects do when they appear. */
    float pop(double t0, double t1) { float t = clamp((float) ((age - t0) / (t1 - t0))), u = t - 1; return t <= 0 ? 0 : 1 + 2.4f * u * u * u + 1.4f * u * u; }
    /** Up with a spring from t0 to t1, down to nothing from t2 to t3. */
    float env(double t0, double t1, double t2, double t3) { return pop(t0, t1) * (1 - into(t2, t3)); }
    float rnd(int i, int salt) {
        int h = seed * 0x27D4EB2F + i * 0x9E3779B1 + salt * 0x85EBCA6B;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12; h *= 0x297A2D39; h ^= h >>> 15;
        return (h >>> 8) / 16777216f;
    }
    int many(int n) { return Math.max(1, Math.round(n * quality)); }
    static double sin(double deg) { return Math.sin(Math.toRadians(deg)); }
    static double cos(double deg) { return Math.cos(Math.toRadians(deg)); }
    /** The fast shiver that Tensura gives to everything that holds power. */
    double shiver(double amount) { return calm ? 0 : sin(clock * 250) * amount; }
    /** Picture number for a piece with several frames. */
    int frame(int first, int frames, double ticks) { return first + (int) (Math.max(0, clock) / ticks) % frames; }

    // ---- one quad
    private float[] at(double x, double y, double z) { return new float[] {(float) (x - camX), (float) (y - camY), (float) (z - camZ)}; }
    /** a top left, b bottom left, c bottom right, d top right; u and v 0..1 inside the piece. */
    private void quad(int cell, float[] a, float[] b, float[] c, float[] d, double u0, double v0, double u1, double v1) {
        double bx = pal % COLS * BLOCK_W + RECT[cell * 4], by = pal / COLS * BLOCK_H + RECT[cell * 4 + 1], w = RECT[cell * 4 + 2] - .06, h = RECT[cell * 4 + 3] - .06;
        float s0 = (float) ((bx + .03 + w * u0) / W), s1 = (float) ((bx + .03 + w * u1) / W), t0 = (float) ((by + .03 + h * v0) / H), t1 = (float) ((by + .03 + h * v1) / H);
        m.add(0, a[0], a[1], a[2], s0, t0, b[0], b[1], b[2], s0, t1, c[0], c[1], c[2], s1, t1, d[0], d[1], d[2], s1, t0, rgb, al);
    }
    private void plane(int cell, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) {
        quad(cell, at(x - ax + bx, y - ay + by, z - az + bz), at(x - ax - bx, y - ay - by, z - az - bz), at(x + ax - bx, y + ay - by, z + az - bz), at(x + ax + bx, y + ay + by, z + az + bz), 0, 0, 1, 1);
    }

    // ---- flat pieces. Sizes are half sizes in blocks.
    /** Always faces the viewer. */
    void board(int cell, double x, double y, double z, double w, double h, double roll) {
        double c = cos(roll), s = sin(roll);
        plane(cell, x, y, z, (m.rx * c + m.ux * s) * w, (m.ry * c + m.uy * s) * w, (m.rz * c + m.uz * s) * w, (m.ux * c - m.rx * s) * h, (m.uy * c - m.ry * s) * h, (m.uz * c - m.rz * s) * h);
    }
    /** Like board, but moved toward the viewer so that a body standing there does not hide it. */
    void front(int cell, double x, double y, double z, double w, double h, double roll, double by) {
        double dx = camX - x, dy = camY - y, dz = camZ - z, l = Math.sqrt(dx * dx + dy * dy + dz * dz), k = l < 1e-4 ? 0 : Math.min(by, l * .5) / l;
        board(cell, x + dx * k, y + dy * k, z + dz * k, w, h, roll);
    }
    /** Stands upright, turns only left and right to face the viewer. */
    void stand(int cell, double x, double y, double z, double w, double h, double lean) {
        double l = Math.sqrt(m.rx * m.rx + m.rz * m.rz), rx = l < 1e-4 ? 1 : m.rx / l, rz = l < 1e-4 ? 0 : m.rz / l, c = cos(lean), s = sin(lean);
        plane(cell, x, y, z, rx * c * w, s * w, rz * c * w, -rx * s * h, c * h, -rz * s * h);
    }
    /** Two pictures through each other, solid from every side: flames, swords, crystals. */
    void cross(int cell, double x, double y, double z, double w, double h, double turn) {
        plane(cell, x, y, z, cos(turn) * w, 0, sin(turn) * w, 0, h, 0); plane(cell, x, y, z, -sin(turn) * w, 0, cos(turn) * w, 0, h, 0);
    }
    /** Lies on the ground. */
    void flat(int cell, double x, double y, double z, double r, double turn) { plane(cell, x, y, z, cos(turn) * r, 0, sin(turn) * r, sin(turn) * r, 0, -cos(turn) * r); }
    /** Any direction: two half axes, across and up. */
    void sheet(int cell, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) { plane(cell, x, y, z, ax, ay, az, bx, by, bz); }

    // ---- rings, pillars, shells
    /**
     * A round strip with few sides around an axis that leans by tilt toward the direction lean. Lower edge: radius r0 at height y0 along the axis, upper edge r1 at y1.
     * Flames, waves and light stand on their lower edge; the picture repeats tiles times around.
     */
    void hoop(int cell, double x, double y, double z, double r0, double y0, double r1, double y1, int sides, int tiles, double turn, double lean, double tilt) { hoop(cell, x, y, z, r0, y0, r1, y1, sides, tiles, turn, lean, tilt, 0, 1); }
    void hoop(int cell, double x, double y, double z, double r0, double y0, double r1, double y1, int sides, int tiles, double turn, double lean, double tilt, double v0, double v1) {
        if (Math.max(Math.abs(r0), Math.abs(r1)) < .02) return;
        if (quality < .45f) { sides = Math.max(6, sides * 2 / 3); tiles = Math.min(tiles, sides); } // far away or on low settings: fewer corners
        sides = Math.max(sides, tiles); int per = Math.max(1, Math.round((float) sides / tiles)), n = per * tiles;
        double cl = cos(lean), sl = sin(lean), ct = cos(tilt), st = sin(tilt); // axis (cl st, ct, sl st); u (cl ct, -st, sl ct); v (-sl, 0, cl)
        float[] p = null, q = null;
        for (int i = 0; i <= n; i++) {
            double a = 360.0 * i / n + turn, c = cos(a), s = sin(a), ux = cl * ct * c - sl * s, uy = -st * c, uz = sl * ct * c + cl * s;
            float[] top = at(x + ux * r1 + cl * st * y1, y + uy * r1 + ct * y1, z + uz * r1 + sl * st * y1), low = at(x + ux * r0 + cl * st * y0, y + uy * r0 + ct * y0, z + uz * r0 + sl * st * y0);
            if (p != null) { double u = (i - 1) % per / (double) per; quad(cell, p, q, low, top, u, v0, u + 1.0 / per, v1); }
            p = top; q = low;
        }
    }
    /** Upright round wall. */
    void tube(int cell, double x, double y, double z, double low, double top, double h, int sides, int tiles, double turn) { hoop(cell, x, y, z, low, 0, top, h, sides, tiles, turn, 0, 0); }
    /** Flat ring on the ground. */
    void ring(int cell, double x, double y, double z, double in, double out, int sides, int tiles, double turn) { hoop(cell, x, y, z, in, 0, out, 0, sides, tiles, turn, 0, 0); }
    /** A turning ring that leans over, thicker in the middle: the bands around Tensura's big attacks. h is its full height. */
    void belt(int cell, double x, double y, double z, double r, double h, double turn, double lean, double tilt) { hoop(cell, x, y, z, r, -h * .5, r * 1.04, h * .5, 12, 4, turn, lean, tilt); }
    /**
     * A ball of five rings with twelve sides, every ring turning its own way. y is its lowest point. open 0..1 grows it from a disc on the ground
     * over a bowl to the full ball.
     */
    void shell(int cell, double x, double y, double z, double r, double open, double speed, int salt) {
        if (r < .03 || open < .02) return;
        double[] lat = {-90, -52, -18, 18, 52, 90}; int[] way = {1, -1, 1, -1, 1}; double[] pace = {.7, 1.15, 1, 1.3, .8};
        for (int i = 0; i < 5; i++) {
            double a = -90 + (lat[i] + 90) * open, b = -90 + (lat[i + 1] + 90) * open, v = ((salt * 7 + i * 11) % 12) / 32.0;
            hoop(cell, x, y + r, z, cos(a) * r, sin(a) * r, cos(b) * r, sin(b) * r, 12, i == 0 || i == 4 ? 3 : 6, clock * speed * way[i] * pace[i] + salt * 40 + i * 25, 0, 0, v, v + .62);
        }
    }

    // ---- solid pieces
    private static final double[][] CORNER = {{-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}};
    private static final int[][] SIDE = {{3, 0, 1, 2}, {6, 5, 4, 7}, {7, 4, 0, 3}, {2, 1, 5, 6}, {7, 3, 2, 6}, {0, 4, 5, 1}};
    private static final double[] LIT = {.84, .84, .7, .7, 1, .55};
    /** A tumbling cube, the heart of Tensura's magic spheres. */
    void cube(int cell, double x, double y, double z, double r, double a, double b, double c) {
        double ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b), cc = cos(c), sc = sin(c); float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            double px = CORNER[i][0] * r, py = CORNER[i][1] * r, pz = CORNER[i][2] * r, qx = px * cc - py * sc, qy = px * sc + py * cc, ry = qy * cb - pz * sb, rz = qy * sb + pz * cb;
            p[i] = at(x + qx * ca + rz * sa, y + ry, z - qx * sa + rz * ca);
        }
        for (int[] s : SIDE) quad(cell, p[s[0]], p[s[1]], p[s[2]], p[s[3]], 0, 0, 1, 1);
    }
    /** Four walls between two squares around an axis; the upper one may be a point. */
    private void trunk(int cell, double[] o, double[] ax, double[] u, double[] v, double h0, double r0, double h1, double r1, double v0, double v1, boolean lid) {
        float[][] low = new float[4][], top = new float[4][]; double[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) { low[i] = corner(o, ax, u, v, h0, c[i][0] * r0, c[i][1] * r0); top[i] = corner(o, ax, u, v, h1, c[i][0] * r1, c[i][1] * r1); }
        int keep = rgb;
        for (int i = 0; i < 4; i++) { shade(i == 0 ? 1 : i == 1 ? .82 : i == 2 ? .68 : .9); quad(cell, top[i], low[i], low[(i + 1) % 4], top[(i + 1) % 4], 0, v0, 1, v1); }
        rgb = keep;
        if (lid) quad(cell, top[0], top[1], top[2], top[3], .1, .1, .7, .4);
    }
    private float[] corner(double[] o, double[] ax, double[] u, double[] v, double h, double p, double q) { return at(o[0] + ax[0] * h + u[0] * p + v[0] * q, o[1] + ax[1] * h + u[1] * p + v[1] * q, o[2] + ax[2] * h + u[2] * p + v[2] * q); }
    /**
     * A spike built from blocks like Tensura's: a broad foot, a waist, a long tip, and two splinters at the foot. The direction need not be unit length.
     * w is half its width at the foot.
     */
    void spire(int cell, double x, double y, double z, double dx, double dy, double dz, double h, double w, double turn, boolean splinters) {
        if (h < .04) return;
        double l = Math.max(1e-5, Math.sqrt(dx * dx + dy * dy + dz * dz)); double[] ax = {dx / l, dy / l, dz / l}, o = {x, y, z}, p = Math.abs(ax[1]) > .95 ? new double[] {1, 0, 0} : new double[] {-ax[2], 0, ax[0]};
        double d = p[0] * ax[0] + p[1] * ax[1] + p[2] * ax[2], n = 0; for (int i = 0; i < 3; i++) { p[i] -= ax[i] * d; n += p[i] * p[i]; } n = Math.sqrt(n);
        for (int i = 0; i < 3; i++) p[i] /= n;
        double[] q = {ax[1] * p[2] - ax[2] * p[1], ax[2] * p[0] - ax[0] * p[2], ax[0] * p[1] - ax[1] * p[0]}, u = new double[3], v = new double[3];
        for (int i = 0; i < 3; i++) { u[i] = p[i] * cos(turn) + q[i] * sin(turn); v[i] = q[i] * cos(turn) - p[i] * sin(turn); }
        trunk(cell, o, ax, u, v, 0, w, h * .34, w * .86, .5, 1, true); trunk(cell, o, ax, u, v, h * .34, w * .62, h * .62, w * .5, .2, .62, true); trunk(cell, o, ax, u, v, h * .62, w * .34, h, .01, 0, .6, false);
        if (splinters) for (int s = -1; s <= 1; s += 2) {
            double[] a = new double[3], f = new double[3]; for (int i = 0; i < 3; i++) { a[i] = ax[i] * .82 + u[i] * .57 * s; f[i] = o[i] + u[i] * w * .8 * s; }
            trunk(cell, f, a, u, v, 0, w * .34, h * .42, .01, 0, .7, false);
        }
    }
    /** An upright box turned to yaw, all sizes halved: along yaw, up, across. */
    void box(int cell, double x, double y, double z, double yaw, double a, double b, double c) {
        double ca = cos(yaw), sa = sin(yaw); float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) { double px = CORNER[i][0] * a, pz = CORNER[i][2] * c; p[i] = at(x + px * ca - pz * sa, y + CORNER[i][1] * b, z + px * sa + pz * ca); }
        for (int i = 0; i < 6; i++) { shade(LIT[i]); quad(cell, p[SIDE[i][0]], p[SIDE[i][1]], p[SIDE[i][2]], p[SIDE[i][3]], 0, 0, 1, 1); }
        shade(1);
    }
    /** A blocky person looking toward yaw, for shadows and afterimages. */
    void person(int cell, double x, double y, double z, double yaw, double height) {
        double u = height / 32; if (u < .004) return;
        double sx = -sin(yaw), sz = cos(yaw);
        box(cell, x, y + 28 * u, z, yaw, 4 * u, 4 * u, 4 * u); box(cell, x, y + 18 * u, z, yaw, 2 * u, 6 * u, 4 * u);
        for (int s = -1; s <= 1; s += 2) { box(cell, x + sx * 6 * u * s, y + 18 * u, z + sz * 6 * u * s, yaw, 2 * u, 6 * u, 1.9 * u); box(cell, x + sx * 2 * u * s, y + 6 * u, z + sz * 2 * u * s, yaw, 2 * u, 6 * u, 1.9 * u); }
    }
    /** A flat box standing on edge, facing the direction yaw: shields, slabs, tablets. */
    void slab(int cell, double x, double y, double z, double yaw, double w, double h, double thick) {
        double fx = cos(yaw), fz = sin(yaw);
        for (int s = -1; s <= 1; s += 2) { shade(s > 0 ? 1 : .7); plane(cell, x + fx * thick * s, y, z + fz * thick * s, -fz * w, 0, fx * w, 0, h, 0); }
        shade(1);
    }

    // ---- strips
    /** A strip along points (x,y,z,...) that always shows its broad side. Widths are half widths at start, middle and end. */
    void path(int cell, double[] p, double w0, double w1, double w2, double tiles, double shift) {
        int n = p.length / 3; if (n < 2) return;
        float[] pl = null, pr = null; double ua = 0; shift -= Math.floor(shift);
        for (int i = 0; i < n; i++) {
            int b = Math.max(0, i - 1) * 3, e = Math.min(n - 1, i + 1) * 3;
            double dx = p[e] - p[b], dy = p[e + 1] - p[b + 1], dz = p[e + 2] - p[b + 2], vx = p[i * 3] - camX, vy = p[i * 3 + 1] - camY, vz = p[i * 3 + 2] - camZ;
            double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz), t = (double) i / (n - 1), w = t < .5 ? w0 + (w1 - w0) * t * 2 : w1 + (w2 - w1) * (t * 2 - 1);
            if (l < 1e-7) { sx = m.rx; sy = m.ry; sz = m.rz; l = 1; }
            w /= l;
            float[] left = {(float) (vx + sx * w), (float) (vy + sy * w), (float) (vz + sz * w)}, right = {(float) (vx - sx * w), (float) (vy - sy * w), (float) (vz - sz * w)};
            double u = shift + t * tiles;
            if (pl != null) piece(cell, pl, pr, left, right, ua, u);
            pl = left; pr = right; ua = u;
        }
    }
    /** One piece of a strip; it is cut where the picture repeats. */
    private void piece(int cell, float[] p0, float[] q0, float[] p1, float[] q1, double u0, double u1) {
        double base = Math.floor(u0 + 1e-6);
        for (int guard = 0; guard < 8 && u1 > base + 1.0001; guard++) {
            float t = (float) ((base + 1 - u0) / (u1 - u0)); float[] pm = mix(p0, p1, t), qm = mix(q0, q1, t);
            quad(cell, p0, q0, qm, pm, Math.max(0, u0 - base), 0, 1, 1); p0 = pm; q0 = qm; u0 = base + 1; base++;
        }
        quad(cell, p0, q0, q1, p1, Math.max(0, u0 - base), 0, Math.min(1, u1 - base), 1);
    }
    private static float[] mix(float[] p, float[] q, float t) { return new float[] {p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t, p[2] + (q[2] - p[2]) * t}; }
    void line(int cell, double x0, double y0, double z0, double x1, double y1, double z1, double w0, double w1, double tiles, double shift) {
        double[] p = new double[15]; for (int i = 0; i < 5; i++) { double t = i / 4.0; p[i * 3] = x0 + (x1 - x0) * t; p[i * 3 + 1] = y0 + (y1 - y0) * t; p[i * 3 + 2] = z0 + (z1 - z0) * t; }
        path(cell, p, w0, (w0 + w1) / 2, w1, tiles, shift);
    }
    /** Points of a curve that bows up (or sideways) between two places; from and to are the part of it to draw, 0..1. */
    double[] bow(double x0, double y0, double z0, double x1, double y1, double z1, double up, double side, double from, double to) {
        int n = 11; double[] p = new double[n * 3]; double dx = x1 - x0, dz = z1 - z0, l = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        for (int i = 0; i < n; i++) { double t = from + (to - from) * i / (n - 1), b = 4 * t * (1 - t); p[i * 3] = x0 + dx * t - dz / l * side * b; p[i * 3 + 1] = y0 + (y1 - y0) * t + up * b; p[i * 3 + 2] = z0 + dz * t + dx / l * side * b; }
        return p;
    }
    /** Lightning: chunky zigzag pieces with side branches. It jumps to a new shape every two ticks unless flashes are off. */
    void bolt(double x0, double y0, double z0, double x1, double y1, double z1, double w, int salt) {
        int shape = calm ? salt * 31 : salt * 31 + (int) (clock / 2) * 7;
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, len = Math.sqrt(dx * dx + dy * dy + dz * dz); if (len < .05) return;
        int n = Math.max(2, Math.min(9, (int) Math.round(len / (w * 4.6)))); double jag = Math.min(.5, .07 * len); double[] a = {x0, y0, z0};
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n, j = i == n ? 0 : jag; double[] b = {x0 + dx * t + (rnd(shape + i, 1) - .5) * 2 * j, y0 + dy * t + (rnd(shape + i, 2) - .5) * 2 * j, z0 + dz * t + (rnd(shape + i, 3) - .5) * 2 * j};
            path(BOLT0 + (int) (rnd(shape + i, 4) * 4), new double[] {a[0], a[1], a[2], b[0], b[1], b[2]}, w, w, w, 1, 0);
            if (i < n && i % 2 == 1 && quality > .5f) { double f = jag * 2.4 + w; path(BOLT0 + (int) (rnd(shape + i, 5) * 4), new double[] {b[0], b[1], b[2], b[0] + (rnd(shape + i, 6) - .5) * 2 * f, b[1] + (rnd(shape + i, 7) - .6) * 2 * f, b[2] + (rnd(shape + i, 8) - .5) * 2 * f}, w * .6, w * .4, w * .2, 1, 0); }
            a = b;
        }
    }
    /** Lightning crawling over a cube around a core: Tensura's thunder spheres. */
    void sparksAround(double x, double y, double z, double r, int salt) {
        for (int i = 0; i < 4; i++) {
            int s = salt * 17 + i + (calm ? 0 : (int) (clock / 2) * 5); double a = rnd(s, 1) * 360, b = rnd(s, 2) * 140 - 70, c = a + 60 + rnd(s, 3) * 60, d = rnd(s, 4) * 140 - 70;
            path(BOLT0 + (int) (rnd(s, 5) * 4), new double[] {x + cos(a) * cos(b) * r, y + sin(b) * r, z + sin(a) * cos(b) * r, x + cos((a + c) / 2) * r, y + sin((b + d) / 2) * r, z + sin((a + c) / 2) * r, x + cos(c) * cos(d) * r, y + sin(d) * r, z + sin(c) * cos(d) * r}, r * .28, r * .34, r * .22, 1, 0);
        }
    }
    /**
     * A sword cut: a crescent on a tilted circle around x,y,z. yaw is where its middle points, tilt leans it (0 flat, 90 upright).
     * open turns its broad side toward the one who struck, who would see only a thin line otherwise.
     * sweep 0..1 draws it from one end to the other; tail is how much of it still shows behind the blade. The ends run out in points.
     */
    void cut(int cell, double x, double y, double z, double yaw, double tilt, double open, double r, double width, double spread, float sweep, float tail) {
        double ax = cos(yaw), az = sin(yaw), sx = -az * cos(tilt), sy = sin(tilt), sz = ax * cos(tilt), co = cos(open), so = sin(open), fx = ax * co + az * sin(tilt) * so, fy = cos(tilt) * so, fz = az * co - ax * sin(tilt) * so; int n = 16; float from = Math.max(0, sweep - tail);
        if (sweep - from < .01f) return;
        float[] po = null, pi = null;
        for (int i = 0; i <= n; i++) {
            float t = from + (sweep - from) * i / n; double body = Math.pow(Math.sin(Math.PI * clamp(t * .98f + .01f)), .8), g = (t - .5) * spread, c = cos(g), s = sin(g), ri = r - width * body;
            float[] o = at(x + (fx * c + sx * s) * r, y + (fy * c + sy * s) * r, z + (fz * c + sz * s) * r), q = at(x + (fx * c + sx * s) * ri, y + (fy * c + sy * s) * ri, z + (fz * c + sz * s) * ri);
            if (po != null) quad(cell, po, pi, q, o, (i - 1) / (double) n, 0, i / (double) n, 1);
            po = o; pi = q;
        }
    }

    // ---- crowds of small pieces. They get smaller instead of fading.
    /** Thrown outward from one place, pulled down by weight. cubes: solid tumbling ones instead of pictures. */
    void burst(int cell, int n, double x, double y, double z, double reach, double weight, double size, double start, double life, boolean cubes) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 11) * 2) / (life * (.6 + .4 * rnd(i, 12))); if (t <= 0 || t >= 1) continue;
            double yaw = rnd(i, 13) * 360, up = rnd(i, 14) * 150 - 50, go = (1 - (1 - t) * (1 - t)) * reach * (.45 + .55 * rnd(i, 15)), s = size * (.6 + .6 * rnd(i, 16)) * Math.min(1, (1 - t) * 2.2), px = x + cos(yaw) * cos(up) * go, py = y + sin(up) * go - weight * t * t, pz = z + sin(yaw) * cos(up) * go;
            if (cubes) cube(cell, px, py, pz, s, age * 14 + i * 40, age * 9 + i * 70, i * 30); else board(cell, px, py, pz, s, s, ((int) (rnd(i, 17) * 4)) * 45);
        }
    }
    /** Floats up from a circle on the ground, again and again. */
    void rise(int cell, int n, double x, double y, double z, double r, double h, double size, double life, double sway) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (clock / life + rnd(i, 21)) % 1.0, yaw = rnd(i, 22) * 360 + sway * t, d = r * Math.sqrt(rnd(i, 23) * .9 + .1), s = size * (.6 + .6 * rnd(i, 24)) * Math.min(1, t * 6) * Math.min(1, (1 - t) * 2.5);
            if (s > .01) board(cell, x + cos(yaw) * d, y + t * h * (.6 + .4 * rnd(i, 25)), z + sin(yaw) * d, s, s, 0);
        }
    }
    /** Drawn in from all sides to one place. */
    void gather(int cell, int n, double x, double y, double z, double r, double size, double start, double life, boolean cubes) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 31) * life * .5) / (life * .5); if (t <= 0 || t >= 1) continue;
            double yaw = rnd(i, 32) * 360 + t * t * 200, up = rnd(i, 33) * 130 - 40, d = r * (1 - t * t) * (.5 + .5 * rnd(i, 34)), s = size * (.6 + .6 * rnd(i, 35)) * Math.min(1, t * 5) * (1 - t * .5), px = x + cos(yaw) * cos(up) * d, py = y + sin(up) * d, pz = z + sin(yaw) * cos(up) * d;
            if (cubes) cube(cell, px, py, pz, s, age * 12 + i * 50, age * 8 + i * 20, i * 45); else board(cell, px, py, pz, s, s, 0);
        }
    }
    /** Flies from one place to another along spread-out arcs. */
    void stream(int cell, int n, double x0, double y0, double z0, double x1, double y1, double z1, double spread, double size, double start, double life, boolean cubes) {
        n = many(n); double dx = x1 - x0, dz = z1 - z0, l = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 41) * life * .45) / (life * .55); if (t <= 0 || t >= 1) continue;
            double e = t * t * (3 - 2 * t), b = Math.sin(Math.PI * t) * spread, yaw = rnd(i, 42) * 360, s = size * (.6 + .6 * rnd(i, 43)) * Math.min(1, t * 6) * Math.min(1, (1 - t) * 6), px = x0 + dx * e - dz / l * cos(yaw) * b, py = y0 + (y1 - y0) * e + (sin(yaw) * .8 + .4) * b, pz = z0 + dz * e + dx / l * cos(yaw) * b;
            if (cubes) cube(cell, px, py, pz, s, age * 15 + i * 50, age * 11 + i * 20, i * 45); else board(cell, px, py, pz, s, s, 0);
        }
    }
    /** Smoke in hard puffs that get smaller. */
    void smoke(int n, double x, double y, double z, double reach, double up, double size, double start, double life) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 51) * life * .3) / (life * .7); if (t <= 0 || t >= 1) continue;
            double yaw = rnd(i, 52) * 360, go = (1 - (1 - t) * (1 - t)) * reach * (.4 + .6 * rnd(i, 53)), s = size * (.7 + .5 * rnd(i, 54));
            board(PUFF0 + Math.min(3, (int) (t * 4)), x + cos(yaw) * go, y + rnd(i, 55) * .5 + up * t, z + sin(yaw) * go, s, s, 0);
        }
    }

    // ---- Tensura's own pieces
    /** One of Tensura's flat pictures, any direction. False when the game does not have it. */
    boolean art(LegendVfxArt.Part p, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) {
        if (!m.have[p.file()]) return false;
        float[] a = at(x - ax + bx, y - ay + by, z - az + bz), b = at(x - ax - bx, y - ay - by, z - az - bz), c = at(x + ax - bx, y + ay - by, z + az - bz), d = at(x + ax + bx, y + ay + by, z + az + bz);
        m.add(LegendVfxMesh.OWN + p.file(), a[0], a[1], a[2], p.u0(), p.v0(), b[0], b[1], b[2], p.u0(), p.v1(), c[0], c[1], c[2], p.u1(), p.v1(), d[0], d[1], d[2], p.u1(), p.v0(), 0xFFFFFF, solid);
        return true;
    }
    boolean artFlat(LegendVfxArt.Part p, double x, double y, double z, double r, double turn) { return r < .02 ? m.have[p.file()] : art(p, x, y, z, cos(turn) * r, 0, sin(turn) * r, sin(turn) * r, 0, -cos(turn) * r); }
    /** Is this model of Tensura's, with this picture, there to be played? */
    boolean can(int model, int file) { return m.models[model] != null && m.have[file]; }
    /** Plays one clip of a Tensura model at a given moment, in seconds. False when it is not there. */
    boolean model(int model, int file, String clip, double seconds, double x, double y, double z, double yaw, double pitch, double roll, double size) {
        if (!can(model, file) || clip != null && !m.models[model].has(clip)) return false;
        if (size > .02) m.models[model].draw(m, file, clip, seconds, x - camX, y - camY, z - camZ, yaw, pitch, roll, size, 0xFFFFFF, solid);
        return true;
    }
    /**
     * Plays start, loop and stop of a Tensura effect inside our own time: it appears within in ticks, is gone out ticks later than leave,
     * and loops between. pace speeds up the loop.
     */
    boolean play(int model, int file, String start, String loop, String stop, double in, double leave, double out, double pace, double x, double y, double z, double yaw, double pitch, double size) {
        if (!can(model, file)) return false;
        LegendVfxModel a = m.models[model]; if (!a.has(start) || !a.has(loop) || !a.has(stop)) return false;
        if (age < in) return model(model, file, start, age / in * a.length(start), x, y, z, yaw, pitch, 0, size);
        if (age < leave) { double l = a.length(loop); return model(model, file, loop, l > 0 ? clock / 20 * pace % l : 0, x, y, z, yaw, pitch, 0, size); }
        return age >= leave + out || model(model, file, stop, (age - leave) / out * a.length(stop), x, y, z, yaw, pitch, 0, size);
    }
}
