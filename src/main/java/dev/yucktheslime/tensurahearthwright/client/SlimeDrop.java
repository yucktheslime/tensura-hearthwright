package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The slime form of players: a round, wet drop with a light on it and two eyes, that never holds quite still. Drawn in model space, the floor is at 1.5. */
final class SlimeDrop {
    private SlimeDrop() {}

    private static final ResourceLocation PLAIN = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int ROUND = 22, UP = 12;

    static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int rgb, float ticks, boolean cocoon) {
        VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(PLAIN));
        body(pose, skin, light, overlay, rgb, ticks, 1f, cocoon ? 252 : 236);
        if (cocoon) return;
        boolean dark = ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) < 240;
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 0.13f, open = ticks % 74 < 4 ? 0.15f : 1f;
            eye(pose, skin, x, 0.045f, 0.075f * open, dark ? 0xC77BFF : 0x14161E, dark ? LightTexture.FULL_BRIGHT : light);
            eye(pose, skin, x - 0.012f, 0.018f, 0.028f * open, 0xFFFFFF, LightTexture.FULL_BRIGHT);
        }
    }

    /** Broad at the foot, round at the top. */
    private static float wide(float up) { return up < 0.28f ? 0.40f + 0.06f * Mth.sin(up / 0.28f * Mth.HALF_PI) : 0.46f * Mth.sqrt(Math.max(0, 1 - Mth.square((up - 0.28f) / 0.72f))); }

    private static void body(PoseStack pose, VertexConsumer out, int light, int overlay, int rgb, float ticks, float grow, int alpha) {
        var last = pose.last();
        float beat = 0.03f * Mth.sin(ticks * 0.18f), high = 0.52f * (1 - beat);
        for (int j = 0; j < UP; j++) for (int i = 0; i < ROUND; i++) for (int k = 0; k < 4; k++) {
            int jj = k == 1 || k == 2 ? j + 1 : j, ii = k >= 2 ? i + 1 : i;
            float up = jj / (float) UP, a = ii * Mth.TWO_PI / ROUND, r = wide(up) * grow * (1 + beat) + 0.008f * Mth.sin(a * 3 + ticks * 0.11f) * up;
            float nx = Mth.sin(a), nz = -Mth.cos(a), ny = up * up;
            float glint = (float) Math.pow(Math.max(0, nx * -0.45f + ny * 0.72f + nz * -0.53f), 9), shade = 0.62f + 0.42f * up, rim = 0.16f * (1 - up) * (1 - up);
            int c = 0;
            for (int s = 0; s <= 16; s += 8) { float v = rgb >> s & 255; v = v * shade + (255 - v) * (0.75f * glint) + rim * 60; c |= Mth.clamp((int) v, 0, 255) << s; }
            out.addVertex(last, nx * r, 1.5f - up * high, nz * r).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(last, 0, 1, 0);
        }
    }

    /** A small upright oval just before the skin. */
    private static void eye(PoseStack pose, VertexConsumer out, float x, float w, float h, int rgb, int light) {
        var last = pose.last();
        float y = 0.27f, front = w < 0.03f ? 0.012f : 0.006f;
        for (int i = 0; i < 8; i++) for (int k = 0; k < 4; k++) {
            float a = (k == 0 || k == 3 ? 0 : k == 1 ? i : i + 1) * Mth.TWO_PI / 8, on = k == 0 || k == 3 ? 0 : 1, px = x + Mth.sin(a) * w * on, py = y + (w < 0.03f ? 0.025f : 0) + Mth.cos(a) * h * on, r = wide(py / 0.52f) + 0.012f;
            out.addVertex(last, px, 1.5f - py, -Mth.sqrt(Math.max(0, r * r - px * px)) - front).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        }
    }
}
