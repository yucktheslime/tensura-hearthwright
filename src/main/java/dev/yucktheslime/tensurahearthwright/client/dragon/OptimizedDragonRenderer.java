package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-only geometry batching. GeckoLib still evaluates every original animated bone on every
 * rendered frame; only immutable cube-local transforms are prepared once per baked model.
 * Deliberately does not change LOD, UVs, bones, draw order, attack poses, or entity logic.
 */
abstract class OptimizedDragonRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
    // Launch flags for diagnosing GL/shader compatibility. No common/server config dependency.
    private static final boolean FAST = !"false".equalsIgnoreCase(System.getProperty("hearthwright.dragon.fastMesh", "true"));
    private static final boolean SPARSE_GLOW = !"false".equalsIgnoreCase(System.getProperty("hearthwright.dragon.sparseGlow", "true"));
    private static final int MAX_MODELS_PER_RENDERER = 24;
    private static final int MAX_MASK_PIXELS = 4_194_304;
    // Renderer is render-thread confined. Keep at most the species-specific model set.
    private final List<ModelPlan> plans = new ArrayList<>();
    private Map<GeoBone, List<DrawUnit>> active;
    private ResourceLocation glowScope;

    OptimizedDragonRenderer(EntityRendererProvider.Context context, GeoModel<T> model) {
        super(context, model);
    }

    /** Only the explicitly scoped glow layer can use the mask; other re-renders remain untouched. */
    final void withGlowTexture(ResourceLocation texture, Runnable call) {
        ResourceLocation previous = glowScope;
        glowScope = texture;
        try { call.run(); } finally { glowScope = previous; }
    }

    @Override
    public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                               MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender,
                               float partialTick, int packedLight, int packedOverlay, int color) {
        Map<GeoBone, List<DrawUnit>> previous = active;
        active = null;
        try {
            if (FAST && (!isReRender || glowScope != null)) {
                ResourceLocation texture = isReRender && SPARSE_GLOW ? glowScope : null;
                active = plan(model, texture);
            }
            super.actuallyRender(poseStack, animatable, model, renderType, buffers, buffer, isReRender,
                partialTick, packedLight, packedOverlay, color);
        } finally { active = previous; }
    }

    private Map<GeoBone, List<DrawUnit>> plan(BakedGeoModel model, ResourceLocation glowTexture) {
        ModelPlan cached = null;
        for (int i = 0; i < plans.size(); i++) {
            ModelPlan candidate = plans.get(i);
            // GeckoLib creates fresh baked-model identities on resource reload.
            if (candidate.model == model && java.util.Objects.equals(candidate.glow, glowTexture)) {
                cached = candidate;
                if (i > 0) { plans.remove(i); plans.add(0, candidate); }
                break;
            }
        }
        if (cached == null) {
            Map<GeoBone, List<DrawUnit>> byBone;
            if (glowTexture != null) {
                // Reuse the already-baked base faces. The emissive pass has the exact same geometry.
                Map<GeoBone, List<DrawUnit>> base = plan(model, null);
                DragonUvMask mask = loadMask(glowTexture);
                if (mask == null) byBone = base;
                else {
                    byBone = new IdentityHashMap<>();
                    for (var entry : base.entrySet()) {
                        List<DrawUnit> visible = new ArrayList<>();
                        for (DrawUnit unit : entry.getValue()) {
                            if (!(unit instanceof PreparedQuad quad) || visibleInMask(quad.vertices, mask))
                                visible.add(unit);
                        }
                        byBone.put(entry.getKey(), List.copyOf(visible));
                    }
                }
            } else {
                byBone = new IdentityHashMap<>();
                for (GeoBone bone : model.topLevelBones()) prepareBone(bone, byBone);
            }
            cached = new ModelPlan(model, glowTexture, byBone);
            plans.add(0, cached);
            if (plans.size() > MAX_MODELS_PER_RENDERER) plans.remove(plans.size() - 1);
        }
        return cached.byBone;
    }

    private static DragonUvMask loadMask(ResourceLocation texture) {
        var manager = Minecraft.getInstance().getResourceManager();
        // Custom animated/filtering texture metadata: render all faces, no assumptions.
        var metadata = ResourceLocation.fromNamespaceAndPath(texture.getNamespace(), texture.getPath() + ".mcmeta");
        if (manager.getResource(metadata).isPresent()) return null;
        var resource = manager.getResource(texture).orElse(null);
        if (resource == null) return null;
        try (var input = resource.open()) {
            var image = ImageIO.read(input);
            if (image == null) return null;
            int w = image.getWidth(), h = image.getHeight();
            if (w <= 0 || h <= 0 || (long) w * h > MAX_MASK_PIXELS) return null;
            return new DragonUvMask(w, h, image.getRGB(0, 0, w, h, null, 0, w));
        } catch (java.io.IOException | RuntimeException ex) {
            // If the resource cannot be read, preserve the entire original glow rendering.
            return null;
        }
    }

    private static void prepareBone(GeoBone bone, Map<GeoBone, List<DrawUnit>> result) {
        List<DrawUnit> units = new ArrayList<>();
        PoseStack local = new PoseStack();
        for (GeoCube cube : bone.getCubes()) {
            // GeckoLib has special view-dependent normal treatment for true zero-thickness planes.
            // Keep their original renderer path for shader/lighting compatibility.
            var size = cube.size();
            if (size.x() == 0 || size.y() == 0 || size.z() == 0) {
                units.add(new OriginalCube(cube));
                continue;
            }
            local.pushPose();
            try {
                var rotation = cube.rotation();
                if (rotation.x() != 0 || rotation.y() != 0 || rotation.z() != 0) {
                    RenderUtil.translateToPivotPoint(local, cube);
                    RenderUtil.rotateMatrixAroundCube(local, cube);
                    RenderUtil.translateAwayFromPivotPoint(local, cube);
                }
                var matrix = local.last();
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null) continue;
                    // Bake only the constant cube-local transform, not any animated bone or entity transform.
                    Vector3f normal = matrix.normal().transform(new Vector3f(quad.normal()));
                    GeoVertex[] vertices = quad.vertices();
                    float[] data = new float[vertices.length * 5];
                    Vector3f transformed = new Vector3f();
                    for (int i = 0; i < vertices.length; i++) {
                        GeoVertex v = vertices[i];
                        matrix.pose().transformPosition(v.position(), transformed);
                        int offset = i * 5;
                        data[offset] = transformed.x(); data[offset + 1] = transformed.y(); data[offset + 2] = transformed.z();
                        data[offset + 3] = v.texU(); data[offset + 4] = v.texV();
                    }
                    units.add(new PreparedQuad(normal.x(), normal.y(), normal.z(), data));
                }
            } finally { local.popPose(); }
        }
        result.put(bone, List.copyOf(units));
        for (GeoBone child : bone.getChildBones()) prepareBone(child, result);
    }

    private static boolean visibleInMask(float[] vertices, DragonUvMask mask) {
        float minU = Float.POSITIVE_INFINITY, minV = Float.POSITIVE_INFINITY;
        float maxU = Float.NEGATIVE_INFINITY, maxV = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < vertices.length; i += 5) {
            minU = Math.min(minU, vertices[i+3]); maxU = Math.max(maxU, vertices[i+3]);
            minV = Math.min(minV, vertices[i+4]); maxV = Math.max(maxV, vertices[i+4]);
        }
        return mask.intersects(minU, minV, maxU, maxV);
    }

    @Override
    public void renderCubesOfBone(PoseStack stack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int color) {
        if (bone.isHidden()) return;
        List<DrawUnit> units = active == null ? null : active.get(bone);
        if (units == null) { super.renderCubesOfBone(stack, bone, buffer, light, overlay, color); return; }
        // All animated bone transforms are already on this stack. One normal/vector scratch pair per bone.
        var matrix = stack.last();
        Vector3f n = new Vector3f(), p = new Vector3f();
        for (DrawUnit unit : units) {
            if (unit instanceof OriginalCube original) {
                stack.pushPose();
                try { super.renderCube(stack, original.cube, buffer, light, overlay, color); }
                finally { stack.popPose(); }
                continue;
            }
            PreparedQuad quad = (PreparedQuad) unit;
            matrix.normal().transform(n.set(quad.nx, quad.ny, quad.nz));
            float[] v = quad.vertices;
            for (int i = 0; i < v.length; i += 5) {
                matrix.pose().transformPosition(p.set(v[i], v[i+1], v[i+2]));
                // Same original UV, packed light, overlay, tint, vertex order and VertexConsumer API.
                buffer.addVertex(p.x(), p.y(), p.z(), color, v[i+3], v[i+4], overlay, light, n.x(), n.y(), n.z());
            }
        }
    }

    private interface DrawUnit {}
    private record OriginalCube(GeoCube cube) implements DrawUnit {}
    private record PreparedQuad(float nx, float ny, float nz, float[] vertices) implements DrawUnit {}
    private record ModelPlan(BakedGeoModel model, ResourceLocation glow, Map<GeoBone, List<DrawUnit>> byBone) {}
}
