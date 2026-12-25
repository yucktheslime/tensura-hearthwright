package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.*;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.resources.data.dialogue.Question;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.*;

@Mixin(value=Question.class,remap=false)
public abstract class McaRoleplayQuestionMixin {
    @Shadow public abstract String getName();
    @Inject(method="getValidAnswers",at=@At("RETURN"),cancellable=true,require=0)
    private void tensuraHearthwright$eventMenu(ServerPlayer p,VillagerEntityMCA npc,CallbackInfoReturnable<List<String>> ci){
        if(SuperPatchMixinPlugin.roleplayHooksVerified() && !McaAddonRoleplayBridge.conversationsInstalled() && "main".equals(getName()) && !npc.isHostile() && RoleplayDialogueService.canOpen(p,npc)){
            List<String> result=new ArrayList<>(ci.getReturnValue());
            if(!result.contains(RoleplayDialogueService.MENU))result.add(0,RoleplayDialogueService.MENU);
            ci.setReturnValue(result);
        }
    }
    @Inject(method="getTranslationKey(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",at=@At("HEAD"),cancellable=true,require=0)
    private static void tensuraHearthwright$choiceLabel(String question,String answer,CallbackInfoReturnable<String> ci){
        if(question.startsWith(DialogueSession.PREFIX))ci.setReturnValue(DialogueSession.displayLabel(question,answer));
        else if("main".equals(question)&&RoleplayDialogueService.MENU.equals(answer))ci.setReturnValue("hearthwright.roleplay.events");
    }
}
