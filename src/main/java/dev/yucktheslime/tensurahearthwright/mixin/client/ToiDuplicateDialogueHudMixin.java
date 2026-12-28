package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.text.CinematicAiUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.yucktheslime.tradeofimmersion.client.dialogue.DialogueHud",remap=false)
public abstract class ToiDuplicateDialogueHudMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true,require=0)
    private static void hw$single(GuiGraphics g,CallbackInfo ci){if(CinematicAiUi.owns(Minecraft.getInstance().screen))ci.cancel();}
}
