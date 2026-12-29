package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer;
import net.conczin.mca.client.render.VillagerEntityMCARenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=VillagerEntityMCARenderer.class,remap=false)
public abstract class McaJinkyungModelRendererMixin {
    @Inject(method="<init>",at=@At("TAIL"),require=1,remap=false)
    private void hearthwright$authoredJinkyung(EntityRendererProvider.Context context,CallbackInfo ci){
        VillagerEntityMCARenderer self=(VillagerEntityMCARenderer)(Object)this;
        self.addLayer(new JinkyungModelLayer(self));
    }
}
