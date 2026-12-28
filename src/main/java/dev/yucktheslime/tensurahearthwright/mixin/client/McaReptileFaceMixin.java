package dev.yucktheslime.tensurahearthwright.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="net.conczin.mca.client.render.layer.FaceLayer",remap=false)
public abstract class McaReptileFaceMixin{
 @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true,remap=false)
 private void hearthwright$face(PoseStack pose,MultiBufferSource buffer,int light,LivingEntity e,float a,float b,float c,float d,float f,float g,CallbackInfo ci){if(ReptileVisuals.full(e))ci.cancel();}
}
