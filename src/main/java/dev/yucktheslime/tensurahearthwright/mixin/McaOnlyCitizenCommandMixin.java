package dev.yucktheslime.tensurahearthwright.mixin;
import com.mojang.brigadier.context.CommandContext;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets={"com.minecolonies.core.commands.citizencommands.CommandCitizenSpawnNew",
                "com.minecolonies.core.commands.citizencommands.CommandCitizenReload"},remap=false)
public abstract class McaOnlyCitizenCommandMixin {
    // Both exact entrypoints report success after native body creation. spawnNew additionally
    // dereferences the null return and posts a citizen-added event. Reject before either action.
    @Inject(method="onExecute(Lcom/mojang/brigadier/context/CommandContext;)I",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$rejectNativeBody(CommandContext<CommandSourceStack> context,CallbackInfoReturnable<Integer> ci){
        if(!McaOnlyColonyPolicy.active())return;
        context.getSource().sendFailure(Component.literal("MCA-only workforce: native citizen spawning and respawning are disabled. Existing villagers are not replaced."));
        ci.setReturnValue(0);
    }
}
