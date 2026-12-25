package dev.yucktheslime.tensurahearthwright.client.weapon;

/** Simple 3D brushes on top of {@link LegendVfxMesh}. World coordinates in, camera-relative quads out. No Minecraft classes. */
class LegendVfxBrush {
    // cells of legend_shapes.png
    static final int GLOW = 0, STAR = 1, RING = 2, SLASH = 3, BOLT = 4, BEAM = 5, FLAME = 6, SMOKE = 7, CRACK = 8, ICE = 9, SWIRL = 10, HEX = 11,
        RUNES = 12, FEATHER = 13, WATER = 14, CHAIN = 15, DROP = 16, PETAL = 17, SWORD = 18, FANG = 19, RAYS = 20, GLASS = 21, CLOTH = 22, WAVES = 23,
        ROCK = 24, PLATE = 25, NEEDLE = 26, BUBBLE = 27, CREST = 28, CURTAIN = 29, FRAME = 30, SNOW = 31;

    final LegendVfxMesh m;
    double camX, camY, camZ;
    /** 1 = all particles, less for far away effects or Minecraft's own "fewer particles" setting. */
    float quality = 1f;
    /** Minecraft's "hide lightning flashes" setting: bolts hold still and big flashes are left out. */
    boolean calm;
    int seed;
    float age;
    /** Fade of the whole effect. */
    float fade = 1f;
    private int sheet, blend = LegendVfxMesh.GLOW, rgb = 0xFFFFFF, rgb2 = 0xFFFFFF;
    private float a = 1f, a2 = 1f;

    LegendVfxBrush(LegendVfxMesh mesh) { m = mesh; }

    // ---- colour
    LegendVfxBrush glow(int c, double alpha) { return paint(LegendVfxMesh.GLOW, c, alpha, c, alpha); }
    LegendVfxBrush dark(int c, double alpha) { return paint(LegendVfxMesh.DARK, c, alpha, c, alpha); }
    /** Second colour is used at the far edge: the tail of a slash, the bottom of a wall, the inside of a ring. */
    LegendVfxBrush glow(int c, double alpha, int c2, double alpha2) { return paint(LegendVfxMesh.GLOW, c, alpha, c2, alpha2); }
    LegendVfxBrush dark(int c, double alpha, int c2, double alpha2) { return paint(LegendVfxMesh.DARK, c, alpha, c2, alpha2); }
    /** Everything until {@link #below()} is drawn over all other effects. */
    void top() { layer = 2; }
    void below() { layer = 0; }
    private int layer;
    private LegendVfxBrush paint(int b, int c, double x, int c2, double x2) {
        blend = b + layer; rgb = c; rgb2 = c2;
        a = clamp((float) x) * fade; a2 = clamp((float) x2) * fade;
        return this;
    }

    // ---- time and chance
    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float ease(float v) { v = clamp(v); return v * v * (3 - 2 * v); }
    /** 0 before t0, 1 after t1, smooth between. */
    float k(double t0, double t1) { return ease((float) ((age - t0) / (t1 - t0))); }
    /** Fast start, slow end: shockwaves, bursts. */
    float out(double t0, double t1) { float t = 1 - clamp((float) ((age - t0) / (t1 - t0))); return 1 - t * t * t; }
    /** Slow start, fast end: things that fall or bite. */
    float in(double t0, double t1) { float t = clamp((float) ((age - t0) / (t1 - t0))); return t * t * t; }
    /** Up from t0 to t1, down from t2 to t3. */
    float env(double t0, double t1, double t2, double t3) { return k(t0, t1) * (1 - k(t2, t3)); }
    float rnd(int i, int salt) {
        int h = seed * 0x27D4EB2F + i * 0x9E3779B1 + salt * 0x85EBCA6B;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12; h *= 0x297A2D39; h ^= h >>> 15;
        return (h >>> 8) / 16777216f;
    }
    int many(int n) { return Math.max(1, Math.round(n * quality)); }
    static double sin(double deg) { return Math.sin(Math.toRadians(deg)); }
    static double cos(double deg) { return Math.cos(Math.toRadians(deg)); }

