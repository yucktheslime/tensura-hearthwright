package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stage-1 Jinkyung stays on the shared MCA player-shaped model.
 * The baked villager mesh uses the wide 4px arms. Slim those arms toward the
 * 3px slim-arm width, narrow the torso a little, and separate the legs.
 * Scales are reset for every other actor because the model instance is shared.
 */
@Mixin(value = VillagerEntityBaseModelMCA.class, remap = false)
public abstract class McaJinkyungProportionMixin {
    @Unique private float hearthwright$headLift;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"), require = 1, remap = false)
    private void hearthwright$restoreHeadPivot(LivingEntity entity, float limbAngle, float limbDistance,
            float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
        if (hearthwright$headLift != 0f) {
            VillagerEntityBaseModelMCA<?> model = (VillagerEntityBaseModelMCA<?>) (Object) this;
            model.head.y += hearthwright$headLift;
            model.hat.copyFrom(model.head);
            hearthwright$headLift = 0f;
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 1, remap = false)
    private void hearthwright$stage1Proportions(LivingEntity entity, float limbAngle, float limbDistance,
            float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
        VillagerEntityBaseModelMCA<?> model = (VillagerEntityBaseModelMCA<?>) (Object) this;
        boolean stage1 = entity instanceof VillagerEntityMCA actor
            && HerSummonModels.isJinkyung(actor.getSkin())
            && HerSummonModels.stage(actor.getSkin()) == 1;
        float arm = stage1 ? 0.88f : 1f;
        float torso = stage1 ? 1f : 1f;
        float leg = stage1 ? 0.90f : 1f;
        scaleXZ(model.head, 1f, 1f);
        model.head.visible = true;
        scaleXZ(model.body, torso, stage1 ? 0.92f : 1f);
        scaleXZ(model.rightArm, arm, arm);
        scaleXZ(model.leftArm, arm, arm);
        scaleXZ(model.rightLeg, leg, 1f);
        scaleXZ(model.leftLeg, leg, 1f);
        if (stage1) {
            // Raise the smaller head above a short neck, keeping the top at the previous height.
            float headScale = dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer.STAGE1_HEAD_SCALE;
            model.head.xScale = headScale;
            model.head.yScale = headScale;
            model.head.zScale = headScale;
            hearthwright$headLift = dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer.STAGE1_NECK_HEIGHT;
            model.head.y -= hearthwright$headLift;
            model.hat.copyFrom(model.head);
            // Pull each leg slightly outward so a seam opens between them.
            model.rightLeg.x -= 0.18f;
            model.leftLeg.x += 0.18f;
        }
    }

    private static void scaleXZ(ModelPart part, float x, float z) {
        if (part == null) return;
        part.xScale = x;
        part.zScale = z;
        part.yScale = 1f;
    }
}
