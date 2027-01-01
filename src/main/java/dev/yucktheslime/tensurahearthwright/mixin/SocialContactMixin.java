package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Tells who it was that wrote first. */
@Pseudo
@Mixin(targets = "com.joelj.mcasocial.social.SocialContact", remap = false)
public abstract class SocialContactMixin {
    @Shadow(remap = false)
    public abstract UUID getUuid();

    @Inject(method = "recordSpontaneousMessage", at = @At("HEAD"), remap = false, require = 0)
    private void hearthwright$from(long day, int variant, CallbackInfo info) { Texts.from(getUuid()); }
}
