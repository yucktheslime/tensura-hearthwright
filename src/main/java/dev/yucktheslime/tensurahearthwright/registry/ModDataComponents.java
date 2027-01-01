package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.data.PendingInheritanceData;
import dev.yucktheslime.tensurahearthwright.modules.goblin.MissingPersonData;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TensuraHearthwrightMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PendingInheritanceData>> PENDING_INHERITANCE =
        DATA_COMPONENTS.registerComponentType(
            "pending_inheritance",
            builder -> builder
                .persistent(PendingInheritanceData.CODEC)
                .networkSynchronized(PendingInheritanceData.STREAM_CODEC)
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WeaponLegendComponent>> WEAPON_LEGEND =
        DATA_COMPONENTS.registerComponentType(
            "weapon_legend",
            builder -> builder
                .persistent(WeaponLegendComponent.CODEC)
                .networkSynchronized(WeaponLegendComponent.STREAM_CODEC)
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent>> WEAPON_TRAITS =
        DATA_COMPONENTS.registerComponentType(
            "weapon_traits",
            builder -> builder
                .persistent(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent.CODEC)
                .networkSynchronized(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent.STREAM_CODEC)
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MissingPersonData>> MISSING_PERSON =
        DATA_COMPONENTS.registerComponentType(
            "missing_person",
            builder -> builder
                .persistent(MissingPersonData.CODEC)
                .networkSynchronized(MissingPersonData.STREAM_CODEC)
        );

    private ModDataComponents() {}

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
