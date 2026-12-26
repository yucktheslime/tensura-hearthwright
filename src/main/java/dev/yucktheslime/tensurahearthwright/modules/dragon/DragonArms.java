package dev.yucktheslime.tensurahearthwright.modules.dragon;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What a True Dragon draws when it fights as a person. Only shown, never carried: nothing to drop, steal or copy. Tensura's weapons when it is there. */
public final class DragonArms {
    private static final Map<String, ItemStack> KNOWN = new HashMap<>();

    private DragonArms() {}

    /** Wind fights with one in each hand. */
    public static boolean both(String species) { return "elemental_wind".equals(species); }

    public static ItemStack of(String species) {
        return KNOWN.computeIfAbsent(species, s -> {
            for (String id : wanted(s)) {
                Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR);
                if (item != Items.AIR) return new ItemStack(item);
            }
            return new ItemStack(Items.NETHERITE_SWORD);
        });
    }

    private static List<String> wanted(String species) {
        return switch (species) {
            case "storm" -> List.of("tensura:high_magisteel_spear", "minecraft:trident");
            case "frost" -> List.of("tensura:ice_blade", "minecraft:diamond_sword");
            case "scorch" -> List.of("tensura:high_magisteel_great_sword", "minecraft:netherite_sword");
            case "elemental_wind" -> List.of("tensura:high_magisteel_kodachi", "minecraft:iron_sword");
            case "elemental_sky" -> List.of("tensura:high_magisteel_katana", "minecraft:iron_sword");
            case "elemental_earth" -> List.of("minecraft:mace");
            case "elemental_water" -> List.of("minecraft:trident");
            case "elemental" -> List.of("tensura:high_magic_staff", "minecraft:golden_sword");
            case "chaos" -> List.of("tensura:hihiirokane_scythe", "minecraft:netherite_hoe");
            default -> List.of("minecraft:netherite_sword");
        };
    }
}
