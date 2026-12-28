package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The cocoon of an awakening black slime: a round, wet drop that never holds quite still. Drawn in model space, the floor is at 1.5. */
final class CocoonDrop {
    private CocoonDrop() {}

    private static final ResourceLocation PLAIN = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/shadow/oil_white.png");
    private static final int ROUND = 22, UP = 12;

    static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int rgb, float ticks) { body(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PLAIN)), light, overlay, rgb, ticks, 255); }

    /** Broad at the foot, round at the top. */
    private static float wide(float up) { return up < 0.28f ? 0.40f + 0.06f * Mth.sin(up / 0.28f * Mth.HALF_PI) : 0.46f * Mth.sqrt(Math.max(0, 1 - Mth.square((up - 0.28f) / 0.72f))); }

    private static void body(PoseStack pose, VertexConsumer out, int light, int overlay, int rgb, float ticks, int alpha) {
        var last = pose.last();
        float beat = 0.03f * Mth.sin(ticks * 0.18f), high = 0.52f * (1 - beat);
        for (int j = 0; j < UP; j++) for (int i = 0; i < ROUND; i++) for (int k = 0; k < 4; k++) {
            int jj = k == 1 || k == 2 ? j + 1 : j, ii = k >= 2 ? i + 1 : i;
            float up = jj / (float) UP, a = ii * Mth.TWO_PI / ROUND, r = wide(up) * (1 + beat) + 0.008f * Mth.sin(a * 3 + ticks * 0.11f) * up;
            float nx = Mth.sin(a), nz = -Mth.cos(a), ny = up * up;
            float glint = (float) Math.pow(Math.max(0, nx * -0.45f + ny * 0.72f + nz * -0.53f), 9), shade = 0.62f + 0.42f * up, rim = 0.16f * (1 - up) * (1 - up);
            int c = 0;
            for (int s = 0; s <= 16; s += 8) { float v = rgb >> s & 255; v = v * shade + (255 - v) * (0.13f * glint) + rim * 19; c |= Mth.clamp((int) v, 0, 255) << s; }
            out.addVertex(last, nx * r, 1.5f - up * high, nz * r).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(last, nx, ny, nz);
        }
    }
}
