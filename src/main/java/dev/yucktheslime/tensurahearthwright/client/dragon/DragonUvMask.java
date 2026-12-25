package dev.yucktheslime.tensurahearthwright.client.dragon;

import java.util.BitSet;

/** Conservative transparent/black texel rejection for the emissive pass only. No Minecraft dependencies. */
final class DragonUvMask {
    private final int width, height;
    private final BitSet[] rows;

    DragonUvMask(int width, int height, int[] argb) {
        if (width <= 0 || height <= 0 || (long) width * height != argb.length)
            throw new IllegalArgumentException("Invalid image dimensions");
        this.width = width;
        this.height = height;
        rows = new BitSet[height];
        for (int y = 0; y < height; y++) {
            BitSet row = rows[y] = new BitSet(width);
            for (int x = 0; x < width; x++) {
                // Preserve even alpha-zero texels with nonzero RGB (custom additive shader safety).
                if (argb[y * width + x] != 0) row.set(x);
            }
        }
    }

    /** Keep out-of-range or invalid UVs: texture wrapping/shader behavior is not inferred. */
    boolean intersects(float minU, float minV, float maxU, float maxV) {
        if (!Float.isFinite(minU) || !Float.isFinite(minV) || !Float.isFinite(maxU) || !Float.isFinite(maxV)
            || minU < 0 || minV < 0 || maxU > 1 || maxV > 1 || minU > maxU || minV > maxV)
            return true;
        // A conservative eight-texel gutter covers filtering and float rounding.
        int x0 = Math.max(0, (int) Math.floor(minU * width) - 8);
        int x1 = Math.min(width - 1, (int) Math.ceil(maxU * width) + 8);
        int y0 = Math.max(0, (int) Math.floor(minV * height) - 8);
        int y1 = Math.min(height - 1, (int) Math.ceil(maxV * height) + 8);
        // Retain edge faces in case a texture wraps rather than clamps.
        if (x0 == 0 || y0 == 0 || x1 == width - 1 || y1 == height - 1) return true;
        for (int y = y0; y <= y1; y++) {
            int bit = rows[y].nextSetBit(x0);
            if (bit >= 0 && bit <= x1) return true;
        }
        return false;
    }
}
