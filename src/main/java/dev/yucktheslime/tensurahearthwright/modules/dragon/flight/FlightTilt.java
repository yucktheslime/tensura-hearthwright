package dev.yucktheslime.tensurahearthwright.modules.dragon.flight;

/** Nose down in a dive, leaning into turns, on its back or upright in a fight. Worked out from how the body moves, the same on both sides. */
public final class FlightTilt {
    /** Nose down is positive, right wing down is positive. In degrees, with the values of the tick before for smooth drawing. */
    public float pitch, roll, lastPitch, lastRoll;
    private float side = 1;

    public void tick(boolean flying, boolean steady, DuelPath.Pose pose, double vx, double vy, double vz, float yawTurn) {
        lastPitch = pitch;
        lastRoll = roll;
        double flat = Math.hypot(vx, vz);
        float wantPitch = 0, wantRoll = 0, speed = 0.16f;
        if (flying && !steady) switch (pose) {
            case FLY, STOOP -> {
                if (flat + Math.abs(vy) > 0.12) wantPitch = clamp((float) -Math.toDegrees(Math.atan2(vy, Math.max(flat, 0.35))) * 0.9f, 72);
                wantRoll = clamp(yawTurn * 13f, 62);
                if (pose == DuelPath.Pose.STOOP) speed = 0.24f;
            }
            case TALONS -> { wantRoll = 180 * side; wantPitch = -8; speed = 0.20f; }
            // the clawing move itself already holds the body about 25 degrees up, so the two angles end up as the same upright stand
            case LOCK -> { wantPitch = -52; speed = 0.22f; }
            case LOCK_BACK -> { wantPitch = -102; wantRoll = 180 * side; speed = 0.22f; }
        }
        if (pose == DuelPath.Pose.FLY && Math.abs(roll) > 1) side = Math.signum(roll);
        pitch += (wantPitch - pitch) * speed;
        roll += (wantRoll - roll) * speed;
        if (!flying && Math.abs(pitch) + Math.abs(roll) < 0.5f) pitch = roll = 0;
    }

    public boolean level() { return pitch == 0 && roll == 0 && lastPitch == 0 && lastRoll == 0; }
    public float pitch(float partial) { return lastPitch + (pitch - lastPitch) * partial; }
    public float roll(float partial) { return lastRoll + (roll - lastRoll) * partial; }

    private static float clamp(float v, float most) { return Math.max(-most, Math.min(most, v)); }
}
