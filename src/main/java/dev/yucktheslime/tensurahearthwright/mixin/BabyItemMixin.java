package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.procreation.ProcreationHookHandler;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.BabyItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BabyItem.class, remap = false)
public abstract class BabyItemMixin {
    @Inject(
        method = "birthChild(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)Lnet/conczin/mca/entity/VillagerEntityMCA;",
        at = @At("RETURN"),
        require = 0
    )
    private void tensuraHearthwright$onBirthChild(
        ItemStack stack,
        ServerLevel world,
        ServerPlayer player,
        CallbackInfoReturnable<VillagerEntityMCA> cir
    ) {
        ProcreationHookHandler.onChildBorn(stack, world, player, cir.getReturnValue());
    }
}
