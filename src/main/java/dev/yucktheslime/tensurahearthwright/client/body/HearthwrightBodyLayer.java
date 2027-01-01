package dev.yucktheslime.tensurahearthwright.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.ShadowRenderPose;
import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightMorphState;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Renders the covered angular Minecraft-style Hearthwright adult body when mode == HEARTHWRIGHT
 * and the entity passes the adult-only age gate.
 *
 * Publishes ActiveBodySwap via ThreadLocal during the render frame so RaceTraitRenderLayer and
 * RaceTraitRenderer know that vanilla body/limbs were swapped (not genuinely invisible) and
 * attach tails, wings, and limb traits flush onto the live morphed geometry.
 */
public final class HearthwrightBodyLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {

    public record ActiveBodySwap(int entityId, HearthwrightBodyProfile.Geometry geometry, HearthwrightMotionBridge motion) {}

    private static final ThreadLocal<ActiveBodySwap> ACTIVE_SWAP = new ThreadLocal<>();
    private static final ThreadLocal<Map<ModelPart,Boolean>> SAVED_VISIBILITY = new ThreadLocal<>();
    public interface Guard extends AutoCloseable { @Override void close(); }
    // Renderer-scoped cleanup even if a render event is cancelled or an add-on throws.
    public static Guard renderScope(LivingEntity entity) {
        ActiveBodySwap previous=ACTIVE_SWAP.get();
        Map<ModelPart,Boolean> before=SAVED_VISIBILITY.get();
        // A nested render can reuse the same renderer/model. Suspend only our outer visibility
        // changes so a canceled nested Pre or a different model lane cannot inherit hidden limbs.
        Map<ModelPart,Boolean> suspended=before==null?null:new IdentityHashMap<>();
        if(before!=null) before.forEach((part,visible)->{
            suspended.put(part,part.visible);
            part.visible=visible;
        });
        ACTIVE_SWAP.remove();
        SAVED_VISIBILITY.remove();
        return () -> {
            restoreVisibility();
            if(suspended!=null) suspended.forEach((part,visible)->part.visible=visible);
            if(previous!=null) ACTIVE_SWAP.set(previous);
            if(before!=null) SAVED_VISIBILITY.set(before);
            if(AnimationDiagnostics.ENABLED && (ACTIVE_SWAP.get()!=previous || SAVED_VISIBILITY.get()!=before
                || suspended!=null&&suspended.entrySet().stream().anyMatch(e->e.getKey().visible!=e.getValue())))
                AnimationDiagnostics.visibilityMismatch();
        };
    }
    private static void restoreVisibility() {
        Map<ModelPart,Boolean> saved=SAVED_VISIBILITY.get();
        if(saved!=null) {
            saved.forEach((part,visible)->part.visible=visible);
            if(AnimationDiagnostics.ENABLED&&saved.entrySet().stream().anyMatch(e->e.getKey().visible!=e.getValue()))
                AnimationDiagnostics.visibilityMismatch();
        }
        SAVED_VISIBILITY.remove();
        ACTIVE_SWAP.remove();
    }
    private static void hide(Map<ModelPart,Boolean> saved,ModelPart part) {
        if(part!=null){saved.putIfAbsent(part,part.visible);part.visible=false;}
    }
    // MCA and vanilla wear/overlay fields; no static optional-mod link.
    private static final String[] EXTRA={"breasts","breastsWear","bodyWear","jacket",
        "leftArmwear","rightArmwear","leftLegwear","rightLegwear","leftSleeve","rightSleeve","leftPants","rightPants"};
    private static final ClassValue<java.util.List<java.lang.reflect.Field>> WEAR_FIELDS=new ClassValue<>() {
        @Override protected java.util.List<java.lang.reflect.Field> computeValue(Class<?> type) {
            var fields=new java.util.ArrayList<java.lang.reflect.Field>();
            for(String name:EXTRA) try {
                var f=type.getField(name);
                if(ModelPart.class.isAssignableFrom(f.getType())) fields.add(f);
            } catch(ReflectiveOperationException|RuntimeException ignored) {}
            return java.util.List.copyOf(fields);
        }
    };

