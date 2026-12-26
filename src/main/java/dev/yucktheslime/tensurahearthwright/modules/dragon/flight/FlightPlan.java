package dev.yucktheslime.tensurahearthwright.modules.dragon.flight;

/** The numbers behind flying, walking and aiming. No Minecraft in here, so it can be tested on its own. */
public final class FlightPlan {
    /** Mouth of the breath pose, measured from the head joint, in blocks at scale 1. */
    public static final double HEAD_FORWARD = 8.465, HEAD_HEIGHT = 4.17, MOUTH_AHEAD = 2.735, MOUTH_BELOW = 1.35;
    /** The steepest a dragon can point its head up or down, in degrees. */
    public static final float MAX_PITCH = 50f;

    private FlightPlan() {}

    /** Where the mouth is in front of the feet when the head points down by this many degrees. */
    public static double mouthForward(double pitch) {
        double p = Math.toRadians(pitch);
        return HEAD_FORWARD + MOUTH_AHEAD * Math.cos(p) - MOUTH_BELOW * Math.sin(p);
    }

    /** And how high it is. */
    public static double mouthHeight(double pitch) {
        double p = Math.toRadians(pitch);
        return HEAD_HEIGHT - MOUTH_AHEAD * Math.sin(p) - MOUTH_BELOW * Math.cos(p);
    }

    /**
     * The pitch that points the breath at something this far in front of the feet and this high above them. The head moves the mouth while it
     * turns, so it is worked out in a few rounds. NaN when the target is too close or too steep to breathe on.
     */
    public static double aimPitch(double ahead, double above, double scale) {
        double pitch = 0, off = 0;
        for (int i = 0; i < 40; i++) {
            double f = ahead - mouthForward(pitch) * scale, y = above - mouthHeight(pitch) * scale;
            if (f < 1.0) return Double.NaN;
            double next = -Math.toDegrees(Math.atan2(y, f));
            off = next - pitch;
            pitch += off * 0.35;
        }
        return Math.abs(pitch) <= MAX_PITCH && Math.abs(off) < 0.5 ? pitch : Double.NaN;
    }

    /** How far the breath has to travel, or infinity when it can't be aimed. */
    public static double breathDistance(double ahead, double above, double scale) {
        double pitch = aimPitch(ahead, above, scale);
        if (Double.isNaN(pitch)) return Double.POSITIVE_INFINITY;
        return Math.hypot(ahead - mouthForward(pitch) * scale, above - mouthHeight(pitch) * scale);
    }

    /** Turns towards a direction, never more than this many degrees at once. */
    public static float turn(float from, float to, float most) {
        float d = (to - from) % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return from + Math.max(-most, Math.min(most, d));
    }

    /** One step of flying: speeds up and slows down smoothly, and brakes when it gets close. */
    public static double[] steer(double vx, double vy, double vz, double dx, double dy, double dz, double top, double grip) {
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double want = Math.min(top, far * 0.2), k = far < 1e-6 ? 0 : want / far;
        return new double[] {vx + (dx * k - vx) * grip, vy + (dy * k - vy) * grip, vz + (dz * k - vz) * grip};
    }

    /** The next point to fly to on the circle, always a little ahead of where it is now. Returns x and z from the centre. */
    public static double[] around(double fromX, double fromZ, int side, double radius) {
        double angle = Math.atan2(fromZ, fromX) + side * 0.45;
        return new double[] {Math.cos(angle) * radius * 1.1, Math.sin(angle) * radius * 1.1};
    }

    /** How far out a dragon circles: far enough that its breath can still point at the target. */
    public static double circleRadius(double scale) { return Math.max(12.0, 18.0 * scale); }

    /** Breath grows with the dragon: this much thicker, and this much longer, than on a dragon of size 1. */
    public static double breathWidth(double scale) { return Math.max(0.6, Math.min(3.0, 1.5 * scale)); }

    public static double breathLength(double scale) { return Math.max(0.6, Math.min(2.0, 1.05 * scale)); }

    /** A dogfight goes round and round: chase, dive at each other, claws locked and spinning down, break apart. */
    public enum Duel { CHASE, CLASH, LOCK, BREAK }

    public static final int DUEL_ROUND = 260;

    /** Both dragons read the same clock, so they do the same thing at the same moment. */
    public static Duel duel(long clock) {
        long t = Math.floorMod(clock, (long) DUEL_ROUND);
        return t < 150 ? Duel.CHASE : t < 180 ? Duel.CLASH : t < 230 ? Duel.LOCK : Duel.BREAK;
    }

    public static double circleHeight(double scale) { return Math.max(6.0, 6.5 * scale); }
}
