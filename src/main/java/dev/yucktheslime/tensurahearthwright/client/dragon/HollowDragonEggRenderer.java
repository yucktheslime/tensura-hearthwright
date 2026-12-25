package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class HollowDragonEggRenderer extends OptimizedDragonRenderer<HollowDragonEggEntity> {
    public HollowDragonEggRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HollowDragonEggModel());
        this.shadowRadius = 0.55f;
        this.addRenderLayer(new DragonGlowLayer<>(this, HollowDragonEggModel::glowTexture));
    }
}
