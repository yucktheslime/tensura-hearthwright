package dev.yucktheslime.tensurahearthwright.mixin;
import com.minecolonies.api.colony.ICivilianData;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

@Pseudo
@Mixin(targets="com.minecolonies.core.colony.managers.VisitorManager",remap=false)
public abstract class McaOnlyVisitorManagerMixin {
    @Inject(method="spawnOrCreateCivilian(Lcom/minecolonies/api/colony/ICivilianData;Lnet/minecraft/world/level/Level;Ljava/util/List;Z)Lcom/minecolonies/api/colony/ICivilianData;",
        at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$noNativeVisitor(ICivilianData data,Level world,List<BlockPos> spawnPositions,boolean force,CallbackInfoReturnable<ICivilianData> ci){
        if(McaOnlyColonyPolicy.active())ci.setReturnValue(data);
    }
}
