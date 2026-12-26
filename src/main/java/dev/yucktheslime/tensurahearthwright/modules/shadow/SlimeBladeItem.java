package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;

/** A sword made of its owner. It can't be dropped, stored or handed over: away from the owner's body it is only slime again. */
public final class SlimeBladeItem extends SwordItem {
    public SlimeBladeItem(Properties properties) { super(Tiers.NETHERITE, properties); }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && !(holder instanceof ServerPlayer p && ShadowArms.ownedBy(stack, p) && ShadowSlime.of(p).armed())) stack.setCount(0);
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) { return false; }

    /** The blade flows forward and cuts everything in a line. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer p && !ShadowArms.longCut(p, stack)) return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) { return false; }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
}
