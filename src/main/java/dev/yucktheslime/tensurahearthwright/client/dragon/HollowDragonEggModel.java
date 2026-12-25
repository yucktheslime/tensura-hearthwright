package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class HollowDragonEggModel extends GeoModel<HollowDragonEggEntity> {
    @Override
    public ResourceLocation getModelResource(HollowDragonEggEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "geo/egg_" + animatable.getElementId() + ".geo.json"
        );
    }

    @Override
    public ResourceLocation getTextureResource(HollowDragonEggEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/egg_" + animatable.getElementId() + ".png"
        );
    }

    @Override
    public ResourceLocation getAnimationResource(HollowDragonEggEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "animations/dragon_egg.animation.json"
        );
    }

    public static ResourceLocation glowTexture(HollowDragonEggEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/egg_" + animatable.getElementId() + "_glow.png"
        );
    }
}
