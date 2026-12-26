package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.text.TextScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Writing to somebody from afar opens the messages first; that mod's own menu is one button further. */
@Pseudo
@Mixin(targets = "com.joelj.mcasocial.client.ClientScreenOpener", remap = false)
public abstract class SocialOpenMixin {
    @Inject(method = "open", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void hearthwright$messages(@Coerce Object packet, CallbackInfo info) { if (TextScreen.instead(packet)) info.cancel(); }
}
