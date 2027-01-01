package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Phase 4 Module H: Client-only Race Visual Trait & Slime Player Form Hooks.
 *
 * Strictly isolated from dedicated server classloading: only referenced inside an
 * FMLEnvironment.dist.isClient() guard from TensuraHearthwrightMod.
 *
 * v0.2.0-rc3: ships a clean makeshift default renderer (MakeshiftRaceVisualRenderer) that draws a
 * translucent bouncy slime-gel shell, elven ears, beast tail and daemon horns.
 *
 * Extension point for ChatGPT Astra's 3D Blockbench/GeckoLib models:
 * Call RaceVisualHooks.registerRendererHook(...) from a client setup listener to receive
 * resolved RaceVisualState + PoseStack before/after player rendering. The first external
 * registration replaces (deactivates) the makeshift default; later registrations are added.
 * Use setMakeshiftDefaultActive(true) to re-enable the makeshift default.
 */
public final class RaceVisualHooks {
    public interface RaceVisualRendererHook {
        default void onRenderPlayerPre(RenderPlayerEvent.Pre event, RaceVisualState state) {}
        default void onRenderPlayerPost(RenderPlayerEvent.Post event, RaceVisualState state) {}
    }

    private static final List<RaceVisualRendererHook> RENDERER_HOOKS = new CopyOnWriteArrayList<>();
    private static volatile boolean makeshiftDefaultActive = true;

    private RaceVisualHooks() {}

    public static void registerClientListeners() {
        NeoForge.EVENT_BUS.addListener(RaceVisualHooks::onRenderPlayerPre);
        NeoForge.EVENT_BUS.addListener(RaceVisualHooks::onRenderPlayerPost);
        NeoForge.EVENT_BUS.register(SlimeFormMorph.class);
        TensuraHearthwrightMod.LOGGER.info("[RaceVisualHooks] Registered client-only race visual & slime form hooks (makeshift default models active until replaced).");
    }

    /** Mod-bus registration for the makeshift default RenderLayer on both player skins. */
    public static void registerClientModBusListeners(IEventBus modEventBus) {
        modEventBus.addListener(MakeshiftRaceVisualRenderer::onAddLayers);
    }

    /**
     * Registers a custom renderer hook. If the makeshift default is still active, this one call
     * replaces it (the makeshift layer stops drawing) so Astra's models render alone.
     */
    public static void registerRendererHook(RaceVisualRendererHook hook) {
        if (hook != null) {
            if (makeshiftDefaultActive) {
                makeshiftDefaultActive = false;
                TensuraHearthwrightMod.LOGGER.info("[RaceVisualHooks] Custom renderer hook registered; makeshift default models replaced.");
            }
            RENDERER_HOOKS.add(hook);
        }
    }

    /** Explicitly replaces every renderer (makeshift default and custom hooks) with the given hook. */
    public static void replaceRendererHooks(RaceVisualRendererHook hook) {
        RENDERER_HOOKS.clear();
        makeshiftDefaultActive = false;
        if (hook != null) RENDERER_HOOKS.add(hook);
    }

    public static boolean isMakeshiftDefaultActive() {
        return makeshiftDefaultActive;
    }

    public static void setMakeshiftDefaultActive(boolean active) {
        makeshiftDefaultActive = active;
    }

    public static boolean isVisualsEnabled() {
        return isEnabled();
    }

    private static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!isEnabled()) return;
        Player player = event.getEntity();
        if(!McaPlayerAppearanceGate.villagerMode(player))return;
        RaceVisualState state = RaceVisualState.resolveForPlayer(player);

        // The makeshift default animates its own gel shell (idle breathe + jump/land squash),
        // so only squash the whole player when a custom hook has replaced it.
        if (!makeshiftDefaultActive && state.slimeForm() && state.bounceAmplitude() > 0.0f) {
            PoseStack pose = event.getPoseStack();
            float time = (player.tickCount + event.getPartialTick()) * 0.18f;
            float wave = (float) Math.sin(time) * state.bounceAmplitude();
            // Subtle squash-and-stretch slime bounce preserving volume
            float scaleY = 1.0f + wave;
            float scaleXZ = 1.0f - (wave * 0.5f);
            pose.scale(scaleXZ, scaleY, scaleXZ);
        }

        for (RaceVisualRendererHook hook : RENDERER_HOOKS) {
            hook.onRenderPlayerPre(event, state);
        }
    }

    private static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (!isEnabled() || RENDERER_HOOKS.isEmpty() || !McaPlayerAppearanceGate.villagerMode(event.getEntity())) return;
        RaceVisualState state = RaceVisualState.resolveForPlayer(event.getEntity());
        for (RaceVisualRendererHook hook : RENDERER_HOOKS) {
            hook.onRenderPlayerPost(event, state);
        }
    }

    private static boolean isEnabled() {
        try {
            return ModCompat.isTensuraLoaded() && SuperPatchConfig.RACE_VISUAL_HOOKS_ENABLED.get();
        } catch (IllegalStateException notLoadedYet) {
            // Server config may not be synced yet before joining a world
            return false;
        }
    }
}
