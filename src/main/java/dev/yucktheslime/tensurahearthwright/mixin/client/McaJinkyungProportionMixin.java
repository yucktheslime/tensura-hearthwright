package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * All Jinkyung stages (1-9) share the approved MCA body proportions from stage 1:
 * 0.85 head seated directly on the shoulders, slim ~3px arms, narrower torso depth, and separated legs.
 * Scales are reset for every other actor because the model instance is shared.
 */
@Mixin(value = VillagerEntityBaseModelMCA.class, remap = false)
public abstract class McaJinkyungProportionMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 1, remap = false)
    private void hearthwright$stage1Proportions(LivingEntity entity, float limbAngle, float limbDistance,
            float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
        VillagerEntityBaseModelMCA<?> model = (VillagerEntityBaseModelMCA<?>) (Object) this;
        boolean jinkyung = entity instanceof VillagerEntityMCA actor
            && HerSummonModels.isJinkyung(actor.getSkin());
        float arm = jinkyung ? 0.88f : 1f;
        float torso = 1f;
        float leg = jinkyung ? 0.90f : 1f;
        scaleXZ(model.head, 1f, 1f);
        model.head.visible = true;
        scaleXZ(model.body, torso, jinkyung ? 0.92f : 1f);
        scaleXZ(model.rightArm, arm, arm);
        scaleXZ(model.leftArm, arm, arm);
        scaleXZ(model.rightLeg, leg, 1f);
        scaleXZ(model.leftLeg, leg, 1f);
        if (jinkyung) {
            // Keep the 0.85 head seated directly on the shoulders as in vanilla Minecraft.
            float headScale = dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer.STAGE1_HEAD_SCALE;
            model.head.xScale = headScale;
            model.head.yScale = headScale;
            model.head.zScale = headScale;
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
