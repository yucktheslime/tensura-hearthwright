package dev.yucktheslime.tensurahearthwright.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile.BustPair;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile.BustSlice;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile.Ring;

/**
 * Native Minecraft 1.21.1 angular voxel mesh emitter for Hearthwright's covered body model.
 * Renders the torso, separated rounded clothed left/right bust forms (BustPair), arms, and legs
 * sampling live 64x64 player/MCA skin & clothing layers (inner + outer wear) and 64x32 rigid armor.
 */
public final class HearthwrightVoxelMesh {
    private HearthwrightVoxelMesh() {}

    public enum Part {
        TORSO(16, 16, 8, 12, 4),
        RIGHT_ARM(40, 16, 4, 12, 4),
        LEFT_ARM(32, 48, 4, 12, 4),
        RIGHT_LEG(0, 16, 4, 12, 4),
        LEFT_LEG(16, 48, 4, 12, 4);

        final int u, v, w, h, d;

        Part(int u, int v, int w, int h, int d) {
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
            this.d = d;
        }
    }

    private static float[][] ring(Ring r, float dilation, Part part) {
        float hw = r.halfWidth() + dilation;
        float fw = r.frontWidth() + dilation;
        float f = r.frontDepth() + dilation;
        float b = r.rearDepth() + dilation;
        float y = r.y();
        boolean torso = part == Part.TORSO;
        float c;
        if (torso) {
            c = .12f + .46f * Math.max(0f, 1f - Math.abs(y - 4.5f) / 6f);
            if (y >= 9f) c *= Math.max(0f, (12f - y) / 3f);
            c = Math.min(c, Math.min((hw - dilation) * .25f, Math.min((f - dilation) * .25f, (b - dilation) * .25f)));
        } else {
            float maxC = (part == Part.LEFT_ARM || part == Part.RIGHT_ARM) ? .18f : .26f;
            c = Math.min(maxC, Math.min((hw - dilation) * .20f, Math.min((f - dilation) * .20f, (b - dilation) * .20f)));
            if (part == Part.LEFT_LEG || part == Part.RIGHT_LEG) c *= Math.min(1f, y / 1.8f);
        }
        c = Math.max(0.02f, Math.min(c, fw * .25f));
        return new float[][]{
                {-fw + c, y, -f}, {fw - c, y, -f}, {fw, y, -f + c}, {hw, y, b - c},
                {hw - c, y, b}, {-hw + c, y, b}, {-hw, y, b - c}, {-fw, y, -f + c}
        };
    }

    private static float[] trackedDeform(HearthwrightMotionBridge motion,float[] p,boolean torso) {
        float[] q=motion.deform(p[0],p[1],p[2],torso);
        if(torso) dev.yucktheslime.tensurahearthwright.client.body.physics.PhysicsDrawDiagnostics.observe("hearthwright",
                Math.max(Math.abs(q[0]-p[0]),Math.max(Math.abs(q[1]-p[1]),Math.abs(q[2]-p[2]))));
        return q;
    }

    /**
     * Emits the two distinct, rounded clothed voxel bust forms (Left & Right) anchored on the torso front.
     * Samples live torso front shirt/tunic/jacket UVs (u=20..28, v=20..32 inner or v=36..48 outerWear).
     */
    public static void drawBustPair(PoseStack pose, VertexConsumer vc, int light, int overlay, int argb,
                                    BustPair bust, float dilation, HearthwrightMotionBridge motion,
                                    boolean outerWear) {
        drawBustPair(pose, vc, light, overlay, argb, bust, dilation, motion, outerWear, 64f, 64f);
    }

