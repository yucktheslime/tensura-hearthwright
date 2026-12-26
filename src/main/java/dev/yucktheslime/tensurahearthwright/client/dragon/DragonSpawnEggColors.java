package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** True Dragon spawn eggs use Minecraft's own speckled spawn egg. The first color is the shell, the second the speckles; babies have them the other way round, lighter. */
public final class DragonSpawnEggColors {
    private DragonSpawnEggColors() {}

    public static void register(RegisterColorHandlersEvent.Item event) {
        eggs(event, "storm", 0x1B3A6B, 0x39A7FF, 0xB8F2FF, 0x39A7FF);
        eggs(event, "frost", 0x3A6EA5, 0xFFFFFF, 0xE6F8FF, 0x3A6EA5);
        eggs(event, "scorch", 0x6E1313, 0xFF5A1F, 0xFFD166, 0xC8321A);
        eggs(event, "elemental", 0x1F5E43, 0xF4D35E, 0x8FE8C4, 0xE0B83A);
        eggs(event, "chaos", 0x220A33, 0xD02BE0, 0xB58AD0, 0x5A1470);
        eggs(event, "wind", 0x56AB8E, 0xF4FFFA, 0xD8F7EA, 0x56AB8E);
        eggs(event, "earth", 0x7A5A2E, 0xE0C080, 0xE3CC9C, 0x8A6838);
        eggs(event, "sky", 0x84BAF6, 0xFFFFFF, 0xDCEEFF, 0x5C98E0);
        eggs(event, "water", 0x127383, 0x5BD1DA, 0xA8EEF2, 0x188A9C);
    }

    private static void eggs(RegisterColorHandlersEvent.Item event, String kind, int shell, int speckles, int babyShell, int babySpeckles) {
        egg(event, kind + "_true_dragon_spawn_egg", shell, speckles);
        egg(event, kind + "_hatchling_spawn_egg", babyShell, babySpeckles);
    }

    private static void egg(RegisterColorHandlersEvent.Item event, String item, int shell, int speckles) {
        event.register((stack, layer) -> 0xFF000000 | (layer == 0 ? shell : speckles),
            BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, item)));
    }
}
