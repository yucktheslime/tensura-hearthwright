package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.ShadowRenderPose;
import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The suit a shadow slime grows over its own body, after the drawing Esau made for it: black plates with thin gold rims and violet stones over a long
 * coat with a violet lining, the hood on the back, the violet lines beating slowly. Boxes and pictures come from tools/shadow/make_suit.py.
 */
public final class ShadowSuitLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation SUIT = picture("suit"), SEAMS = picture("suit_glow");
    private final HumanoidModel<T> suit;
    private final ModelPart[] coat = new ModelPart[6];

    private static ResourceLocation picture(String name) { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/shadow/" + name + ".png"); }

    public ShadowSuitLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        ModelPart root = ShadowSuitModel.create().bakeRoot();
        suit = new HumanoidModel<>(root);
        for (int i = 0; i < coat.length; i++) coat[i] = root.getChild("body").getChild("coat" + i);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limbSwing, float swing, float partial, float age, float yaw, float pitch) {
        ShadowState s = ShadowSlime.of(e);
        if (!s.armed() || !s.has(ShadowRules.SUIT) || e.isInvisible() || !dev.yucktheslime.tensurahearthwright.client.SlimeFormMorph.suitReady(e)) return;
        getParentModel().copyPropertiesTo(suit);
        suit.setAllVisible(true);
        float run = Mth.clamp(swing, 0, 1);
        float stride = Math.max(0, Mth.abs(Mth.sin(limbSwing * 0.66f)) * 0.55f * run), lift = 0.10f + 0.65f * run;
        for (int i = 0; i < coat.length; i++) { // two behind, one at each side, two in front: they swing with the step and never hang quite still
            float wave = 0.045f * Mth.sin(age * 0.09f + i * 1.3f) * (1 + 2 * run);
            boolean behind = i < 2, beside = i == 2 || i == 3;
            coat[i].xRot = behind ? lift + wave + stride * 0.3f : beside ? 0 : -0.08f - stride - 0.1f * wave;
            coat[i].zRot = beside ? (i == 2 ? 1 : -1) * (0.14f + 0.3f * run + wave) : (i % 2 == 0 ? 1 : -1) * (0.03f + 0.05f * run);
        }
        PoseStack coatPose=ShadowRenderPose.copy(pose);
        try(var diagnostic=AnimationDiagnostics.begin("shadow-suit",e,coatPose,suit)) {
            suit.renderToBuffer(coatPose, buffers.getBuffer(RenderType.entityTranslucent(SUIT)), light, LivingEntityRenderer.getOverlayCoords(e, 0f), 0xFFFFFFFF);
            diagnostic.complete();
        }
        int glow = 175 + (int) (75 * Mth.sin(age * 0.14f));
        PoseStack glowPose=ShadowRenderPose.copy(pose);
        try(var diagnostic=AnimationDiagnostics.begin("shadow-suit-glow",e,glowPose,suit)) {
            suit.renderToBuffer(glowPose, buffers.getBuffer(RenderType.eyes(SEAMS)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | glow << 16 | glow << 8 | glow);
            diagnostic.complete();
        }
    }
}
