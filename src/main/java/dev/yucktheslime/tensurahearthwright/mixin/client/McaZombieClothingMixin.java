package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.UndeadVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Use MCA's own corresponding tattered zombie clothing counterpart if present.
 * Immersive-library/custom outfits and burnt textures fall back unchanged. */
@Pseudo
@Mixin(targets = "net.conczin.mca.client.render.layer.ClothingLayer", remap = false)
public abstract class McaZombieClothingMixin {
    @Inject(method = "getSkin(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/resources/ResourceLocation;",
        at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void hearthwright$nativeZombieWardrobe(LivingEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
        if (!UndeadVisuals.zombie(entity)) return;
        ResourceLocation original = cir.getReturnValue();
        if (original == null || !original.getNamespace().equals("mca")
                || !original.getPath().startsWith("skins/clothing/normal/")) return;
        ResourceLocation replacement = ResourceLocation.fromNamespaceAndPath("mca",
            original.getPath().replace("skins/clothing/normal/", "skins/clothing/zombie/"));
        if (Minecraft.getInstance().getResourceManager().getResource(replacement).isPresent()) {
            cir.setReturnValue(replacement);
        }
    }
}
