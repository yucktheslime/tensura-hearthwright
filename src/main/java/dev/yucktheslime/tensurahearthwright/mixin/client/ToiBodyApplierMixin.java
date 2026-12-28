package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.body.ToiModelOwnership;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Block TOI's soft-body geometry and height overrides at its own central predicate.
 * Do not cancel apply(): its native reset/clear branch prevents stale meshes on shared models. */
@Pseudo
@Mixin(targets="dev.yucktheslime.mcabodyshapes.client.BodyShapeApplier",remap=false)
public abstract class ToiBodyApplierMixin {
    @Inject(method="shouldShape(Lnet/minecraft/world/entity/LivingEntity;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void hw$selectedBody(LivingEntity entity,CallbackInfoReturnable<Boolean> cir) {
        if (!ToiModelOwnership.permitsToi(entity) ||
            (ToiModelOwnership.managed(entity) &&
                (dev.yucktheslime.tensurahearthwright.client.UndeadVisuals.usesNativeAnatomy(entity)
                 || dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.nativeSkin(entity))))
            cir.setReturnValue(false);
    }
}
