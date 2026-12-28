package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.text.CinematicAiUi;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets="dev.otectus.mcaconversations.client.dialogue.cinematic.CinematicDialogueGui",remap=false)
public abstract class CinematicToiMixin {
    @Inject(method="render",at=@At("HEAD"),require=0)
    private void hw$before(GuiGraphics g,int x,int y,float delta,@Coerce Object input,CallbackInfo ci){CinematicAiUi.before(input);}
    @Inject(method="render",at=@At("TAIL"),require=0)
    private void hw$after(GuiGraphics g,int x,int y,float delta,@Coerce Object input,CallbackInfo ci){CinematicAiUi.render(g,x,y,delta);}
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$click(double x,double y,int b,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.click(x,y,b))ci.setReturnValue(true);}
    @Inject(method="mouseReleased",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$release(double x,double y,int b,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.intercept())ci.setReturnValue(true);}
    @Inject(method="mouseDragged",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$drag(double x,double y,int b,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.intercept())ci.setReturnValue(true);}
    @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$scroll(double x,double y,double d,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.scroll(d))ci.setReturnValue(true);}
    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$key(int k,int scan,int mods,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.key(k,scan,mods))ci.setReturnValue(true);}
    @Inject(method="charTyped",at=@At("HEAD"),cancellable=true,require=0)
    private void hw$typed(char c,int mods,CallbackInfoReturnable<Boolean> ci){if(CinematicAiUi.typed(c,mods))ci.setReturnValue(true);}
    @Inject(method="reset",at=@At("HEAD"),require=0)
    private void hw$reset(CallbackInfo ci){CinematicAiUi.reset();}
}
