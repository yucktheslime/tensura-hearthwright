package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponAlignment;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Strictly client-only tooltip lore for Named Weapon Legends (Module L).
 * Registered only from HearthwrightClientInit.
 */
public final class WeaponLegendTooltipHandler {
    private WeaponLegendTooltipHandler() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null) return;

        if (comp.awakened()) {
            ChatFormatting accent = comp.alignment() == WeaponAlignment.MALICE
                ? ChatFormatting.DARK_RED
                : (comp.alignment() == WeaponAlignment.VALOR ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            event.getToolTip().add(Component.literal("★ Legend: " + comp.legendTitle()).withStyle(accent));
            event.getToolTip().add(Component.literal("  Kills: " + comp.kills()
                + (comp.bossKills() > 0 ? " (Bosses: " + comp.bossKills() + ")" : "")
                + " | " + comp.alignment().name()).withStyle(ChatFormatting.GRAY));
            if (!comp.originalOwnerName().isBlank()) {
                event.getToolTip().add(Component.literal("  Forged by: " + comp.originalOwnerName()).withStyle(ChatFormatting.DARK_GRAY));
            }
        } else if (comp.kills() > 0) {
            event.getToolTip().add(Component.literal("Battle Tally: " + comp.kills() + " kills").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