    public static void drawBustPair(PoseStack pose, VertexConsumer vc, int light, int overlay, int argb,
                                    BustPair bust, float dilation, HearthwrightMotionBridge motion,
                                    boolean outerWear, float texW, float texH) {
        if (bust == null || bust.maxDepth() < 0.05f || bust.slices() == null || bust.slices().length < 2) {
            return;
        }
        float vBase = outerWear ? 36f : 20f;
        float zWall = -(bust.baseFrontZ() + dilation - 0.15f);
        BustSlice[] slices = bust.slices();

        // Emit Left (side = +1, u = 20..24) and Right (side = -1, u = 24..28) distinct rounded forms
        for (int side : new int[]{1, -1}) {
            float cx = side * bust.centerX();
            float uStart = (side > 0) ? 20f : 24f;
            float uSpan = 4f;

            for (int k = 0; k < slices.length - 1; k++) {
                float[][] aPts = bustArc(cx, slices[k], zWall, dilation);
                float[][] bPts = bustArc(cx, slices[k + 1], zWall, dilation);
                float v0 = VoxelSkinUv.inside(vBase,12f,slices[k].y()/12f);
                float v1 = VoxelSkinUv.inside(vBase,12f,slices[k+1].y()/12f);

                // 5 smooth facets around the front of each lobe (inner wall -> inner bevel -> rounded front -> outer bevel -> outer wall)
                float[] uFrac = {0.00f, 0.18f, 0.42f, 0.58f, 0.82f, 1.00f};
                for (int si = 0; si < 5; si++) {
                    float[][] p = {
                            aPts[si].clone(), aPts[si + 1].clone(),
                            bPts[si + 1].clone(), bPts[si].clone()
                    };
                    for (int i = 0; i < 4; i++) {
                        p[i] = trackedDeform(motion,p[i],true);
                    }
                    // Compute smooth outward face normal
                    float e1x = p[1][0] - p[0][0], e1y = p[1][1] - p[0][1], e1z = p[1][2] - p[0][2];
                    float e2x = p[3][0] - p[0][0], e2y = p[3][1] - p[0][1], e2z = p[3][2] - p[0][2];
                    float nx = e1y * e2z - e1z * e2y;
                    float ny = e1z * e2x - e1x * e2z;
                    float nz = e1x * e2y - e1y * e2x;

                    // Both bust forms are subdivisions of a single torso-front UV rectangle.
                    float u0 = VoxelSkinUv.inside(20f,8f,(uStart-20f+uSpan*uFrac[si])/8f);
                    float u1 = VoxelSkinUv.inside(20f,8f,(uStart-20f+uSpan*uFrac[si+1])/8f);
                    float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                    HearthwrightProfileQuad.quad(pose.last(), vc, light, overlay, argb, texW, texH, p, uv, nx, ny, nz);
                }
            }
        }
    }

    /** 6-point rounded arc across one bust lobe from left edge to right edge. */
    private static float[][] bustArc(float cx, BustSlice s, float zWall, float dilation) {
        float hw = s.halfWidth() + dilation * 0.6f;
        float d = s.depth() > 0.001f ? (s.depth() + dilation) : 0f;
        float y = s.y();
        // Smooth rounded semi-elliptical arc (6 points across width: -1.0, -0.82, -0.36, +0.36, +0.82, +1.0)
        // Z depth multipliers: 0.0 (flush at rib), 0.62 (rounded side), 1.00 (broad flat-rounded front), 1.00, 0.62, 0.0
        return new float[][]{
                {cx - hw,          y, zWall},
                {cx - hw * 0.82f,  y, zWall - d * 0.66f},
                {cx - hw * 0.34f,  y, zWall - d},
                {cx + hw * 0.34f,  y, zWall - d},
                {cx + hw * 0.82f,  y, zWall - d * 0.66f},
                {cx + hw,          y, zWall}
        };
    }

    public static void draw(PoseStack pose, VertexConsumer vc, int light, int overlay, int argb,
                            Ring[] rings, Part part, float dilation, float yOffset,
                            HearthwrightMotionBridge motion, boolean outerWear) {
        draw(pose, vc, light, overlay, argb, rings, part, dilation, yOffset, motion, outerWear, 64f, 64f);
    }

