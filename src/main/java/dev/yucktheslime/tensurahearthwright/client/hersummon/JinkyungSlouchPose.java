package dev.yucktheslime.tensurahearthwright.client.hersummon;

import net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

/**
 * Per-stage posture progression layered after native walking and authored combat poses.
 * Stage 1 keeps its locked 1.0 slouch; later stages gradually straighten to a confident upright stance at stage 9.
 */
public final class JinkyungSlouchPose {
    private JinkyungSlouchPose() {}

    public static float stageWeight(int stage) {
        return switch (stage) {
            case 1 -> 1.00f;
            case 2 -> 0.90f;
            case 3 -> 0.78f;
            case 4 -> 0.62f;
            case 5 -> 0.45f;
            case 6 -> 0.30f;
            case 7 -> 0.18f;
            case 8 -> 0.08f;
            default -> 0.00f;
        };
    }

    public static final class Saved {
        private final ModelPart[] parts;
        private final PartPose[] poses = new PartPose[4];

        Saved(VillagerEntityBaseModelMCA<?> m) {
            parts = new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm};
            for (int i = 0; i < parts.length; i++) poses[i] = parts[i].storePose();
        }

        public void restore(VillagerEntityBaseModelMCA<?> m) {
            for (int i = 0; i < parts.length; i++) parts[i].loadPose(poses[i]);
            m.hat.copyFrom(m.head);
        }
    }

    public static Saved apply(VillagerEntityBaseModelMCA<?> m, VillagerEntityMCA actor, int stage, float limbAmount) {
        Saved saved = new Saved(m);
        float weight = stageWeight(stage);
        var earth = HerSummonVfxClient.current(actor.getId());
        var learned = HerSummonVfxClient.currentLearned(actor.getId());

        // Let authored combat, item use, swimming and flight keep their own poses.
        if (actor.isUsingItem() || actor.swinging || m.attackTime > 0f || actor.isAggressive()
                || actor.isPassenger() || actor.isVisuallySwimming() || actor.getFallFlyingTicks() > 4) {
            weight = 0f;
        }
        if (earth != null || learned != null) weight = 0f;
        if (weight <= 0f) {
            m.hat.copyFrom(m.head);
            return saved;
        }

        float moving = Mth.clamp(limbAmount, 0f, 1f);
        weight *= 1f - 0.15f * moving;
        float lean = 13f * Mth.DEG_TO_RAD * weight;
        float c = Mth.cos(lean), s = Mth.sin(lean);

        // Lean the torso forward around the hips so the waist stays attached to the legs.
        float hipLocal = 12f * m.body.yScale;
        float hipY = m.body.y + hipLocal * Mth.cos(m.body.xRot);
        float hipZ = m.body.z + hipLocal * Mth.sin(m.body.xRot);
        for (ModelPart p : saved.parts) {
            float y = p.y - hipY, z = p.z - hipZ;
            p.y = hipY + c * y - s * z;
            p.z = hipZ + s * y + c * z;
        }
        m.body.xRot += lean;

        // Head sits directly on the shoulders, pushed forward and tilted down.
        float bodyAngle = m.body.xRot;
        float down = 0.45f * weight;
        float forward = 0.65f * weight;
        m.head.y += down * Mth.cos(bodyAngle) + forward * Mth.sin(bodyAngle);
        m.head.z += down * Mth.sin(bodyAngle) - forward * Mth.cos(bodyAngle);
        m.head.xRot += 18f * Mth.DEG_TO_RAD * weight;

        // Rounded shoulders, with arms hanging down and retaining a loose walking swing.
        m.rightArm.z -= 0.85f * weight;
        m.leftArm.z -= 0.85f * weight;
        m.rightArm.x += 0.20f * weight;
        m.leftArm.x -= 0.20f * weight;
        m.rightArm.y -= 0.15f * weight;
        m.leftArm.y -= 0.15f * weight;
        m.rightArm.xRot = Mth.lerp(weight, m.rightArm.xRot, m.rightArm.xRot * (0.35f + 0.50f * moving) - 0.06f);
        m.leftArm.xRot = Mth.lerp(weight, m.leftArm.xRot, m.leftArm.xRot * (0.35f + 0.50f * moving) - 0.06f);
        m.rightArm.yRot += 0.12f * weight;
        m.leftArm.yRot -= 0.12f * weight;
        m.rightArm.zRot = Mth.lerp(weight, m.rightArm.zRot, 0.015f + m.rightArm.zRot * 0.15f);
        m.leftArm.zRot = Mth.lerp(weight, m.leftArm.zRot, -0.015f + m.leftArm.zRot * 0.15f);

        m.hat.copyFrom(m.head);
        return saved;
    }
}
