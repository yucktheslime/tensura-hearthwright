package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.Worthy;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Dragon Sword asks here why somebody may not draw it. Nothing stands against those whom Reinhard himself found worthy. */
@Pseudo
@Mixin(targets = "dev.tensurablade.DragonEligibility", remap = false)
public abstract class DragonSwordWorthMixin {
    @Inject(method = "rejection(Lnet/minecraft/world/entity/player/Player;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void hearthwright$worthy(Player player, CallbackInfoReturnable<String> info) {
        if (Worthy.is(player)) info.setReturnValue(null);
    }
}
