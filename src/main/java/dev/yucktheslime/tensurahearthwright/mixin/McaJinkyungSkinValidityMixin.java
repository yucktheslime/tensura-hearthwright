package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.resources.SkinVisualIds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve the exact built-in Jinkyung appearance marker without loosening MCA validation. */
@Mixin(value=SkinVisualIds.class,remap=false)
public abstract class McaJinkyungSkinValidityMixin {
    @Inject(method="isBodySkin(Ljava/lang/String;)Z",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void hearthwright$jinkyungSkin(String id,CallbackInfoReturnable<Boolean> cir){
        if(HerSummonModels.SKIN.equals(id))cir.setReturnValue(true);
    }
}
