package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.ServerBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="dev.otectus.mcaconversations.compat.mca.McaHandles",remap=false)
public abstract class TaggedDeliveryMixin {
    @Inject(method="sendDialogueLine(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;Z)Z",at=@At("HEAD"))
    private static void hwtoi$before(ServerPlayer p,Component text,boolean silent,CallbackInfoReturnable<Boolean> ci){if(!silent)ServerBridge.nativeBefore(p,text);}
    @Inject(method="sendDialogueLine(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;Z)Z",at=@At("RETURN"))
    private static void hwtoi$sent(ServerPlayer p,Component text,boolean silent,CallbackInfoReturnable<Boolean> ci){
        if(ci.getReturnValueZ())ServerBridge.nativeSent(p,text);
    }
}
