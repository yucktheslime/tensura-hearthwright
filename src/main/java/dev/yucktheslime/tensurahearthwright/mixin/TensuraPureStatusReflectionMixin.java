package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tensura 2.0.1.5: Darkness, Hypnos, Confusion and Mud Hand release apply hostile vanilla-format status with an
 * exact original caster but no prior damage event or Tensura ability metadata. */
@Mixin(targets={"io.github.manasmods.tensura.ability.magic.spiritual.darkness.DarknessMagic",
                "io.github.manasmods.tensura.ability.magic.aspectual.mental.HypnosMagic",
                "io.github.manasmods.tensura.ability.magic.aspectual.illusion.ConfusionMagic",
                "io.github.manasmods.tensura.ability.magic.aspectual.earth.MudHandMagic"},remap=false)
public abstract class TensuraPureStatusReflectionMixin {
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=1,remap=false)
    private boolean hearthwright$returnNativeStatus(LivingEntity target,MobEffectInstance effect,Entity caster,Operation<Boolean> original){
        return !CrossReverieReflection.tensuraNativeStatus(target,effect,caster)&&original.call(target,effect,caster);
    }
}
