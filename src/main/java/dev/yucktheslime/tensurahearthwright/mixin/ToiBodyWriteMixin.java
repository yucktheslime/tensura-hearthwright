package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.body.ToiModelOwnership;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep TOI's periodic native-gene write out of non-TOI modes; saved shape data is not deleted. */
@Pseudo
@Mixin(targets="dev.yucktheslime.mcabodyshapes.body.BodyShapeWrites",remap=false)
public abstract class ToiBodyWriteMixin {
    @Inject(method={
        "syncBust(Lnet/minecraft/world/entity/Entity;Ldev/yucktheslime/mcabodyshapes/body/BodyShape;)V",
        "writeBustGene(Lnet/minecraft/world/entity/Entity;Ldev/yucktheslime/mcabodyshapes/body/BodyShape;)V"
    },at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void hw$selectedBody(Entity entity,@Coerce Object shape,CallbackInfo ci) {
        if (!ToiModelOwnership.permitsToi(entity)) ci.cancel();
    }
}
