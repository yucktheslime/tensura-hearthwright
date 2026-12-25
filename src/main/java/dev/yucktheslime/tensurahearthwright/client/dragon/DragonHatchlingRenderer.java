package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class DragonHatchlingRenderer extends OptimizedDragonRenderer<DragonHatchlingEntity> {
    public DragonHatchlingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DragonHatchlingModel());
        this.shadowRadius = 0.6f;
        this.addRenderLayer(new DragonGlowLayer<>(this, DragonHatchlingModel::glowTexture));
    }
}
