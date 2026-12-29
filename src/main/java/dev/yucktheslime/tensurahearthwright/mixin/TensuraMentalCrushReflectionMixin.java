package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Exact pinned Mental Crush native resolution. Redirect ONLY the selected ring wearer,
 * so native max-SHP/weakness/resistance/nullification calculations use real recipient. */
@Mixin(targets="io.github.manasmods.tensura.ability.magic.aspectual.mental.MentalCrushMagic",remap=false)
public abstract class TensuraMentalCrushReflectionMixin {
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"),require=1,remap=false)
    private LivingEntity hearthwright$mentalRecipient(LivingEntity caster,double range,boolean a,boolean b,Operation<LivingEntity> original,@Share("mentalHolder") LocalRef<ServerPlayer> ward){
        LivingEntity target=original.call(caster,range,a,b);
        if(target instanceof ServerPlayer holder&&CrossReverieReflection.mentalCrushWard(holder,caster)){
            ward.set(holder);return CrossReverieReflection.mentalCrushRecipient(holder,caster);
        }
        return target;
    }
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FF)Z"),require=1,remap=false)
    private boolean hearthwright$returnMentalSpiritual(LivingEntity target,Entity attacker,DamageSource source,float amount,float resistance,Operation<Boolean> original,@Share("mentalHolder") LocalRef<ServerPlayer> ward){
        if(ward.get()==null)return original.call(target,attacker,source,amount,resistance);
        return attacker instanceof LivingEntity caster&&CrossReverieReflection.mentalCrushSpiritual(ward.get(),caster,attacker,source,amount,resistance);
    }
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=2,remap=false)
    private boolean hearthwright$returnMentalStatus(LivingEntity target,MobEffectInstance effect,Entity attacker,Operation<Boolean> original,@Share("mentalHolder") LocalRef<ServerPlayer> ward){
        if(ward.get()==null)return original.call(target,effect,attacker);
        if(attacker instanceof LivingEntity caster)CrossReverieReflection.mentalCrushStatus(ward.get(),caster,effect,(recipient,holder)->original.call(recipient,new MobEffectInstance(effect),holder));
        return false;
    }
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"),require=1,remap=false)
    private boolean hearthwright$returnMentalInsanity(LivingEntity target,MobEffectInstance effect,Entity attacker,ManasSkill skill,int mode,Operation<Boolean> original,@Share("mentalHolder") LocalRef<ServerPlayer> ward){
        if(ward.get()==null)return original.call(target,effect,attacker,skill,mode);
        if(attacker instanceof LivingEntity caster)CrossReverieReflection.mentalCrushStatus(ward.get(),caster,effect,(recipient,holder)->original.call(recipient,new MobEffectInstance(effect),holder,skill,mode));
        return false;
    }
}
