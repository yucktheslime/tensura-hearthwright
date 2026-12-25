package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.client.body.physics.NativeModelScope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional target only; this exact override exists in MCA Reborn 7.7.36 1.21.1.
 * Existing SuperPatchMixinPlugin skips net.conczin.mca.* when MCA is absent.
 */
@Pseudo
@Mixin(targets="net.conczin.mca.client.model.VillagerEntityBaseModelMCA",remap=false)
public abstract class UnifiedMcaModelRenderMixin {
    @WrapMethod(method="renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",remap=false)
    private void hearthwright$mcaLayerScope(PoseStack pose,VertexConsumer buffer,int light,int overlay,int color,Operation<Void> original){
        try(var scope=NativeModelScope.withModel(this)){
            original.call(pose,buffer,light,overlay,color);
        }
    }
}
