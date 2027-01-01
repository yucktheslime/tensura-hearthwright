package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.item.DragonVariantSpawnEggItem;
import dev.yucktheslime.tensurahearthwright.item.HollowDragonEggItem;
import dev.yucktheslime.tensurahearthwright.item.RacialMcaVillagerSpawnItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Central item registry for Tensura Hearthwright spawn eggs, placeable Hollow Dragon Eggs,
 * and genuine MCA racial villager spawn items.
 */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TensuraHearthwrightMod.MOD_ID);

    // ---- Cross Reverie recovered physical items; Archive retrieval is server-authorized separately ----
    public static final DeferredItem<Item> CROSS_REVERIE_STAFF = ITEMS.register("cross_reverie_staff", dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieStaffItem::new);
    public static final DeferredItem<Item> ABYSSAL_SINGULARITY_HORN = ITEMS.register("abyssal_singularity_horn", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> DEMON_LORDS_RING = ITEMS.register("demon_lords_ring", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ASTROLABE_GEAR_CIRCLET = ITEMS.register("astrolabe_gear_circlet", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> PRISMATIC_RUNE_BAND = ITEMS.register("prismatic_rune_band", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> OBSIDIAN_STAR_SIGIL_CREST = ITEMS.register("obsidian_star_sigil_crest", () -> new Item(new Item.Properties().stacksTo(1)));

    // ---- True Dragon Spawn Eggs ----
    public static final DeferredItem<DragonVariantSpawnEggItem> STORM_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("storm_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "storm");
    public static final DeferredItem<DragonVariantSpawnEggItem> FROST_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("frost_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "frost");
    public static final DeferredItem<DragonVariantSpawnEggItem> SCORCH_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("scorch_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "scorch");
    public static final DeferredItem<DragonVariantSpawnEggItem> ELEMENTAL_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("elemental_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "elemental");
    public static final DeferredItem<DragonVariantSpawnEggItem> CHAOS_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("chaos_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "chaos");
    public static final DeferredItem<DragonVariantSpawnEggItem> WIND_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("wind_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "elemental_wind");
    public static final DeferredItem<DragonVariantSpawnEggItem> EARTH_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("earth_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "elemental_earth");
    public static final DeferredItem<DragonVariantSpawnEggItem> SKY_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("sky_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "elemental_sky");
    public static final DeferredItem<DragonVariantSpawnEggItem> WATER_TRUE_DRAGON_SPAWN_EGG =
        registerDragonEgg("water_true_dragon_spawn_egg", DragonVariantSpawnEggItem.Kind.TRUE_DRAGON, "elemental_water");

    // ---- Secondary Dragon Spawn Eggs ----
    public static final DeferredItem<DragonVariantSpawnEggItem> CAVE_DRAKE_SPAWN_EGG =
        registerDragonEgg("cave_drake_spawn_egg", DragonVariantSpawnEggItem.Kind.SECONDARY_DRAGON, "cave_drake");
    public static final DeferredItem<DragonVariantSpawnEggItem> GALE_WYVERN_SPAWN_EGG =
        registerDragonEgg("gale_wyvern_spawn_egg", DragonVariantSpawnEggItem.Kind.SECONDARY_DRAGON, "gale_wyvern");
    public static final DeferredItem<DragonVariantSpawnEggItem> MARSH_DRAKE_SPAWN_EGG =
        registerDragonEgg("marsh_drake_spawn_egg", DragonVariantSpawnEggItem.Kind.SECONDARY_DRAGON, "marsh_drake");

    // ---- Dragon Hatchling Spawn Eggs ----
    public static final DeferredItem<DragonVariantSpawnEggItem> STORM_HATCHLING_SPAWN_EGG =
        registerDragonEgg("storm_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "storm");
    public static final DeferredItem<DragonVariantSpawnEggItem> FROST_HATCHLING_SPAWN_EGG =
        registerDragonEgg("frost_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "frost");
    public static final DeferredItem<DragonVariantSpawnEggItem> SCORCH_HATCHLING_SPAWN_EGG =
        registerDragonEgg("scorch_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "scorch");
    public static final DeferredItem<DragonVariantSpawnEggItem> ELEMENTAL_HATCHLING_SPAWN_EGG =
        registerDragonEgg("elemental_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "elemental");
    public static final DeferredItem<DragonVariantSpawnEggItem> CHAOS_HATCHLING_SPAWN_EGG =
        registerDragonEgg("chaos_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "chaos");
    public static final DeferredItem<DragonVariantSpawnEggItem> WIND_HATCHLING_SPAWN_EGG =
        registerDragonEgg("wind_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "elemental_wind");
    public static final DeferredItem<DragonVariantSpawnEggItem> EARTH_HATCHLING_SPAWN_EGG =
        registerDragonEgg("earth_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "elemental_earth");
    public static final DeferredItem<DragonVariantSpawnEggItem> SKY_HATCHLING_SPAWN_EGG =
        registerDragonEgg("sky_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "elemental_sky");
    public static final DeferredItem<DragonVariantSpawnEggItem> WATER_HATCHLING_SPAWN_EGG =
        registerDragonEgg("water_hatchling_spawn_egg", DragonVariantSpawnEggItem.Kind.HATCHLING, "elemental_water");

    // ---- Placeable Hollow Dragon Egg Items ----
    public static final DeferredItem<HollowDragonEggItem> HOLLOW_STORM_DRAGON_EGG_ITEM =
        registerHollowEgg("hollow_storm_dragon_egg_item", "storm");
    public static final DeferredItem<HollowDragonEggItem> HOLLOW_FROST_DRAGON_EGG_ITEM =
        registerHollowEgg("hollow_frost_dragon_egg_item", "frost");
    public static final DeferredItem<HollowDragonEggItem> HOLLOW_SCORCH_DRAGON_EGG_ITEM =
        registerHollowEgg("hollow_scorch_dragon_egg_item", "scorch");
    public static final DeferredItem<HollowDragonEggItem> HOLLOW_ELEMENTAL_DRAGON_EGG_ITEM =
        registerHollowEgg("hollow_elemental_dragon_egg_item", "elemental");
    public static final DeferredItem<HollowDragonEggItem> HOLLOW_CHAOS_DRAGON_EGG_ITEM =
        registerHollowEgg("hollow_chaos_dragon_egg_item", "chaos");

    // ---- Racial MCA Villager Spawn Items (zero custom non-MCA villager entities) ----
    public static final DeferredItem<RacialMcaVillagerSpawnItem> DWARF_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("dwarf_villager_spawn_egg", "tensura:dwarf");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> ELF_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("elf_villager_spawn_egg", "tensura:elf");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> BEASTMAN_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("beastman_villager_spawn_egg", "tensura:beastfolk");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> OGRE_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("ogre_villager_spawn_egg", "tensura:ogre");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> LIZARDMAN_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("lizardman_villager_spawn_egg", "tensura:lizardman");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> MAJIN_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("majin_villager_spawn_egg", "tensura:majin");
    public static final DeferredItem<RacialMcaVillagerSpawnItem> DAEMON_VILLAGER_SPAWN_EGG =
        registerRacialVillagerEgg("daemon_villager_spawn_egg", "tensura:daemon");

    /** Only a shadow slime can make one, so it is in no creative tab and has no recipe. */
    public static final DeferredItem<dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeBladeItem> SHADOW_SLIME_BLADE = ITEMS.register("shadow_slime_blade",
        () -> new dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeBladeItem(new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));

    private ModItems() {}

    private static DeferredItem<DragonVariantSpawnEggItem> registerDragonEgg(
        String id, DragonVariantSpawnEggItem.Kind kind, String variant
    ) {
        return ITEMS.register(id, () -> new DragonVariantSpawnEggItem(kind, variant, new Item.Properties()));
    }

    private static DeferredItem<HollowDragonEggItem> registerHollowEgg(String id, String element) {
        return ITEMS.register(id, () -> new HollowDragonEggItem(element, new Item.Properties().stacksTo(1)));
    }

    private static DeferredItem<RacialMcaVillagerSpawnItem> registerRacialVillagerEgg(String id, String raceId) {
        return ITEMS.register(id, () -> new RacialMcaVillagerSpawnItem(raceId, new Item.Properties()));
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }

    public static void registerDispenserBehaviors() {
        List<DeferredItem<DragonVariantSpawnEggItem>> eggs = List.of(
            STORM_TRUE_DRAGON_SPAWN_EGG,
            FROST_TRUE_DRAGON_SPAWN_EGG,
            SCORCH_TRUE_DRAGON_SPAWN_EGG,
            ELEMENTAL_TRUE_DRAGON_SPAWN_EGG,
            CHAOS_TRUE_DRAGON_SPAWN_EGG,
            WIND_TRUE_DRAGON_SPAWN_EGG,
            EARTH_TRUE_DRAGON_SPAWN_EGG,
            SKY_TRUE_DRAGON_SPAWN_EGG,
            WATER_TRUE_DRAGON_SPAWN_EGG,
            CAVE_DRAKE_SPAWN_EGG,
            GALE_WYVERN_SPAWN_EGG,
            MARSH_DRAKE_SPAWN_EGG,
            STORM_HATCHLING_SPAWN_EGG,
            FROST_HATCHLING_SPAWN_EGG,
            SCORCH_HATCHLING_SPAWN_EGG,
            ELEMENTAL_HATCHLING_SPAWN_EGG,
            CHAOS_HATCHLING_SPAWN_EGG,
            WIND_HATCHLING_SPAWN_EGG,
            EARTH_HATCHLING_SPAWN_EGG,
            SKY_HATCHLING_SPAWN_EGG,
            WATER_HATCHLING_SPAWN_EGG
        );
        for (DeferredItem<DragonVariantSpawnEggItem> holder : eggs) {
            DragonVariantSpawnEggItem item = holder.get();
            DispenserBlock.registerBehavior(item, item.createDispenserBehavior());
        }
    }
}
