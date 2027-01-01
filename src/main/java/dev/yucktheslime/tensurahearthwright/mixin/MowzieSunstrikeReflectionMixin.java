package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Exact 1.8.2 strike: the second onFire source has no entity, but this native call has the caster. */
@Pseudo
@Mixin(targets="com.bobmowzie.mowziesmobs.server.entity.effects.EntitySunstrike",remap=false)
public abstract class MowzieSunstrikeReflectionMixin {
    @Shadow(remap=false) private LivingEntity caster;
    @WrapOperation(method="damageEntityLivingBaseNearby(D)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=0),require=1,remap=false)
    private boolean hearthwright$reflectStrikeProjectile(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        if(CrossReverieReflection.mowzieSunstrike(target,caster,source,amount,false))return false;
        return original.call(target,source,amount);
    }
    @WrapOperation(method="damageEntityLivingBaseNearby(D)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=1),require=1,remap=false)
    private boolean hearthwright$reflectStrikeFire(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        if(CrossReverieReflection.mowzieSunstrike(target,caster,source,amount,true))return false;
        return original.call(target,source,amount);
    }
}
