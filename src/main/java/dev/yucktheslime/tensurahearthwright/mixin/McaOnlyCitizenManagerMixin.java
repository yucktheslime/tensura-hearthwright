package dev.yucktheslime.tensurahearthwright.mixin;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.ICivilianData;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

@Pseudo
@Mixin(targets="com.minecolonies.core.colony.managers.CitizenManager",remap=false)
public abstract class McaOnlyCitizenManagerMixin {
    // Exact 1.1.1448: getSettings() begins the initial citizen branch, after legacy refresh.
    // Cancel before createAndRegisterCivilianData, tutorial injection, or spawn announcements.
    @Inject(method="onColonyTick(Lcom/minecolonies/api/colony/IColony;)V",
        at=@At(value="INVOKE",target="Lcom/minecolonies/api/colony/IColony;getSettings()Lcom/minecolonies/api/colony/buildings/modules/ICommonSettingsModule;",ordinal=0),
        cancellable=true,require=1,remap=false)
    private void hw$noInitial(IColony colony,CallbackInfo ci){if(McaOnlyColonyPolicy.active())ci.cancel();}

    // Must precede native existing.discard() on a matching UUID. Return input exactly as
    // native no-arrival branches already do; never create/register a replacement body.
    @Inject(method="spawnOrCreateCivilian(Lcom/minecolonies/api/colony/ICivilianData;Lnet/minecraft/world/level/Level;Ljava/util/List;Z)Lcom/minecolonies/api/colony/ICivilianData;",
        at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$noNativeBody(ICivilianData data,Level world,List<BlockPos> spawnPositions,boolean force,CallbackInfoReturnable<ICivilianData> ci){
        if(McaOnlyColonyPolicy.active())ci.setReturnValue(data);
    }
}
