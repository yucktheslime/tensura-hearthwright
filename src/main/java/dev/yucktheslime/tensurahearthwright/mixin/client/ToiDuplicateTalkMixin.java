package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.text.CinematicAiUi;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets="dev.yucktheslime.tradeofimmersion.client.dialogue.McaScreens",remap=false)
public abstract class ToiDuplicateTalkMixin {
    @Inject(method="villager",at=@At("HEAD"),cancellable=true,require=0)
    private static void hw$single(Screen s,CallbackInfoReturnable<Entity> ci){if(CinematicAiUi.owns(s))ci.setReturnValue(null);}
}
