package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.render.layer.SkinLayer;
import net.conczin.mca.client.render.layer.VillagerLayer;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The authored full-body texture contains its own clothes, face and hair.
 * Suppress only the random native decorative texture layers on this exact marker;
 * native humanoid body, animations, armor and held-item rendering remain unchanged. */
@Mixin(value=VillagerLayer.class,remap=false)
public abstract class McaJinkyungLayerMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hearthwright$jinkyungLayer(PoseStack pose,MultiBufferSource buffer,int light,LivingEntity e,float limb,float speed,float tick,float age,float yaw,float pitch,CallbackInfo ci){
        if(e instanceof VillagerEntityMCA v&&HerSummonModels.isJinkyung(v.getSkin())){
            // Stage 1 uses the native MCA skin layer and body. Decorative clothing/hair layers stay off
            // so the authored MCA-format skin is what shows. Later stages keep the previous custom mesh.
            if(HerSummonModels.stage(v.getSkin())==1){
                if(!((Object)this instanceof SkinLayer))ci.cancel();
            }else if(dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer.ready()||!((Object)this instanceof SkinLayer)){
                ci.cancel();
            }
        }
    }
}
