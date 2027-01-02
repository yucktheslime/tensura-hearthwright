package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.EntityDimensions;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Uniform height for the native MCA Jinkyung actor. The body stays the MCA villager model;
 * only a single scale is applied, so head, limbs and texture layout keep MCA proportions.
 * Default standing height is 2.5 blocks. Config range is 1.8 to 3.0 blocks.
 */
public final class HerSummonScale {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue HEIGHT;
    /** Horizontal scale relative to height, so the MCA body reads tall and slender. */
    public static final float SLIM = 0.85f;
    static {
        var b = new ModConfigSpec.Builder();
        b.comment("Jinkyung standing height in blocks. The MCA body is scaled uniformly.");
        HEIGHT = b.defineInRange("jinkyungHeight", 2.5, 1.8, 3.0);
        SPEC = b.build();
    }

    private HerSummonScale() {}

    public static float heightBlocks() {
        try {
            return HEIGHT.get().floatValue();
        } catch (RuntimeException ex) {
            return 2.5f;
        }
    }

    /** Visual height of this MCA body before our uniform scale, in blocks. */
    public static float nativeVisualHeight(VillagerEntityMCA actor) {
        float raw = actor.getRawVerticalScaleFactor();
        if (!(raw > 0.05f) || Float.isNaN(raw)) raw = 1f;
        return 2.0f * raw;
    }

    public static float factor(VillagerEntityMCA actor) {
        if (actor == null || !HerSummonModels.isJinkyung(actor.getSkin()) || actor.isBaby()) return 1f;
        float nativeH = nativeVisualHeight(actor);
        return heightBlocks() / nativeH;
    }

    public static EntityDimensions apply(VillagerEntityMCA actor, EntityDimensions base) {
        float f = factor(actor);
        if (Math.abs(f - 1f) < 0.001f) return base;
        float slim = HerSummonModels.stage(actor.getSkin()) == 1 ? SLIM : 1f;
        return base.scale(f * slim, f);
    }
}
