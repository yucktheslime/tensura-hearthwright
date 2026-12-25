package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.client.body.physics.DeformingVertexConsumer;
import dev.yucktheslime.tensurahearthwright.client.body.physics.NativeModelScope;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelPart.class)
public abstract class UnifiedCubeRenderMixin {
    @WrapOperation(method="compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/model/geom/ModelPart$Cube;compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void hearthwright$existingCube(ModelPart.Cube cube,PoseStack.Pose pose,VertexConsumer buffer,int light,int overlay,int color,Operation<Void> original){
        var region=NativeModelScope.region((ModelPart)(Object)this);
        var wrapped=DeformingVertexConsumer.wrap(buffer,pose,region,NativeModelScope.motion(),NativeModelScope.maxDisplacement());
        original.call(cube,pose,wrapped,light,overlay,color);
    }
}
