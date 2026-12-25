package dev.yucktheslime.tensurahearthwright.client.weapon;

import java.util.Arrays;

/**
 * Quads for one frame of legendary weapon effects, one list per picture. List 0 is our own pixel sheet, the others are Tensura's pictures.
 * Everything is flat color with hard edges and writes depth, the way Tensura draws its own effects: no added light.
 * Holds no Minecraft classes, so the same code can be drawn and looked at outside the game. Positions are relative to the camera at 0,0,0.
 */
public final class LegendVfxMesh {
    public static final int OWN = 1, LISTS = OWN + LegendVfxArt.FILES.length;
    /** Which of Tensura's pictures and effect models the running game really has. Set by whoever draws. */
    public final boolean[] have = new boolean[LegendVfxArt.FILES.length];
    public final LegendVfxModel[] models = new LegendVfxModel[LegendVfxArt.MODELS.length];
    public static String artFile(int i) { return LegendVfxArt.FILES[i]; }

    /** x, y, z, u, v for each corner, four corners a quad. */
    public final float[][] xyzuv = new float[LISTS][20 * 32];
    public final int[][] argb = new int[LISTS][4 * 32];
    public final int[] quads = new int[LISTS];
    /** Camera right and up. */
    public float rx = 1, ry, rz, ux, uy = 1, uz;
    /**
     * True while drawing for the one who holds the weapon, seen through their own eyes: whatever stands between them and the target turns
     * see-through, what is behind the target stays solid. A legendary weapon must never blind its owner.
     */
    public boolean own;
    /** Quads for everything on screen together. What does not fit any more is left out. */
    public int limit = 12000;
    private int total;
    private long[] keys = new long[256];

    public void clear() { Arrays.fill(quads, 0); total = 0; }
    public int total() { return total; }
    /** Share of the budget that is used up, 0 to 1. */
    public float used() { return (float) total / limit; }

    /**
     * Corners in order, uv already inside the picture. A quad right in front of any eyes fades out, so an effect around you never covers your screen.
     * rgb multiplies the picture, 0xFFFFFF leaves it as it is.
     */
    void add(int list, float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
             float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv, int rgb, float alpha) {
        if (total >= limit) return;
        float mx = (ax + bx + cx + dx) * .25f, my = (ay + by + cy + dy) * .25f, mz = (az + bz + cz + dz) * .25f;
        if (!(mx > -1e5f && mx < 1e5f && my > -1e5f && my < 1e5f && mz > -1e5f && mz < 1e5f)) return; // also drops NaN
        float d = (float) Math.sqrt(mx * mx + my * my + mz * mz), near = !own ? (d - .8f) / 1.5f : d < 3.2f ? (d - 1f) * .23f : .5f + (d - 3.2f) * .3f;
        alpha *= near < 1f ? near : 1f;
        if (!(alpha >= .1f)) return; // the game would throw these pixels away anyway
        int q = quads[list], i = q * 20, k = q * 4;
        if (i + 20 > xyzuv[list].length) { xyzuv[list] = Arrays.copyOf(xyzuv[list], xyzuv[list].length * 2); argb[list] = Arrays.copyOf(argb[list], argb[list].length * 2); }
        float[] p = xyzuv[list];
        p[i] = ax; p[i + 1] = ay; p[i + 2] = az; p[i + 3] = au; p[i + 4] = av; p[i + 5] = bx; p[i + 6] = by; p[i + 7] = bz; p[i + 8] = bu; p[i + 9] = bv;
        p[i + 10] = cx; p[i + 11] = cy; p[i + 12] = cz; p[i + 13] = cu; p[i + 14] = cv; p[i + 15] = dx; p[i + 16] = dy; p[i + 17] = dz; p[i + 18] = du; p[i + 19] = dv;
        int c = (int) (Math.min(1f, alpha) * 255f) << 24 | rgb & 0xFFFFFF;
        int[] col = argb[list];
        col[k] = c; col[k + 1] = c; col[k + 2] = c; col[k + 3] = c;
        quads[list]++; total++;
    }

    /** The quads of a list from far to near, so that see-through parts show what is behind them. The low 32 bits of each entry are the quad's number. */
    public long[] farToNear(int list) {
        int n = quads[list];
        if (keys.length < n) keys = new long[Math.max(n, keys.length * 2)];
        float[] p = xyzuv[list];
        for (int q = 0; q < n; q++) {
            int i = q * 20;
            float x = p[i] + p[i + 5] + p[i + 10] + p[i + 15], y = p[i + 1] + p[i + 6] + p[i + 11] + p[i + 16], z = p[i + 2] + p[i + 7] + p[i + 12] + p[i + 17];
            keys[q] = (long) (Integer.MAX_VALUE - Float.floatToIntBits(x * x + y * y + z * z)) << 32 | q; // positive floats sort like their bits
        }
        Arrays.sort(keys, 0, n);
        return keys;
    }
}
