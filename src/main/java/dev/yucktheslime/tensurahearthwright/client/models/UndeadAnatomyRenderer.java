package dev.yucktheslime.tensurahearthwright.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.data.UndeadAppearance;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Render the exact vanilla Skeleton geometry and texture on existing animated MCA anchors.
 * Native MCA armor/held-item layers remain untouched; no new entity or inventory is made. */
public final class UndeadAnatomyRenderer {
    private static final ResourceLocation BONES = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
    private static final ResourceLocation KNIGHT_EYES = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/races/traits/death_knight_socket_glow.png");
    private final ModelPart root = SkeletonModel.createBodyLayer().bakeRoot();
    private final ModelPart head = local("head"), body = local("body"),
        leftArm = local("left_arm"), rightArm = local("right_arm"),
        leftLeg = local("left_leg"), rightLeg = local("right_leg");
    private ModelPart local(String id) {
        ModelPart p = root.getChild(id);
        p.loadPose(PartPose.ZERO);
        return p;
    }
    public void render(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, int skinRgb, UndeadAppearance.Kind kind) {
        render(model,pose,buffers,light,overlay,skinRgb,kind,"");
    }
    public void render(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, int skinRgb, UndeadAppearance.Kind kind, String raceId) {
        if (!UndeadAppearance.skeletal(kind)) return;
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(BONES));
        if(kind != UndeadAppearance.Kind.HEADLESS) {
            draw(model.head, head, pose, vertices, light, overlay);
        }
        draw(model.body, body, pose, vertices, light, overlay);
        draw(model.leftArm, leftArm, pose, vertices, light, overlay);
        draw(model.rightArm, rightArm, pose, vertices, light, overlay);
        draw(model.leftLeg, leftLeg, pose, vertices, light, overlay);
        draw(model.rightLeg, rightLeg, pose, vertices, light, overlay);
        // Finish all solid mesh submissions before requesting another RenderType.
        // BufferSource can flush the old non-fixed buffer while switching to eyes.
        if(kind != UndeadAppearance.Kind.HEADLESS && "ascension:death_knight".equals(raceId))
            draw(model.head,head,pose,buffers.getBuffer(RenderType.eyes(KNIGHT_EYES)),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);

    }
    private static void draw(ModelPart anchor, ModelPart part, PoseStack pose, VertexConsumer vertices,
                             int light, int overlay) {
        if (anchor == null || !anchor.visible) return;
        pose.pushPose();
        try {
            anchor.translateAndRotate(pose);
            part.render(pose, vertices, light, overlay, 0xffffffff);
        } finally {pose.popPose();}
    }
}
