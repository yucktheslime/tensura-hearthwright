package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightBodyLayer;
import dev.yucktheslime.tensurahearthwright.client.models.RaceTraitRenderer;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Native rc5 vanilla RenderLayer wrapping RaceTraitRenderer (217 native ModelPart meshes).
 * Preserves MCA's base skins, faces, hair, wardrobe, and genetics while overlaying modular
 * racial traits anchored to the live morphed body when HearthwrightBodyLayer is active.
 */
public final class RaceTraitRenderLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private final RaceTraitRenderer traitRenderer;

    public RaceTraitRenderLayer(LivingEntityRenderer<T, M> parent) {
        super(parent);
        this.traitRenderer = new RaceTraitRenderer();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!RaceVisualHooks.isVisualsEnabled() || entity.isInvisible()) return;

        RaceVisualState state;
        if (entity instanceof Player player) {
            state = RaceVisualState.resolveForPlayer(player);
        } else if (entity.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
            DescendantTensuraData data = entity.getData(ModAttachments.DESCENDANT_TENSURA.get());
            state = RaceVisualState.resolveForDescendant(entity, data);
        } else {
            return;
        }

        if (state == null || state.raceId() == null || state.raceId().isBlank()) return;
        AppearanceGenetics app = state.appearance();
        if (app == null) app = AppearanceGenetics.DEFAULT;

        // Deterministic seeded ModularAppearance once per entity (never randomized per render)
        ModularAppearance modular;
        if (entity.hasData(ModAttachments.MODULAR_APPEARANCE.get())
                && entity.getData(ModAttachments.MODULAR_APPEARANCE.get()).seeded()) {
            modular = entity.getData(ModAttachments.MODULAR_APPEARANCE.get()).appearance();
        } else {
            long seed = entity.getUUID().getMostSignificantBits() ^ entity.getUUID().getLeastSignificantBits();
            modular = ModularAppearance.defaults(
                    state.raceId(), state.subtypeId(), state.secondarySubtypeId(),
                    state.humanoidForm(), seed, app.hairColorRgb(), app.accentColorRgb());
        }

        HearthwrightBodyLayer.ActiveBodySwap swap = HearthwrightBodyLayer.getActiveSwap(entity);
        boolean adult = HearthwrightAgeGate.isShapeableAdult(entity);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0f);
        boolean helmet = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();

        traitRenderer.renderModular(
                getParentModel(),
                pose,
                buffers,
                packedLight,
                overlay,
                state.raceId(),
                state.subtypeId(),
                state.secondarySubtypeId(),
                state.humanoidForm(),
                adult,
                modular,
                app.skinColorRgb(),
                app.hairColorRgb(),
                app.eyeColorRgb(),
                app.accentColorRgb(),
                ageInTicks,
                entity.isFallFlying(),
                helmet,
                swap != null ? swap.geometry() : null,
                swap != null,
                dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge.allowsBeard(entity)
        );
    }
}
