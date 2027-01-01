package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.MudHandMagic;
import io.github.manasmods.tensura.entity.magic.field.MudHands;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the native zero-damage Mud Hands field carrying the actual Mud Hand skill.
 * Preserve Tensura's own UUID/ability/mode attachment on the returned binding. */
@Mixin(targets="io.github.manasmods.tensura.entity.TensuraProjectile",remap=false)
public abstract class TensuraMudHandsFieldReflectionMixin {
    @WrapOperation(method="applyMobEffects(Lnet/minecraft/world/entity/LivingEntity;)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"),require=1,remap=false)
    private boolean hearthwright$returnNativeMudBinding(LivingEntity target,MobEffectInstance effect,Entity origin,ManasSkill skill,int mode,Operation<Boolean> original){
        if((Object)this instanceof MudHands&&skill instanceof MudHandMagic
            &&CrossReverieReflection.tensuraNativeStatus(target,effect,origin,
                (caster,holder)->original.call(caster,new MobEffectInstance(effect),holder,skill,mode)))return false;
        return original.call(target,effect,origin,skill,mode);
    }
}
