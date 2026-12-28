package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA Social Expansion lets somebody write to a player first. */
@Pseudo
@Mixin(targets = "com.joelj.mcasocial.social.SpontaneousMessageService", remap = false)
public abstract class SocialFirstMessageMixin {
    @Inject(method = "tick", at = @At("HEAD"), remap = false, require = 0)
    private static void hearthwright$begin(ServerPlayer player, CallbackInfo info) { Texts.begin(player, null, "", 0); }

    @Inject(method = "tick", at = @At("RETURN"), remap = false, require = 0)
    private static void hearthwright$end(ServerPlayer player, CallbackInfo info) { Texts.end(); }
}
