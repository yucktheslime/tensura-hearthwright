package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides Tensura's top status panel and analysis readout only while the Gravity Abyss letterbox is up. */
@Pseudo
@Mixin(targets = "io.github.manasmods.tensura.handler.client.OverlayHandler", remap = false)
public abstract class TensuraCinematicHudMixin {
    @Inject(method = {"renderHud(Lnet/minecraft/client/gui/GuiGraphics;)V", "pre_renderStatus()V", "pre_renderStatusBars()V", "pre_renderAnalysis()V", "pre_renderEffects()V"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void hearthwright$clearLetterbox(CallbackInfo ci) {
        if (CrossReverieCinematics.abyssLetterbox()) ci.cancel();
    }
}
