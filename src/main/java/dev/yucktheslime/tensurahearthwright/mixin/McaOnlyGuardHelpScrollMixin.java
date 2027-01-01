package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.compat.McaOnlyColonyPolicy;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.minecolonies.core.items.ItemScrollGuardHelp",remap=false)
public abstract class McaOnlyGuardHelpScrollMixin {
    // Native help scroll discards a live guard before calling spawnOrCreateCivilian.
    // Blocking only the manager would discard the loaded guard without creating its replacement.
    @Inject(method="onItemUseSuccess(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/world/item/ItemStack;",
        at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hw$noNativeGuardReplacement(ItemStack original,Level level,ServerPlayer player,CallbackInfoReturnable<ItemStack> ci){
        if(!McaOnlyColonyPolicy.active())return;
        player.displayClientMessage(Component.literal("MCA-only workforce: this scroll replaces native guards, so it has not been used."),true);
        ci.setReturnValue(original);
    }
}
