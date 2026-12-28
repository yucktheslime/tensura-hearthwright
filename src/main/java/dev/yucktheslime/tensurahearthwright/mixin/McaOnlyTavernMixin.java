package dev.yucktheslime.tensurahearthwright.mixin;
import com.minecolonies.api.colony.IVisitorData;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.minecolonies.core.colony.buildings.modules.TavernBuildingModule",remap=false)
public abstract class McaOnlyTavernMixin {
    // The exact native method is nullable and spawnVisitorInternal handles null.
    @Inject(method="spawnVisitor()Lcom/minecolonies/api/colony/IVisitorData;",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$noVisitor(CallbackInfoReturnable<IVisitorData> ci){if(McaOnlyColonyPolicy.active())ci.setReturnValue(null);}
}
