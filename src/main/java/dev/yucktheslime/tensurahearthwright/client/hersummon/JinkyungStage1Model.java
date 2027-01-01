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
 * Articulated Minecraft-native Stage 1 (First arrival) Jinkyung model.
 * Tall, slender proportions with longer, thinner limbs, layered 3D outfit details
 * (loose-neck faded charcoal tee with uneven hem, tapered cropped black trousers, bare feet),
 * and messy shoulder-length black hair with gentle idle/walk sway on individual hair locks.
 */
final class JinkyungStage1Model {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "tensura_hearthwright", "textures/entity/her_summon/jinkyung_stage1_v2.png");

    final ModelPart root;
    final ModelPart head;
    final ModelPart body;
    final ModelPart rightArm;
    final ModelPart leftArm;
    final ModelPart rightLeg;
    final ModelPart leftLeg;

    // Articulated swaying hair lock child parts under head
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

    /**
     * Gentle, subtle idle sway on individual hair locks, plus soft trailing motion during walking.
     * Kept small so hair breathes naturally without flailing or clipping into face/shoulders.
     */
    void animateHair(float ageInTicks, float limbSwing, float limbSwingAmount) {
        float walk = Mth.clamp(limbSwingAmount, 0.0f, 1.0f);
        float walkBounce = Mth.cos(limbSwing * 1.3324f) * walk;
        float t = ageInTicks * 0.072f;

        // Irregular messy front bangs: subtle breeze sway
        bangL.xRot  = -0.055f + Mth.sin(t + 0.3f) * 0.028f + walk * 0.035f;
        bangL.zRot  =  0.095f + Mth.cos(t * 0.85f + 0.7f) * 0.024f;

        bangCL.xRot = -0.070f + Mth.sin(t * 1.08f + 1.0f) * 0.032f + walk * 0.040f;
        bangCL.zRot = -0.070f + Mth.cos(t * 0.92f + 1.4f) * 0.024f;

        bangC.xRot  = -0.060f + Mth.sin(t * 0.98f + 1.8f) * 0.025f + walk * 0.030f;
        bangC.zRot  =  0.040f + Mth.sin(t * 0.88f + 2.1f) * 0.020f;

        bangCR.xRot = -0.070f + Mth.sin(t * 1.04f + 2.5f) * 0.032f + walk * 0.040f;
        bangCR.zRot =  0.085f + Mth.cos(t * 0.86f + 2.8f) * 0.024f;

        bangR.xRot  = -0.055f + Mth.sin(t * 0.95f + 3.2f) * 0.028f + walk * 0.035f;
        bangR.zRot  = -0.105f + Mth.cos(t * 0.80f + 3.6f) * 0.024f;

        // Shoulder-length side locks: gentle outward breath + soft backward drift when walking
        sideLF.xRot =  0.035f + Mth.sin(t * 0.92f + 0.9f) * 0.034f + walk * 0.12f + walkBounce * 0.032f;
        sideLF.zRot =  0.095f + Mth.cos(t * 0.78f + 0.4f) * 0.030f + walk * 0.02f;

        sideRF.xRot =  0.035f + Mth.sin(t * 0.90f + 2.2f) * 0.034f + walk * 0.12f - walkBounce * 0.032f;
        sideRF.zRot = -0.095f - Mth.cos(t * 0.76f + 1.9f) * 0.030f - walk * 0.02f;

        sideLB.xRot =  0.065f + Mth.sin(t * 0.86f + 1.6f) * 0.038f + walk * 0.15f - walkBounce * 0.032f;
        sideLB.zRot =  0.080f + Mth.cos(t * 0.72f + 1.1f) * 0.028f;

        sideRB.xRot =  0.065f + Mth.sin(t * 0.84f + 3.1f) * 0.038f + walk * 0.15f + walkBounce * 0.032f;
        sideRB.zRot = -0.080f - Mth.cos(t * 0.70f + 2.7f) * 0.028f;

        // Back shoulder-length locks: soft breathing sway + gentle trailing lift while walking
        backL.xRot =  0.095f + Mth.sin(t * 0.82f + 0.5f) * 0.040f + walk * 0.17f + walkBounce * 0.038f;
        backL.zRot =  0.035f + Mth.cos(t * 0.74f + 0.8f) * 0.024f;

        backC.xRot =  0.115f + Mth.sin(t * 0.88f + 1.8f) * 0.045f + walk * 0.20f + walkBounce * 0.042f;
        backC.zRot =  Mth.sin(t * 0.68f + 2.4f) * 0.022f;

        backR.xRot =  0.095f + Mth.sin(t * 0.80f + 3.3f) * 0.040f + walk * 0.17f - walkBounce * 0.038f;
        backR.zRot = -0.035f + Mth.cos(t * 0.72f + 3.7f) * 0.024f;
    }

    private static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // ==================== HEAD + MESSY LAYERED HAIR ====================
        PartDefinition head = root.addOrReplaceChild("head",
            CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5f, -7.8f, -3.1f, 7, 6, 6, new CubeDeformation(-0.22f, -0.10f, -0.18f))
                .texOffs(27, 0).addBox(-3.0f, -2.5f, -2.6f, 6, 2, 5, new CubeDeformation(-0.30f, -0.12f, -0.25f))
                .texOffs(50, 0).addBox(-1.5f, -1.6f, -1.5f, 3, 3, 3, new CubeDeformation(-0.24f, 0.05f, -0.24f))
                .texOffs(63, 0).addBox(-3.60f, -5.2f, -0.3f, 1, 2, 1, new CubeDeformation(-0.18f))
                .texOffs(63, 0).addBox( 2.60f, -5.2f, -0.3f, 1, 2, 1, new CubeDeformation(-0.18f))
                .texOffs(68, 0).addBox(-3.5f, -8.35f, -3.4f, 7, 4, 7, new CubeDeformation(0.22f, 0.14f, 0.20f))
                .texOffs(0, 13).addBox(-3.5f, -7.55f, -3.65f, 7, 3, 1, new CubeDeformation(0.08f, 0.04f, 0.06f))
                .texOffs(17, 13).addBox(-3.5f, -7.40f,  2.65f, 7, 6, 1, new CubeDeformation(0.14f, 0.10f, 0.12f))
                .texOffs(34, 13).addBox(-3.70f, -7.20f, -1.8f, 1, 5, 4, new CubeDeformation(0.06f, 0.05f, 0.08f))
                .texOffs(34, 13).addBox( 2.70f, -7.20f, -1.8f, 1, 5, 4, new CubeDeformation(0.06f, 0.05f, 0.08f)),
            PartPose.ZERO);

        head.addOrReplaceChild("tuft_l",
            CubeListBuilder.create().texOffs(97, 0).addBox(-2.0f, -1.2f, -2.0f, 4, 2, 4, new CubeDeformation(-0.16f)),
            PartPose.offsetAndRotation(-1.35f, -8.35f, -0.25f, 0.08f, 0.06f, -0.13f));
        head.addOrReplaceChild("tuft_r",
            CubeListBuilder.create().texOffs(114, 0).addBox(-1.5f, -1.1f, -2.0f, 3, 2, 4, new CubeDeformation(-0.16f)),
            PartPose.offsetAndRotation( 1.65f, -8.25f,  0.20f, -0.06f, -0.08f, 0.15f));

        // 5 asymmetric, jagged swaying front bangs (hides both eyes organically, no straight bowl-cut!)
        head.addOrReplaceChild("bang_l",
            CubeListBuilder.create().texOffs(45, 13).addBox(-1.0f, 0.0f, -0.5f, 2, 5, 1, new CubeDeformation(-0.14f, -0.35f, -0.14f)),
            PartPose.offsetAndRotation(-2.35f, -7.35f, -3.50f, -0.055f, 0.08f, 0.095f));
        head.addOrReplaceChild("bang_cl",
            CubeListBuilder.create().texOffs(52, 13).addBox(-0.5f, 0.0f, -0.5f, 1, 6, 1, new CubeDeformation(0.10f, -0.35f, -0.12f)),
            PartPose.offsetAndRotation(-1.10f, -7.45f, -3.68f, -0.070f, 0.02f, -0.070f));
        head.addOrReplaceChild("bang_c",
            CubeListBuilder.create().texOffs(57, 13).addBox(-1.0f, 0.0f, -0.5f, 2, 4, 1, new CubeDeformation(-0.12f, 0.05f, -0.14f)),
            PartPose.offsetAndRotation( 0.15f, -7.45f, -3.62f, -0.060f, 0.0f, 0.040f));
        head.addOrReplaceChild("bang_cr",
            CubeListBuilder.create().texOffs(64, 13).addBox(-0.5f, 0.0f, -0.5f, 1, 5, 1, new CubeDeformation(0.12f, 0.15f, -0.12f)),
            PartPose.offsetAndRotation( 1.25f, -7.40f, -3.68f, -0.070f, -0.03f, 0.085f));
        head.addOrReplaceChild("bang_r",
            CubeListBuilder.create().texOffs(69, 13).addBox(-1.0f, 0.0f, -0.5f, 2, 5, 1, new CubeDeformation(-0.14f, -0.15f, -0.14f)),
            PartPose.offsetAndRotation( 2.35f, -7.35f, -3.50f, -0.055f, -0.08f, -0.105f));

        // Shoulder-length side locks
        head.addOrReplaceChild("side_l_front",
            CubeListBuilder.create().texOffs(76, 13).addBox(-0.6f, 0.0f, -1.0f, 1, 8, 2, new CubeDeformation(0.02f, -0.20f, -0.06f)),
            PartPose.offsetAndRotation(-3.52f, -6.5f, -1.55f, 0.035f, 0.05f, 0.095f));
        head.addOrReplaceChild("side_r_front",
            CubeListBuilder.create().texOffs(76, 13).addBox(-0.4f, 0.0f, -1.0f, 1, 8, 2, new CubeDeformation(0.02f, -0.20f, -0.06f)),
            PartPose.offsetAndRotation( 3.52f, -6.5f, -1.55f, 0.035f, -0.05f, -0.095f));
        head.addOrReplaceChild("side_l_back",
            CubeListBuilder.create().texOffs(83, 13).addBox(-0.6f, 0.0f, -1.0f, 1, 9, 2, new CubeDeformation(0.04f, -0.15f, -0.04f)),
            PartPose.offsetAndRotation(-3.52f, -6.1f,  0.85f, 0.065f, -0.04f, 0.08f));
        head.addOrReplaceChild("side_r_back",
            CubeListBuilder.create().texOffs(83, 13).addBox(-0.4f, 0.0f, -1.0f, 1, 9, 2, new CubeDeformation(0.04f, -0.15f, -0.04f)),
            PartPose.offsetAndRotation( 3.52f, -6.1f,  0.85f, 0.065f,  0.04f, -0.08f));

        // Back shoulder-length curtain locks
        head.addOrReplaceChild("back_l",
            CubeListBuilder.create().texOffs(90, 13).addBox(-1.5f, 0.0f, -0.5f, 3, 7, 1, new CubeDeformation(-0.08f, 0.0f, 0.04f)),
            PartPose.offsetAndRotation(-2.05f, -4.6f, 3.08f, 0.095f, -0.05f, 0.035f));
        head.addOrReplaceChild("back_c",
            CubeListBuilder.create().texOffs(99, 13).addBox(-1.5f, 0.0f, -0.5f, 3, 8, 1, new CubeDeformation(-0.04f, 0.0f, 0.06f)),
            PartPose.offsetAndRotation( 0.00f, -4.6f, 3.22f, 0.115f,  0.0f, 0.0f));
        head.addOrReplaceChild("back_r",
            CubeListBuilder.create().texOffs(90, 13).addBox(-1.5f, 0.0f, -0.5f, 3, 7, 1, new CubeDeformation(-0.08f, 0.0f, 0.04f)),
            PartPose.offsetAndRotation( 2.05f, -4.6f, 3.08f, 0.095f,  0.05f, -0.035f));

        // ==================== BODY ====================
        PartDefinition body = root.addOrReplaceChild("body",
            CubeListBuilder.create()
                .texOffs(0, 25).addBox(-3.5f, -3.0f, -2.0f, 7, 6, 4, new CubeDeformation(-0.14f, 0.0f, -0.18f))
                .texOffs(23, 25).addBox(-3.5f,  2.6f, -2.0f, 7, 5, 4, new CubeDeformation(-0.30f, 0.0f, -0.32f))
                .texOffs(46, 25).addBox(-3.3f, -3.25f, -1.6f, 2, 1, 3, new CubeDeformation(-0.05f, -0.18f, -0.08f))
                .texOffs(46, 25).addBox( 1.3f, -3.25f, -1.6f, 2, 1, 3, new CubeDeformation(-0.05f, -0.18f, -0.08f))
                .texOffs(57, 25).addBox(-2.5f, -3.25f,  1.05f, 5, 1, 1, new CubeDeformation(-0.05f, -0.18f, -0.08f))
                .texOffs(0, 36).addBox(-3.5f,  6.2f, -2.0f, 7, 3, 4, new CubeDeformation(-0.22f, 0.0f, -0.24f)),
            PartPose.ZERO);

        body.addOrReplaceChild("hem_front_l",
            CubeListBuilder.create().texOffs(70, 25).addBox(-2.0f, 0.0f, -0.5f, 4, 3, 1, new CubeDeformation(-0.08f, -0.05f, -0.18f)),
            PartPose.offsetAndRotation(-1.45f, 5.4f, -1.75f, -0.05f, 0.0f, 0.045f));
        body.addOrReplaceChild("hem_front_r",
            CubeListBuilder.create().texOffs(81, 25).addBox(-1.5f, 0.0f, -0.5f, 3, 2, 1, new CubeDeformation(-0.05f, 0.0f, -0.18f)),
            PartPose.offsetAndRotation( 1.85f, 5.4f, -1.75f, -0.04f, 0.0f, -0.05f));
        body.addOrReplaceChild("hem_back",
            CubeListBuilder.create().texOffs(90, 25).addBox(-3.5f, 0.0f, -0.5f, 7, 3, 1, new CubeDeformation(-0.18f, 0.05f, -0.18f)),
            PartPose.offsetAndRotation( 0.0f, 5.4f,  1.78f,  0.055f, 0.0f, 0.0f));

        // ==================== ARMS (Sleek narrow shoulders, draped short sleeves, slender long arms) ====================
        root.addOrReplaceChild("rightArm",
            CubeListBuilder.create()
                .texOffs(23, 36).addBox(-0.55f, -2.2f, -1.5f, 3, 4, 3, new CubeDeformation(0.08f, 0.05f, 0.14f))
                .texOffs(36, 36).addBox(-0.60f,  1.15f, -1.5f, 3, 1, 3, new CubeDeformation(0.16f, -0.08f, 0.20f))
                .texOffs(49, 36).addBox(-0.35f,  1.8f, -1.5f, 3, 5, 3, new CubeDeformation(-0.34f, 0.05f, -0.34f))
                .texOffs(62, 36).addBox(-0.30f,  6.1f, -1.5f, 3, 6, 3, new CubeDeformation(-0.40f, -0.10f, -0.40f)),
            PartPose.ZERO);

        root.addOrReplaceChild("leftArm",
            CubeListBuilder.create()
                .texOffs(23, 36).addBox(-2.45f, -2.2f, -1.5f, 3, 4, 3, new CubeDeformation(0.08f, 0.05f, 0.14f))
                .texOffs(36, 36).addBox(-2.40f,  1.15f, -1.5f, 3, 1, 3, new CubeDeformation(0.16f, -0.08f, 0.20f))
                .texOffs(49, 36).addBox(-2.65f,  1.8f, -1.5f, 3, 5, 3, new CubeDeformation(-0.34f, 0.05f, -0.34f))
                .texOffs(62, 36).addBox(-2.70f,  6.1f, -1.5f, 3, 6, 3, new CubeDeformation(-0.40f, -0.10f, -0.40f)),
            PartPose.ZERO);

        // ==================== LEGS (Long slender tapered cropped trousers + bare ankles & feet) ====================
        root.addOrReplaceChild("rightLeg",
            CubeListBuilder.create()
                .texOffs(75, 36).addBox(-1.40f,  0.0f, -2.0f, 3, 8, 4, new CubeDeformation(0.10f, 0.0f, -0.26f))
                .texOffs(105, 36).addBox(-1.35f,  7.7f, -1.5f, 3, 6, 3, new CubeDeformation(-0.08f, 0.0f, 0.02f))
                .texOffs(13, 49).addBox(-1.35f, 12.7f, -1.5f, 3, 1, 3, new CubeDeformation(0.08f, 0.02f, 0.12f))
                .texOffs(26, 49).addBox(-0.88f, 13.5f, -1.0f, 2, 2, 2, new CubeDeformation(0.08f, 0.12f, 0.10f))
                .texOffs(35, 49).addBox(-0.88f, 15.65f, -2.35f, 2, 1, 4, new CubeDeformation(0.14f, 0.05f, -0.05f)),
            PartPose.ZERO);

        root.addOrReplaceChild("leftLeg",
            CubeListBuilder.create()
                .texOffs(90, 36).addBox(-1.60f,  0.0f, -2.0f, 3, 8, 4, new CubeDeformation(0.10f, 0.0f, -0.26f))
                .texOffs(0, 49).addBox(-1.65f,  7.7f, -1.5f, 3, 6, 3, new CubeDeformation(-0.08f, 0.0f, 0.02f))
                .texOffs(13, 49).addBox(-1.65f, 12.7f, -1.5f, 3, 1, 3, new CubeDeformation(0.08f, 0.02f, 0.12f))
                .texOffs(26, 49).addBox(-1.12f, 13.5f, -1.0f, 2, 2, 2, new CubeDeformation(0.08f, 0.12f, 0.10f))
                .texOffs(35, 49).addBox(-1.12f, 15.65f, -2.35f, 2, 1, 4, new CubeDeformation(0.14f, 0.05f, -0.05f)),
            PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }
}
