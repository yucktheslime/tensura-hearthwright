package dev.yucktheslime.tensurahearthwright.client.weapon;

/**
 * Quads for one frame of legendary weapon effects, sorted into lists. The first eight: two picture sheets, each drawn dark (normal blending)
 * or glowing (added light), and each of those once below and once on top. Holds no Minecraft classes, so the same code can be drawn and looked at outside the game.
 * Positions are relative to the camera, which sits at 0,0,0.
 */
public final class LegendVfxMesh {
    public static final int DARK = 0, GLOW = 1, TOP_DARK = 2, TOP_GLOW = 3, SHAPES = 0, EMBLEMS = 1;
    /** Drawing order: dark layers first, so the light lands on top of them. The top pair is for black cores that must stay black. Index = blend * 2 + sheet. */
    public static final int OWN = 8;
    /** After our own lists comes one list for each of Tensura's pictures, always normal blending. */
    public static final int LISTS = OWN + LegendVfxArt.FILES.length;
    /** Which of Tensura's pictures the running game really has. Set by whoever draws. */
    public final boolean[] have = new boolean[LegendVfxArt.FILES.length];
    /** The order to draw the lists in: dark, Tensura's pictures, light, then the top pair. */
    public static final int[] ORDER = new int[LISTS];
    static {
        int n = 0;
        ORDER[n++] = 0; ORDER[n++] = 1;
        for (int i = OWN; i < LISTS; i++) ORDER[n++] = i;
        for (int i = 2; i < OWN; i++) ORDER[n++] = i;
    }
    public static String artFile(int i) { return LegendVfxArt.FILES[i]; }

    private static final float INSET = 0.6f / 256f;

    public final float[][] xyzuv = new float[LISTS][20 * 64];
    public final int[][] argb = new int[LISTS][4 * 64];
    public final int[] quads = new int[LISTS];
    /** Camera right and up. */
    public float rx = 1, ry, rz, ux, uy = 1, uz;
    public int limit = 12000;
    private int total;

    public void clear() {
        java.util.Arrays.fill(quads, 0);
        total = 0;
    }

    public int total() { return total; }

    /**
     * Corners a,b,c,d in order. u and v are 0..1 inside the cell. Colour is rgb, alpha 0..1 per corner.
     * A quad right in front of the eyes fades out, so an effect around you never covers your screen.
     */
    void quad(int sheet, int blend, int cell, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
              float dx, float dy, float dz, float au, float av, float bu, float bv, float cu, float cv, float du, float dv,
              int ca, float aa, int cb, float ab, int cc, float ac, int cd, float ad) {
        // Light alone washes out in daylight (red on grass turns salmon). A thin coat of the same colour underneath keeps it true.
        if ((blend & 1) == GLOW) {
            float ink = cell == 0 && sheet == SHAPES ? .25f : .85f;
            add(sheet, blend - 1, cell, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, au, av, bu, bv, cu, cv, du, dv, ca, aa * ink, cb, ab * ink, cc, ac * ink, cd, ad * ink);
        }
        add(sheet, blend, cell, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, au, av, bu, bv, cu, cv, du, dv, ca, aa, cb, ab, cc, ac, cd, ad);
    }

    private void add(int sheet, int blend, int cell, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
              float dx, float dy, float dz, float au, float av, float bu, float bv, float cu, float cv, float du, float dv,
              int ca, float aa, int cb, float ab, int cc, float ac, int cd, float ad) {
        if (total >= limit) return;
        float mx = (ax + bx + cx + dx) * .25f, my = (ay + by + cy + dy) * .25f, mz = (az + bz + cz + dz) * .25f;
        float near = ((float) Math.sqrt(mx * mx + my * my + mz * mz) - .7f) / 1.7f;
        if (near <= 0f) return;
        if (near > 1f) near = 1f;
        if ((aa + ab + ac + ad) * near < .012f) return;
        if (!(mx > -1e5f && mx < 1e5f && my > -1e5f && my < 1e5f && mz > -1e5f && mz < 1e5f)) return; // also drops NaN
        int rows = sheet == SHAPES ? 4 : 6;
        float u0 = (cell & 7) / 8f, v0 = (cell >> 3) / (float) rows, us = 1f / 8f, vs = 1f / rows;
        store(blend * 2 + sheet, blend, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, u0 + us * in(au), v0 + vs * in(av), u0 + us * in(bu), v0 + vs * in(bv),
            u0 + us * in(cu), v0 + vs * in(cv), u0 + us * in(du), v0 + vs * in(dv), ca, aa * near, cb, ab * near, cc, ac * near, cd, ad * near);
    }

