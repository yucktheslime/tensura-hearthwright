package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.function.Function;

/**
 * Strictly client-only emissive glow layer rendering our verified textures/<species>_glow.png masks at fullbright.
 */
public final class DragonGlowLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    private final Function<T, ResourceLocation> glowTextureProvider;

    public DragonGlowLayer(GeoRenderer<T> renderer, Function<T, ResourceLocation> glowTextureProvider) {
        super(renderer);
        this.glowTextureProvider = glowTextureProvider;
    }

    @Override
    public void render(PoseStack poseStack, T animatable, BakedGeoModel bakedModel, RenderType renderType,
                       MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                       int packedLight, int packedOverlay) {
        ResourceLocation glowTex = glowTextureProvider.apply(animatable);
        if (glowTex == null) return;
        RenderType glowRenderType = RenderType.eyes(glowTex);
        Runnable glow = () -> getRenderer().reRender(
            bakedModel, poseStack, bufferSource, animatable,
            glowRenderType, bufferSource.getBuffer(glowRenderType),
            partialTick, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF
        );
        if (getRenderer() instanceof OptimizedDragonRenderer<?> optimized) optimized.withGlowTexture(glowTex, glow);
        else glow.run();
    }
}
