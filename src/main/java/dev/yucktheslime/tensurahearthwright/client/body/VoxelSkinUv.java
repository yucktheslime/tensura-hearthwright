package dev.yucktheslime.tensurahearthwright.client.body;
/** Maps a normalized model-face coordinate to the interior of its atlas rectangle.
 * A half-texel inset prevents adjacent-face color bleed with scaled or filtered textures.
 * All ring segments share the same full-face range, so their UVs join continuously.
 */
public final class VoxelSkinUv {
    private VoxelSkinUv() {}
    public static float inside(float start,float extent,float coordinate) {
        if (!Float.isFinite(coordinate)) coordinate=0;
        float t=Math.max(0f, Math.min(1f,coordinate));
        float pad=Math.min(.5f,extent*.25f);
        return start+pad+t*(extent-2f*pad);
    }
}
