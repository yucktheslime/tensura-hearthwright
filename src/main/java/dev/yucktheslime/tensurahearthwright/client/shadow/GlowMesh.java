package dev.yucktheslime.tensurahearthwright.client.shadow;

/** Flat pieces, collected for one frame. Three lists: what darkens the world, dark slime that hides what is behind it, and light that adds up. No Minecraft in here. */
public final class GlowMesh {
    public static final int DARK = 0, SOLID = 1, LIGHT = 2, LISTS = 3, MOST = 24000;
    /** Per corner x, y, z, u, v. */
    public final float[][] at = {new float[4 * 5 * 64], new float[4 * 5 * 5000], new float[4 * 5 * MOST]};
    public final int[][] argb = {new int[4 * 64], new int[4 * 5000], new int[4 * MOST]};
    public final int[] quads = new int[LISTS];

    public void clear() { java.util.Arrays.fill(quads, 0); }

    void corner(int list, int k, double x, double y, double z, double u, double v, int color) {
        int n = quads[list] * 4 + k, i = n * 5;
        float[] p = at[list];
        p[i] = (float) x; p[i + 1] = (float) y; p[i + 2] = (float) z; p[i + 3] = (float) u; p[i + 4] = (float) v;
        argb[list][n] = color;
    }

    boolean room(int list) { return (quads[list] + 1) * 4 <= argb[list].length; }
    void done(int list) { quads[list]++; }
}
