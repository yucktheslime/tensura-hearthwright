package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The suit a shadow slime grows over its own body: black gel plates with violet seams, drops running up the shoulders, a small crown of drops, four
 * ribbons of slime that hang from the back and never stop moving, and a slow violet ring behind them. Our own design and our own pictures
 * (tools/shadow/make_textures.py). It follows whatever body and pose lies under it.
 */
public final class ShadowSuitLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation SUIT = picture("suit"), SEAMS = picture("suit_glow");
    private static final int RIBBONS = 4;
    private final HumanoidModel<T> suit;
    private final ModelPart[] ribbon = new ModelPart[RIBBONS], tip = new ModelPart[RIBBONS];
    private final ModelPart ring;

    private static ResourceLocation picture(String name) { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/shadow/" + name + ".png"); }

    public ShadowSuitLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        ModelPart root = model().bakeRoot();
        suit = new HumanoidModel<>(root);
        for (int i = 0; i < RIBBONS; i++) {
            ribbon[i] = root.getChild("body").getChild("ribbon" + i);
            tip[i] = ribbon[i].getChild("tip");
        }
        ring = root.getChild("body").getChild("ring");
    }

    private static LayerDefinition model() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.46f), 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        // no helmet, the face stays free: only a band with three drops that stand up
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -7.2f, -4, 8, 2, 8, new CubeDeformation(0.4f)), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create()
            .texOffs(32, 0).addBox(-1, -11, -5, 2, 4, 1)
            .texOffs(38, 0).addBox(-3.6f, -9.6f, -4.9f, 1, 3, 1)
            .texOffs(38, 0).addBox(2.6f, -9.6f, -4.9f, 1, 3, 1), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 32).addBox(-4.6f, -0.9f, -2.9f, 9.2f, 2, 5.8f, new CubeDeformation(0.25f)), PartPose.ZERO);
        body.addOrReplaceChild("heart", CubeListBuilder.create().texOffs(44, 0).addBox(-1.5f, 2.5f, -3.4f, 3, 3, 1), PartPose.ZERO);
        body.addOrReplaceChild("ring", CubeListBuilder.create().texOffs(0, 48).addBox(-8, -8, 0, 16, 16, 0), PartPose.offset(0, 3, 5.2f));
        for (int i = 0; i < RIBBONS; i++) {
            PartDefinition r = body.addOrReplaceChild("ribbon" + i, CubeListBuilder.create().texOffs(32, 32).addBox(-1.5f, 0, 0, 3, 8, 1), PartPose.offset(-3.3f + 2.2f * i, i % 3 == 0 ? 8.5f : 10, 2.4f));
            r.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(42, 32).addBox(-1, 0, 0, 2, i % 3 == 0 ? 9 : 7, 1), PartPose.offset(0, 8, 0));
        }
        shoulder(root.getChild("right_arm"), -1);
        shoulder(root.getChild("left_arm"), 1);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** side -1: the right one. */
    private static void shoulder(PartDefinition arm, int side) {
        arm.addOrReplaceChild("plate", CubeListBuilder.create().mirror(side > 0).texOffs(0, 40).addBox(side < 0 ? -4.2f : -1.2f, -3.3f, -2.9f, 5.4f, 3, 5.8f, new CubeDeformation(0.2f)), PartPose.rotation(0, 0, 0.14f * side));
        arm.addOrReplaceChild("drops", CubeListBuilder.create().texOffs(32, 0).addBox(side < 0 ? -3.9f : 1.9f, -6.6f, -0.9f, 2, 4, 1).texOffs(38, 0).addBox(side < 0 ? -2.2f : 1.2f, -5.4f, 1.1f, 1, 3, 1), PartPose.rotation(0, 0, 0.22f * side));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limbSwing, float swing, float partial, float age, float yaw, float pitch) {
        ShadowState s = ShadowSlime.of(e);
        if (!s.armed() || !s.has(ShadowRules.SUIT) || e.isInvisible()) return;
        getParentModel().copyPropertiesTo(suit);
        suit.setAllVisible(true);
        float run = Mth.clamp(swing, 0, 1);
        for (int i = 0; i < RIBBONS; i++) {
            float wave = Mth.sin(age * 0.11f + i * 1.7f), after = Mth.sin(age * 0.11f + i * 1.7f - 0.9f);
            ribbon[i].xRot = 0.16f + 0.75f * run + 0.10f * wave;
            ribbon[i].zRot = (i - 1.5f) * -0.10f + 0.07f * wave;
            tip[i].xRot = 0.14f * after + 0.25f * run;
            tip[i].zRot = 0.12f * after;
        }
        ring.zRot = age * 0.02f;
        suit.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(SUIT)), light, LivingEntityRenderer.getOverlayCoords(e, 0f), 0xFFFFFFFF);
        int glow = 170 + (int) (70 * Mth.sin(age * 0.14f));
        suit.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(SEAMS)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | glow << 16 | glow << 8 | glow);
    }
}
