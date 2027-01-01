package dev.yucktheslime.tensurahearthwright.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;

import java.lang.reflect.Method;

/** Client only: the hair color MCA really draws (rainbow trait, then dye, then genetics), as in MCA's HairLayer. */
final class McaHairColor {
    /** MCA hair textures are light grey, so the drawn hair is a little darker than the color itself. */
    private static final int HAIR_TEXTURE = 215;
    private static boolean probed;
    private static Method getVillager,getTraits, hasTrait, getHairDye, getGenetics, getGene, paletteColor;
    private static Object rainbow, albinism, eumelanin, pheomelanin, hairPalette;

    private McaHairColor() {}

    private static void probe() {
        if (probed) return;
        probed = true;
        try {
            Class<?> like = Class.forName("net.conczin.mca.entity.VillagerLike");
            Class<?> traits = Class.forName("net.conczin.mca.entity.ai.Traits");
            Class<?> trait = Class.forName("net.conczin.mca.entity.ai.Traits$Trait");
            Class<?> genetics = Class.forName("net.conczin.mca.entity.ai.Genetics");
            Class<?> gene = Class.forName("net.conczin.mca.entity.ai.Genetics$GeneType");
            Class<?> palette = Class.forName("net.conczin.mca.client.resources.ColorPalette");
            Class<?> common = Class.forName("net.conczin.mca.client.model.CommonVillagerModel");
            getVillager = common.getMethod("getVillager",Entity.class);
            getTraits = like.getMethod("getTraits");
            hasTrait = traits.getMethod("hasTrait", trait);
            getHairDye = like.getMethod("getHairDye");
            getGenetics = like.getMethod("getGenetics");
            getGene = genetics.getMethod("getGene", gene);
            rainbow = traits.getField("RAINBOW").get(null);
            albinism = traits.getField("ALBINISM").get(null);
            eumelanin = genetics.getField("EUMELANIN").get(null);
            pheomelanin = genetics.getField("PHEOMELANIN").get(null);
            hairPalette = palette.getField("HAIR").get(null);
            paletteColor = palette.getMethod("getColor", float.class, float.class, float.class);
        } catch (Throwable t) {
            paletteColor = null;
        }
    }

    static int rgb(LivingEntity villager, float partialTick, int fallback) {
        probe();
        if (paletteColor == null) return fallback;
        try {
            // The same client-side VillagerLike instance MCA uses, including its Villager-mode player data.
            Object mca=getVillager.invoke(null,villager);
            if(mca==null)return fallback;
            Object traits = getTraits.invoke(mca);
            if ((Boolean) hasTrait.invoke(traits, rainbow)) return onTexture(rainbowColor(villager, partialTick));
            int dye = (Integer) getHairDye.invoke(mca);
            if (dye != 0xFF000000) return onTexture(dye);
            float k = (Boolean) hasTrait.invoke(traits, albinism) ? 0.1f : 1f;
            Object genes = getGenetics.invoke(mca);
            return onTexture((Integer) paletteColor.invoke(hairPalette,
                    (Float) getGene.invoke(genes, eumelanin) * k, (Float) getGene.invoke(genes, pheomelanin) * k, 0f));
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static int rainbowColor(LivingEntity e, float partialTick) {
        int n = Math.abs(e.tickCount) / 25 + e.getId(), count = DyeColor.values().length;
        float t = (Math.abs(e.tickCount) % 25 + partialTick) / 25f;
        int a = DyeColor.byId(n % count).getTextureDiffuseColor(), b = DyeColor.byId((n + 1) % count).getTextureDiffuseColor();
        return mix(a, b, t, 16) | mix(a, b, t, 8) | mix(a, b, t, 0);
    }

    private static int mix(int a, int b, float t, int shift) {
        int x = (a >> shift) & 255, y = (b >> shift) & 255;
        return Math.round(x + (y - x) * t) << shift;
    }

    static int onTexture(int c) {
        return ((c >> 16) & 255) * HAIR_TEXTURE / 255 << 16 | ((c >> 8) & 255) * HAIR_TEXTURE / 255 << 8 | (c & 255) * HAIR_TEXTURE / 255;
    }
}
