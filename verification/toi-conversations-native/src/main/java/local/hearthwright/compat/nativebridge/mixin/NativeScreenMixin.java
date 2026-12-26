package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.ClientBridge;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="net.conczin.mca.client.gui.InteractScreen",remap=false)
public abstract class NativeScreenMixin {
    @Shadow @Final private VillagerLike<?> villager;
    @Inject(method="setLastPhrase",at=@At("RETURN"))
    private void hwtoi$sideDisplayed(Component text,boolean silent,CallbackInfo ci){ClientBridge.sideDisplayed(villager.asEntity().getUUID(),text);}
}
