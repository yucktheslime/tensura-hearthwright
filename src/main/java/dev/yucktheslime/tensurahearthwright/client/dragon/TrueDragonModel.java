package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class TrueDragonModel extends GeoModel<TrueDragonEntity> {
    @Override
    public ResourceLocation getModelResource(TrueDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "geo/" + animatable.getSpecies() + ".geo.json"
        );
    }

    @Override
    public ResourceLocation getTextureResource(TrueDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/" + animatable.getSpecies() + ".png"
        );
    }

    @Override
    public ResourceLocation getAnimationResource(TrueDragonEntity animatable) {
        String animFile = "chaos".equals(animatable.getSpecies()) ? "chaos.animation.json"
            : "elemental_water".equals(animatable.getSpecies()) ? "elemental_water.animation.json" : "true_dragon.animation.json";
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "animations/" + animFile
        );
    }

    public static ResourceLocation glowTexture(TrueDragonEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
            TensuraHearthwrightMod.MOD_ID, "textures/" + animatable.getSpecies() + "_glow.png"
        );
    }

    // v0.6.7: the v0.4.2 breath pose lock is gone. breath_charge, breath_loop and breath_release now aim the
    // neck and open the jaw themselves, and BossVfxClientRenderer places the beam at that authored mouth position.
}
