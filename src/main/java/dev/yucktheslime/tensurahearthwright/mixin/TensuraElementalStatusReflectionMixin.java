package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Exact native Solar Flare and Earth Jail source-less status calls. The original
 * onRelease caster is authoritative; preserve even unusual native duration/amplifier. */
@Mixin(targets={"io.github.manasmods.tensura.ability.magic.spiritual.light.SolarFlareMagic",
                "io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic"},remap=false)
public abstract class TensuraElementalStatusReflectionMixin {
    @WrapOperation(method="onRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;III)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=3,remap=false)
    private boolean hearthwright$returnNativeElementalStatus(LivingEntity target,MobEffectInstance effect,Operation<Boolean> original,
               ManasSkillInstance instance,LivingEntity caster,int heldTicks,int keyNumber,int mode){
        return !CrossReverieReflection.tensuraNativeStatus(target,effect,caster)&&original.call(target,effect);
    }
}
