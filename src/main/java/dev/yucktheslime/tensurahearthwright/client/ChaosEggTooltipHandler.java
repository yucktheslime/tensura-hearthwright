package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosDragonEggRitualHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client-only hint on the Ender Dragon Egg. Registered only from HearthwrightClientInit, so dedicated servers never load this class. */
public final class ChaosEggTooltipHandler {
    private ChaosEggTooltipHandler() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!ChaosDragonEggRitualHandler.isDragonEgg(event.getItemStack())) return;
        event.getToolTip().add(Component.literal("Once three bosses have fallen in this world,").withStyle(ChatFormatting.DARK_PURPLE));
        event.getToolTip().add(Component.literal("place it down to wake the Chaos Dragon Egg.").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
