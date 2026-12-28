package dev.yucktheslime.tensurahearthwright.mixin;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IVisitorData;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.minecolonies.core.colony.interactionhandling.RecruitmentInteraction",remap=false)
public abstract class McaOnlyRecruitmentMixin {
    // No charge, visitor deletion, citizen record or body conversion for legacy visitors.
    @Inject(method="onServerResponseTriggered(ILnet/minecraft/world/entity/player/Player;Lcom/minecolonies/api/colony/ICitizenData;)V",
        at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$noNativeRecruitment(int responseId,Player player,ICitizenData data,CallbackInfo ci){
        if(McaOnlyColonyPolicy.active()&&data instanceof IVisitorData){
            player.displayClientMessage(Component.literal("This colony employs existing MCA villagers. Native colonist recruitment is disabled."),true);
            ci.cancel();
        }
    }
}
