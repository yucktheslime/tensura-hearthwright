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
 * Stage 1 is messy shoulder-length hair with a fringe that hides the eyes.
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
        root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-4.2f, -8.45f, -4.25f, 8.4f, 2.2f, 8.6f), PartPose.ZERO);
        root.addOrReplaceChild("tuftA", CubeListBuilder.create().texOffs(36, 0)
            .addBox(-1.0f, -1.3f, -0.7f, 1.7f, 1.5f, 1.6f),
            PartPose.offsetAndRotation(-1.7f, -8.15f, -0.8f, 0.15f, 0.5f, -0.45f));
        root.addOrReplaceChild("tuftB", CubeListBuilder.create().texOffs(44, 0)
            .addBox(-0.7f, -1.1f, -0.6f, 1.5f, 1.3f, 1.4f),
            PartPose.offsetAndRotation(1.6f, -8.05f, 0.6f, 0.25f, -0.4f, 0.5f));
        root.addOrReplaceChild("tuftC", CubeListBuilder.create().texOffs(52, 0)
            .addBox(-0.55f, -0.9f, -0.5f, 1.2f, 1.1f, 1.3f),
            PartPose.offsetAndRotation(0.3f, -8.2f, 2.0f, -0.35f, 0.3f, 0.2f));

        // Shoulder-length messy locks. Uneven lengths, widths and rest angles so the silhouette is shaggy.
        Object[][] spec = {
            {"fringe0", -3.0f, -7.7f, -4.55f, 2.6f, 4.3f, 0.85f, true, -0.10f,  0.12f,  0.18f},
            {"fringe1", -1.5f, -8.0f, -4.70f, 2.8f, 4.8f, 0.90f, true, -0.06f, -0.05f, -0.08f},
            {"fringe2",  0.2f, -8.05f, -4.75f, 2.9f, 5.0f, 0.95f, true, -0.05f,  0.04f,  0.10f},
            {"fringe3",  1.8f, -7.85f, -4.65f, 2.7f, 4.6f, 0.90f, true, -0.08f, -0.10f, -0.16f},
            {"fringe4",  3.15f, -7.5f, -4.50f, 2.3f, 4.0f, 0.80f, true, -0.12f,  0.16f,  0.22f},
            {"sideL0", -4.55f, -6.8f, -2.4f, 1.35f, 9.6f, 2.4f, false, -0.04f,  0.08f,  0.10f},
            {"sideL1", -4.85f, -6.2f,  0.4f, 1.45f, 9.2f, 2.6f, false,  0.02f, -0.06f,  0.16f},
            {"sideL2", -4.50f, -5.6f,  2.5f, 1.30f, 8.6f, 2.2f, false,  0.08f,  0.10f,  0.12f},
            {"sideR0",  4.55f, -6.7f, -2.2f, 1.35f, 9.8f, 2.5f, false, -0.03f, -0.08f, -0.12f},
            {"sideR1",  4.85f, -6.1f,  0.6f, 1.45f, 9.0f, 2.5f, false,  0.03f,  0.05f, -0.18f},
            {"sideR2",  4.45f, -5.5f,  2.6f, 1.25f, 8.4f, 2.1f, false,  0.07f, -0.12f, -0.10f},
            {"back0", -2.7f, -6.4f,  4.55f, 2.5f, 9.4f, 1.25f, false,  0.06f,  0.06f,  0.08f},
            {"back1",  0.0f, -6.8f,  4.80f, 2.7f, 10.0f, 1.35f, false,  0.04f, -0.03f, -0.04f},
            {"back2",  2.6f, -6.3f,  4.50f, 2.4f, 9.0f, 1.20f, false,  0.08f, -0.07f, -0.10f},
            {"back3", -0.3f, -5.2f,  5.20f, 3.4f, 8.2f, 1.00f, false,  0.10f,  0.04f,  0.05f},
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
                lock.xRot = restX[i] + trail + sway * 0.65f;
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

