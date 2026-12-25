package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class SecondaryDragonModel extends GeoModel<SecondaryDragonEntity> {
    @Override
    public ResourceLocation getModelResource(SecondaryDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "geo/" + animatable.getSpecies() + ".geo.json"
        );
    }

    @Override
    public ResourceLocation getTextureResource(SecondaryDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/" + animatable.getSpecies() + ".png"
        );
    }

    @Override
    public ResourceLocation getAnimationResource(SecondaryDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "animations/" + animatable.getSpecies() + ".animation.json"
        );
    }

    public static ResourceLocation glowTexture(SecondaryDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/" + animatable.getSpecies() + "_glow.png"
        );
    }
}
