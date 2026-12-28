package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.CultivationEyeClient;
import dev.yucktheslime.tensurahearthwright.client.LichEyeClient;
import dev.yucktheslime.tensurahearthwright.client.LichSkinClient;
import net.conczin.mca.client.render.layer.FaceLayer;
import net.conczin.mca.client.resources.EyeTextureLayers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Use the exact native occupied iris mask for FULL, LEFT and RIGHT, never new eye shapes. */
@Pseudo @Mixin(targets="net.conczin.mca.client.render.layer.FaceLayer",remap=false)
public abstract class McaCultivationIrisMixin {
    @WrapOperation(method="renderFinal(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FZZ)V",
        at=@At(value="INVOKE",target="Lnet/conczin/mca/client/render/layer/FaceLayer;getOrGenerateEyeLayer(Lnet/minecraft/resources/ResourceLocation;Lnet/conczin/mca/client/resources/EyeTextureLayers$Layer;Lnet/conczin/mca/client/resources/EyeTextureLayers$Side;)Lnet/minecraft/resources/ResourceLocation;"),remap=false)
    private ResourceLocation hearthwright$maskedIris(FaceLayer<?,?> instance,ResourceLocation original,EyeTextureLayers.Layer layer,EyeTextureLayers.Side side,
        Operation<ResourceLocation> operation,PoseStack pose,MultiBufferSource buffers,int light,LivingEntity entity,float tick,boolean alpha,boolean outline){
        var source=operation.call(instance,original,layer,side);
        boolean dotFallback=layer==EyeTextureLayers.Layer.DETAILS&&LichEyeClient.colored(entity)
            &&LichEyeClient.emptyNativeIris(operation.call(instance,original,EyeTextureLayers.Layer.IRIS,EyeTextureLayers.Side.FULL));
        var lich=LichEyeClient.layer(source,entity,layer,dotFallback);
        if(!java.util.Objects.equals(lich,source))return lich;
        return layer==EyeTextureLayers.Layer.IRIS?CultivationEyeClient.iris(source,CultivationEyeClient.effect(entity)):source;
    }
    @WrapOperation(method="renderFinal(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FZZ)V",
        at=@At(value="INVOKE",target="Lnet/conczin/mca/client/render/layer/FaceLayer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/HumanoidModel;ILnet/minecraft/resources/ResourceLocation;IZZ)V"),remap=false)
    private void hearthwright$irisLight(FaceLayer<?,?> instance,PoseStack pose,MultiBufferSource buffers,int light,HumanoidModel<?> model,int color,
        ResourceLocation texture,int overlay,boolean alpha,boolean outline,Operation<Void> operation){
        operation.call(instance,pose,buffers,LichEyeClient.light(texture,CultivationEyeClient.light(texture,light)),model,LichEyeClient.tint(texture,color),texture,overlay,alpha,outline);
    }
    @Inject(method="clearGeneratedEyeTextureCache()V",at=@At("HEAD"),remap=false)
    private static void hearthwright$clearEffects(CallbackInfo ci){CultivationEyeClient.clear();LichEyeClient.clear();LichSkinClient.clear();}
}
