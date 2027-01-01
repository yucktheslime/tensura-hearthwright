package dev.yucktheslime.tensurahearthwright.mixin;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.minecolonies.core.entity.ai.workers.service.EntityAIWorkUndertaker",remap=false)
public abstract class McaOnlyUndertakerResurrectionMixin {
    // Native resurrection creates a new citizen record, reports success, awards a stat and
    // clears the grave even when body spawning was blocked. Leave the grave and supplies intact.
    @Inject(method="tryResurrect()Lcom/minecolonies/api/entity/ai/statemachine/states/IAIState;",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$preserveLegacyGrave(CallbackInfoReturnable<IAIState> ci){
        if(McaOnlyColonyPolicy.active())ci.setReturnValue(AIWorkerState.IDLE);
    }
}
