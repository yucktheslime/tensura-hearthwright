package dev.yucktheslime.tensurahearthwright.client.colony;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.RaceTraitRenderLayer;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Draws ears, horns and tails on hired villagers too, when MCA Colony Integration is installed. Citizens without a race look as always. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CitizenRaceLayer {
    private CitizenRaceLayer() {}

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        if (!ModCompat.isMcaColonyIntegrationLoaded()) return;
        for (var id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (!"minecolonies".equals(id.getNamespace()) || !"citizen".equals(id.getPath())) continue;
            EntityRenderer<?> raw = event.getRenderer((EntityType) BuiltInRegistries.ENTITY_TYPE.get(id));
            if (raw instanceof LivingEntityRenderer renderer && renderer.getModel() instanceof HumanoidModel<?>) renderer.addLayer(new RaceTraitRenderLayer(renderer));
        }
    }
}
