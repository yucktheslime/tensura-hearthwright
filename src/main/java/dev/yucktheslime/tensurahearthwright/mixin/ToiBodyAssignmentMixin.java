package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.body.ToiModelOwnership;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TOI 0.6.2's bundled body-shapes module: do not automatically assign every MCA adult. */
@Pseudo
@Mixin(targets="dev.yucktheslime.mcabodyshapes.body.BodyShapeAssignment",remap=false)
public abstract class ToiBodyAssignmentMixin {
    @Inject(method="isAdultNpcVillager(Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void hw$selectedBody(Entity entity,CallbackInfoReturnable<Boolean> cir) {
        if (!ToiModelOwnership.permitsToi(entity)) cir.setReturnValue(false);
    }
}
