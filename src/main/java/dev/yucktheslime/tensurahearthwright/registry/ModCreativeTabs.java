package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;

/**
 * All approved user-facing Hearthwright items belong in one predictable creative tab.
 * Actual spawn items also belong in vanilla's Spawn Eggs tab (they are custom item
 * classes, not vanilla SpawnEggItem subclasses, so vanilla cannot discover them).
 * No item registration, spawn placement, ritual, ownership or survival rule is changed.
 */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TensuraHearthwrightMod.MOD_ID);

    private static final List<String> DRAGON_SPAWN_EGGS = List.of(
        "storm_true_dragon_spawn_egg", "frost_true_dragon_spawn_egg", "scorch_true_dragon_spawn_egg",
        "elemental_true_dragon_spawn_egg", "chaos_true_dragon_spawn_egg", "wind_true_dragon_spawn_egg",
        "earth_true_dragon_spawn_egg", "sky_true_dragon_spawn_egg", "water_true_dragon_spawn_egg",
        "cave_drake_spawn_egg", "gale_wyvern_spawn_egg", "marsh_drake_spawn_egg",
        "storm_hatchling_spawn_egg", "frost_hatchling_spawn_egg", "scorch_hatchling_spawn_egg",
        "elemental_hatchling_spawn_egg", "chaos_hatchling_spawn_egg", "wind_hatchling_spawn_egg",
        "earth_hatchling_spawn_egg", "sky_hatchling_spawn_egg", "water_hatchling_spawn_egg");
    private static final List<String> RACIAL_SPAWN_EGGS = List.of(
        "dwarf_villager_spawn_egg", "elf_villager_spawn_egg", "beastman_villager_spawn_egg",
        "ogre_villager_spawn_egg", "lizardman_villager_spawn_egg", "majin_villager_spawn_egg",
        "daemon_villager_spawn_egg");
    private static final List<String> PLACEABLE_EGGS = List.of(
        "hollow_storm_dragon_egg_item", "hollow_frost_dragon_egg_item", "hollow_scorch_dragon_egg_item",
        "hollow_elemental_dragon_egg_item", "hollow_chaos_dragon_egg_item",
        "wind_dragon_egg", "earth_dragon_egg", "sky_dragon_egg", "water_dragon_egg");
    private static final List<String> OTHER_ITEMS = List.of(
        "empty_soul_vessel", "royal_goblin_blood", "goblin_kings_scepter", "goblin_baby",
        "rescue_order", "straw_cradle", "missing_person_poster", "monkey_king_crown");

    /** Explicit approved items only; never expose shadow_slime_blade or future technical-only items by scanning a namespace. */
    @SafeVarargs
    private static void add(Consumer<Item> output, List<String>... groups) {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (List<String> group : groups) ids.addAll(group);
        for (String path : ids) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, path);
            BuiltInRegistries.ITEM.getOptional(id).ifPresentOrElse(output,
                () -> TensuraHearthwrightMod.LOGGER.warn("[Creative] Approved item is not registered: {}", id));
        }
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> HEARTHWRIGHT_TAB =
        CREATIVE_MODE_TABS.register("tensura_hearthwright", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tensura_hearthwright"))
            .icon(() -> new ItemStack(ModItems.HOLLOW_STORM_DRAGON_EGG_ITEM.get()))
            .displayItems((parameters, output) ->
                add(output::accept, DRAGON_SPAWN_EGGS, PLACEABLE_EGGS, RACIAL_SPAWN_EGGS, OTHER_ITEMS))
            .build());

    private ModCreativeTabs() {}

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(ModCreativeTabs::vanillaEggs);
    }

    /** Creative inventory placement only. This is not a natural spawn rule. */
    private static void vanillaEggs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS)) {
            add(event::accept, DRAGON_SPAWN_EGGS, RACIAL_SPAWN_EGGS);
        }
    }
}
