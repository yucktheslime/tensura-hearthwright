package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.client.body.physics.NativeModelScope;
import net.minecraft.client.model.AgeableListModel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AgeableListModel.class)
public abstract class UnifiedModelRenderMixin {
    @WrapMethod(method="renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
    private void hearthwright$layerScope(PoseStack pose,VertexConsumer buffer,int light,int overlay,int color,Operation<Void> original){
        try(var scope=NativeModelScope.withModel(this)){
            original.call(pose,buffer,light,overlay,color);
        }
    }
}
