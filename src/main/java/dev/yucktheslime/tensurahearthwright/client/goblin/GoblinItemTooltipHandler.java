package dev.yucktheslime.tensurahearthwright.client.goblin;

import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietyRegistry;
import dev.yucktheslime.tensurahearthwright.modules.goblin.MissingPersonData;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Strictly client-only tooltip handler for v0.6.2 Goblin Society items.
 */
public final class GoblinItemTooltipHandler {
    private GoblinItemTooltipHandler() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        if (stack.is(GoblinSocietyRegistry.MISSING_PERSON_POSTER_ITEM.get())) {
            MissingPersonData d = stack.get(ModDataComponents.MISSING_PERSON.get());
            if (d != null && d.isValid()) {
                event.getToolTip().add(Component.literal("Name: " + d.name()).withStyle(ChatFormatting.GOLD));
                event.getToolTip().add(Component.literal("Gender: " + d.gender()).withStyle(ChatFormatting.GRAY));
                event.getToolTip().add(Component.literal("Profession: " + d.profession()).withStyle(ChatFormatting.GRAY));
                event.getToolTip().add(Component.literal("Original Race: " + d.originalRace()).withStyle(ChatFormatting.AQUA));
                event.getToolTip().add(Component.literal("Status: " + (d.rescued() ? "Rescued" : "Missing — Use Rescue Order"))
                    .withStyle(d.rescued() ? ChatFormatting.GREEN : ChatFormatting.RED));
            } else {
                event.getToolTip().add(Component.literal("Blank Missing Person Poster").withStyle(ChatFormatting.DARK_GRAY));
            }
        } else if (stack.is(GoblinSocietyRegistry.GOBLIN_KINGS_SCEPTER.get())) {
            event.getToolTip().add(Component.literal("Right-click one of your allied Goblins to crown them as Goblin King.")
                .withStyle(ChatFormatting.GOLD));
        } else if (stack.is(GoblinSocietyRegistry.RESCUE_ORDER.get())) {
            event.getToolTip().add(Component.literal("Use on a Missing Person Poster to recover an abducted villager.")
                .withStyle(ChatFormatting.GREEN));
        } else if (stack.is(GoblinSocietyRegistry.GOBLIN_BABY.get())) {
            event.getToolTip().add(Component.literal("Right-click ground to raise a loyal player-allied Goblin.")
                .withStyle(ChatFormatting.GREEN));
        } else if (stack.is(GoblinSocietyRegistry.ROYAL_GOBLIN_BLOOD.get())) {
            event.getToolTip().add(Component.literal("Dropped by a Goblin King. Crafts the Goblin King's Scepter.")
                .withStyle(ChatFormatting.DARK_RED));
        }
    }
}
