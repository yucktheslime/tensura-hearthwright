package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.hersummon.HerSummonVfxClient;
import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungModelLayer;
import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungCombatAnimator;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppress normal displayed equipment only during a visual cue. The actual inventory is untouched. */
@Mixin(ItemInHandLayer.class)
public abstract class McaJinkyungItemLayerMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true,require=1)
    private void hearthwright$virtualProp(PoseStack pose,MultiBufferSource buffer,int light,LivingEntity e,float limb,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci){
        if(e instanceof VillagerEntityMCA actor&&HerSummonModels.isJinkyung(actor.getSkin())&&JinkyungModelLayer.ready()&&JinkyungCombatAnimator.showProp(HerSummonVfxClient.current(actor.getId())))ci.cancel();
    }
}
