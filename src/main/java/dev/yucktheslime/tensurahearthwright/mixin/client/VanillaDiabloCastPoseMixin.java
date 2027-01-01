package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCastPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pinned vanilla 1.21.1 humanoid setupAnim descriptor, as used by Hearthwright's existing pose hook.
 * Restrict to player models and let the MCA extended model's tail apply its own pose only once. */
@Mixin(value=HumanoidModel.class,priority=900)
public abstract class VanillaDiabloCastPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("HEAD"),require=0)
    private void hw$restoreDiabloPose(LivingEntity entity,float limb,float distance,float age,float yaw,float pitch,CallbackInfo ci){
        Object self=this;
        if(self instanceof PlayerModel<?> playerModel && !self.getClass().getName().startsWith("net.conczin.mca."))
            CrossReverieCastPose.restoreModel(playerModel);
    }

    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),require=0)
    private void hw$diabloCastPose(LivingEntity entity,float limb,float distance,float age,float yaw,float pitch,CallbackInfo ci){
        Object self=this;
        if(self instanceof PlayerModel<?> playerModel && !self.getClass().getName().startsWith("net.conczin.mca."))
            CrossReverieCastPose.applyModel(playerModel,entity);
    }
}

