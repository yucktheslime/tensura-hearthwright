package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Reusable wind hair for every Jinkyung stage (1-9). Layered locks are children of the native
 * MCA head, so they follow head rotation and the uniform body scale.
 * Stage 1 is locked: short unkempt hair ending around the ears and upper nape, with a full fringe hiding the face.
 * Later stages gradually grow a little longer/looser close to the skull and part the fringe to reveal one eye.
 */
public final class JinkyungWindHair {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "tensura_hearthwright", "textures/entity/her_summon/jinkyung_wind_hair.png");

    public enum Style {
        STAGE1_LOCKED(1.0f),
        EARLY_COVERED(1.0f),
        MID_PARTED(1.0f),
        LATE_PARTED(1.0f);
        public final float length;
        Style(float length) { this.length = length; }
    }

    private final ModelPart root;
    private final ModelPart[] locks;
    private final boolean[] fringe;
    private final float[] restX;
    private final float[] restY;
    private final float[] restZ;

    private JinkyungWindHair(ModelPart root, ModelPart[] locks, boolean[] fringe, float[] restX, float[] restY, float[] restZ) {
        this.root = root;
        this.locks = locks;
        this.fringe = fringe;
        this.restX = restX;
        this.restY = restY;
        this.restZ = restZ;
    }

    public static JinkyungWindHair create() {
        return forStage(1);
    }

    public static JinkyungWindHair forStage(int stage) {
        if (stage <= 1) return createStage1Locked();
        boolean parted = stage >= 5;
        // Gradual lock length growth (in model px) from stage 2 to 9; stays close to skull (<1px out).
        float extra = switch (stage) {
            case 2 -> 0.55f;
            case 3 -> 1.05f;
            case 4 -> 1.50f;
            case 5 -> 1.95f;
            case 6 -> 2.35f;
            case 7 -> 2.70f;
            case 8 -> 3.00f;
            default -> 3.25f;
        };
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-4.15f, -8.22f, -4.15f, 8.30f, 1.65f, 8.30f), PartPose.ZERO);
        root.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-3.25f, -8.38f, -3.30f, 5.70f, 0.22f, 6.20f),
            PartPose.offsetAndRotation(0.1f, 0f, 0f, 0f, -0.08f, 0f));

        // Early stages keep messy low tufts; later stages smooth out slightly while staying natural.
        if (stage <= 5) {
            root.addOrReplaceChild("tuftA", CubeListBuilder.create().texOffs(36, 0)
                .addBox(-0.8f, -0.50f, -0.8f, 1.6f, 0.70f, 1.6f),
                PartPose.offsetAndRotation(-1.8f, -8.15f, -1.0f, 0.12f, 0.4f, -0.25f));
            root.addOrReplaceChild("tuftB", CubeListBuilder.create().texOffs(44, 0)
                .addBox(-0.7f, -0.40f, -0.9f, 1.4f, 0.60f, 1.8f),
                PartPose.offsetAndRotation(1.5f, -8.12f, 1.2f, -0.10f, -0.3f, 0.28f));
        }

        Object[][] spec;
        if (!parted) {
            // Stages 2-4: full fringe hiding face, locks slightly longer & looser at ears/nape.
            root.addOrReplaceChild("fringeBase", CubeListBuilder.create().texOffs(16, 28)
                .addBox(-4.20f, -7.85f, -4.28f, 8.40f, 7.55f, 0.31f), PartPose.ZERO);
            root.addOrReplaceChild("fringeCornerL", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-4.46f, -7.90f, -4.55f, 0.50f, 7.35f, 2.05f), PartPose.ZERO);
            root.addOrReplaceChild("fringeCornerR", CubeListBuilder.create().texOffs(16, 16)
                .addBox(3.96f, -7.90f, -4.55f, 0.50f, 7.05f, 2.05f), PartPose.ZERO);
            spec = new Object[][]{
                {"fringe0", -3.35f, -8.00f, -4.40f, 1.65f, 7.55f, 0.34f, true, -0.012f, 0.00f,  0.035f},
                {"fringe1", -1.90f, -8.08f, -4.52f, 1.90f, 7.25f, 0.36f, true, -0.010f, 0.00f, -0.065f},
                {"fringe2", -0.30f, -8.05f, -4.43f, 1.85f, 7.85f, 0.36f, true, -0.012f, 0.00f, -0.025f},
                {"fringe3",  1.30f, -8.10f, -4.54f, 1.80f, 7.55f, 0.34f, true, -0.010f, 0.00f, -0.080f},
                {"fringe4",  3.05f, -7.95f, -4.40f, 2.05f, 7.65f, 0.34f, true, -0.012f, 0.00f,  0.025f},
                {"sideL0", -4.20f, -6.90f, -2.65f, 0.36f, 3.65f + extra * 0.75f, 1.65f, false,  0.00f, 0.00f,  0.025f},
                {"sideL1", -4.25f, -7.10f, -0.65f, 0.40f, 4.55f + extra * 0.90f, 2.10f, false, -0.06f, 0.00f,  0.030f},
                {"sideL2", -4.20f, -6.95f,  2.25f, 0.36f, 4.90f + extra,         2.90f, false,  0.05f, 0.00f,  0.020f},
                {"sideR0",  4.20f, -6.90f, -2.50f, 0.36f, 4.05f + extra * 0.75f, 1.75f, false,  0.00f, 0.00f, -0.025f},
                {"sideR1",  4.25f, -7.10f, -0.45f, 0.40f, 4.25f + extra * 0.90f, 2.10f, false, -0.05f, 0.00f, -0.030f},
                {"sideR2",  4.20f, -6.95f,  2.30f, 0.36f, 5.10f + extra,         2.85f, false,  0.04f, 0.00f, -0.020f},
                {"back0",  -2.65f, -7.00f,  4.20f, 2.70f, 4.75f + extra,         0.36f, false,  0.015f, 0.00f,  0.050f},
                {"back1",   0.00f, -7.10f,  4.28f, 2.80f, 5.35f + extra * 1.10f, 0.40f, false,  0.012f, 0.00f, -0.040f},
                {"back2",   2.65f, -7.00f,  4.20f, 2.65f, 4.40f + extra,         0.34f, false,  0.018f, 0.00f, -0.055f},
            };
        } else {
            // Stages 5-9: parted fringe reveals Jinkyung's right eye (-X / viewer left) while covering his left eye (+X / viewer right), matching ref 20.
            root.addOrReplaceChild("fringePartR", CubeListBuilder.create().texOffs(16, 28)
                .addBox(-0.20f, -7.85f, -4.28f, 4.40f, 7.15f, 0.30f), PartPose.ZERO);
            root.addOrReplaceChild("fringeCornerR", CubeListBuilder.create().texOffs(16, 16)
                .addBox(3.96f, -7.90f, -4.55f, 0.46f, 6.80f + extra * 0.45f, 2.00f), PartPose.ZERO);
            spec = new Object[][]{
                // Short swept forehead lock on open right-eye side (-X)
                {"fringe0", -3.45f, -8.00f, -4.34f, 1.50f, 6.40f + extra * 0.35f, 0.32f, true, -0.010f, 0.00f,  0.060f},
                {"fringe1", -1.95f, -8.05f, -4.32f, 1.75f, 2.85f,                 0.32f, true, -0.008f, 0.00f,  0.045f},
                // Long parted locks sweeping over the left eye (+X)
                {"fringe2",  0.15f, -8.05f, -4.40f, 1.90f, 7.30f + extra * 0.30f, 0.34f, true, -0.010f, 0.00f, -0.045f},
                {"fringe3",  1.65f, -8.08f, -4.46f, 1.85f, 7.55f + extra * 0.35f, 0.34f, true, -0.010f, 0.00f, -0.060f},
                {"fringe4",  3.20f, -7.95f, -4.38f, 1.95f, 7.20f + extra * 0.40f, 0.32f, true, -0.012f, 0.00f, -0.025f},
                {"sideL0", -4.20f, -6.90f, -2.55f, 0.36f, 4.40f + extra * 0.85f, 1.70f, false,  0.00f, 0.00f,  0.020f},
                {"sideL1", -4.24f, -7.05f, -0.55f, 0.38f, 5.10f + extra * 0.95f, 2.15f, false, -0.04f, 0.00f,  0.025f},
                {"sideL2", -4.20f, -6.95f,  2.25f, 0.36f, 5.20f + extra,         2.90f, false,  0.04f, 0.00f,  0.018f},
                {"sideR0",  4.20f, -6.90f, -2.45f, 0.36f, 4.65f + extra * 0.85f, 1.75f, false,  0.00f, 0.00f, -0.020f},
                {"sideR1",  4.24f, -7.05f, -0.45f, 0.38f, 5.05f + extra * 0.95f, 2.15f, false, -0.04f, 0.00f, -0.025f},
                {"sideR2",  4.20f, -6.95f,  2.30f, 0.36f, 5.35f + extra,         2.85f, false,  0.04f, 0.00f, -0.018f},
                {"back0",  -2.65f, -7.00f,  4.20f, 2.70f, 5.00f + extra,         0.36f, false,  0.015f, 0.00f,  0.035f},
                {"back1",   0.00f, -7.10f,  4.26f, 2.80f, 5.65f + extra * 1.05f, 0.38f, false,  0.012f, 0.00f, -0.030f},
                {"back2",   2.65f, -7.00f,  4.20f, 2.65f, 4.85f + extra,         0.34f, false,  0.018f, 0.00f, -0.040f},
            };
        }
        return bakeSpec(mesh, root, spec);
    }

    /** LOCKED Stage-1 hair geometry from approved commit 6caee6f. Do not alter. */
    private static JinkyungWindHair createStage1Locked() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Skull is x -4..4, y -8..0, z -4..4. Front is -Z.
        root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-4.15f, -8.22f, -4.15f, 8.30f, 1.65f, 8.30f), PartPose.ZERO);
        root.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-3.25f, -8.38f, -3.30f, 5.70f, 0.22f, 6.20f),
            PartPose.offsetAndRotation(0.1f, 0f, 0f, 0f, -0.08f, 0f));
        root.addOrReplaceChild("tuftA", CubeListBuilder.create().texOffs(36, 0)
            .addBox(-0.8f, -0.55f, -0.8f, 1.6f, 0.8f, 1.6f),
            PartPose.offsetAndRotation(-1.8f, -8.15f, -1.0f, 0.12f, 0.4f, -0.25f));
        root.addOrReplaceChild("tuftB", CubeListBuilder.create().texOffs(44, 0)
            .addBox(-0.7f, -0.45f, -0.9f, 1.4f, 0.7f, 1.8f),
            PartPose.offsetAndRotation(1.5f, -8.12f, 1.2f, -0.10f, -0.3f, 0.28f));
        root.addOrReplaceChild("tuftC", CubeListBuilder.create().texOffs(52, 0)
            .addBox(-0.6f, -0.4f, -0.6f, 1.3f, 0.65f, 1.2f),
            PartPose.offsetAndRotation(0.1f, -8.18f, 2.7f, 0.20f, 0.2f, -0.15f));
        root.addOrReplaceChild("fringeBase", CubeListBuilder.create().texOffs(16, 28)
            .addBox(-4.20f, -7.85f, -4.28f, 8.40f, 7.55f, 0.31f), PartPose.ZERO);
        root.addOrReplaceChild("fringeCornerL", CubeListBuilder.create().texOffs(0, 16)
            .addBox(-4.46f, -7.90f, -4.55f, 0.50f, 7.35f, 2.05f), PartPose.ZERO);
        root.addOrReplaceChild("fringeCornerR", CubeListBuilder.create().texOffs(16, 16)
            .addBox(3.96f, -7.90f, -4.55f, 0.50f, 7.05f, 2.05f), PartPose.ZERO);

        Object[][] spec = {
            {"fringe0", -3.35f, -8.00f, -4.40f, 1.65f, 7.55f, 0.34f, true, -0.012f,  0.00f,  0.035f},
            {"fringe1", -1.90f, -8.08f, -4.52f, 1.90f, 7.25f, 0.36f, true, -0.010f,  0.00f, -0.065f},
            {"fringe2", -0.30f, -8.05f, -4.43f, 1.85f, 7.85f, 0.36f, true, -0.012f,  0.00f, -0.025f},
            {"fringe3",  1.30f, -8.10f, -4.54f, 1.80f, 7.55f, 0.34f, true, -0.010f,  0.00f, -0.080f},
            {"fringe4",  3.05f, -7.95f, -4.40f, 2.05f, 7.65f, 0.34f, true, -0.012f,  0.00f,  0.025f},
            {"sideL0", -4.20f, -6.90f, -2.65f, 0.36f, 3.65f, 1.65f, false,  0.00f,  0.00f,  0.025f},
            {"sideL1", -4.25f, -7.10f, -0.65f, 0.40f, 4.55f, 2.10f, false, -0.08f,  0.00f,  0.035f},
            {"sideL2", -4.20f, -6.95f,  2.25f, 0.36f, 4.90f, 2.90f, false,  0.05f,  0.00f,  0.020f},
            {"sideR0",  4.20f, -6.90f, -2.50f, 0.36f, 4.05f, 1.75f, false,  0.00f,  0.00f, -0.025f},
            {"sideR1",  4.25f, -7.10f, -0.45f, 0.40f, 4.25f, 2.10f, false, -0.06f,  0.00f, -0.035f},
            {"sideR2",  4.20f, -6.95f,  2.30f, 0.36f, 5.10f, 2.85f, false,  0.04f,  0.00f, -0.020f},
            {"back0", -2.65f, -7.00f,  4.20f, 2.70f, 4.75f, 0.36f, false,  0.015f, 0.00f,  0.055f},
            {"back1",  0.00f, -7.10f,  4.28f, 2.80f, 5.35f, 0.40f, false,  0.012f, 0.00f, -0.045f},
            {"back2",  2.65f, -7.00f,  4.20f, 2.65f, 4.40f, 0.34f, false,  0.018f, 0.00f, -0.060f},
        };
        return bakeSpec(mesh, root, spec);
    }

    private static JinkyungWindHair bakeSpec(MeshDefinition mesh, PartDefinition root, Object[][] spec) {
        String[] names = new String[spec.length];
        boolean[] fringe = new boolean[spec.length];
        float[] restX = new float[spec.length];
        float[] restY = new float[spec.length];
        float[] restZ = new float[spec.length];
        for (int i = 0; i < spec.length; i++) {
            names[i] = (String) spec[i][0];
            fringe[i] = (Boolean) spec[i][7];
            float px = (Float) spec[i][1], py = (Float) spec[i][2], pz = (Float) spec[i][3];
            float sx = (Float) spec[i][4], sy = (Float) spec[i][5], sz = (Float) spec[i][6];
            restX[i] = (Float) spec[i][8];
            restY[i] = (Float) spec[i][9];
            restZ[i] = (Float) spec[i][10];
            int u = (i % 4) * 16;
            int v = 16 + (i / 4) * 12;
            root.addOrReplaceChild(names[i], CubeListBuilder.create().texOffs(u, v)
                .addBox(-sx / 2f, 0f, -sz / 2f, sx, sy, sz),
                PartPose.offsetAndRotation(px, py, pz, restX[i], restY[i], restZ[i]));
        }
        ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        ModelPart[] locks = new ModelPart[names.length];
        for (int i = 0; i < names.length; i++) locks[i] = baked.getChild(names[i]);
        return new JinkyungWindHair(baked, locks, fringe, restX, restY, restZ);
    }

    public static Style styleFor(int stage) {
        if (stage <= 1) return Style.STAGE1_LOCKED;
        if (stage <= 4) return Style.EARLY_COVERED;
        if (stage <= 6) return Style.MID_PARTED;
        return Style.LATE_PARTED;
    }

    public void animate(LivingEntity actor, float age, float limbAmount, Style style) {
        float speed = Mth.clamp(limbAmount, 0f, 1f);
        Vec3 motion = actor.getDeltaMovement();
        float fall = (float) Mth.clamp(-motion.y * 1.6, 0.0, 1.0);
        if (actor.onGround()) fall *= 0.15f;
        // A subtle travelling wave; the fringe stays in front of the face.
        float wind = 0.012f + speed * 0.014f + fall * 0.016f;
        float trail = speed * 0.035f + fall * 0.045f;
        for (int i = 0; i < locks.length; i++) {
            ModelPart lock = locks[i];
            float phase = i * 0.73f;
            float sway = Mth.sin(age * 0.085f + phase) * wind;
            float flutter = Mth.cos(age * 0.13f + phase * 1.15f) * wind * 0.65f;
            if (fringe[i]) {
                lock.xRot = restX[i] - Math.abs(sway) * 0.35f - trail * 0.15f;
            } else {
                lock.xRot = restX[i] + trail + sway * 0.65f;
            }
            lock.yRot = restY[i] + Mth.sin(age * 0.05f + phase) * 0.006f;
            lock.zRot = restZ[i] + flutter;
            lock.yScale = style.length;
        }
    }

    public void render(PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        root.render(pose, consumer, light, overlay, 0xffffffff);
    }
}
