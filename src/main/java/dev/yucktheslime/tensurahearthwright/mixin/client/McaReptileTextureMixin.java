package dev.yucktheslime.tensurahearthwright.mixin.client;
import dev.yucktheslime.tensurahearthwright.client.reptile.ReptileSkinTextures;
import dev.yucktheslime.tensurahearthwright.client.LichSkinClient;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.conczin.mca.client.render.layer.VillagerLayer",remap=false)
public abstract class McaReptileTextureMixin{
 @Inject(method="canUse(Lnet/minecraft/resources/ResourceLocation;)Z",at=@At("HEAD"),cancellable=true,remap=false)
 private void hearthwright$dynamic(ResourceLocation id,CallbackInfoReturnable<Boolean> cir){if(ReptileSkinTextures.registered(id)||LichSkinClient.registered(id))cir.setReturnValue(true);}
}
