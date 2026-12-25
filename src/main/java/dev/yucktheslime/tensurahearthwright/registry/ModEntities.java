package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the 4 v0.4.0 GeckoLib dragon entities without replacing any MCA or Tensura entities.
 */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, TensuraHearthwrightMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<TrueDragonEntity>> TRUE_DRAGON =
        ENTITIES.register("true_dragon", () -> EntityType.Builder.of(TrueDragonEntity::new, MobCategory.MONSTER)
            .sized(3.8f, 3.6f)
            .clientTrackingRange(12)
            .build("true_dragon"));

    public static final DeferredHolder<EntityType<?>, EntityType<SecondaryDragonEntity>> SECONDARY_DRAGON =
        ENTITIES.register("secondary_dragon", () -> EntityType.Builder.of(SecondaryDragonEntity::new, MobCategory.MONSTER)
            .sized(2.4f, 2.1f)
            .clientTrackingRange(10)
            .build("secondary_dragon"));

    public static final DeferredHolder<EntityType<?>, EntityType<DragonHatchlingEntity>> DRAGON_HATCHLING =
        ENTITIES.register("dragon_hatchling", () -> EntityType.Builder.of(DragonHatchlingEntity::new, MobCategory.CREATURE)
            .sized(0.95f, 0.9f)
            .clientTrackingRange(8)
            .build("dragon_hatchling"));

    public static final DeferredHolder<EntityType<?>, EntityType<HollowDragonEggEntity>> HOLLOW_DRAGON_EGG =
        ENTITIES.register("hollow_dragon_egg", () -> EntityType.Builder.of(HollowDragonEggEntity::new, MobCategory.MISC)
            .sized(0.85f, 1.05f)
            .clientTrackingRange(8)
            .build("hollow_dragon_egg"));

    private ModEntities() {}

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        modEventBus.addListener(ModEntities::onEntityAttributes);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(TRUE_DRAGON.get(), TrueDragonEntity.createAttributes().build());
        event.put(SECONDARY_DRAGON.get(), SecondaryDragonEntity.createAttributes().build());
        event.put(DRAGON_HATCHLING.get(), DragonHatchlingEntity.createAttributes().build());
        event.put(HOLLOW_DRAGON_EGG.get(), HollowDragonEggEntity.createAttributes().build());
    }
}
