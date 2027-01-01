package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.reptile.*;
import dev.yucktheslime.tensurahearthwright.client.LichSkinClient;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.conczin.mca.client.render.layer.SkinLayer",remap=false)
public abstract class McaReptileSkinMixin{
 @Inject(method="getSkin(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/resources/ResourceLocation;",at=@At("RETURN"),cancellable=true,remap=false)
 private void hearthwright$skin(LivingEntity entity,CallbackInfoReturnable<ResourceLocation> cir){ResourceLocation original=cir.getReturnValue(),next=ReptileSkinTextures.skin(entity,original);next=LichSkinClient.skin(entity,next);if(!java.util.Objects.equals(next,original))cir.setReturnValue(next);}
 @Inject(method="getColor(Lnet/minecraft/world/entity/LivingEntity;F)I",at=@At("RETURN"),cancellable=true,remap=false)
 private void hearthwright$tint(LivingEntity entity,float partial,CallbackInfoReturnable<Integer> cir){var l=ReptileVisuals.look(entity);if(l.kind()==ReptileVisuals.Kind.FULL_REPTILE)cir.setReturnValue(0xff000000|l.rgb());else if(LichSkinClient.active(entity))cir.setReturnValue(LichSkinClient.tint(entity,cir.getReturnValue()));}
}
