package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonScale;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Collision, eye height and the nametag anchor all come from these dimensions. */
@Mixin(value=VillagerEntityMCA.class, remap=false)
public abstract class McaJinkyungDimensionsMixin {
    @Inject(method="getDefaultDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;", at=@At("RETURN"), cancellable=true, require=1)
    private void hearthwright$jinkyungHeight(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        VillagerEntityMCA self = (VillagerEntityMCA)(Object)this;
        cir.setReturnValue(HerSummonScale.apply(self, cir.getReturnValue()));
    }
}
