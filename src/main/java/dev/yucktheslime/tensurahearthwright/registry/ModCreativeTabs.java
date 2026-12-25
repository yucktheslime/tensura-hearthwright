package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationItems;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietyRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Dedicated Creative Mode Tab containing every single registered Tensura Hearthwright item
 * across ModItems, DragonHumanizationItems, and GoblinSocietyRegistry so nothing is /give-only.
 */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TensuraHearthwrightMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> HEARTHWRIGHT_TAB =
        CREATIVE_MODE_TABS.register("tensura_hearthwright", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tensura_hearthwright"))
            .icon(() -> new ItemStack(ModItems.HOLLOW_STORM_DRAGON_EGG_ITEM.get()))
            .displayItems((parameters, output) -> {
                // True Dragon Spawn Eggs
                output.accept(ModItems.STORM_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.FROST_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.SCORCH_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.ELEMENTAL_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.CHAOS_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.WIND_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.EARTH_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.SKY_TRUE_DRAGON_SPAWN_EGG.get());
                output.accept(ModItems.WATER_TRUE_DRAGON_SPAWN_EGG.get());

                // Secondary Dragon Spawn Eggs
                output.accept(ModItems.CAVE_DRAKE_SPAWN_EGG.get());
                output.accept(ModItems.GALE_WYVERN_SPAWN_EGG.get());
                output.accept(ModItems.MARSH_DRAKE_SPAWN_EGG.get());

                // Dragon Hatchling Spawn Eggs
                output.accept(ModItems.STORM_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.FROST_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.SCORCH_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.ELEMENTAL_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.CHAOS_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.WIND_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.EARTH_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.SKY_HATCHLING_SPAWN_EGG.get());
                output.accept(ModItems.WATER_HATCHLING_SPAWN_EGG.get());

                // Placeable Hollow Dragon Egg Items
                output.accept(ModItems.HOLLOW_STORM_DRAGON_EGG_ITEM.get());
                output.accept(ModItems.HOLLOW_FROST_DRAGON_EGG_ITEM.get());
                output.accept(ModItems.HOLLOW_SCORCH_DRAGON_EGG_ITEM.get());
                output.accept(ModItems.HOLLOW_ELEMENTAL_DRAGON_EGG_ITEM.get());
                output.accept(ModItems.HOLLOW_CHAOS_DRAGON_EGG_ITEM.get());

                // Racial MCA Villager Spawn Items
                output.accept(ModItems.DWARF_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.ELF_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.BEASTMAN_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.OGRE_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.LIZARDMAN_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.MAJIN_VILLAGER_SPAWN_EGG.get());
                output.accept(ModItems.DAEMON_VILLAGER_SPAWN_EGG.get());

                // Dragon Humanization & Soul Vessel
                output.accept(DragonHumanizationItems.EMPTY_SOUL_VESSEL.get());

                // Goblin Society & Living World Items/Blocks
                output.accept(GoblinSocietyRegistry.ROYAL_GOBLIN_BLOOD.get());
                output.accept(GoblinSocietyRegistry.GOBLIN_KINGS_SCEPTER.get());
                output.accept(GoblinSocietyRegistry.GOBLIN_BABY.get());
                output.accept(GoblinSocietyRegistry.RESCUE_ORDER.get());
                output.accept(GoblinSocietyRegistry.STRAW_CRADLE_ITEM.get());
                output.accept(GoblinSocietyRegistry.MISSING_PERSON_POSTER_ITEM.get());
            })
            .build());

    private ModCreativeTabs() {}

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
