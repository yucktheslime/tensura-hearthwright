package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class SecondaryDragonRenderer extends OptimizedDragonRenderer<SecondaryDragonEntity> {
    public SecondaryDragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SecondaryDragonModel());
        this.shadowRadius = 1.4f;
        this.addRenderLayer(new DragonGlowLayer<>(this, SecondaryDragonModel::glowTexture));
    }
}
