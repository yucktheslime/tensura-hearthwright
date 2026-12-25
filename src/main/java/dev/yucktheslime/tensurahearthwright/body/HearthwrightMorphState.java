package dev.yucktheslime.tensurahearthwright.body;

import static dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile.*;

/**
 * Saved morph & outfit-fit resolution for the Hearthwright renderer.
 * Rigid armor fits the exact same resolved profile with zero local flex.
 */
public record HearthwrightMorphState(
        HearthwrightBodyProfile minimum,
        HearthwrightBodyProfile maximum,
        float weight,
        float motionAmount,
        OutfitFit outfitFit) {

    public static final int SCHEMA = 1;

    public enum OutfitFit {
        CLOTHED(.85f, true),
        PADDED(1.0f, true),
        RIGID_ARMOR(1.25f, false);

        public final float clearance;
        public final boolean flexible;

        OutfitFit(float clearance, boolean flexible) {
            this.clearance = clearance;
            this.flexible = flexible;
        }

        public static OutfitFit read(String s) {
            if (s != null) {
                try {
                    return valueOf(s);
                } catch (IllegalArgumentException ignored) {}
            }
            return CLOTHED;
        }
    }

    public static final HearthwrightMorphState DEFAULT =
            new HearthwrightMorphState(Preset.SLIM.profile, Preset.THICK.profile, .5f, 1f, OutfitFit.CLOTHED);

    public HearthwrightMorphState {
        if (minimum == null) minimum = DEFAULT.minimum;
        if (maximum == null) maximum = DEFAULT.maximum;
        weight = unit(weight, .5f);
        motionAmount = unit(motionAmount, 1f);
        if (outfitFit == null) outfitFit = OutfitFit.CLOTHED;
    }

    private static float unit(float x, float fallback) {
        return Float.isFinite(x) ? Math.max(0f, Math.min(1f, x)) : fallback;
    }

    public static HearthwrightBodyProfile blend(HearthwrightBodyProfile a, HearthwrightBodyProfile b, float t) {
        float u = unit(t, .5f);
        return new HearthwrightBodyProfile(
                lerp(a.build(), b.build(), u),
                lerp(a.curves(), b.curves(), u),
                lerp(a.waist(), b.waist(), u),
                lerp(a.hips(), b.hips(), u),
                lerp(a.upperVolume(), b.upperVolume(), u),
                lerp(a.upperAngle(), b.upperAngle(), u),
                lerp(a.chestSize(), b.chestSize(), u),
                lerp(a.extendedUpperVolume(), b.extendedUpperVolume(), u),
                lerp(a.hipDepth(), b.hipDepth(), u),
                lerp(a.thighFullness(), b.thighFullness(), u),
                lerp(a.upperFrontWidth(), b.upperFrontWidth(), u),
                lerp(a.legFullness(), b.legFullness(), u));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public HearthwrightBodyProfile resolve() {
        return blend(minimum, maximum, weight);
    }

    public record Resolved(
            HearthwrightBodyProfile profile,
            Geometry geometry,
            float motionStrength,
            OutfitFit outfitFit,
            float innerDilation,
            float outerWearDilation,
            float armorDilation) {}

    public Resolved build() {
        HearthwrightBodyProfile p = resolve();
        Geometry g = p.geometry();
        float effectiveMotion = outfitFit.flexible ? motionAmount : 0f;
        float inner = 0.0f;
        float outer = 0.18f * outfitFit.clearance;
        float armor = 0.32f * outfitFit.clearance;
        return new Resolved(p, g, effectiveMotion, outfitFit, inner, outer, armor);
    }
}
