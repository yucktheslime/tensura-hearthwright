package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.NativeAudio;
import dev.otectus.mcaconversations.conversation.UtteranceTag;
import net.minecraft.network.chat.Component;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="dev.otectus.mcaconversations.client.ClientPresentation",remap=false)
public abstract class BubbleMixin {
    @Inject(method="spokenLine",at=@At("HEAD"),cancellable=true)
    private static void hwtoi$delay(UtteranceTag.Id id,Component text,CallbackInfoReturnable<Boolean> ci){if(NativeAudio.delay(id))ci.setReturnValue(true);}
    @Inject(method="spokenExternalOrTaggedLine",at=@At("HEAD"),cancellable=true)
    private static void hwtoi$delayExternal(UUID speaker,Component text,CallbackInfoReturnable<Boolean> ci){
        if(text!=null&&UtteranceTag.read(text).filter(id->speaker!=null&&speaker.equals(id.speaker())).map(NativeAudio::delay).orElse(false))ci.setReturnValue(true);
    }
}
