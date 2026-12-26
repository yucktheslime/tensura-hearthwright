package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.HealingStop;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tensura asks here before its regeneration skills give health back. */
@Pseudo
@Mixin(targets = "io.github.manasmods.tensura.ability.SkillUtils", remap = false)
public abstract class TensuraHealingMixin {
    @Inject(method = "shouldCancelHealing(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void hearthwright$dragonWound(LivingEntity entity, CallbackInfoReturnable<Boolean> info) {
        if (HealingStop.stopped(entity)) info.setReturnValue(true);
    }
}
