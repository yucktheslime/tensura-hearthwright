package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.CommonVillagerModel;
import net.conczin.mca.client.render.layer.SkinLayer;
import net.conczin.mca.client.render.layer.VillagerLayer;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The authored full-body MCA skins contain their own clothes, face and hair.
 * Keep SkinLayer active and suppress only random decorative layers on Jinkyung stages 1-9 and Maina costume. */
@Mixin(value=VillagerLayer.class,remap=false)
public abstract class McaJinkyungLayerMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hearthwright$jinkyungLayer(PoseStack pose,MultiBufferSource buffer,int light,LivingEntity e,float limb,float speed,float tick,float age,float yaw,float pitch,CallbackInfo ci){
        VillagerLike<?> v = e instanceof VillagerLike<?> vl ? vl : CommonVillagerModel.getVillager(e);
        if(v != null && HerSummonModels.isAuthoredSkin(v.getSkin())){
            if(!((Object)this instanceof SkinLayer)) ci.cancel();
        }
    }
}