    // ---- flat pictures
    private void raw(int cell, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) {
        float px = (float) (x - camX), py = (float) (y - camY), pz = (float) (z - camZ);
        float ex = (float) ax, ey = (float) ay, ez = (float) az, fx = (float) bx, fy = (float) by, fz = (float) bz;
        m.quad(sheet, blend, cell, px - ex + fx, py - ey + fy, pz - ez + fz, px - ex - fx, py - ey - fy, pz - ez - fz,
            px + ex - fx, py + ey - fy, pz + ez - fz, px + ex + fx, py + ey + fy, pz + ez + fz,
            0, 0, 0, 1, 1, 1, 1, 0, rgb, a, rgb2, a2, rgb2, a2, rgb, a);
    }
    /** Always faces the viewer. Sizes are half-widths; roll in degrees. */
    void board(int cell, double x, double y, double z, double w, double h, double roll) {
        double c = cos(roll), s = sin(roll);
        raw(cell, x, y, z, (m.rx * c + m.ux * s) * w, (m.ry * c + m.uy * s) * w, (m.rz * c + m.uz * s) * w,
            (m.ux * c - m.rx * s) * h, (m.uy * c - m.ry * s) * h, (m.uz * c - m.rz * s) * h);
    }
    void board(int cell, double x, double y, double z, double r) { board(cell, x, y, z, r, r, 0); }
    /** Like board, but moved toward the viewer so that a body standing there does not hide it. */
    void front(int cell, double x, double y, double z, double r, double roll, double by) { double[] p = nearer(x, y, z, by); board(cell, p[0], p[1], p[2], r, r, roll); }
    void iconFront(int emblem, double x, double y, double z, double r, double roll, double by) { double[] p = nearer(x, y, z, by); icon(emblem, p[0], p[1], p[2], r, roll); }
    private double[] nearer(double x, double y, double z, double by) {
        double dx = camX - x, dy = camY - y, dz = camZ - z, l = Math.sqrt(dx * dx + dy * dy + dz * dz), k = l < 1e-4 ? 0 : Math.min(by, l * .5) / l;
        return new double[] {x + dx * k, y + dy * k, z + dz * k};
    }
    /** Stands upright, turns only left and right to face the viewer: flames, swords, banners. */
    void stand(int cell, double x, double y, double z, double w, double h, double lean) {
        double l = Math.sqrt(m.rx * m.rx + m.rz * m.rz), rx = l < 1e-4 ? 1 : m.rx / l, rz = l < 1e-4 ? 0 : m.rz / l, c = cos(lean), s = sin(lean);
        raw(cell, x, y, z, rx * c * w, s * w, rz * c * w, -rx * s * h, c * h, -rz * s * h);
    }
    /** Lies on the ground. */
    void flat(int cell, double x, double y, double z, double r, double turn) {
        raw(cell, x, y, z, cos(turn) * r, 0, sin(turn) * r, sin(turn) * r, 0, -cos(turn) * r);
    }
    /** Any direction: two half-axes. */
    void plate(int cell, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) { raw(cell, x, y, z, ax, ay, az, bx, by, bz); }
    void icon(int emblem, double x, double y, double z, double r, double roll) { sheet = 1; board(emblem, x, y, z, r, r, roll); sheet = 0; }
    void iconStand(int emblem, double x, double y, double z, double r) { sheet = 1; stand(emblem, x, y, z, r, r, 0); sheet = 0; }
    void iconFlat(int emblem, double x, double y, double z, double r, double turn) { sheet = 1; flat(emblem, x, y, z, r, turn); sheet = 0; }

    void iconPlate(int emblem, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) { sheet = 1; raw(emblem, x, y, z, ax, ay, az, bx, by, bz); sheet = 0; }

