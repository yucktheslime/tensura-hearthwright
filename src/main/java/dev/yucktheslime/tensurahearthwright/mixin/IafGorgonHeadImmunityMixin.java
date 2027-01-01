package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the native raycast target. A rejected player hurt also suppresses statue creation;
 * the native item consumption policy and any other target remain untouched. */
@Pseudo
@Mixin(targets="com.iafenvoy.iceandfire.item.GorgonHeadItem",remap=false)
public abstract class IafGorgonHeadImmunityMixin {
    @WrapOperation(method="releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,remap=false)
    private boolean hearthwright$wardStoneHead(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        return !CrossReverieReflection.gorgonImmune(target)&&original.call(target,source,amount);
    }
}
