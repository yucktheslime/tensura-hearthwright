package dev.yucktheslime.tensurahearthwright.entity.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the dragon attack entities by itself, so no shared registry file has to change. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class TornadoRegistry {
    private static EntityType<TornadoEntity> type;
    private static EntityType<TsunamiEntity> tsunami;
    private static EntityType<DragonSpikeEntity> spike;
    private static EntityType<DragonMeteorEntity> meteor;

    private TornadoRegistry() {}

    public static EntityType<TornadoEntity> type() { return type; }
    public static EntityType<TsunamiEntity> tsunami() { return tsunami; }
    public static EntityType<DragonSpikeEntity> spike() { return spike; }
    public static EntityType<DragonMeteorEntity> meteor() { return meteor; }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE, helper -> {
            type = EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                .sized(1.0f, 3.0f).noSave().fireImmune().clientTrackingRange(12).updateInterval(2).build("tornado");
            helper.register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "tornado"), type);
            tsunami = EntityType.Builder.<TsunamiEntity>of(TsunamiEntity::new, MobCategory.MISC)
                .sized(2.0f, 6.0f).noSave().fireImmune().clientTrackingRange(12).updateInterval(1).build("tsunami");
            helper.register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "tsunami"), tsunami);
            spike = EntityType.Builder.<DragonSpikeEntity>of(DragonSpikeEntity::new, MobCategory.MISC)
                .sized(1.5f, 3.0f).noSave().fireImmune().clientTrackingRange(8).updateInterval(20).build("dragon_spike");
            helper.register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "dragon_spike"), spike);
            meteor = EntityType.Builder.<DragonMeteorEntity>of(DragonMeteorEntity::new, MobCategory.MISC)
                .sized(1.5f, 1.5f).noSave().fireImmune().clientTrackingRange(10).updateInterval(20).build("dragon_meteor");
            helper.register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "dragon_meteor"), meteor);
        });
    }
}
