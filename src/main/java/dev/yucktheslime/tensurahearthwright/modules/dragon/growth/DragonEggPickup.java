package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

/** Moving a dragon egg: sneak and right-click with an empty hand to pick it up, then place it somewhere safer. It cools down on the way, so it loses half its progress. */
public final class DragonEggPickup {
    private static final String WARMTH = "hearthwright_egg_warmth", FULL = "hearthwright_ritual_chaos";

    private DragonEggPickup() {}

    /** Called for every click on a placed egg. */
    public static InteractionResult click(HollowDragonEggEntity egg, Player player, InteractionHand hand, UUID keeper) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (egg.level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer who) || !egg.isAlive()) return InteractionResult.PASS;
        if (!player.isShiftKeyDown()) {
            int minutes = Math.max(1, (int) Math.ceil((HollowDragonEggEntity.INCUBATION_COMPLETE_TICKS - egg.getIncubationTicks()) / 1200.0));
            say(who, "It hatches in about " + minutes + (minutes == 1 ? " minute." : " minutes.") + " Sneak and right-click to pick it up.");
            return InteractionResult.CONSUME;
        }
        if (keeper != null && !keeper.equals(player.getUUID()) && !player.hasInfiniteMaterials()) {
            say(who, "This egg belongs to someone else.");
            return InteractionResult.CONSUME;
        }
        ItemStack stack = stackOf(egg);
        if (stack.isEmpty()) return InteractionResult.PASS;
        egg.level().playSound(null, egg.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 0.6f);
        egg.discard();
        player.setItemInHand(hand, stack);
        say(who, "You pick up the egg. It cools a little on the way.");
        return InteractionResult.CONSUME;
    }

    static ItemStack stackOf(HollowDragonEggEntity egg) {
        Item item = switch (egg.getElementId()) {
            case "storm" -> ModItems.HOLLOW_STORM_DRAGON_EGG_ITEM.get();
            case "frost" -> ModItems.HOLLOW_FROST_DRAGON_EGG_ITEM.get();
            case "scorch" -> ModItems.HOLLOW_SCORCH_DRAGON_EGG_ITEM.get();
            case "elemental" -> ModItems.HOLLOW_ELEMENTAL_DRAGON_EGG_ITEM.get();
            case "chaos" -> ModItems.HOLLOW_CHAOS_DRAGON_EGG_ITEM.get();
            default -> DragonEggItem.of(egg.getElementId());
        };
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        int warmth = cooled(egg.getIncubationTicks());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(WARMTH, warmth);
            tag.putBoolean(FULL, egg.isRitualChaosEgg());
        });
        return stack;
    }

    public static int cooled(int ticks) { return Math.max(0, ticks / 2); }

    /** Gives a freshly placed egg back what the item remembers. */
    public static void restore(ItemStack stack, HollowDragonEggEntity egg) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return;
        var tag = data.copyTag();
        egg.setIncubationTicks(tag.getInt(WARMTH));
        if (tag.getBoolean(FULL)) egg.markRitualChaosEgg();
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }
}
