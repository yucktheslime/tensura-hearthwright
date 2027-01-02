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
    private final dev.yucktheslime.tensurahearthwright.client.models.UndeadAnatomyRenderer undead=new dev.yucktheslime.tensurahearthwright.client.models.UndeadAnatomyRenderer();
    private final dev.yucktheslime.tensurahearthwright.client.reptile.ReptileAnatomyRenderer reptile=new dev.yucktheslime.tensurahearthwright.client.reptile.ReptileAnatomyRenderer();

    public RaceTraitRenderLayer(LivingEntityRenderer<T, M> parent) {
        super(parent);
        this.traitRenderer = new RaceTraitRenderer();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!RaceVisualHooks.isVisualsEnabled() || entity.isInvisible()) return;
        if (entity instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin())) return;

        RaceVisualState state;
        if (entity instanceof Player player) {
            if(!McaPlayerAppearanceGate.villagerMode(player))return;
            state = RaceVisualState.resolveForPlayer(player);
        } else if (entity.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
            DescendantTensuraData data = entity.getData(ModAttachments.DESCENDANT_TENSURA.get());
            state = RaceVisualState.resolveForDescendant(entity, data);
        } else {
            return;
        }

        if (state == null || state.raceId() == null || state.raceId().isBlank()) return;
        if(!dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.acceptsForm(state.raceId(),state.humanoidForm()))return;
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
        boolean helmet = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !dev.yucktheslime.tensurahearthwright.item.MonkeyKingCrownItem.is(entity.getItemBySlot(EquipmentSlot.HEAD));

        // Native MCA hair includes its live dye, genes and rainbow/albinism traits.
        // Tail texture hue must follow the same displayed hair, not the independent fur palette.
        var undeadKind=UndeadVisuals.kind(entity);
        boolean skeletal=dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.skeletal(undeadKind);
        if(skeletal){
            undead.render(getParentModel(),pose,buffers,packedLight,overlay,app.skinColorRgb(),undeadKind,state.raceId());
            modular=UndeadVisuals.withoutFleshAccessories(modular);
        }
        UndeadClassAura.render(entity,state.raceId());
        Integer lockedSlimeHair=SlimePlayerHair.rgb(entity);
        int effectiveHair=lockedSlimeHair!=null?lockedSlimeHair:app.hairColorRgb();
        int displayHair=lockedSlimeHair!=null?lockedSlimeHair:(modular.nativeHair()?McaHairColor.onTexture(effectiveHair):McaHairColor.rgb(entity,partialTick,effectiveHair));
        var velocity=entity.getDeltaMovement();
        boolean powered=!(entity instanceof Player)&&dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.capable(state.raceId(),state.subtypeId(),adult,state.humanoidForm(),true);
        var wingMotion=dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.pose(!entity.onGround(),powered&&entity.isNoGravity(),entity.isFallFlying(),velocity.y,Math.sqrt(velocity.horizontalDistanceSqr()));
        dev.yucktheslime.tensurahearthwright.client.models.CultivationPathMarkingRenderer.render(getParentModel(),state.raceId(),state.humanoidForm(),pose,buffers,packedLight,overlay,modular.scaleRgb(),ageInTicks,helmet,!entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),swap!=null?swap.geometry():null,swap!=null);
        var reptileLook=dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.look(entity);
        reptile.render(getParentModel(),pose,buffers,packedLight,overlay,reptileLook);
        traitRenderer.setReptileKind(reptileLook.kind());
        traitRenderer.setWingMotion(wingMotion);
        try { traitRenderer.renderModular(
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
                effectiveHair,
                app.eyeColorRgb(),
                app.accentColorRgb(),
                ageInTicks,
                entity.isFallFlying(),
                helmet,
                swap != null ? swap.geometry() : null,
                swap != null,
                !skeletal&&reptileLook.kind()==dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.NONE&&dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge.allowsBeard(entity),
                displayHair
        ); } finally { traitRenderer.setReptileKind(dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.NONE); traitRenderer.setWingMotion(dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GROUND); }
    }
}
