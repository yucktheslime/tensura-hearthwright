package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.shadow.tensura.NativeBodyPredation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Both exact 2.0.1.5 native lethal devour implementations. No ordinary death listener. */
@Pseudo @Mixin(targets={"io.github.manasmods.tensura.entity.magic.beam.PredatorMistProjectile",
    "io.github.manasmods.tensura.entity.magic.beam.GluttonyMistProjectile"},remap=false)
public abstract class PredationBodyAcquisitionMixin {
    @Inject(method="devourTarget(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V",at=@At("TAIL"),remap=false)
    private void hearthwright$learnConsumedBody(LivingEntity victim,LivingEntity owner,CallbackInfo ci){
        NativeBodyPredation.afterNativeDevour((Entity)(Object)this,victim,owner);
    }
}
