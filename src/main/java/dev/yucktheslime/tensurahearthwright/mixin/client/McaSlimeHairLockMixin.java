package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.SlimePlayerHair;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Subsequent native editor dyes cannot recolor the committed slime's in-world hair. */
@Pseudo @Mixin(targets="net.conczin.mca.client.render.layer.HairLayer",remap=false)
public abstract class McaSlimeHairLockMixin {
    @Inject(method="getColor(Lnet/minecraft/world/entity/LivingEntity;F)I",at=@At("HEAD"),cancellable=true,remap=false)
    private void hearthwright$lockedSlimeHair(LivingEntity actor,float partial,CallbackInfoReturnable<Integer> cir){
        Integer tint=SlimePlayerHair.nativeTint(actor);
        if(tint!=null)cir.setReturnValue(tint);
    }
}
