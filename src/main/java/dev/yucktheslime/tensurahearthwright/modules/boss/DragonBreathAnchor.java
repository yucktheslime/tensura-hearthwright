package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightPlan;
import net.minecraft.world.phys.Vec3;

/**
 * Authoritative emitter anchor & geometric hit-detection math for Dragon Mouth vs. Humanoid Hand
 * breath casting. Synchronizes server-side ray/cone hit detection with the exact client VFX origin.
 * Pure common/server class: zero client imports.
 */
public final class DragonBreathAnchor {
    public enum AnchorKind {
        DRAGON_MOUTH("dragon_mouth", "animation.true_dragon.breath_loop"),
        HUMANOID_HANDS("humanoid_hands", "animation.humanoid_dragon.humanoid_cast_spell");

        private final String id;
        private final String primaryClipName;

        AnchorKind(String id, String primaryClipName) {
            this.id = id;
            this.primaryClipName = primaryClipName;
        }

        public String id() { return id; }
        public String primaryClipName() { return primaryClipName; }
    }

    public record AnchorPose(
        AnchorKind kind,
        Vec3 origin,
        Vec3 direction,
        float yawDeg,
        float pitchDeg
    ) {}

    /** Mouth position in the breath_loop pose of the v0.6.7 rigs, in blocks per unit visual scale. */
    public static final double DRAGON_MOUTH_FORWARD = 11.20;
    public static final double DRAGON_MOUTH_HEIGHT = 2.82;

    private DragonBreathAnchor() {}

    /**
     * Computes unit forward direction from Minecraft yaw (deg) and pitch (deg).
     */
    public static Vec3 lookDirection(float yawDeg, float pitchDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        double dx = -Math.sin(yawRad) * cosPitch;
        double dy = -Math.sin(pitchRad);
        double dz = Math.cos(yawRad) * cosPitch;
        Vec3 v = new Vec3(dx, dy, dz);
        return v.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : v.normalize();
    }

    /**
     * Computes the authoritative world-space emitter anchor for either Dragon form (mouth) or
     * Humanoid form (hands converged in front of chest).
     */
    public static AnchorPose computeAnchor(Vec3 entityPos, double eyeHeight, float headYawDeg, float pitchDeg,
                                           boolean humanoidForm, float visualScale) {
        // Existing optional / lesser-dragon callers retain their previous emitter dimensions.
        return computeAnchor(entityPos, eyeHeight, headYawDeg, pitchDeg, humanoidForm, visualScale, false);
    }

    public static AnchorPose computeAnchor(Vec3 entityPos, double eyeHeight, float headYawDeg, float pitchDeg,
                                           boolean humanoidForm, float visualScale, boolean trueDragonRig) {
        float scale = Math.max(0.3f, visualScale);
        Vec3 dir = lookDirection(headYawDeg, pitchDeg);
        if (humanoidForm) {
            // Humanoid casting: energy converges between outstretched hands in front of chest
            double forward = 0.95;
            double yOff = Math.max(0.85, eyeHeight - 0.32);
            Vec3 origin = new Vec3(
                entityPos.x + dir.x * forward,
                entityPos.y + yOff + dir.y * 0.35,
                entityPos.z + dir.z * forward
            );
            return new AnchorPose(AnchorKind.HUMANOID_HANDS, origin, dir, headYawDeg, pitchDeg);
        } else {
            // Dragon form: energy converges from chest/neck and erupts directly from jaws/mouth
            // On our own dragons the head turns with the breath (TrueDragonModel), which moves the mouth along.
            float bend = Math.max(-FlightPlan.MAX_PITCH, Math.min(FlightPlan.MAX_PITCH, pitchDeg));
            double forward = (trueDragonRig ? FlightPlan.mouthForward(bend) : 2.60) * scale;
            double yOff = trueDragonRig ? FlightPlan.mouthHeight(bend) * scale : eyeHeight - 0.15 * scale;
            // The new rig's mouth pose is in body space; pitching the ray must
            // not shorten the mouth offset or detach the muzzle from the snout.
            double yawRad = Math.toRadians(headYawDeg);
            double offsetX = trueDragonRig ? -Math.sin(yawRad) : dir.x;
            double offsetZ = trueDragonRig ? Math.cos(yawRad) : dir.z;
            Vec3 origin = new Vec3(
                entityPos.x + offsetX * forward,
                entityPos.y + yOff + (trueDragonRig ? 0.0 : dir.y * (1.25 * scale)),
                entityPos.z + offsetZ * forward
            );
            return new AnchorPose(AnchorKind.DRAGON_MOUTH, origin, dir, headYawDeg, pitchDeg);
        }
    }

    /**
     * Tests whether a target point lies inside a narrow high-compression ray (FOCUSED_DISCHARGE or STARDUST_NOVA).
     */
    public static boolean isPointInFocusedRay(AnchorPose anchor, Vec3 targetPoint, double range, double halfWidth) {
        if (anchor == null || targetPoint == null || range <= 0.0 || halfWidth <= 0.0) return false;
        Vec3 rel = targetPoint.subtract(anchor.origin());
        double along = rel.dot(anchor.direction());
        if (along < -0.5 || along > range) return false;
        Vec3 closest = anchor.origin().add(anchor.direction().scale(Math.max(0.0, along)));
        double perpDistSq = targetPoint.distanceToSqr(closest);
        // Slight smooth flare from mouth (0.75x) to tip (1.10x) matching the anime beam silhouette
        double t = Math.max(0.0, Math.min(1.0, along / range));
        double localRadius = halfWidth * (0.75 + 0.35 * t);
        return perpDistSq <= localRadius * localRadius;
    }

    /**
     * Tests whether a target point lies inside a widening anime breath cone (WIDE_SUSTAINED_BREATH).
     */
    public static boolean isPointInWideCone(AnchorPose anchor, Vec3 targetPoint, double range, double farHalfWidth) {
        if (anchor == null || targetPoint == null || range <= 0.0 || farHalfWidth <= 0.0) return false;
        Vec3 rel = targetPoint.subtract(anchor.origin());
        double along = rel.dot(anchor.direction());
        if (along < -0.4 || along > range) return false;
        Vec3 closest = anchor.origin().add(anchor.direction().scale(Math.max(0.0, along)));
        double perpDistSq = targetPoint.distanceToSqr(closest);
        double t = Math.max(0.0, Math.min(1.0, along / range));
        // Smooth monotonic cone expansion from mouth (1.05 blocks) to farHalfWidth at range
        double localRadius = 1.05 + (farHalfWidth - 1.05) * Math.pow(t, 0.88);
        return perpDistSq <= localRadius * localRadius;
    }

    public static boolean isPointInBreathVolume(AnchorPose anchor, BreathAttackMode mode, Vec3 targetPoint,
                                                double range, double halfWidth) {
        if (mode == BreathAttackMode.WIDE_SUSTAINED_BREATH) {
            return isPointInWideCone(anchor, targetPoint, range, halfWidth);
        }
        return isPointInFocusedRay(anchor, targetPoint, range, halfWidth);
    }
}