    // ---- strips
    /** Tensura's own picture, any direction. White keeps its colours. Returns false when the game does not have it. */
    boolean art(LegendVfxArt.Part p, double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz, double alpha) {
        if (!m.have[p.file()]) return false;
        float px = (float) (x - camX), py = (float) (y - camY), pz = (float) (z - camZ), al = clamp((float) alpha) * fade;
        float ex = (float) ax, ey = (float) ay, ez = (float) az, fx = (float) bx, fy = (float) by, fz = (float) bz;
        m.art(p, px - ex + fx, py - ey + fy, pz - ez + fz, px - ex - fx, py - ey - fy, pz - ez - fz, px + ex - fx, py + ey - fy, pz + ez - fz,
            px + ex + fx, py + ey + fy, pz + ez + fz, 0, 0, 0, 1, 1, 1, 1, 0, 0xFFFFFF, al, al);
        return true;
    }
    boolean artFlat(LegendVfxArt.Part p, double x, double y, double z, double r, double turn, double alpha) {
        return art(p, x, y, z, cos(turn) * r, 0, sin(turn) * r, sin(turn) * r, 0, -cos(turn) * r, alpha);
    }
    boolean artBoard(LegendVfxArt.Part p, double x, double y, double z, double r, double roll, double by, double alpha) {
        double[] q = nearer(x, y, z, by);
        double c = cos(roll) * r, s = sin(roll) * r;
        return art(p, q[0], q[1], q[2], m.rx * c + m.ux * s, m.ry * c + m.uy * s, m.rz * c + m.uz * s, m.ux * c - m.rx * s, m.uy * c - m.ry * s, m.uz * c - m.rz * s, alpha);
    }
    /** Tensura's picture along a path, like {@link #path}. It is laid once over the whole length. */
    boolean artPath(LegendVfxArt.Part part, double[] p, double w0, double w1, double w2, double alpha) {
        int n = p.length / 3;
        if (!m.have[part.file()] || n < 2) return false;
        float al = clamp((float) alpha) * fade;
        float[] pl = null, pr = null;
        for (int i = 0; i < n; i++) {
            int b = Math.max(0, i - 1) * 3, e = Math.min(n - 1, i + 1) * 3;
            double dx = p[e] - p[b], dy = p[e + 1] - p[b + 1], dz = p[e + 2] - p[b + 2], vx = p[i * 3] - camX, vy = p[i * 3 + 1] - camY, vz = p[i * 3 + 2] - camZ;
            double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz), t = (double) i / (n - 1), w = t < .5 ? w0 + (w1 - w0) * t * 2 : w1 + (w2 - w1) * (t * 2 - 1);
            if (l < 1e-7) { sx = m.rx; sy = m.ry; sz = m.rz; l = 1; }
            w /= l;
            float[] left = {(float) (vx + sx * w), (float) (vy + sy * w), (float) (vz + sz * w)}, right = {(float) (vx - sx * w), (float) (vy - sy * w), (float) (vz - sz * w)};
            if (pl != null) { float u0 = (float) (i - 1) / (n - 1), u1 = (float) i / (n - 1); m.art(part, pl[0], pl[1], pl[2], pr[0], pr[1], pr[2], right[0], right[1], right[2], left[0], left[1], left[2], u0, 0, u0, 1, u1, 1, u1, 0, 0xFFFFFF, al, al); }
            pl = left; pr = right;
        }
        return true;
    }

    /** One piece of a strip. u may run past 1 and wraps; the piece is cut where the picture repeats. */
    private void piece(int cell, float[] p0, float[] q0, float[] p1, float[] q1, float u0, float u1, float al0, float al1) {
        float base = (float) Math.floor(u0 + 1e-4f), end = u1 - base;
        if (end > 1.0002f && u1 - u0 <= 1.001f) {
            float t = (base + 1 - u0) / (u1 - u0);
            float[] pm = mix(p0, p1, t), qm = mix(q0, q1, t);
            float am = al0 + (al1 - al0) * t;
            piece(cell, p0, q0, pm, qm, u0 - base, 1f, al0, am);
            piece(cell, pm, qm, p1, q1, 0f, end - 1f, am, al1);
            return;
        }
        float s = Math.max(0, u0 - base);
        m.quad(sheet, blend, cell, p0[0], p0[1], p0[2], q0[0], q0[1], q0[2], q1[0], q1[1], q1[2], p1[0], p1[1], p1[2],
            s, 0, s, 1, end, 1, end, 0, rgb, a * al0, rgb2, a2 * al0, rgb2, a2 * al1, rgb, a * al1);
    }
    private static float[] mix(float[] p, float[] q, float t) { return new float[] {p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t, p[2] + (q[2] - p[2]) * t}; }
    private float[] at(double x, double y, double z) { return new float[] {(float) (x - camX), (float) (y - camY), (float) (z - camZ)}; }
    private int segments(double r) { return Math.max(12, Math.min(48, (int) ((14 + r * 5) * (.55f + .45f * quality)))); }

    /** Flat ring on the ground; the picture's top edge is at rOut. It turns instead of scrolling. */
    void ring(int cell, double x, double y, double z, double rOut, double rIn, int tiles, double turn) { wall(cell, x, y, z, rIn, rOut, 0, tiles, turn); }
    /** Round wall from radius rLow at y to radius rTop at y + h. First colour on top, second at the bottom. */
    void wall(int cell, double x, double y, double z, double rLow, double rTop, double h, int tiles, double turn) {
        int per = Math.max(1, Math.round((float) segments(Math.max(rLow, rTop)) / tiles)), n = per * tiles;
        float[] p = null, q = null;
        for (int i = 0; i <= n; i++) {
            double t = 360.0 * i / n + turn, c = cos(t), s = sin(t);
            float[] top = at(x + c * rTop, y + h, z + s * rTop), low = at(x + c * rLow, y, z + s * rLow);
            if (p != null) piece(cell, p, q, top, low, (i - 1) % per / (float) per, ((i - 1) % per + 1) / (float) per, 1, 1);
            p = top; q = low;
        }
    }
    /** Part of a ball. yaw range and height range (-90 bottom, 90 top) in degrees. */
    void dome(int cell, double x, double y, double z, double r, double yaw0, double yaw1, double low, double high, int tilesU, int tilesV) {
        int nu = Math.max(tilesU, Math.round(segments(r) * (float) Math.abs(yaw1 - yaw0) / 360f)), nv = Math.max(tilesV, 6);
        nu = (nu + tilesU - 1) / tilesU * tilesU; nv = (nv + tilesV - 1) / tilesV * tilesV;
        for (int j = 0; j < nv; j++) {
            double e0 = low + (high - low) * j / nv, e1 = low + (high - low) * (j + 1) / nv;
            float v0 = (float) (j * tilesV % nv) / nv, v1 = v0 + (float) tilesV / nv;
            for (int i = 0; i < nu; i++) {
                double w0 = yaw0 + (yaw1 - yaw0) * i / nu, w1 = yaw0 + (yaw1 - yaw0) * (i + 1) / nu;
                float u0 = (float) (i * tilesU % nu) / nu, u1 = u0 + (float) tilesU / nu;
                float[] p = ball(x, y, z, r, w0, e1), q = ball(x, y, z, r, w0, e0), s = ball(x, y, z, r, w1, e0), t = ball(x, y, z, r, w1, e1);
                m.quad(sheet, blend, cell, p[0], p[1], p[2], q[0], q[1], q[2], s[0], s[1], s[2], t[0], t[1], t[2],
                    u0, 1 - v1, u0, 1 - v0, u1, 1 - v0, u1, 1 - v1, rgb, a, rgb2, a2, rgb2, a2, rgb, a);
            }
        }
    }
    private float[] ball(double x, double y, double z, double r, double yaw, double e) {
        double c = cos(e) * r;
        return at(x + cos(yaw) * c, y + sin(e) * r, z + sin(yaw) * c);
    }
    /** A strip along points (x,y,z,...) that always shows its broad side. Widths are half-widths at start, middle and end. */
    void path(int cell, double[] p, double w0, double w1, double w2, double tiles, double shift) {
        int n = p.length / 3;
        if (n < 2) return;
        shift -= Math.floor(shift);
        float[] pl = null, pr = null;
        float ua = 0;
        for (int i = 0; i < n; i++) {
            int b = Math.max(0, i - 1) * 3, e = Math.min(n - 1, i + 1) * 3;
            double dx = p[e] - p[b], dy = p[e + 1] - p[b + 1], dz = p[e + 2] - p[b + 2], vx = p[i * 3] - camX, vy = p[i * 3 + 1] - camY, vz = p[i * 3 + 2] - camZ;
            double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz);
            double t = (double) i / (n - 1), w = t < .5 ? w0 + (w1 - w0) * t * 2 : w1 + (w2 - w1) * (t * 2 - 1);
            if (l < 1e-7) { sx = m.rx; sy = m.ry; sz = m.rz; l = 1; }
            w /= l;
            float[] left = {(float) (vx + sx * w), (float) (vy + sy * w), (float) (vz + sz * w)}, right = {(float) (vx - sx * w), (float) (vy - sy * w), (float) (vz - sz * w)};
            float u = (float) (shift + t * tiles);
            if (pl != null) piece(cell, pl, pr, left, right, ua, u, 1, 1);
            pl = left; pr = right; ua = u;
        }
    }
    /** Hanging cloth: points along its top edge, and how far it hangs down. */
    void sheet(int cell, double[] top, double drop) {
        int n = top.length / 3 - 1;
        for (int i = 0; i < n; i++) piece(cell, at(top[i * 3], top[i * 3 + 1], top[i * 3 + 2]), at(top[i * 3], top[i * 3 + 1] - drop, top[i * 3 + 2]),
            at(top[i * 3 + 3], top[i * 3 + 4], top[i * 3 + 5]), at(top[i * 3 + 3], top[i * 3 + 4] - drop, top[i * 3 + 5]), i / (float) n, (i + 1) / (float) n, 1, 1);
    }
    void line(int cell, double x0, double y0, double z0, double x1, double y1, double z1, double w0, double w1, double tiles, double shift) {
        int n = Math.max(2, (int) Math.ceil(tiles) + 1);
        double[] p = new double[n * 3];
        for (int i = 0; i < n; i++) { double t = i / (n - 1.0); p[i * 3] = x0 + (x1 - x0) * t; p[i * 3 + 1] = y0 + (y1 - y0) * t; p[i * 3 + 2] = z0 + (z1 - z0) * t; }
        path(cell, p, w0, (w0 + w1) / 2, w1, tiles, shift);
    }
    /** Points of a curve that bows up (or sideways) between two places; from and to are the part of it to draw, 0..1. */
    double[] bow(double x0, double y0, double z0, double x1, double y1, double z1, double up, double side, double from, double to) {
        int n = 11;
        double[] p = new double[n * 3];
        double dx = x1 - x0, dz = z1 - z0, l = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        for (int i = 0; i < n; i++) {
            double t = from + (to - from) * i / (n - 1), b = 4 * t * (1 - t);
            p[i * 3] = x0 + dx * t - dz / l * side * b; p[i * 3 + 1] = y0 + (y1 - y0) * t + up * b; p[i * 3 + 2] = z0 + dz * t + dx / l * side * b;
        }
        return p;
    }
    /** Lightning with side branches: coloured halo, white core. It jumps to a new shape every two ticks unless flashes are off. */
    void bolt(double x0, double y0, double z0, double x1, double y1, double z1, double w, int color, double alpha, int salt) {
        int shape = calm ? salt * 31 : salt * 31 + (int) (age / 2) * 7;
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int n = Math.max(4, Math.min(12, (int) (len * 1.3) + 2));
        double jag = Math.min(.55, .09 * len);
        double[] p = new double[(n + 1) * 3];
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n, j = i == 0 || i == n ? 0 : jag;
            p[i * 3] = x0 + dx * t + (rnd(shape + i, 1) - .5) * 2 * j; p[i * 3 + 1] = y0 + dy * t + (rnd(shape + i, 2) - .5) * 2 * j; p[i * 3 + 2] = z0 + dz * t + (rnd(shape + i, 3) - .5) * 2 * j;
        }
        glow(color, alpha * .8); path(BOLT, p, w * 2.6, w * 2.2, w * 1.6, n, 0);
        glow(0xFFFFFF, alpha); path(BOLT, p, w * .9, w * .8, w * .5, n, 0);
        for (int b = 1; b < n && quality > .5f; b += 3) {
            double[] q = new double[9];
            for (int i = 0; i < 3; i++) for (int c = 0; c < 3; c++) q[i * 3 + c] = p[b * 3 + c] + (rnd(shape + b, 5 + c) - .5) * i * jag * 2.2 + (rnd(shape + b + i, 9 + c) - .5) * (i == 0 ? 0 : jag * .5);
            glow(color, alpha * .7); path(BOLT, q, w * 1.3, w * .8, .01, 2, 0);
        }
    }
    /**
     * A sword cut: a crescent on a tilted circle around x,y,z. yaw is where its middle points, tilt leans it (0 flat, 90 upright).
     * sweep 0..1 draws it from one end to the other; tail is how much of it still shows behind the blade.
     */
    void cut(int cell, double x, double y, double z, double yaw, double tilt, double r, double width, double spread, float sweep, float tail) {
        double fx = cos(yaw), fz = sin(yaw), sx = -fz * cos(tilt), sy = sin(tilt), sz = fx * cos(tilt);
        int n = 18;
        float from = Math.max(0, sweep - tail);
        if (sweep - from < .01f) return;
        float[] po = null, pi = null;
        float lastA = 0;
        for (int i = 0; i <= n; i++) {
            float t = from + (sweep - from) * i / n, body = (float) Math.sin(Math.PI * clamp(t * .96f + .02f)), al = clamp((t - from) / Math.max(.05f, tail) * 1.6f) * Math.min(1, body * 2.2f);
            double g = (t - .5) * spread, c = cos(g), s = sin(g), ri = r - width * body;
            float[] o = at(x + (fx * c + sx * s) * r, y + sy * s * r, z + (fz * c + sz * s) * r), q = at(x + (fx * c + sx * s) * ri, y + sy * s * ri, z + (fz * c + sz * s) * ri);
            if (po != null) piece(cell, po, pi, o, q, (i - 1) / (float) n * .999f, i / (float) n * .999f, lastA, al);
            po = o; pi = q; lastA = al;
        }
    }
    /** A pointed crystal, fang or slab. Direction need not be unit length. */
    void spike(int cell, double x, double y, double z, double dx, double dy, double dz, double len, double rad, int sides, double turn) {
        double l = Math.max(1e-5, Math.sqrt(dx * dx + dy * dy + dz * dz));
        dx /= l; dy /= l; dz /= l;
        double ax = Math.abs(dy) > .9 ? 1 : -dz, ay = 0, az = Math.abs(dy) > .9 ? 0 : dx, n = Math.sqrt(ax * ax + az * az);
        ax /= n; az /= n;
        double d = ax * dx + az * dz;
        ax -= dx * d; ay -= dy * d; az -= dz * d;
        double bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
        float[] tip = at(x + dx * len, y + dy * len, z + dz * len);
        double w = len * .16;
        for (int i = 0; i < sides; i++) {
            double t0 = turn + 360.0 * i / sides, t1 = turn + 360.0 * (i + 1) / sides;
            float[] w0 = at(x + dx * w + (ax * cos(t0) + bx * sin(t0)) * rad, y + dy * w + (ay * cos(t0) + by * sin(t0)) * rad, z + dz * w + (az * cos(t0) + bz * sin(t0)) * rad);
            float[] w1 = at(x + dx * w + (ax * cos(t1) + bx * sin(t1)) * rad, y + dy * w + (ay * cos(t1) + by * sin(t1)) * rad, z + dz * w + (az * cos(t1) + bz * sin(t1)) * rad);
            float shade = .55f + .45f * (float) Math.abs(cos(t0 * 1.0 + 35));
            m.quad(sheet, blend, cell, tip[0], tip[1], tip[2], w0[0], w0[1], w0[2], w1[0], w1[1], w1[2], tip[0], tip[1], tip[2],
                .5f, 0, 0, 1, 1, 1, .5f, 0, tone(rgb, shade), a, tone(rgb2, shade), a2, tone(rgb2, shade), a2, tone(rgb, shade), a);
        }
    }
    private static int tone(int c, float s) { return (int) ((c >> 16 & 255) * s) << 16 | (int) ((c >> 8 & 255) * s) << 8 | (int) ((c & 255) * s); }

    // ---- crowds of small pictures. Colour must be set first; every one of them fades by itself.
    private void each(int cell, double x, double y, double z, double w, double h, double roll, float alpha) {
        float k0 = a, k1 = a2;
        a *= alpha; a2 *= alpha;
        board(cell, x, y, z, w, h, roll);
        a = k0; a2 = k1;
    }
    /** Thrown outward from one place, pulled down by weight. */
    void burst(int cell, int n, double x, double y, double z, double reach, double weight, double size, double start, double life) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 11) * 2) / (life * (.6 + .4 * rnd(i, 12)));
            if (t <= 0 || t >= 1) continue;
            double yaw = rnd(i, 13) * 360, up = rnd(i, 14) * 150 - 50, go = (1 - (1 - t) * (1 - t)) * reach * (.45 + .55 * rnd(i, 15));
            each(cell, x + cos(yaw) * cos(up) * go, y + sin(up) * go - weight * t * t, z + sin(yaw) * cos(up) * go, size * (1 - .6 * t), size * (1 - .6 * t),
                rnd(i, 16) * 360 + t * 200 * (rnd(i, 17) - .5), (float) Math.min(1, (1 - t) * 1.6));
        }
    }
    /** Floats up from a circle on the ground, again and again. */
    void rise(int cell, int n, double x, double y, double z, double r, double h, double size, double life, double sway) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age / life + rnd(i, 21)) % 1.0, yaw = rnd(i, 22) * 360 + sway * t, d = r * Math.sqrt(rnd(i, 23) * .9 + .1), s = size * (.5 + .5 * rnd(i, 24));
            each(cell, x + cos(yaw) * d, y + t * h * (.6 + .4 * rnd(i, 25)), z + sin(yaw) * d, s, s, (rnd(i, 26) - .5) * 70, (float) (Math.min(1, t * 5) * Math.min(1, (1 - t) * 2.5)));
        }
    }
    /** Drawn in from all sides to one place. */
    void gather(int cell, int n, double x, double y, double z, double r, double size, double start, double life) {
        n = many(n);
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 31) * life * .5) / (life * .5);
            if (t <= 0 || t >= 1) continue;
            double yaw = rnd(i, 32) * 360 + t * t * 160, up = rnd(i, 33) * 130 - 40, d = r * (1 - t * t) * (.5 + .5 * rnd(i, 34));
            each(cell, x + cos(yaw) * cos(up) * d, y + sin(up) * d, z + sin(yaw) * cos(up) * d, size * (1 - t * .5), size * (1 - t * .5), yaw, (float) Math.min(1, t * 4));
        }
    }
    /** Flies from one place to another along spread-out arcs. */
    void stream(int cell, int n, double x0, double y0, double z0, double x1, double y1, double z1, double spread, double size, double start, double life) {
        n = many(n);
        double dx = x1 - x0, dz = z1 - z0, l = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        for (int i = 0; i < n; i++) {
            double t = (age - start - rnd(i, 41) * life * .45) / (life * .55);
            if (t <= 0 || t >= 1) continue;
            double e = t * t * (3 - 2 * t), b = Math.sin(Math.PI * t) * spread, yaw = rnd(i, 42) * 360, s = size * (.6 + .4 * rnd(i, 43));
            each(cell, x0 + dx * e - dz / l * cos(yaw) * b, y0 + (y1 - y0) * e + (sin(yaw) * .8 + .4) * b, z0 + dz * e + dx / l * cos(yaw) * b, s, s, 0, (float) (Math.min(1, t * 6) * Math.min(1, (1 - t) * 6)));
        }
    }
    /** Soft dark patch that keeps bright effects readable in daylight and on snow. */
    void shade(double x, double y, double z, double r, double alpha) { dark(0x000000, alpha); flat(GLOW, x, y + .03, z, r, 0); }
}
