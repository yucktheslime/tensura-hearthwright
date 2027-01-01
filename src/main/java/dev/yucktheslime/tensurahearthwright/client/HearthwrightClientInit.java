package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightBodyLayer;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightClientCommands;
import dev.yucktheslime.tensurahearthwright.client.dragon.DragonHatchlingRenderer;
import dev.yucktheslime.tensurahearthwright.client.dragon.HollowDragonEggRenderer;
import dev.yucktheslime.tensurahearthwright.client.dragon.SecondaryDragonRenderer;
import dev.yucktheslime.tensurahearthwright.client.dragon.BossVfxClientRenderer;
import dev.yucktheslime.tensurahearthwright.client.dragon.SpellCircleClientRenderer;
import dev.yucktheslime.tensurahearthwright.client.dragon.TrueDragonRenderer;
import dev.yucktheslime.tensurahearthwright.client.goblin.GoblinItemTooltipHandler;
import dev.yucktheslime.tensurahearthwright.network.SyncSpellCirclePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Strictly client-only registration for rc5 HearthwrightBodyLayer, RaceTraitRenderLayer,
 * and /hearthwright body editor command. Never loaded on a dedicated server.
 */
public final class HearthwrightClientInit {
    private HearthwrightClientInit() {}

    public static void register(IEventBus modEventBus) {
        RaceVisualHooks.registerClientListeners();
        RaceVisualHooks.registerClientModBusListeners(modEventBus);
        // Replace makeshift default with native rc5 RaceTraitRenderLayer
        RaceVisualHooks.setMakeshiftDefaultActive(false);

        modEventBus.addListener(HearthwrightClientInit::onAddLayers);
        modEventBus.addListener(RecallKey::register);
        NeoForge.EVENT_BUS.addListener(RecallKey::tick);
        dev.yucktheslime.tensurahearthwright.client.shadow.ShadowClient.init(modEventBus);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.shadow.ShadowGlow::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.shadow.ShadowGlow::onCamera);
        // every setting of the mod, in the list of mods
        net.neoforged.fml.ModLoadingContext.get().getActiveContainer().registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modEventBus.addListener(dev.yucktheslime.tensurahearthwright.client.dragon.DragonSpawnEggColors::register);
        modEventBus.addListener(HearthwrightClientInit::onRegisterEntityRenderers);
        modEventBus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class, e -> e.enqueueWork(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieGearView::register));
        SyncSpellCirclePayload.setClientCueReceiver(SpellCircleClientRenderer::acceptCue);
        NeoForge.EVENT_BUS.addListener(SpellCircleClientRenderer::onRenderLevelStage);
        dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue.setReceiver(cue -> {
            if(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.gateArrow(cue))return;
            if(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.copyCue(cue)){dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.split(cue);return;}
            dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCastPose.receive(cue);
            dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.receive(cue);
            dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.receive(cue);
            dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieSpellAudio.receive(cue);
        });
        dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.register();
        dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieSpellAudio.register();
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx::render);
        dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieHitCue.setReceiver(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieHitVfx::receive);
        dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflectionCue.setReceiver(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieReflectionVfx::receive);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieReflectionVfx::render);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieHitVfx::render);
        NeoForge.EVENT_BUS.addListener(BossVfxClientRenderer::onRenderLevelStage);
        dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload.setClientReceiver(dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxRenderer::accept);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, HearthwrightBodyLayer::onRenderLivingPre);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Post.class, HearthwrightBodyLayer::onRenderLivingPost);
        // v0.6.3 unified spring-damper body physics (OG MCA / TOI torso response; Hearthwright voxel body consumes the solver via HearthwrightMotionBridge)
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient::onEntityLeave);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(HearthwrightClientCommands::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(WeaponLegendTooltipHandler::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(ChaosEggTooltipHandler::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(GoblinItemTooltipHandler::onItemTooltip);
    }

    private static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TRUE_DRAGON.get(), TrueDragonRenderer::new);
        event.registerEntityRenderer(ModEntities.SECONDARY_DRAGON.get(), SecondaryDragonRenderer::new);
        event.registerEntityRenderer(ModEntities.DRAGON_HATCHLING.get(), DragonHatchlingRenderer::new);
        event.registerEntityRenderer(ModEntities.HOLLOW_DRAGON_EGG.get(), HollowDragonEggRenderer::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        int attachedCount = 0;

        // 1. Attach to both vanilla PlayerRenderer skins (wide & slim)
        for (PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<?> raw = event.getSkin(skin);
            if (raw instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new HearthwrightBodyLayer(playerRenderer));
                playerRenderer.addLayer(new RaceTraitRenderLayer(playerRenderer));
                playerRenderer.addLayer(new dev.yucktheslime.tensurahearthwright.client.shadow.ShadowSuitLayer<>(playerRenderer));
                attachedCount++;
            }
        }

        // 2. Attach cleanly to MCA villager renderers (zero static link to net.conczin.mca)
        for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (!"mca".equals(id.getNamespace())) continue;
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            EntityRenderer<?> raw = event.getRenderer((EntityType) type);
            if (raw instanceof LivingEntityRenderer<?, ?> livingRenderer
                    && livingRenderer.getModel() instanceof HumanoidModel<?>) {
                ((LivingEntityRenderer) livingRenderer).addLayer(new HearthwrightBodyLayer((LivingEntityRenderer) livingRenderer));
                ((LivingEntityRenderer) livingRenderer).addLayer(new RaceTraitRenderLayer((LivingEntityRenderer) livingRenderer));
                attachedCount++;
            }
        }

        TensuraHearthwrightMod.LOGGER.info(
                "[Tensura Hearthwright] Attached rc5 HearthwrightBodyLayer & RaceTraitRenderLayer to {} renderers.",
                attachedCount
        );
    }
}

