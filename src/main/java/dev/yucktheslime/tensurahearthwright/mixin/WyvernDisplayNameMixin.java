package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Changes presented names, never the native custom name or entity registry. */
@Mixin(Entity.class)
public abstract class WyvernDisplayNameMixin {
    @Inject(method="getName",at=@At("RETURN"),cancellable=true,require=0)
    private void hearthwright$displayName(CallbackInfoReturnable<Component> cir){
        if((Object)this instanceof LivingEntity e&&IafWyvernAscension.isIafWyvern(e))
            cir.setReturnValue(IafWyvernAscension.displayName(e,cir.getReturnValue()));
    }
}
