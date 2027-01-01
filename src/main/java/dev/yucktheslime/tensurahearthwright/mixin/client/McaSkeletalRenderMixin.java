package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.UndeadVisuals;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA 7.7.36 Face/HairLayer.render call super.render; preserve the common animation/copy step,
 * and skip human flesh/face/hair and the cosmetic wardrobe shell. Real equipment keeps its original passes. */
@Pseudo
@Mixin(targets = "net.conczin.mca.client.render.layer.VillagerLayer", remap = false)
public abstract class McaSkeletalRenderMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/conczin/mca/client/render/layer/VillagerLayer;renderFinal(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FZZ)V", remap = false),
        cancellable = true, require = 0, remap = false)
    private void hearthwright$skipFleshyPasses(PoseStack pose, MultiBufferSource buffers, int light,
            LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        String layer = ((Object)this).getClass().getName();
        if (layer.equals("net.conczin.mca.client.render.layer.ClothingLayer")) {
            if (dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.hideCosmeticClothes(UndeadVisuals.kind(entity)))
                ci.cancel();
            return;
        }
        if (layer.equals("net.conczin.mca.client.render.layer.SkinLayer")
                || layer.equals("net.conczin.mca.client.render.layer.FaceLayer")
                || layer.equals("net.conczin.mca.client.render.layer.HairLayer")) {
            if (UndeadVisuals.skeletal(entity) || layer.equals("net.conczin.mca.client.render.layer.HairLayer") && dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.full(entity)) ci.cancel();
        }
    }
}
