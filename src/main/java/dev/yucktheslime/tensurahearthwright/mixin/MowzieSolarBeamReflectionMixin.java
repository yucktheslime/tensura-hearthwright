package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Exact 1.8.2 Sun's Blessing mixed spell damage. Ordinary projectiles/fire are untouched. */
@Pseudo
@Mixin(targets="com.bobmowzie.mowziesmobs.server.entity.effects.EntitySolarBeam",remap=false)
public abstract class MowzieSolarBeamReflectionMixin {
    @WrapOperation(method="tick()V",at=@At(value="INVOKE",target="Lcom/bobmowzie/mowziesmobs/server/damage/DamageUtil;dealMixedDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Lorg/apache/commons/lang3/tuple/Pair;"),require=1,remap=false)
    private Pair<Boolean,Boolean> hearthwright$reflectSolarMixed(LivingEntity target,DamageSource projectile,float projectileAmount,
              DamageSource fire,float fireAmount,Operation<Pair<Boolean,Boolean>> original){
        if(CrossReverieReflection.mowzieMixedSun(target,projectile,projectileAmount,fire,fireAmount,false,
            (caster,returned,a,source,b)->Boolean.TRUE.equals(original.call(caster,returned,a,source,b).getRight())))
            return Pair.of(false,false);
        return original.call(target,projectile,projectileAmount,fire,fireAmount);
    }
}
