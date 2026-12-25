package dev.yucktheslime.tensurahearthwright.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Self-contained Minecraft 1.21.1 quad emitter for angular voxel rings.
 * Zero static links to external body mods.
 */
public final class HearthwrightProfileQuad {
    private HearthwrightProfileQuad() {}

    public static void quad(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, int argb,
                            float texW, float texH, float[][] p, float[][] uv,
                            float nx, float ny, float nz) {
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-6f) {
            nx /= len;
            ny /= len;
            nz /= len;
        } else {
            ny = 1f;
        }
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        for (int i = 0; i < 4; i++) {
            vc.addVertex(pose, p[i][0] / 16f, p[i][1] / 16f, p[i][2] / 16f)
                    .setColor(r, g, b, a)
                    .setUv(uv[i][0] / texW, uv[i][1] / texH)
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }
}
