package dev.yucktheslime.tensurahearthwright.client.body;

import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;


/**
 * Motion bridge for Hearthwright's covered torso geometry.
 * Uses the single unified solver when it owns Hearthwright mode, otherwise zero motion.
 * Never runs a second spring or changes the limbs, hitbox, or head.
 * - Rigid armor passes STILL (zero local flex).
 */
public record HearthwrightMotionBridge(Offset upper, Offset lower, float maxDisplacement) {
    public HearthwrightMotionBridge(Offset upper, Offset lower) { this(upper, lower, 1.8f); }

    public record Offset(float x, float y, float pitch, float roll) {
        public static final Offset NONE = new Offset(0f, 0f, 0f, 0f);
        public boolean isNone() {
            return x == 0f && y == 0f && pitch == 0f && roll == 0f;
        }
    }

    public static final HearthwrightMotionBridge STILL = new HearthwrightMotionBridge(Offset.NONE, Offset.NONE);

    public static HearthwrightMotionBridge sample(LivingEntity entity, HearthwrightBodyProfile p, float strength) {
        strength = Float.isFinite(strength) ? Mth.clamp(strength, 0f, 1f) : 1f;
        if (entity == null || strength <= 0f || !HearthwrightAgeGate.isShapeableAdult(entity)) {
            return STILL;
        }
        // v0.6.3: unified spring-damper solver drives the covered Hearthwright torso when it owns Hearthwright mode.
        if (dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.drivesHearthwrightMode(entity)) {
            var out = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.sample(entity, strength, dev.yucktheslime.tensurahearthwright.client.body.physics.NativeModelScope.partialFor(entity));
            if (!dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate.isShapeableAdult(entity)) return STILL;
            float uScale = Mth.clamp(.10f + .22f * p.build() + .18f * p.curves() + .50f * p.upperVolume(), 0f, 1f);
            float lScale = Mth.clamp(.20f + .45f * p.build() + .35f * p.curves(), 0f, 1f);
            // Upper = clothed chest/bust region (chestplate-dampened); lower = clothed hip/glute region (leggings-dampened).
            float v = out.vertical();
            float lx = out.lateral();
            float lv = out.lowerVertical();
            float llx = out.lowerLateral();
            // TH-57: visual gain raised (~2.2x upper, ~2.4x lower) and scaled by bust / hip-glute proportion
            // (default slider = 1.0, max slider 500 = up to 1.8) so the bounce reads clearly; still bounded.
            float bp = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.proportionScale(entity, true);
            float hp = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.proportionScale(entity, false);
            // TH-58: soft elastic tuning - slightly higher visual gain so the underdamped rebound reads.
            float ug = 2.7f * bp, lg = 2.9f * hp;
            Offset u = uScale > 0f ? new Offset(lx * 0.35f * uScale * ug, v * 0.45f * uScale * ug, v * 4.5f * uScale * ug, lx * 2.5f * uScale * ug) : Offset.NONE;
            Offset l = lScale > 0f ? new Offset(llx * 0.25f * lScale * lg, lv * 0.35f * lScale * lg, lv * 3.0f * lScale * lg, llx * 2.0f * lScale * lg) : Offset.NONE;
            return new HearthwrightMotionBridge(u, l, dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.settings().maxDisplacement());
        }

        // Master/mode toggle or external owner: do not run a second legacy spring.
        return STILL;
    }

    /**
     * Bounded local vertex deformation for torso rings; smoothly tapers to zero at neck,
     * waist, and hip seam so skeletal parent joints and garment seams never tear.
     */
    public float[] deform(float x, float y, float z, boolean torso) {
        if (!torso || (upper.isNone() && lower.isNone())) {
            return new float[]{x, y, z};
        }
        float u = z < 0f ? bell(y, 0f, 3.8f, 8.0f) : 0f;
        float l = z > 0f ? bell(y, 8.0f, 10.5f, 12.0f) : 0f;
        float[] out = {x, y, z};
        bend(out, upper, u, 0f, -1.9f);
        bend(out, lower, l, 8f, 2f);
        // TH-58: subtle elastic squash/stretch follow-through on the covered regions. Vertical spring motion
        // widens (squash) or narrows (stretch) the clothed bust / hip-glute cross-section; volume-ish preserving,
        // bounded to +-9%, and tapered to zero at the neck, waist and hip seam by the same bell weights.
        squash(out, upper.y(), u, -1.9f);
        squash(out, lower.y(), l, 2f);
        // Bound the final rendered displacement even after rotation/squash and proportional gain.
        float max = Math.max(0f, Math.min(2f, maxDisplacement));
        out[0]=clampDelta(x,out[0],max);
        out[1]=clampDelta(y,out[1],max);
        out[2]=clampDelta(z,out[2],max);
        return out;
    }
    private static float clampDelta(float base,float moved,float max) {
        return Float.isFinite(moved)?base+Mth.clamp(moved-base,-max,max):base;
    }

    private static void squash(float[] p, float yOffset, float weight, float pivotZ) {
        if (weight == 0f || !Float.isFinite(yOffset) || yOffset == 0f) return;
        // Negative vertical offset = compressed (landing) => widen; positive => slight stretch/narrow.
        float e = -yOffset * 0.35f;
        e = e > 0.09f ? 0.09f : (e < -0.09f ? -0.09f : e);
        float wide = 1f + e * weight;
        float tall = 1f - 0.5f * e * weight;
        p[0] = p[0] * wide;
        p[2] = pivotZ + (p[2] - pivotZ) * wide;
        // Scale around the local region center, not around the feet/world origin.
        float pivotY = pivotZ < 0f ? 3.8f : 10.5f;
        p[1] = pivotY + (p[1] - pivotY) * tall;
    }

    private static void bend(float[] p, Offset o, float weight, float pivotY, float pivotZ) {
        if (weight == 0f || o.isNone()) return;
        float x = p[0], y = p[1] - pivotY, z = p[2] - pivotZ;
        double pitch = Math.toRadians(o.pitch() * weight);
        double roll = Math.toRadians(o.roll() * weight);
        float yp = (float) (y * Math.cos(pitch) - z * Math.sin(pitch));
        float zp = (float) (y * Math.sin(pitch) + z * Math.cos(pitch));
        p[0] = (float) (x * Math.cos(roll) - yp * Math.sin(roll)) + o.x() * weight;
        p[1] = (float) (x * Math.sin(roll) + yp * Math.cos(roll)) + pivotY + o.y() * weight;
        p[2] = zp + pivotZ;
    }

    private static float bell(float y, float a, float m, float b) {
        if (y <= a || y >= b) return 0f;
        float v = y < m ? (y - a) / (m - a) : (b - y) / (b - m);
        return v * v * (3f - 2f * v);
    }
}
