package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.render.DynamicSkinCache;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=DynamicSkinCache.class,remap=false)
public abstract class McaJinkyungStitchedSkinMixin {
    @Inject(method="getOrCreateStitchedSkin(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/resources/ResourceLocation;",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void hearthwright$jinkyungTexture(Entity e,CallbackInfoReturnable<ResourceLocation> cir){
        if(e instanceof VillagerEntityMCA v&&HerSummonModels.SKIN.equals(v.getSkin()))cir.setReturnValue(HerSummonModels.SKIN_ID);
    }
}
