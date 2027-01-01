package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBreath",remap=false)
public abstract class MowzieIceBreathReflectionMixin {
    @WrapOperation(method="hitEntities()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0,remap=false)
    private boolean hearthwright$reflectBreath(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        if(CrossReverieReflection.mowzieIce((Entity)(Object)this,target,source,amount,.23f))return false;
        return original.call(target,source,amount);
    }
}
