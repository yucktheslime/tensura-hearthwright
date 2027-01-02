package dev.yucktheslime.tensurahearthwright.client.hersummon;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Stage 1 (First arrival) Jinkyung, reworked: small adult head (about 1/7 of height) with one
 * skull cube and a slim neck (no stacked jaw), tall slender body with a longer torso and legs,
 * narrow shoulders and thin arms. Messy shoulder-length hair keeps 12 gently swaying locks.
 */
final class JinkyungStage1Model {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "tensura_hearthwright", "textures/entity/her_summon/jinkyung_stage1_v2.png");

    final ModelPart root;
    final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg;
    private final ModelPart bangL, bangCL, bangC, bangCR, bangR;
    private final ModelPart sideLF, sideRF, sideLB, sideRB;
    private final ModelPart backL, backC, backR;

    private JinkyungStage1Model(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.rightArm = root.getChild("rightArm");
        this.leftArm = root.getChild("leftArm");
        this.rightLeg = root.getChild("rightLeg");
        this.leftLeg = root.getChild("leftLeg");
        this.bangL = head.getChild("bang_l");
        this.bangCL = head.getChild("bang_cl");
        this.bangC = head.getChild("bang_c");
        this.bangCR = head.getChild("bang_cr");
        this.bangR = head.getChild("bang_r");
        this.sideLF = head.getChild("side_l_front");
        this.sideRF = head.getChild("side_r_front");
        this.sideLB = head.getChild("side_l_back");
        this.sideRB = head.getChild("side_r_back");
        this.backL = head.getChild("back_l");
        this.backC = head.getChild("back_c");
        this.backR = head.getChild("back_r");
    }

    static JinkyungStage1Model create() {
        return new JinkyungStage1Model(createLayer().bakeRoot());
    }

    ModelPart bone(String name) {
        return switch (name) {
            case "head" -> head;
            case "body" -> body;
            case "rightArm" -> rightArm;
            case "leftArm" -> leftArm;
            case "rightLeg" -> rightLeg;
            case "leftLeg" -> leftLeg;
            default -> null;
        };
    }

    /** Gentle idle sway on the hair locks, with a little trailing drift while walking. */
    void animateHair(float ageInTicks, float limbSwing, float limbSwingAmount) {
        float walk = Mth.clamp(limbSwingAmount, 0.0f, 1.0f);
        float bounce = Mth.cos(limbSwing * 1.3324f) * walk;
        float t = ageInTicks * 0.072f;

        bangL.xRot  = -0.04f + Mth.sin(t + 0.3f) * 0.026f + walk * 0.03f;
        bangL.zRot  =  0.10f + Mth.cos(t * 0.85f + 0.7f) * 0.022f;
        bangCL.xRot = -0.05f + Mth.sin(t * 1.08f + 1.0f) * 0.030f + walk * 0.035f;
        bangCL.zRot = -0.06f + Mth.cos(t * 0.92f + 1.4f) * 0.022f;
        bangC.xRot  = -0.045f + Mth.sin(t * 0.98f + 1.8f) * 0.024f + walk * 0.03f;
        bangC.zRot  =  0.04f + Mth.sin(t * 0.88f + 2.1f) * 0.018f;
        bangCR.xRot = -0.05f + Mth.sin(t * 1.04f + 2.5f) * 0.030f + walk * 0.035f;
        bangCR.zRot =  0.07f + Mth.cos(t * 0.86f + 2.8f) * 0.022f;
        bangR.xRot  = -0.04f + Mth.sin(t * 0.95f + 3.2f) * 0.026f + walk * 0.03f;
        bangR.zRot  = -0.11f + Mth.cos(t * 0.80f + 3.6f) * 0.022f;

        sideLF.xRot = 0.03f + Mth.sin(t * 0.92f + 0.9f) * 0.032f + walk * 0.11f + bounce * 0.03f;
        sideLF.zRot = 0.06f + Mth.cos(t * 0.78f + 0.4f) * 0.028f;
        sideRF.xRot = 0.03f + Mth.sin(t * 0.90f + 2.2f) * 0.032f + walk * 0.11f - bounce * 0.03f;
        sideRF.zRot = -0.06f - Mth.cos(t * 0.76f + 1.9f) * 0.028f;
        sideLB.xRot = 0.05f + Mth.sin(t * 0.86f + 1.6f) * 0.036f + walk * 0.14f - bounce * 0.03f;
        sideLB.zRot = 0.05f + Mth.cos(t * 0.72f + 1.1f) * 0.026f;
        sideRB.xRot = 0.05f + Mth.sin(t * 0.84f + 3.1f) * 0.036f + walk * 0.14f + bounce * 0.03f;
        sideRB.zRot = -0.05f - Mth.cos(t * 0.70f + 2.7f) * 0.026f;

        backL.xRot = 0.07f + Mth.sin(t * 0.82f + 0.5f) * 0.038f + walk * 0.16f + bounce * 0.035f;
        backL.zRot = 0.03f + Mth.cos(t * 0.74f + 0.8f) * 0.022f;
        backC.xRot = 0.09f + Mth.sin(t * 0.88f + 1.8f) * 0.042f + walk * 0.18f + bounce * 0.04f;
        backC.zRot = Mth.sin(t * 0.68f + 2.4f) * 0.020f;
        backR.xRot = 0.07f + Mth.sin(t * 0.80f + 3.3f) * 0.038f + walk * 0.16f - bounce * 0.035f;
        backR.zRot = -0.03f + Mth.cos(t * 0.72f + 3.7f) * 0.022f;
    }

    private static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Head: one 5x5x5 skull (no separate jaw cube) and a slim neck tucked under the chin.
        PartDefinition head = root.addOrReplaceChild("head",
            CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5f, -14.311f, -2.5f, 5, 5, 5, new CubeDeformation(-1.698f, -1.639f, -1.668f))
                .texOffs(21, 0).addBox(-1.0f, -11.6f, -0.9f, 2, 6, 2, new CubeDeformation(-0.5f, 0.0f, -0.45f))
                .texOffs(30, 0).addBox(-3.0f, -14.173f, -3.0f, 6, 3, 6, new CubeDeformation(-2.079f, -1.054f, -2.02f))
                .texOffs(68, 0).addBox(-3.0f, -13.257f, -1.896f, 6, 2, 1, new CubeDeformation(-1.871f, -0.614f, -0.233f))
                .texOffs(83, 0).addBox(-3.0f, -13.811f, 0.658f, 6, 4, 1, new CubeDeformation(-1.871f, -1.05f, -0.233f))
                .texOffs(98, 0).addBox(-1.599f, -13.811f, -1.762f, 1, 4, 4, new CubeDeformation(-0.292f, -0.99f, -1.139f))
                .texOffs(98, 0).addBox(0.599f, -13.811f, -1.762f, 1, 4, 4, new CubeDeformation(-0.292f, -0.99f, -1.139f)),
            PartPose.ZERO);

        head.addOrReplaceChild("tuft_l",
            CubeListBuilder.create().texOffs(55, 0).addBox(-1.5f, -0.559f, -1.5f, 3, 1, 3, new CubeDeformation(-0.609f, -0.203f, -0.609f)),
            PartPose.offsetAndRotation(-0.297f, -13.504f, -0.119f, 0.06f, 0.05f, -0.16f));
        head.addOrReplaceChild("tuft_r",
            CubeListBuilder.create().texOffs(55, 0).addBox(-1.5f, -0.5f, -1.5f, 3, 1, 3, new CubeDeformation(-0.668f, -0.262f, -0.668f)),
            PartPose.offsetAndRotation(0.327f, -13.475f, 0.178f, -0.05f, -0.06f, 0.18f));

        // Five irregular bangs covering both eyes.
        head.addOrReplaceChild("bang_l",
            CubeListBuilder.create().texOffs(109, 0).addBox(-1.0f, -0.812f, -0.351f, 2, 4, 1, new CubeDeformation(-0.554f, -1.347f, -0.292f)),
            PartPose.offsetAndRotation(-0.683f, -12.791f, -1.277f, -0.04f, 0.06f, 0.10f));
        head.addOrReplaceChild("bang_cl",
            CubeListBuilder.create().texOffs(116, 0).addBox(-0.5f, -1.015f, -0.351f, 1, 5, 1, new CubeDeformation(-0.233f, -1.787f, -0.292f)),
            PartPose.offsetAndRotation(-0.297f, -12.851f, -1.307f, -0.05f, 0.02f, -0.07f));
        head.addOrReplaceChild("bang_c",
            CubeListBuilder.create().texOffs(109, 0).addBox(-1.0f, -0.812f, -0.351f, 2, 4, 1, new CubeDeformation(-0.584f, -1.168f, -0.292f)),
            PartPose.offsetAndRotation(0.059f, -12.851f, -1.295f, -0.045f, 0.0f, 0.04f));
        head.addOrReplaceChild("bang_cr",
            CubeListBuilder.create().texOffs(116, 0).addBox(-0.5f, -1.015f, -0.351f, 1, 5, 1, new CubeDeformation(-0.233f, -1.668f, -0.292f)),
            PartPose.offsetAndRotation(0.356f, -12.821f, -1.307f, -0.05f, -0.03f, 0.07f));
        head.addOrReplaceChild("bang_r",
            CubeListBuilder.create().texOffs(109, 0).addBox(-1.0f, -0.812f, -0.351f, 2, 4, 1, new CubeDeformation(-0.555f, -1.287f, -0.292f)),
            PartPose.offsetAndRotation(0.713f, -12.791f, -1.277f, -0.04f, -0.06f, -0.11f));

        // Shoulder-length side locks.
        head.addOrReplaceChild("side_l_front",
            CubeListBuilder.create().texOffs(121, 0).addBox(-0.5f, -1.421f, -1.0f, 1, 7, 2, new CubeDeformation(-0.203f, -1.54f, -0.436f)),
            PartPose.offsetAndRotation(-1.099f, -12.584f, -0.475f, 0.03f, 0.04f, 0.06f));
        head.addOrReplaceChild("side_r_front",
            CubeListBuilder.create().texOffs(121, 0).addBox(-0.5f, -1.421f, -1.0f, 1, 7, 2, new CubeDeformation(-0.203f, -1.54f, -0.436f)),
            PartPose.offsetAndRotation(1.099f, -12.584f, -0.475f, 0.03f, -0.04f, -0.06f));
        head.addOrReplaceChild("side_l_back",
            CubeListBuilder.create().texOffs(0, 11).addBox(-0.5f, -1.624f, -1.0f, 1, 8, 2, new CubeDeformation(-0.203f, -1.743f, -0.436f)),
            PartPose.offsetAndRotation(-1.099f, -12.405f, 0.327f, 0.05f, -0.03f, 0.05f));
        head.addOrReplaceChild("side_r_back",
            CubeListBuilder.create().texOffs(0, 11).addBox(-0.5f, -1.624f, -1.0f, 1, 8, 2, new CubeDeformation(-0.203f, -1.743f, -0.436f)),
            PartPose.offsetAndRotation(1.099f, -12.405f, 0.327f, 0.05f, 0.03f, -0.05f));

        // Back curtain.
        head.addOrReplaceChild("back_l",
            CubeListBuilder.create().texOffs(7, 11).addBox(-1.0f, -1.421f, -0.441f, 2, 7, 1, new CubeDeformation(-0.436f, -1.421f, -0.191f)),
            PartPose.offsetAndRotation(-0.624f, -11.989f, 1.099f, 0.07f, -0.04f, 0.03f));
        head.addOrReplaceChild("back_c",
            CubeListBuilder.create().texOffs(14, 11).addBox(-1.0f, -1.624f, -0.441f, 2, 8, 1, new CubeDeformation(-0.406f, -1.624f, -0.18f)),
            PartPose.offsetAndRotation(0.0f, -11.989f, 1.129f, 0.09f, 0.0f, 0.0f));
        head.addOrReplaceChild("back_r",
            CubeListBuilder.create().texOffs(7, 11).addBox(-1.0f, -1.421f, -0.441f, 2, 7, 1, new CubeDeformation(-0.436f, -1.421f, -0.191f)),
            PartPose.offsetAndRotation(0.624f, -11.989f, 1.099f, 0.07f, 0.04f, -0.03f));

        // Body: narrow torso raised to meet the slim neck, longer through the waist.
        PartDefinition body = root.addOrReplaceChild("body",
            CubeListBuilder.create()
                .texOffs(21, 11).addBox(-3.0f, -9.6f, -1.5f, 6, 6, 3, new CubeDeformation(-0.15f, 0.0f, 0.05f))
                .texOffs(40, 11).addBox(-3.0f, -3.7f, -1.5f, 6, 6, 3, new CubeDeformation(-0.35f, 0.0f, -0.1f))
                .texOffs(59, 11).addBox(-3.0f, -9.85f, -1.5f, 6, 1, 3, new CubeDeformation(-0.1f, -0.28f, 0.1f))
                .texOffs(102, 11).addBox(-3.0f, 3.6f, -1.5f, 6, 3, 3, new CubeDeformation(-0.25f, 0.0f, -0.05f)),
            PartPose.ZERO);
        body.addOrReplaceChild("hem_front_l",
            CubeListBuilder.create().texOffs(93, 11).addBox(-1.5f, 0.0f, -0.3f, 3, 3, 1, new CubeDeformation(0.0f, 0.0f, -0.1f)),
            PartPose.offsetAndRotation(-1.3f, 2.0f, -1.4f, -0.04f, 0.0f, 0.04f));
        body.addOrReplaceChild("hem_front_r",
            CubeListBuilder.create().texOffs(78, 11).addBox(-3.0f, 0.0f, -0.3f, 6, 2, 1, new CubeDeformation(-0.1f, 0.0f, -0.1f)),
            PartPose.offsetAndRotation(0.0f, 2.0f, -1.4f, -0.03f, 0.0f, 0.0f));
        body.addOrReplaceChild("hem_back",
            CubeListBuilder.create().texOffs(78, 11).addBox(-3.0f, 0.0f, -0.7f, 6, 2, 1, new CubeDeformation(-0.1f, 0.2f, -0.1f)),
            PartPose.offsetAndRotation(0.0f, 2.0f, 1.4f, 0.04f, 0.0f, 0.0f));

        // Arms: thin (~2.5 px), long, short loose sleeves. Native arm pivot is y=2 and is lifted 2.6.
        root.addOrReplaceChild("rightArm",
            CubeListBuilder.create()
                .texOffs(0, 22).addBox(-0.35f, -8.9f, -1.5f, 3, 4, 3, new CubeDeformation(-0.62f, 0.15f, -0.55f))
                .texOffs(13, 22).addBox(-0.3f, -5.1f, -1.5f, 3, 6, 3, new CubeDeformation(-0.5f, 0.0f, -0.45f))
                .texOffs(26, 22).addBox(-0.3f, 0.7f, -1.5f, 3, 7, 3, new CubeDeformation(-0.55f, 0.0f, -0.5f)),
            PartPose.ZERO);
        root.addOrReplaceChild("leftArm",
            CubeListBuilder.create()
                .texOffs(0, 22).addBox(-2.65f, -8.9f, -1.5f, 3, 4, 3, new CubeDeformation(-0.62f, 0.15f, -0.55f))
                .texOffs(13, 22).addBox(-2.7f, -5.1f, -1.5f, 3, 6, 3, new CubeDeformation(-0.5f, 0.0f, -0.45f))
                .texOffs(26, 22).addBox(-2.7f, 0.7f, -1.5f, 3, 7, 3, new CubeDeformation(-0.55f, 0.0f, -0.5f)),
            PartPose.ZERO);

        // Legs: long, slim, cropped trousers with a clear cuff, bare ankles and feet.
        root.addOrReplaceChild("rightLeg",
            CubeListBuilder.create()
                .texOffs(39, 22).addBox(-1.5f, -2.6f, -1.5f, 3, 8, 3, new CubeDeformation(-0.2f, 0.0f, -0.1f))
                .texOffs(52, 22).addBox(-1.5f, 5.2f, -1.5f, 3, 8, 3, new CubeDeformation(-0.35f, 0.0f, -0.25f))
                .texOffs(65, 22).addBox(-1.0f, 12.9f, -1.0f, 2, 3, 2, new CubeDeformation(-0.15f, 0.15f, -0.1f))
                .texOffs(74, 22).addBox(-1.0f, 15.7f, -2.4f, 2, 1, 4, new CubeDeformation(0.05f, 0.05f, 0.0f)),
            PartPose.ZERO);
        root.addOrReplaceChild("leftLeg",
            CubeListBuilder.create()
                .texOffs(39, 22).addBox(-1.5f, -2.6f, -1.5f, 3, 8, 3, new CubeDeformation(-0.2f, 0.0f, -0.1f))
                .texOffs(52, 22).addBox(-1.5f, 5.2f, -1.5f, 3, 8, 3, new CubeDeformation(-0.35f, 0.0f, -0.25f))
                .texOffs(65, 22).addBox(-1.0f, 12.9f, -1.0f, 2, 3, 2, new CubeDeformation(-0.15f, 0.15f, -0.1f))
                .texOffs(74, 22).addBox(-1.0f, 15.7f, -2.4f, 2, 1, 4, new CubeDeformation(0.05f, 0.05f, 0.0f)),
            PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }
}
