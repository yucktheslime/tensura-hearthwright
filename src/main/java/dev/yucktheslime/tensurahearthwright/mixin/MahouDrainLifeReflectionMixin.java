package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieMahouAccess;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact Mahou 1.36.32 eligible Drain Life boundary. False skips native generic punish/reward task. */
@Pseudo
@Mixin(targets="stepsword.mahoutsukai.tile.boundary.DrainLifeBoundaryMahoujinTileEntity",remap=false)
public abstract class MahouDrainLifeReflectionMixin {
    @WrapOperation(method="drainLife(Lnet/minecraft/world/entity/LivingEntity;)Z",at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/util/EffectUtil;magicAttack(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/entity/LivingEntity;)V"),require=1,remap=false)
    private void hearthwright$returnEligibleDrain(LivingEntity target,float amount,LivingEntity caster,Operation<Void> original,@Share("wardDrain") LocalBooleanRef ward){
        ward.set(CrossReverieMahouAccess.wardDrainLife(target,amount,caster));
        if(!ward.get())original.call(target,amount,caster);
    }
    @Inject(method="drainLife(Lnet/minecraft/world/entity/LivingEntity;)Z",at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/util/EffectUtil;magicAttack(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/entity/LivingEntity;)V",shift=At.Shift.AFTER),cancellable=true,require=1,remap=false)
    private void hearthwright$skipWardedAftermath(LivingEntity target,CallbackInfoReturnable<Boolean> cir,@Share("wardDrain") LocalBooleanRef ward){
        if(ward.get())cir.setReturnValue(false);
    }
}
