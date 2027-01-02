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
 * Reusable wind hair for every Jinkyung stage. Layered locks are children of the native
 * MCA head, so they follow head rotation and the uniform body scale.
 * Stage 1 is close-fitting messy hair ending at the nape, with a fringe that hides the eyes.
 * Later stages reuse this layout and motion; {@link Style#length} changes lock length.
 */
public final class JinkyungWindHair {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "tensura_hearthwright", "textures/entity/her_summon/jinkyung_wind_hair.png");

    public enum Style {
        STAGE1_SHOULDER(1.0f),
        /** Reserved for later stages. Same lock layout until a stage-specific length is approved. */
        LATER(1.0f);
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
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Skull is x -4..4, y -8..0, z -4..4. Front is -Z.
        // Close-fitting hair stays less than 1px outside the skull at rest.
        root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-4.15f, -8.22f, -4.15f, 8.30f, 1.65f, 8.30f), PartPose.ZERO);
        root.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-3.25f, -8.38f, -3.30f, 5.70f, 0.22f, 6.20f),
            PartPose.offsetAndRotation(0.1f, 0f, 0f, 0f, -0.08f, 0f));

        // Thin, close locks with uneven ends at the nape and just below the ears.
        Object[][] spec = {
            {"fringe0", -3.05f, -7.95f, -4.20f, 2.05f, 4.40f, 0.34f, true, -0.015f,  0.00f,  0.06f},
            {"fringe1", -1.05f, -8.05f, -4.27f, 2.30f, 4.95f, 0.38f, true, -0.010f,  0.00f, -0.05f},
            {"fringe2",  1.05f, -8.00f, -4.23f, 2.25f, 4.65f, 0.36f, true, -0.012f,  0.00f, -0.08f},
            {"fringe3",  3.05f, -7.90f, -4.19f, 2.00f, 4.15f, 0.32f, true, -0.015f,  0.00f, -0.03f},
            {"sideL0", -4.20f, -6.90f, -1.75f, 0.36f, 5.95f, 2.25f, false,  0.00f,  0.00f,  0.012f},
            {"sideL1", -4.23f, -6.85f,  1.55f, 0.40f, 6.95f, 2.80f, false,  0.02f,  0.00f,  0.015f},
            {"sideR0",  4.20f, -6.90f, -1.55f, 0.36f, 5.65f, 2.25f, false,  0.00f,  0.00f, -0.012f},
            {"sideR1",  4.23f, -6.85f,  1.65f, 0.40f, 6.75f, 2.80f, false,  0.02f,  0.00f, -0.015f},
            {"back0", -2.65f, -7.00f,  4.20f, 2.70f, 6.65f, 0.36f, false,  0.010f, 0.00f,  0.015f},
            {"back1",  0.00f, -7.10f,  4.25f, 2.80f, 7.55f, 0.40f, false,  0.008f, 0.00f, -0.012f},
            {"back2",  2.65f, -7.00f,  4.20f, 2.65f, 6.35f, 0.34f, false,  0.012f, 0.00f, -0.018f},
        };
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
        return stage <= 1 ? Style.STAGE1_SHOULDER : Style.LATER;
    }

    public void animate(LivingEntity actor, float age, float limbAmount, Style style) {
        float speed = Mth.clamp(limbAmount, 0f, 1f);
        Vec3 motion = actor.getDeltaMovement();
        float fall = (float) Mth.clamp(-motion.y * 1.6, 0.0, 1.0);
        if (actor.onGround()) fall *= 0.15f;
        // Rest sway stays small. Running and falling trail the locks, without flipping them horizontal.
        float wind = 0.018f + speed * 0.045f + fall * 0.07f;
        float trail = speed * 0.30f + fall * 0.42f;
        for (int i = 0; i < locks.length; i++) {
            ModelPart lock = locks[i];
            float phase = i * 0.73f;
            float sway = Mth.sin(age * 0.085f + phase) * wind;
            float flutter = Mth.cos(age * 0.13f + phase * 1.15f) * wind * 0.55f;
            if (fringe[i]) {
                lock.xRot = restX[i] - trail * 0.12f + sway * 0.4f;
            } else {
                lock.xRot = restX[i] + trail * 0.40f + sway * 0.65f;
            }
            lock.yRot = restY[i] + Mth.sin(age * 0.05f + phase) * (0.008f + speed * 0.02f);
            lock.zRot = restZ[i] + flutter;
            lock.yScale = style.length;
        }
    }

    public void render(PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        root.render(pose, consumer, light, overlay, 0xffffffff);
    }
}