    /** One of Tensura's pictures. u and v are 0..1 inside the part. */
    void art(LegendVfxArt.Part p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
             float au, float av, float bu, float bv, float cu, float cv, float du, float dv, int rgb, float a0, float a1) {
        if (total >= limit || !have[p.file()]) return;
        float mx = (ax + bx + cx + dx) * .25f, my = (ay + by + cy + dy) * .25f, mz = (az + bz + cz + dz) * .25f;
        float near = ((float) Math.sqrt(mx * mx + my * my + mz * mz) - .7f) / 1.7f;
        if (!(near > 0f) || (a0 + a1) * near < .02f || !(mx > -1e5f && mx < 1e5f && my > -1e5f && my < 1e5f && mz > -1e5f && mz < 1e5f)) return;
        near = Math.min(1f, near);
        store(OWN + p.file(), DARK, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, u(p, au, av), v(p, au, av), u(p, bu, bv), v(p, bu, bv),
            u(p, cu, cv), v(p, cu, cv), u(p, du, dv), v(p, du, dv), rgb, a0 * near, rgb, a0 * near, rgb, a1 * near, rgb, a1 * near);
    }
    private static float u(LegendVfxArt.Part p, float u, float v) { float t = p.turned() ? v : u; return p.u0() + (p.u1() - p.u0()) * Math.max(0, Math.min(1, t)); }
    private static float v(LegendVfxArt.Part p, float u, float v) { float t = p.turned() ? u : v; return p.v0() + (p.v1() - p.v0()) * Math.max(0, Math.min(1, t)); }

    private void store(int list, int blend, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                       float au, float av, float bu, float bv, float cu, float cv, float du, float dv, int ca, float aa, int cb, float ab, int cc, float ac, int cd, float ad) {
        int q = quads[list];
        if ((q + 1) * 20 > xyzuv[list].length) {
            xyzuv[list] = java.util.Arrays.copyOf(xyzuv[list], xyzuv[list].length * 2);
            argb[list] = java.util.Arrays.copyOf(argb[list], argb[list].length * 2);
        }
        int i = q * 20, k = q * 4;
        float[] p = xyzuv[list];
        put(p, i, ax, ay, az, au, av);
        put(p, i + 5, bx, by, bz, bu, bv);
        put(p, i + 10, cx, cy, cz, cu, cv);
        put(p, i + 15, dx, dy, dz, du, dv);
        int[] c = argb[list];
        c[k] = pack(blend, ca, aa);
        c[k + 1] = pack(blend, cb, ab);
        c[k + 2] = pack(blend, cc, ac);
        c[k + 3] = pack(blend, cd, ad);
        quads[list]++;
        total++;
    }

    private static float in(float t) { return INSET + (t < 0 ? 0 : t > 1 ? 1 : t) * (1f - 2f * INSET); }

    private static void put(float[] p, int i, float x, float y, float z, float u, float v) {
        p[i] = x; p[i + 1] = y; p[i + 2] = z; p[i + 3] = u; p[i + 4] = v;
    }

    /** Added light ignores alpha, so there the fade has to be in the colour itself. */
    private static int pack(int blend, int rgb, float a) {
        a = a < 0 ? 0 : a > 1 ? 1 : a;
        if ((blend & 1) == DARK) return (int) (a * 255f) << 24 | rgb & 0xFFFFFF;
        return 0xFF000000 | (int) ((rgb >> 16 & 255) * a) << 16 | (int) ((rgb >> 8 & 255) * a) << 8 | (int) ((rgb & 255) * a);
    }
}