    private final LivingEntityRenderer<T, M> parentRenderer;

    public HearthwrightBodyLayer(LivingEntityRenderer<T, M> renderer) {
        super(renderer);
        this.parentRenderer = renderer;
    }

    public static ActiveBodySwap getActiveSwap(LivingEntity entity) {
        ActiveBodySwap swap = ACTIVE_SWAP.get();
        if (swap != null && entity != null && swap.entityId() == entity.getId()) {
            return swap;
        }
        return null;
    }

    public static boolean isBodySwapped(LivingEntity entity) {
        return getActiveSwap(entity) != null;
    }

    public static boolean shouldUseHearthwright(LivingEntity entity) {
        if (entity == null || entity.isInvisible() || !HearthwrightAgeGate.isShapeableAdult(entity) || dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.nativeSkin(entity) || dev.yucktheslime.tensurahearthwright.client.UndeadVisuals.usesNativeAnatomy(entity)) {
            return false;
        }
        if (!entity.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            return false;
        }
        HearthwrightBodyData data = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
        return data.mode() == HearthwrightBodyProfile.Mode.HEARTHWRIGHT;
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static ResourceLocation textureOf(LivingEntityRenderer renderer,LivingEntity entity) {
        return renderer.getTextureLocation(entity);
    }
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) return;
        LivingEntity entity = event.getEntity();
        if (!shouldUseHearthwright(entity)) return;
        // MCA's parent location is a dynamic 64x64 stitched skin. If it failed,
        // leave the original layered renderer intact rather than hide limbs and draw missing texture.
        ResourceLocation texture = textureOf(event.getRenderer(),entity);
        if (!(entity instanceof net.minecraft.world.entity.player.Player)
                && !(Minecraft.getInstance().getTextureManager().getTexture(texture) instanceof DynamicTexture)) return;
        HearthwrightBodyData data = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
        HearthwrightMorphState.Resolved resolved = data.resolveGeometry();
        HearthwrightMotionBridge motion = HearthwrightMotionBridge.sample(entity, resolved.profile(), resolved.motionStrength());
        ACTIVE_SWAP.set(new ActiveBodySwap(entity.getId(), resolved.geometry(), motion));

