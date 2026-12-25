package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An Ice and Fire dragon in human form has no head, wing or tail hitboxes: they can't be clicked, hit or pushed against. */
@Pseudo
@Mixin(targets = "com.iafenvoy.iceandfire.entity.MultipartPartEntity", remap = false)
public abstract class IafPersonPartMixin {
    @Inject(method = "isPickable()Z", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void hearthwright$notPickable(CallbackInfoReturnable<Boolean> cir) {
        if (IafPerson.is(((PartEntity<?>) (Object) this).getParent())) cir.setReturnValue(false);
    }

    @Inject(method = "collideWithNearbyEntities()V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void hearthwright$noPush(CallbackInfo ci) {
        if (IafPerson.is(((PartEntity<?>) (Object) this).getParent())) ci.cancel();
    }
}
