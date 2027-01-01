package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCastPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.conczin.mca.client.model.CommonVillagerModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional MCA Reborn extended player hook matching the existing Shadow casting descriptor.
 * SuperPatchMixinPlugin already gates all net.conczin.mca targets when MCA is absent.
 * Re-sync clothing after arm rotation; no scaling or model replacement. */
@Pseudo
@Mixin(targets="net.conczin.mca.client.model.PlayerEntityExtendedModel",remap=false,priority=900)
public abstract class McaDiabloCastPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("HEAD"),require=0,remap=false)
    private void hw$restoreDiabloPose(LivingEntity entity,float limb,float distance,float age,float yaw,float pitch,CallbackInfo ci){
        Object self=this;
        if(self instanceof HumanoidModel<?> model && CrossReverieCastPose.restoreModel(model)
            && self instanceof CommonVillagerModel<?> common)common.syncWearParts();
    }

    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),require=0,remap=false)
    private void hw$diabloCastPose(LivingEntity entity,float limb,float distance,float age,float yaw,float pitch,CallbackInfo ci){
        Object self=this;
        if(self instanceof HumanoidModel<?> model && CrossReverieCastPose.applyModel(model,entity)
            && self instanceof CommonVillagerModel<?> common)common.syncWearParts();
    }
}

