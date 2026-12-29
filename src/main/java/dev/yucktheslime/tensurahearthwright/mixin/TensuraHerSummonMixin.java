package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import java.util.UUID;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonMagic;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonNative;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.summon.SummonOtherworlderMagic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact native Otherworlder charge path; native mana cost, mastery and cooldown remain intact. */
@Mixin(value=SummonOtherworlderMagic.class,remap=false)
public abstract class TensuraHerSummonMixin {
    @WrapOperation(method="onHeld(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;II)Z",
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/magic/summon/SummonOtherworlderMagic;createSummon(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/phys/Vec3;Ljava/lang/String;)V"),require=1,remap=false)
    private void hearthwright$herSummon(SummonOtherworlderMagic skill,ManasSkillInstance instance,LivingEntity owner,int mode,Vec3 position,String key,Operation<Void> original){
        if(!HerSummonNative.prepare(instance,owner,mode,position,key))original.call(skill,instance,owner,mode,position,key);
    }
    @Inject(method="onHeld(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;II)Z",at=@At("RETURN"),require=1,remap=false)
    private void hearthwright$complete(ManasSkillInstance instance,LivingEntity owner,int held,int mode,CallbackInfoReturnable<Boolean> cir){HerSummonNative.afterHeld(instance,owner);}
    @WrapMethod(method="removeFailedSummon")
    private void hearthwright$cancel(ManasSkillInstance instance,LivingEntity owner,int mode,Operation<Void> original){
        boolean pending=HerSummonNative.pendingLoaded(instance,owner);original.call(instance,owner,mode);
        HerSummonNative.afterFailed(instance,owner,pending);
    }
    @WrapOperation(method="onHeld(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;II)Z",
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/magic/summon/SummonOtherworlderMagic;callForthSummon(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILjava/util/UUID;I)Z"),require=1,remap=false)
    private boolean hearthwright$recall(SummonOtherworlderMagic skill,ManasSkillInstance instance,LivingEntity owner,int mode,UUID actor,int time,Operation<Boolean> original){
        if(!(instance.getSkill() instanceof HerSummonMagic)||!HerSummonNative.isActiveRecall(owner,actor))return original.call(skill,instance,owner,mode,actor,time);
        instance.addMasteryPoint(owner);instance.setCoolDowns(skill.getSuccessCooldown(instance,owner));skill.onPostSummon(instance,owner,(net.minecraft.world.entity.AgeableMob)((net.minecraft.server.level.ServerLevel)owner.level()).getEntity(actor),mode);return true;
    }
    @WrapOperation(method={"onPressed","onHeld"},
        at=@At(value="INVOKE",target="Ldev/architectury/registry/registries/RegistrySupplier;get()Ljava/lang/Object;"),require=2,remap=false)
    private Object hearthwright$nativeCircleSkill(RegistrySupplier<?> supplier,Operation<Object> original,ManasSkillInstance instance,LivingEntity owner,int a,int b){
        return instance.getSkill() instanceof HerSummonMagic?instance.getSkill():original.call(supplier);
    }
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hearthwright$dismissPress(ManasSkillInstance instance,LivingEntity owner,int key,int mode,CallbackInfo ci){
        if(!(instance.getSkill() instanceof HerSummonMagic))return;
        if(!HerSummonNative.authorized(instance,owner)){ci.cancel();return;}
        if(HerSummonNative.wantsDismiss(owner)){HerSummonNative.dismiss(owner);ci.cancel();}
    }
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hearthwright$dismissHold(ManasSkillInstance instance,LivingEntity owner,int held,int mode,CallbackInfoReturnable<Boolean> cir){
        if(instance.getSkill() instanceof HerSummonMagic&&(!HerSummonNative.authorized(instance,owner)||HerSummonNative.wantsDismiss(owner)))cir.setReturnValue(false);
    }
}
