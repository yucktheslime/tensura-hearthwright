package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.dragon.IafPersonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Uses our person renderer for an Ice and Fire dragon in human form, whatever renderer Ice and Fire itself has. */
@Mixin(EntityRenderDispatcher.class)
public abstract class IafPersonRendererMixin {
    @Inject(method = "getRenderer", at = @At("HEAD"), cancellable = true)
    private void hearthwright$person(Entity entity, CallbackInfoReturnable<EntityRenderer<?>> cir) {
        IafPersonRenderer person = IafPersonRenderer.forEntity(entity);
        if (person != null) cir.setReturnValue(person);
    }
}
