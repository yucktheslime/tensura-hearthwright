package dev.yucktheslime.tensurahearthwright.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The optional MCA Colony Integration addon offers replacement-based conversion.
 * Hearthwright instead keeps the same living MCA actor for colony work.
 * Reject both directions at the request entry point before conversion/creation.
 */
@Pseudo
@Mixin(targets = "com.jaden.mcacolonycompat.McaColonyCompat", remap = false)
public abstract class McaColonyConversionGateMixin {
    @Inject(method = "handleConversionRequest(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void tensuraHearthwright$keepIdentity(ServerPlayer player, int entityId, CallbackInfo ci) {
        player.displayClientMessage(Component.translatable("message.tensura_hearthwright.colony.keep_identity"), true);
        ci.cancel();
    }
}
