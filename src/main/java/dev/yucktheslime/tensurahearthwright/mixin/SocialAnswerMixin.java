package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** MCA Social Expansion answers a message sent from afar. */
@Pseudo
@Mixin(targets = "com.joelj.mcasocial.social.ContactInteractionService", remap = false)
public abstract class SocialAnswerMixin {
    @Inject(method = "perform", at = @At("HEAD"), remap = false, require = 0)
    private static void hearthwright$begin(ServerPlayer player, UUID contact, String action, int device, CallbackInfoReturnable<Boolean> info) { Texts.begin(player, contact, action, device); }

    @Inject(method = "perform", at = @At("RETURN"), remap = false, require = 0)
    private static void hearthwright$end(ServerPlayer player, UUID contact, String action, int device, CallbackInfoReturnable<Boolean> info) { Texts.end(Boolean.TRUE.equals(info.getReturnValue())); }
}
