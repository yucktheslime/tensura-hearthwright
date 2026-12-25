package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosDragonEggRitualHandler;
import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosRitualRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * v0.6.1 client-only tooltip: shows how many bosses a minecraft:dragon_egg has absorbed.
 * Registered only from HearthwrightClientInit, so dedicated servers never load this class.
 */
public final class ChaosEggTooltipHandler {
    private ChaosEggTooltipHandler() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        int bosses = ChaosDragonEggRitualHandler.bossesOf(stack);
        if (bosses <= 0) return;
        event.getToolTip().add(Component.literal(ChaosRitualRules.tooltipLine(bosses)).withStyle(ChatFormatting.DARK_PURPLE));
        event.getToolTip().add(Component.literal(ChaosRitualRules.isReady(bosses)
                ? "Place it down to wake the Chaos Dragon Egg."
                : "Slay strong bosses near it. It can be carried, stored in a chest or placed.")
            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
