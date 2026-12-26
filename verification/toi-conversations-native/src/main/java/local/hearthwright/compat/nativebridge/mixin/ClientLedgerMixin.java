package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.ClientBridge;
import dev.otectus.mcaconversations.conversation.UtteranceTag;
import dev.otectus.mcaconversations.client.dialogue.ClientUtteranceLedger;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="dev.otectus.mcaconversations.client.dialogue.ClientUtteranceLedger",remap=false)
public abstract class ClientLedgerMixin {
    @Inject(method="record",at=@At("RETURN"))
    private void hwtoi$displayed(UtteranceTag.Id id,Component text,ClientUtteranceLedger.Surface surface,long tick,CallbackInfoReturnable<ClientUtteranceLedger.Entry> ci){
        if(ci.getReturnValue()!=null)ClientBridge.displayed(id,surface);
    }
}
