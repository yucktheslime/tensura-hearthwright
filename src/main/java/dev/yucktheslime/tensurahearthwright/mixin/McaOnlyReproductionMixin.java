package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.minecolonies.core.colony.managers.ReproductionManager",remap=false)
public abstract class McaOnlyReproductionMixin {
    // Native MCA family/birth handling stays independent.
    @Inject(method="trySpawnChild()V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$useMcaFamilies(CallbackInfo ci){if(McaOnlyColonyPolicy.active())ci.cancel();}
}
