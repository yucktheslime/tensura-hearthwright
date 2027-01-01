package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieMahouAccess;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Exact 1.36.32 Mahou Emrys focused lightning and true-Zap hit branches.
 * No classification of natural lightning or unrelated source-less status calls. */
@Pseudo
@Mixin(targets="stepsword.mahoutsukai.entity.LightningEntity",remap=false)
public abstract class MahouLightningReflectionMixin {
    @Shadow(remap=false) public LivingEntity caster;
    @Unique private boolean hearthwright$focusedWard;
    @Unique private boolean hearthwright$zapWard;

    @WrapOperation(method="tick()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,remap=false)
    private boolean hearthwright$returnFocused(LivingEntity target,DamageSource source,float amount,Operation<Boolean> original){
        hearthwright$focusedWard=CrossReverieMahouAccess.reflectFocused((Entity)(Object)this,target,caster,source,amount);
        return !hearthwright$focusedWard&&original.call(target,source,amount);
    }

    @WrapOperation(method="tick()V",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;lastHurtByPlayerTime:I",opcode=Opcodes.PUTFIELD),require=1,remap=false)
    private void hearthwright$focusedCombatMarker(LivingEntity target,int ticks,Operation<Void> original){
        if(!hearthwright$focusedWard)original.call(target,ticks);
    }

    @WrapOperation(method="tick()V",at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/item/emrys/StaffEmrys;zap(Lnet/minecraft/world/entity/LivingEntity;ZLnet/minecraft/world/entity/player/Player;)V",ordinal=0),require=1,remap=false)
    private void hearthwright$focusedChain(LivingEntity target,boolean bypass,Player payer,Operation<Void> original){
        // The warded wearer was not struck, so cannot become a new native chain origin.
        if(!hearthwright$focusedWard)original.call(target,bypass,payer);
    }

    @WrapOperation(method="tick()V",at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/util/EffectUtil;magicAttack(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/entity/LivingEntity;)V"),require=1,remap=false)
    private void hearthwright$returnZap(LivingEntity target,float amount,LivingEntity intermediary,Operation<Void> original){
        hearthwright$zapWard=CrossReverieMahouAccess.wardZap((Entity)(Object)this,target,amount);
        if(!hearthwright$zapWard)original.call(target,amount,intermediary);
    }

    @WrapOperation(method="tick()V",at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/util/EffectUtil;buff(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;ZI)V"),require=1,remap=false)
    private void hearthwright$returnZapCooldown(LivingEntity target,Holder<MobEffect> effect,boolean additive,int ticks,Operation<Void> original){
        if(!hearthwright$zapWard){original.call(target,effect,additive,ticks);return;}
        LivingEntity payer=CrossReverieMahouAccess.reflectedZapStatusTarget((Entity)(Object)this,target);
        if(payer!=null)original.call(payer,effect,additive,ticks);
    }
}
