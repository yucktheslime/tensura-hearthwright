package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.*;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.resources.Dialogues;
import net.conczin.mca.resources.data.dialogue.Question;
import net.conczin.mca.network.Network;
import net.conczin.mca.network.s2c.InteractionDialogueQuestionResponse;
import net.conczin.mca.network.s2c.InteractionDialogueResponse;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Dialogues.class,remap=false)
public abstract class McaRoleplayDialogueMixin {
    @Shadow public abstract Question getQuestion(String key);
    @Inject(method="selectAnswer",at=@At("HEAD"),cancellable=true,require=0)
    private void tensuraHearthwright$handleEvent(VillagerEntityMCA npc,ServerPlayer player,String question,String answer,CallbackInfo ci){
        boolean start="main".equals(question)&&RoleplayDialogueService.MENU.equals(answer);
        boolean event=question.startsWith(DialogueSession.PREFIX);
        if(!start&&!event){RoleplayDialogueService.clear(player);return;}
        ci.cancel(); // Reserved protocol never falls through to arbitrary native MCA actions.
        if(npc.isHostile()||!RoleplayDialogueService.eligible(player,npc)){RoleplayDialogueService.clear(player);return;}
        if(start && McaAddonRoleplayBridge.questsInstalled()){
            if(RoleplayDialogueService.canOpen(player,npc))McaAddonRoleplayBridge.openNativeCommission(player,npc,RoleplaySavedData.get(player.serverLevel()).binding(npc.getUUID()));
            return;
        }
        var view=start?RoleplayDialogueService.open(player,npc):RoleplayDialogueService.choose(player,npc,question,answer);
        if(view==null)return;
        if("main".equals(view.question())){
            Question main=getQuestion("main");
            if(main!=null){
                Network.sendToPlayer(new InteractionDialogueQuestionResponse(Component.literal("What else would you like to discuss?"),true),player);
                Network.sendToPlayer(new InteractionDialogueResponse(main,player,npc),player);
            }
            return;
        }
        Network.sendToPlayer(new InteractionDialogueQuestionResponse(Component.literal(view.line()),true),player);
        Network.sendToPlayer(new InteractionDialogueResponse(view.question(),view.answers()),player);
    }
}
