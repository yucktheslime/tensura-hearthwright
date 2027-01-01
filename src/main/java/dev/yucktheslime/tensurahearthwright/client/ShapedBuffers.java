package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * Passes everything on to the real buffers, moving each point and tinting each color by its height above the entity's feet. That lets a whole
 * villager, with clothes and hair, melt without touching its model.
 */
final class ShapedBuffers implements MultiBufferSource {
    /** Works on x, y and z measured from the feet, in blocks. */
    interface Shape { void apply(float[] point); }
    /** How much gel color a point at this height gets, 0 to 1. */
    interface Gel { float at(float height); }

    private final MultiBufferSource inner;
    private final float x, y, z;
    private final Shape shape;
    private final Gel gel;
    private final int rgb;

    /** The pose is the one the entity is drawn with, so its origin is the feet. */
    ShapedBuffers(MultiBufferSource inner, PoseStack pose, Shape shape, Gel gel, int rgb) {
        var m = pose.last().pose();
        this.inner = inner;
        this.x = m.m30();
        this.y = m.m31();
        this.z = m.m32();
        this.shape = shape;
        this.gel = gel;
        this.rgb = rgb;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) { return new Shaped(inner.getBuffer(type)); }

    private final class Shaped implements VertexConsumer {
        private final VertexConsumer out;
        private final float[] p = new float[3];
        private float height;

        Shaped(VertexConsumer out) { this.out = out; }

        @Override
        public VertexConsumer addVertex(float vx, float vy, float vz) {
            p[0] = vx - x;
            p[1] = vy - y;
            p[2] = vz - z;
            height = p[1];
            shape.apply(p);
            out.addVertex(p[0] + x, p[1] + y, p[2] + z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            float k = gel.at(height);
            out.setColor(mix(r, rgb >> 16 & 255, k), mix(g, rgb >> 8 & 255, k), mix(b, rgb & 255, k), a);
            return this;
        }

        private static int mix(int from, int to, float k) { return Math.round(from + (to - from) * k); }

        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float nx, float ny, float nz) { out.setNormal(nx, ny, nz); return this; }
    }
}
