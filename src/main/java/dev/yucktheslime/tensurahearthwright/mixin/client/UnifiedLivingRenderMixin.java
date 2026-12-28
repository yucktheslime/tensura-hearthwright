package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.body.physics.NativeModelScope;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightBodyLayer;
import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntityRenderer.class)
public abstract class UnifiedLivingRenderMixin {
    @WrapMethod(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    private void hearthwright$bodyPhysicsScope(LivingEntity entity,float yaw,float partial,PoseStack poses,MultiBufferSource buffers,int light,Operation<Void> original){
        var renderer=(LivingEntityRenderer<?,?>)(Object)this;
        try(var diagnostic=AnimationDiagnostics.begin("living-render",entity,poses,renderer.getModel())) {
            try(var body=HearthwrightBodyLayer.renderScope(entity); var scope=NativeModelScope.begin(entity,partial,renderer.getModel())){
                original.call(entity,yaw,partial,poses,buffers,light);
            }
            diagnostic.complete();
        }
    }
}
