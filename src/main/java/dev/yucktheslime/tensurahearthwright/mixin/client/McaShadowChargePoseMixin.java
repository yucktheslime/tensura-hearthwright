package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.shadow.ShadowChargePose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.conczin.mca.client.model.CommonVillagerModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native MCA extended player override; exact setupAnim hook also used by installed TOI.
 * Existing optional MCA mixin plugin gates this target if MCA is absent. */
@Pseudo
@Mixin(targets="net.conczin.mca.client.model.PlayerEntityExtendedModel",remap=false)
public abstract class McaShadowChargePoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),require=0,remap=false)
    private void hw$shadowFlourish(LivingEntity entity,float limb,float distance,float age,float yaw,float pitch,CallbackInfo ci){
        Object self=this;
        if(self instanceof HumanoidModel<?> model&&ShadowChargePose.applyModel(model,entity)&&self instanceof CommonVillagerModel<?> common)
            common.syncWearParts();
    }
}
