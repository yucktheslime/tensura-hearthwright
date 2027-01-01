package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Native Earth Jail: keep the original accepted-hit gate and evaluate both of its
 * native Earth resistance checks on the real reflected recipient, not the wearer. */
@Mixin(targets="io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic",remap=false)
public abstract class TensuraEarthJailReflectionMixin {
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,remap=false)
    private boolean hearthwright$nativeAcceptedEarthJail(LivingEntity target,DamageSource source,float amount,Operation<Boolean> original,
               ManasSkillInstance instance,LivingEntity caster,int heldTicks,int keyNumber,int mode,@Share("earthRecipient") LocalRef<LivingEntity> recipient){
        recipient.set(null);
        Boolean accepted=CrossReverieReflection.tensuraEarthJailHit(target,source,amount,caster);
        if(accepted==null)return original.call(target,source,amount);
        if(accepted)recipient.set(caster);
        return accepted;
    }
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/SkillUtils;isSkillToggled(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z"),require=2,remap=false)
    private boolean hearthwright$nativeEarthRecipientResistance(LivingEntity target,ManasSkill skill,Operation<Boolean> original,@Share("earthRecipient") LocalRef<LivingEntity> recipient){
        return original.call(recipient.get()==null?target:recipient.get(),skill);
    }
}
