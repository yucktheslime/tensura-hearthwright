package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieMahouAccess;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
/** Exact 1.36.32 FallenDownBeamEntity.tick invocation. Never tags ambient onFire. */
@Pseudo
@Mixin(targets="stepsword.mahoutsukai.entity.mahoujin.FallenDownBeamEntity", remap=false)
public abstract class MahouFallenDownReflectionMixin {
    @Redirect(method="tick()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0)
    private boolean hearthwright$returnFallenDown(Entity target,DamageSource source,float amount){
        if(CrossReverieMahouAccess.reflect((Entity)(Object)this,target,source,amount,true))return false;
        return target.hurt(source,amount);
    }
}
