package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.ClientBridge;
import local.hearthwright.compat.nativebridge.NativeAudio;
import net.minecraft.world.entity.Entity;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="net.conczin.mca.client.gui.InteractScreen",remap=false)
public abstract class NativeScreenMixin {
    @Shadow @Final private VillagerLike<?> villager;
    @Redirect(method="setLastPhrase",at=@At(value="INVOKE",target="Lnet/conczin/mca/entity/VillagerLike;sendChatMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"))
    private Component hwtoi$scope(VillagerLike<?> v,Component text,Entity player){return NativeAudio.scope(text,v.asEntity().getUUID(),()->v.sendChatMessage(text,player));}
    @Inject(method="setLastPhrase",at=@At("RETURN"))
    private void hwtoi$sideDisplayed(Component text,boolean silent,CallbackInfo ci){ClientBridge.sideDisplayed(villager.asEntity().getUUID(),text);}
}
