package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Ice and Fire CE 2.2.3 spawns its statue before the lethal player hurt call.
 * Gate the gaze before statue creation, not merely its damage event. */
@Pseudo
@Mixin(targets="com.iafenvoy.iceandfire.entity.GorgonEntity",remap=false)
public abstract class IafGorgonGazeImmunityMixin {
    @WrapOperation(method="aiStep()V",at=@At(value="INVOKE",target="Lcom/iafenvoy/iceandfire/entity/GorgonEntity;isBlindfolded(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1,remap=false)
    private boolean hearthwright$wardStoneGaze(LivingEntity target,Operation<Boolean> original){
        return original.call(target)||CrossReverieReflection.gorgonImmune(target);
    }
}
