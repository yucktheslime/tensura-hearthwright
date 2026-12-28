package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieMahouAccess;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
/** Exact 1.36.32 LightningEntity.tick invocation. Never tags natural lightning. */
@Pseudo
@Mixin(targets="stepsword.mahoutsukai.entity.LightningEntity", remap=false)
public abstract class MahouLightningReflectionMixin {
    @Redirect(method="tick()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0)
    private boolean hearthwright$returnLightning(LivingEntity target,DamageSource source,float amount){
        if(CrossReverieMahouAccess.reflect((Entity)(Object)this,target,source,amount,false))return false;
        return target.hurt(source,amount);
    }
}
