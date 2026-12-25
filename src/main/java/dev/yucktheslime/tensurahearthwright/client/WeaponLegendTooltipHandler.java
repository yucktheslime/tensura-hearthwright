package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Strictly client-only tooltip lore for Named Weapon Legends (Module L).
 * Registered only from HearthwrightClientInit.
 */
public final class WeaponLegendTooltipHandler {
    private WeaponLegendTooltipHandler() {}

    private static final String KEY = "tooltip.tensura_hearthwright.";

    /**
     * Order, top to bottom: the legend and its story, magicules, traits, record. The lines go right under the name, so the enchantments and the
     * Apotheosis affixes stay together below them, unchanged.
     */
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        WeaponLegendComponent legend = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        WeaponTraitsComponent traits = stack.get(ModDataComponents.WEAPON_TRAITS.get());
        if (legend == null && (traits == null || traits.isEmpty())) return;
        List<Component> out = new ArrayList<>();
        ChatFormatting accent = legend == null ? ChatFormatting.AQUA : switch (legend.alignment()) {
            case MALICE -> ChatFormatting.DARK_RED;
            case VALOR -> ChatFormatting.GOLD;
            case NEUTRAL -> ChatFormatting.AQUA;
        };
        if (legend != null && legend.awakened()) {
            out.add(Component.literal("\u2605 ").append(legend.legendTitle()).withStyle(accent, ChatFormatting.BOLD));
            if(traits!=null&&LegacyWeaponRules.majorCount(traits.traits())>0){
                int count=LegacyWeaponRules.majorCount(traits.traits());
                out.add(Component.translatable(KEY+"legend.tier",LegacyWeaponRules.tier(traits.traits()),count).withStyle(accent));
                try{
                    if(WeaponTraitConfig.TIERED_POWERS.get()&&count<3){
                        if(traits.traits().size()>=WeaponTraitsComponent.MAX_TRAITS)
                            out.add(Component.translatable(KEY+"legend.full_slots").withStyle(ChatFormatting.DARK_GRAY));
                        else out.add(Component.translatable(KEY+"legend.next_tier",
                            count==1?WeaponTraitConfig.MYTHIC_KILLS.get():Math.max(WeaponTraitConfig.MYTHIC_KILLS.get(),WeaponTraitConfig.GOD_KILLS.get()),
                            count==1?WeaponTraitConfig.MYTHIC_BOSSES.get():Math.max(WeaponTraitConfig.MYTHIC_BOSSES.get(),WeaponTraitConfig.GOD_BOSSES.get())).withStyle(ChatFormatting.GRAY));
                    }
                }catch(RuntimeException ignored){ /* server configuration not synced yet */ }
            }
            out.add(Component.translatable(KEY + "legend.story." + legend.alignment().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        } else if (legend != null && legend.kills() > 0) {
            int need = Math.max(1, SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get());
            out.add(Component.translatable(KEY + "legend.waking", bar(legend.kills() / (double) need, accent), Math.min(legend.kills(), need), need).withStyle(ChatFormatting.GRAY));
        }
        if (traits != null && !traits.isEmpty()) {
            if (traits.capacity() > 0) {
                out.add(Component.translatable(KEY + "magicules", bar(traits.magicules() / traits.capacity(), ChatFormatting.LIGHT_PURPLE),
                    String.format(Locale.ROOT, "%,.0f", traits.magicules()), String.format(Locale.ROOT, "%,.0f", traits.capacity())).withStyle(ChatFormatting.GRAY));
            }
            boolean more = Screen.hasShiftDown();
            for (Map.Entry<String, Integer> t : new TreeMap<>(traits.traits()).entrySet()) {
                String key = "weapon_trait.tensura_hearthwright." + t.getKey();
                out.add(Component.literal("\u25C6 ").append(Component.translatable(key)).append(" ").append(Component.translatable("enchantment.level." + t.getValue())).withStyle(ChatFormatting.LIGHT_PURPLE));
                if (more) out.add(Component.literal("   ").append(Component.translatable(key + ".desc")).withStyle(ChatFormatting.DARK_GRAY));
            }
            if (!more && !traits.traits().isEmpty()) out.add(Component.translatable(KEY + "hold_shift").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        if (legend != null && legend.awakened()) {
            out.add(Component.translatable(KEY + (legend.bossKills() > 0 ? "legend.record_bosses" : "legend.record"), legend.kills(), legend.bossKills()).withStyle(ChatFormatting.DARK_GRAY));
            if (!legend.originalOwnerName().isBlank()) out.add(Component.translatable(KEY + "legend.first_owner", legend.originalOwnerName()).withStyle(ChatFormatting.DARK_GRAY));
        }
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), out);
    }

    private static Component bar(double filled, ChatFormatting color) {
        int on = (int) Math.round(Math.max(0, Math.min(1, filled)) * 10);
        return Component.literal("|".repeat(on)).withStyle(color).append(Component.literal("|".repeat(10 - on)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