        Map<ModelPart,Boolean> saved=new IdentityHashMap<>();
        SAVED_VISIBILITY.set(saved);
        hide(saved,model.body);
        hide(saved,model.leftArm); hide(saved,model.rightArm);
        hide(saved,model.leftLeg); hide(saved,model.rightLeg);
        for(var f:WEAR_FIELDS.get(model.getClass())) try {
            if(f.get(model) instanceof ModelPart part) hide(saved,part);
        } catch(IllegalAccessException|RuntimeException ignored) {}
    }

    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        if(getActiveSwap(event.getEntity())!=null) restoreVisibility();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!shouldUseHearthwright(entity) || entity.isInvisible()) {
            return;
        }

        HearthwrightBodyData data = entity.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
        HearthwrightMorphState.Resolved resolved = data.resolveGeometry();
        ActiveBodySwap swap = getActiveSwap(entity);
        if(swap==null) return; // no native swap -> never double-draw or draw missing atlas
        HearthwrightBodyProfile.Geometry g = swap.geometry();
        HearthwrightMotionBridge motion = swap.motion();

        ResourceLocation tex = parentRenderer.getTextureLocation(entity);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
        M model = getParentModel();
        // Keep our procedural body transforms out of the shared entity stack.
        pose = ShadowRenderPose.copy(pose);

        // 1. Torso (inner clothing/skin + outer jacket wear)
        pose.pushPose();
        try {
        model.body.translateAndRotate(pose);
        HearthwrightVoxelMesh.draw(pose, vc, packedLight, overlay, 0xFFFFFFFF,
                g.torso(), HearthwrightVoxelMesh.Part.TORSO, resolved.innerDilation(), 0f, motion, false);
        HearthwrightVoxelMesh.draw(pose, vc, packedLight, overlay, 0xFFFFFFFF,
                g.torso(), HearthwrightVoxelMesh.Part.TORSO, resolved.outerWearDilation(), 0f, motion, true);
        HearthwrightVoxelMesh.drawBustPair(pose, vc, packedLight, overlay, 0xFFFFFFFF,
                g.bust(), resolved.innerDilation(), motion, false);
        HearthwrightVoxelMesh.drawBustPair(pose, vc, packedLight, overlay, 0xFFFFFFFF,
                g.bust(), resolved.outerWearDilation(), motion, true);
        } finally { pose.popPose(); }

        // 2. Arms (anchored flush to posed shoulder bones with outward hip-clearance tilt)
        float armTilt = g.armTiltDegrees();
        drawArm(pose, vc, packedLight, overlay, model.leftArm, g.arm(), HearthwrightVoxelMesh.Part.LEFT_ARM,
                resolved, g.armX(), -armTilt);
        drawArm(pose, vc, packedLight, overlay, model.rightArm, g.arm(), HearthwrightVoxelMesh.Part.RIGHT_ARM,
                resolved, -g.armX(), armTilt);

        // 3. Legs (anchored to posed hip bones, flush at legX)
        drawLeg(pose, vc, packedLight, overlay, model.leftLeg, g.leg(), HearthwrightVoxelMesh.Part.LEFT_LEG,
                resolved, g.legX());
        drawLeg(pose, vc, packedLight, overlay, model.rightLeg, g.leg(), HearthwrightVoxelMesh.Part.RIGHT_LEG,
                resolved, -g.legX());
    }

    private static void drawArm(PoseStack pose, VertexConsumer vc, int light, int overlay,
                                net.minecraft.client.model.geom.ModelPart armPart,
                                HearthwrightBodyProfile.Ring[] rings, HearthwrightVoxelMesh.Part part,
                                HearthwrightMorphState.Resolved resolved, float targetX, float tiltDeg) {
        pose.pushPose();
        try {
        float deltaX = (targetX - armPart.x) / 16f;
        pose.translate(deltaX, 0f, 0f);
        armPart.translateAndRotate(pose);
        pose.mulPose(Axis.ZP.rotationDegrees(tiltDeg));
        HearthwrightVoxelMesh.draw(pose, vc, light, overlay, 0xFFFFFFFF,
                rings, part, resolved.innerDilation(), -2f, HearthwrightMotionBridge.STILL, false);
        HearthwrightVoxelMesh.draw(pose, vc, light, overlay, 0xFFFFFFFF,
                rings, part, resolved.outerWearDilation(), -2f, HearthwrightMotionBridge.STILL, true);
        } finally { pose.popPose(); }
    }

    private static void drawLeg(PoseStack pose, VertexConsumer vc, int light, int overlay,
                                net.minecraft.client.model.geom.ModelPart legPart,
                                HearthwrightBodyProfile.Ring[] rings, HearthwrightVoxelMesh.Part part,
                                HearthwrightMorphState.Resolved resolved, float targetX) {
        pose.pushPose();
        try {
        float deltaX = (targetX - legPart.x) / 16f;
        pose.translate(deltaX, 0f, 0f);
        legPart.translateAndRotate(pose);
        HearthwrightVoxelMesh.draw(pose, vc, light, overlay, 0xFFFFFFFF,
                rings, part, resolved.innerDilation(), 0f, HearthwrightMotionBridge.STILL, false);
        HearthwrightVoxelMesh.draw(pose, vc, light, overlay, 0xFFFFFFFF,
                rings, part, resolved.outerWearDilation(), 0f, HearthwrightMotionBridge.STILL, true);
        } finally { pose.popPose(); }
    }
}
