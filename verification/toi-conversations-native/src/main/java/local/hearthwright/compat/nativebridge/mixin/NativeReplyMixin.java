package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.ServerBridge;
import dev.otectus.mcaconversations.conversation.OfferDispatch;
import dev.otectus.mcaconversations.McaConversationsConfig;
import dev.otectus.mcaconversations.chat.ChatModeSession;
import dev.otectus.mcaconversations.compat.mca.McaHandles;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="dev.otectus.mcaconversations.conversation.NativeGuiIntegration",remap=false)
public abstract class NativeReplyMixin {
    @Shadow private static boolean isActiveGuiPartner(ServerPlayer player,UUID id,boolean sameThread){throw new AssertionError();}
    @Shadow private static boolean sendUntaggedSideReply(ServerPlayer player,MutableComponent line){throw new AssertionError();}
    @Inject(method="redirectVillagerMessageToGui",at=@At("HEAD"),cancellable=true)
    private static void hwtoi$resolvedSideReply(ServerPlayer p,Object payload,CallbackInfoReturnable<Boolean> ci){
        if(p==null||p.getServer()==null||!p.getServer().isSameThread()||payload==null||OfferDispatch.inTurn()
            ||!McaConversationsConfig.keepDialogueGuiOpen()||ChatModeSession.activeFor(p))return;
        UUID id=McaHandles.villagerMessageUuid(payload);
        if(id==null||!isActiveGuiPartner(p,id,true))return;
        MutableComponent text=McaHandles.villagerMessageContent(payload);
        if(ServerBridge.rewriteSideReply(p,id,text,()->isActiveGuiPartner(p,id,true),line->sendUntaggedSideReply(p,line)))ci.setReturnValue(true);
    }
}
