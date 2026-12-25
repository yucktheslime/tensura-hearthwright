package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class DragonHatchlingModel extends GeoModel<DragonHatchlingEntity> {
    private static String assetElement(DragonHatchlingEntity animatable) {
        return dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonElements.normalize(animatable.getElementId());
    }

    @Override
    public ResourceLocation getModelResource(DragonHatchlingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "geo/hatchling_" + assetElement(animatable) + ".geo.json"
        );
    }

    @Override
    public ResourceLocation getTextureResource(DragonHatchlingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/hatchling_" + assetElement(animatable) + ".png"
        );
    }

    @Override
    public ResourceLocation getAnimationResource(DragonHatchlingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "animations/hatchling_" + assetElement(animatable) + ".animation.json"
        );
    }

    public static ResourceLocation glowTexture(DragonHatchlingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/hatchling_" + assetElement(animatable) + "_glow.png"
        );
    }
}