    public static void draw(PoseStack pose, VertexConsumer vc, int light, int overlay, int argb,
                            Ring[] rings, Part part, float dilation, float yOffset,
                            HearthwrightMotionBridge motion, boolean outerWear, float texW, float texH) {
        int u = part.u, v = part.v, w = part.w, d = part.d;
        if (outerWear) {
            switch (part) {
                case TORSO -> { u = 16; v = 32; }
                case RIGHT_ARM -> { u = 40; v = 32; }
                case LEFT_ARM -> { u = 48; v = 48; }
                case RIGHT_LEG -> { u = 0; v = 32; }
                case LEFT_LEG -> { u = 0; v = 48; }
            }
        }
        int[] us = {u + d, u + d + w, u + 2 * d + w, u};
        int[] ws = {w, d, w, d};
        boolean torso = part == Part.TORSO;
        int[] nface = {0, 0, 1, 2, 2, 2, 3, 0};
        float[] lo = {.08f, .92f, .08f, 0f, .08f, .92f, .08f, 0f};
        float[] hi = {.92f, 1f, .92f, .08f, .92f, 1f, .92f, .08f};
        float[][] normals = {
                {0, 0, -1}, {1, 0, -1}, {1, 0, 0}, {1, 0, 1},
                {0, 0, 1}, {-1, 0, 1}, {-1, 0, 0}, {-1, 0, -1}
        };
        int count = nface.length;
        for (int k = 0; k < rings.length - 1; k++) {
            Ring a = rings[k], b = rings[k + 1];
            float[][] a4 = ring(a, dilation, part);
            float[][] b4 = ring(b, dilation, part);
            for (int si = 0; si < count; si++) {
                int j = (si + 1) % count;
                float[][] p = {a4[si].clone(), a4[j].clone(), b4[j].clone(), b4[si].clone()};
                for (int i = 0; i < 4; i++) {
                    p[i] = trackedDeform(motion,p[i],torso);
                    p[i][1] += yOffset;
                }
                float v0 = VoxelSkinUv.inside(v+d,part.h,a.y()/part.h);
                float v1 = VoxelSkinUv.inside(v+d,part.h,b.y()/part.h);
                int sf = nface[si];
                float u0 = VoxelSkinUv.inside(us[sf],ws[sf],lo[si]);
                float u1 = VoxelSkinUv.inside(us[sf],ws[sf],hi[si]);
                float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                float[] n = normals[si];
                HearthwrightProfileQuad.quad(pose.last(), vc, light, overlay, argb, texW, texH, p, uv, n[0], n[1], n[2]);
            }
        }
        for (int end = 0; end < 2; end++) {
            Ring r = rings[end == 0 ? 0 : rings.length - 1];
            float[][] p = ring(r, dilation, part);
            for (float[] q : p) q[1] += yOffset;
            float u0 = u + d + (end == 0 ? 0 : w);
            float[] center = new float[3];
            for (float[] q : p) {
                for (int axis = 0; axis < 3; axis++) center[axis] += q[axis] / count;
            }
            float minx = -Math.max(r.halfWidth(), r.frontWidth()) - dilation;
            float maxx = -minx;
            float minz = -r.frontDepth() - dilation;
            float maxz = r.rearDepth() + dilation;
            for (int i = 0; i < count; i++) {
                int j = (i + 1) % count;
                if (Math.abs(p[i][0] - p[j][0]) + Math.abs(p[i][2] - p[j][2]) < 1e-6f) continue;
                float[][] tri = {p[i], p[j], center, center};
                float[][] tuv = new float[4][2];
                for (int ix = 0; ix < 4; ix++) {
                    tuv[ix][0] = VoxelSkinUv.inside(u0,w,(tri[ix][0]-minx)/Math.max(1e-4f,maxx-minx));
                    tuv[ix][1] = VoxelSkinUv.inside(v,d,(tri[ix][2]-minz)/Math.max(1e-4f,maxz-minz));
                }
                HearthwrightProfileQuad.quad(pose.last(), vc, light, overlay, argb, texW, texH, tri, tuv, 0, end == 0 ? -1 : 1, 0);
            }
        }
    }
}
