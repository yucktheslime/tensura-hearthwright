package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossCombatVfxData;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * The breath sigils, back in front of the mouth. They use the original circle_(element).png sheets: four layers in one picture (outer ring,
 * shape, emblem, arcs), each turning at its own speed. Water and Elemental have sheets of their own.
 */
final class DragonSigil {
    static final String RAINBOW = "prismatic";
    private static final float[] SPIN = {28f, -46f, 63f, -20f};
    private static final float EDGE = 0.5f / 512f;

    private DragonSigil() {}

    /** Which sheet this caster uses. */
    static String key(Entity caster, String element) {
        if (caster instanceof TrueDragonEntity dragon) {
            if ("elemental_water".equals(dragon.getSpecies())) return "water";
            if ("elemental".equals(dragon.getSpecies())) return RAINBOW;
        }
        return BossCombatVfxData.canonicalElement(element);
    }

    /** The pose already sits at the mouth and looks along the breath, so +z is forward. {@code size} is 1 for a normal dragon. */
    static void mouth(PoseStack pose, MultiBufferSource buffers, String key, float size, float seconds, float progress, boolean charge, boolean release) {
        float grow = charge ? smooth(progress / 0.8f) : 1f, out = release ? smooth(progress) : 0f, alpha = (charge ? grow : 1f) * (1f - out);
        if (alpha <= 0.02f) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(sheet(key)));
        disc(pose, vc, 1.1f * size, 2.6f * size * (0.25f + 0.75f * grow) * (1f + out * 0.6f), seconds, 1f + (1f - grow) * 3f, alpha);
        float second = charge ? smooth((progress - 0.45f) / 0.5f) : 1f;
        disc(pose, vc, (3.0f + out * 1.6f) * size, 1.6f * size * second * (1f + out * 0.6f), seconds, -1.5f, alpha * second * 0.85f);
        if (!charge) disc(pose, vc, (4.8f + out * 2.8f) * size, 1.0f * size * (1f + out * 0.6f), seconds, 2.2f, alpha * 0.7f);
    }

    /** One big seal under the caster. The pose sits on the ground. */
    static void ground(PoseStack pose, MultiBufferSource buffers, String key, float radius, float seconds, float progress, boolean charge, boolean release) {
        float grow = charge ? smooth(progress / 0.8f) : 1f, alpha = (charge ? grow : release ? 1f - smooth(progress) : 1f) * 0.75f;
        if (alpha <= 0.02f) return;
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(-90f));
        disc(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(sheet(key))), 0f, radius * (0.4f + 0.6f * grow), seconds, 0.4f, alpha);
        pose.popPose();
    }

    private static ResourceLocation sheet(String key) {
        return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/circle_" + key + ".png");
    }

    private static void disc(PoseStack pose, VertexConsumer vc, float z, float r, float seconds, float speed, float alpha) {
        if (r <= 0.01f) return;
        int a = Mth.clamp((int) (alpha * 245f), 0, 255);
        for (int layer = 0; layer < 4; layer++) {
            pose.pushPose();
            pose.translate(0f, 0f, z + layer * 0.02f);
            pose.mulPose(Axis.ZP.rotationDegrees(seconds * SPIN[layer] * speed % 360f));
            float u0 = (layer % 2) * 0.5f + EDGE, v0 = (layer / 2) * 0.5f + EDGE, u1 = u0 + 0.5f - 2 * EDGE, v1 = v0 + 0.5f - 2 * EDGE;
            Matrix4f m = pose.last().pose();
            for (int side = 0; side < 2; side++) { // both faces, so it shows from behind the dragon too
                float s = side == 0 ? r : -r, n = side == 0 ? 1f : -1f;
                vertex(vc, m, -s, -r, u0, v1, a, n);
                vertex(vc, m, s, -r, u1, v1, a, n);
                vertex(vc, m, s, r, u1, v0, a, n);
                vertex(vc, m, -s, r, u0, v0, a, n);
            }
            pose.popPose();
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float u, float v, int a, float n) {
        vc.addVertex(m, x, y, 0f).setColor(255, 255, 255, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 0f, n);
    }

    static float smooth(float v) { v = Mth.clamp(v, 0f, 1f); return v * v * (3f - 2f * v); }
}
