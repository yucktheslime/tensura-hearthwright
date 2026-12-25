package dev.yucktheslime.tensurahearthwright.client.reputation;

import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionData;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-only visual adapter for v0.5.0 Reputation Reactions.
 * Applies sampled canonical 6-bone keyframes to vanilla/MCA/MineColonies HumanoidModels
 * after setupAnim(), preserving entity identity, collision, scale, and attachments.
 */
public final class ReputationReactionClientAdapter {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    private record ActiveReaction(
        ReputationReactionType type,
        int subjectEntityId,
        int holdTicks,
        long startClientTick,
        int totalTicks
    ) {}

    private static final Map<Integer, ActiveReaction> ACTIVE = new ConcurrentHashMap<>();

    private ReputationReactionClientAdapter() {}

    public static void acceptReaction(ReputationReactionData data) {
        if (data == null) return;
        Optional<ReputationReactionType> typeOpt = ReputationReactionType.byId(data.reactionId());
        if (typeOpt.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        long nowTick = mc.level != null ? mc.level.getGameTime() : data.startGameTime();
        ReputationReactionType type = typeOpt.get();
        int hold = type.isSequencedHold()
            ? (data.holdTicks() > 0 ? data.holdTicks() : type.defaultHoldTicks())
            : 0;
        int total = type.totalDurationTicks(hold);

        ACTIVE.put(data.entityId(), new ActiveReaction(type, data.subjectEntityId(), hold, nowTick, total));
    }

    public static boolean hasActiveReaction(int entityId) {
        return ACTIVE.containsKey(entityId);
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    /**
     * Called from HumanoidModelReputationMixin at @At("TAIL") of HumanoidModel#setupAnim.
     * Remaps Bedrock/GeckoLib Y-up, front-(-Z) rotations & pixel offsets into Minecraft HumanoidModel space.
     */
    public static void applyToHumanoidModel(LivingEntity entity, HumanoidModel<?> model, float ageInTicks) {
        if (entity == null || model == null) return;
        ActiveReaction active = ACTIVE.get(entity.getId());
        if (active == null) return;

        // Full-body priority: yield cleanly to hurt, active falling/jumping, or rapid locomotion
        // (Avoid raw !entity.onGround() because client-side NoAI/newly-synced entities report onGround=false)
        if (!entity.isAlive() || entity.hurtTime > 0
            || Math.abs(entity.getDeltaMovement().y) > 0.30
            || entity.getDeltaMovement().horizontalDistanceSqr() > 0.06) {
            resetModelOffsets(model);
            ACTIVE.remove(entity.getId());
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        long nowTick = mc.level != null ? mc.level.getGameTime() : active.startClientTick();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        float elapsedTicks = (nowTick - active.startClientTick()) + partial;

        if (elapsedTicks < 0f) elapsedTicks = 0f;
        if (elapsedTicks >= active.totalTicks()) {
            resetModelOffsets(model);
            ACTIVE.remove(entity.getId());
            return;
        }

        // Smooth blend-in (3 ticks) & blend-out (4 ticks) per REPUTATION_REACTIONS_ADAPTER.json
        float blendIn = Mth.clamp(elapsedTicks / ReputationReactionType.IDLE_TO_REACTION_TICKS, 0f, 1f);
        float remaining = active.totalTicks() - elapsedTicks;
        float blendOut = Mth.clamp(remaining / ReputationReactionType.REACTION_TO_IDLE_TICKS, 0f, 1f);
        float weight = Math.min(blendIn, blendOut);

        ReputationAnimationLibrary.ClipData clip;
        float clipTimeSec;

        if (active.type().isSequencedHold()) {
            int enterT = active.type().enterClip().ticks();
            int loopEndT = enterT + active.holdTicks();
            if (elapsedTicks < enterT) {
                clip = ReputationAnimationLibrary.getClip(active.type().enterClip());
                clipTimeSec = elapsedTicks / 20.0f;
            } else if (elapsedTicks < loopEndT) {
                clip = ReputationAnimationLibrary.getClip(active.type().loopClip());
                clipTimeSec = (elapsedTicks - enterT) / 20.0f;
            } else {
                clip = ReputationAnimationLibrary.getClip(active.type().exitClip());
                clipTimeSec = (elapsedTicks - loopEndT) / 20.0f;
            }
        } else {
            clip = ReputationAnimationLibrary.getClip(active.type().enterClip());
            clipTimeSec = elapsedTicks / 20.0f;
        }

        if (clip == null) return;

        ReputationAnimationLibrary.BonePose body = clip.sampleBone("body", clipTimeSec);
        ReputationAnimationLibrary.BonePose head = clip.sampleBone("head", clipTimeSec);
        ReputationAnimationLibrary.BonePose rArm = clip.sampleBone("right_arm", clipTimeSec);
        ReputationAnimationLibrary.BonePose lArm = clip.sampleBone("left_arm", clipTimeSec);
        ReputationAnimationLibrary.BonePose rLeg = clip.sampleBone("right_leg", clipTimeSec);
        ReputationAnimationLibrary.BonePose lLeg = clip.sampleBone("left_leg", clipTimeSec);

        // Remap Bedrock/GeckoLib (Y-up, head/arms parented to body) -> Vanilla HumanoidModel (Y-down, flat parts)
        float bodyX = -body.rotationDeg().x() * DEG_TO_RAD;
        float bodyY = body.rotationDeg().y() * DEG_TO_RAD;
        float bodyZ = body.rotationDeg().z() * DEG_TO_RAD;

        float headX = -(body.rotationDeg().x() + head.rotationDeg().x()) * DEG_TO_RAD;
        float headY = (body.rotationDeg().y() + head.rotationDeg().y()) * DEG_TO_RAD;
        float headZ = (body.rotationDeg().z() + head.rotationDeg().z()) * DEG_TO_RAD;

        float rArmX = -(body.rotationDeg().x() + rArm.rotationDeg().x()) * DEG_TO_RAD;
        float rArmY = (body.rotationDeg().y() + rArm.rotationDeg().y()) * DEG_TO_RAD;
        float rArmZ = (body.rotationDeg().z() + rArm.rotationDeg().z()) * DEG_TO_RAD;

        float lArmX = -(body.rotationDeg().x() + lArm.rotationDeg().x()) * DEG_TO_RAD;
        float lArmY = (body.rotationDeg().y() + lArm.rotationDeg().y()) * DEG_TO_RAD;
        float lArmZ = (body.rotationDeg().z() + lArm.rotationDeg().z()) * DEG_TO_RAD;

        float rLegX = -rLeg.rotationDeg().x() * DEG_TO_RAD;
        float rLegY = rLeg.rotationDeg().y() * DEG_TO_RAD;
        float rLegZ = rLeg.rotationDeg().z() * DEG_TO_RAD;

        float lLegX = -lLeg.rotationDeg().x() * DEG_TO_RAD;
        float lLegY = lLeg.rotationDeg().y() * DEG_TO_RAD;
        float lLegZ = lLeg.rotationDeg().z() * DEG_TO_RAD;

        float bodyDropY = -body.positionPx().y() * weight;
        float bodyShiftZ = body.positionPx().z() * 0.35f * weight;
        float rLegDropY = -rLeg.positionPx().y() * weight;
        float lLegDropY = -lLeg.positionPx().y() * weight;

        model.body.xRot = Mth.lerp(weight, model.body.xRot, bodyX);
        model.body.yRot = Mth.lerp(weight, model.body.yRot, bodyY);
        model.body.zRot = Mth.lerp(weight, model.body.zRot, bodyZ);
        model.body.y = model.body.getInitialPose().y + bodyDropY;
        model.body.z = model.body.getInitialPose().z + bodyShiftZ;

        model.head.xRot = Mth.lerp(weight, model.head.xRot, headX);
        model.head.yRot = Mth.lerp(weight, model.head.yRot, headY);
        model.head.zRot = Mth.lerp(weight, model.head.zRot, headZ);
        model.head.y = model.head.getInitialPose().y + bodyDropY;
        model.head.z = model.head.getInitialPose().z + bodyShiftZ;
        model.hat.copyFrom(model.head);

        model.rightArm.xRot = Mth.lerp(weight, model.rightArm.xRot, rArmX);
        model.rightArm.yRot = Mth.lerp(weight, model.rightArm.yRot, rArmY);
        model.rightArm.zRot = Mth.lerp(weight, model.rightArm.zRot, rArmZ);
        model.rightArm.y = model.rightArm.getInitialPose().y + bodyDropY;
        model.rightArm.z = model.rightArm.getInitialPose().z + bodyShiftZ;

        model.leftArm.xRot = Mth.lerp(weight, model.leftArm.xRot, lArmX);
        model.leftArm.yRot = Mth.lerp(weight, model.leftArm.yRot, lArmY);
        model.leftArm.zRot = Mth.lerp(weight, model.leftArm.zRot, lArmZ);
        model.leftArm.y = model.leftArm.getInitialPose().y + bodyDropY;
        model.leftArm.z = model.leftArm.getInitialPose().z + bodyShiftZ;

        model.rightLeg.xRot = Mth.lerp(weight, model.rightLeg.xRot, rLegX);
        model.rightLeg.yRot = Mth.lerp(weight, model.rightLeg.yRot, rLegY);
        model.rightLeg.zRot = Mth.lerp(weight, model.rightLeg.zRot, rLegZ);
        model.rightLeg.y = model.rightLeg.getInitialPose().y + rLegDropY;
        model.rightLeg.z = model.rightLeg.getInitialPose().z;

        model.leftLeg.xRot = Mth.lerp(weight, model.leftLeg.xRot, lLegX);
        model.leftLeg.yRot = Mth.lerp(weight, model.leftLeg.yRot, lLegY);
        model.leftLeg.zRot = Mth.lerp(weight, model.leftLeg.zRot, lLegZ);
        model.leftLeg.y = model.leftLeg.getInitialPose().y + lLegDropY;
        model.leftLeg.z = model.leftLeg.getInitialPose().z;

        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(model.body);
            pm.rightSleeve.copyFrom(model.rightArm);
            pm.leftSleeve.copyFrom(model.leftArm);
            pm.rightPants.copyFrom(model.rightLeg);
            pm.leftPants.copyFrom(model.leftLeg);
        }
    }

    private static void resetModelOffsets(HumanoidModel<?> model) {
        model.body.y = model.body.getInitialPose().y;
        model.body.z = model.body.getInitialPose().z;
        model.head.y = model.head.getInitialPose().y;
        model.head.z = model.head.getInitialPose().z;
        model.hat.copyFrom(model.head);
        model.rightArm.y = model.rightArm.getInitialPose().y;
        model.rightArm.z = model.rightArm.getInitialPose().z;
        model.leftArm.y = model.leftArm.getInitialPose().y;
        model.leftArm.z = model.leftArm.getInitialPose().z;
        model.rightLeg.y = model.rightLeg.getInitialPose().y;
        model.rightLeg.z = model.rightLeg.getInitialPose().z;
        model.leftLeg.y = model.leftLeg.getInitialPose().y;
        model.leftLeg.z = model.leftLeg.getInitialPose().z;
        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(model.body);
            pm.rightSleeve.copyFrom(model.rightArm);
            pm.leftSleeve.copyFrom(model.leftArm);
            pm.rightPants.copyFrom(model.rightLeg);
            pm.leftPants.copyFrom(model.leftLeg);
        }
    }
}
