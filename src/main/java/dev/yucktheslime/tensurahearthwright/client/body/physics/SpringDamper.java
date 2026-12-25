package dev.yucktheslime.tensurahearthwright.client.body.physics;

/**
 * v0.6.3 deterministic, frame-rate-independent damped harmonic oscillator (semi-implicit Euler
 * with fixed-size substeps, dt clamping, and NaN/Inf guards).
 *
 * Pure Java: no Minecraft types, so it is unit-testable and cannot leak client classes.
 * Equation: x'' = -k * (x - target) - c * x' + drive
 */
public final class SpringDamper {
    public static final float MAX_DT_SECONDS = 0.25f;
    public static final float SUBSTEP_SECONDS = 1f / 120f;
    public static final int MAX_SUBSTEPS = 64;

    private float position;
    private float velocity;

    public float position() { return position; }
    public float velocity() { return velocity; }

    public void reset() {
        position = 0f;
        velocity = 0f;
    }

    public void set(float pos, float vel) {
        position = finite(pos) ? pos : 0f;
        velocity = finite(vel) ? vel : 0f;
    }

    /** Adds an instantaneous velocity impulse (e.g. landing). */
    public void impulse(float dv, float maxDisplacement) {
        if (!finite(dv)) return;
        velocity += dv;
        guard(maxDisplacement);
    }

    /**
     * Advances the oscillator by dt seconds toward {@code target} under external {@code drive}.
     * Non-finite inputs are ignored safely; the state is always finite and bounded afterwards.
     */
    public void step(float dt, float stiffness, float damping, float target, float drive, float maxDisplacement) {
        if (!finite(dt) || dt <= 0f) return;
        if (!finite(stiffness) || !finite(damping) || !finite(target) || !finite(drive)) {
            guard(maxDisplacement);
            return;
        }
        float k = clamp(stiffness, 1f, 400f);
        float c = clamp(damping, 0.1f, 80f);
        float max = finite(maxDisplacement) ? clamp(maxDisplacement, 0f, 4f) : 1f;
        float remaining = Math.min(dt, MAX_DT_SECONDS);
        int steps = Math.max(1, Math.min(MAX_SUBSTEPS, (int) Math.ceil(remaining / SUBSTEP_SECONDS)));
        float h = remaining / steps;
        for (int i = 0; i < steps; i++) {
            float accel = -k * (position - target) - c * velocity + drive;
            velocity += accel * h;          // semi-implicit Euler: update velocity first
            position += velocity * h;
            if (!finite(position) || !finite(velocity)) {
                reset();
                return;
            }
            if (position > max) { position = max; if (velocity > 0f) velocity = 0f; }
            if (position < -max) { position = -max; if (velocity < 0f) velocity = 0f; }
        }
        guard(max);
    }

    private void guard(float maxDisplacement) {
        if (!finite(position) || !finite(velocity)) {
            reset();
            return;
        }
        float max = finite(maxDisplacement) ? clamp(maxDisplacement, 0f, 4f) : 1f;
        position = clamp(position, -max, max);
        velocity = clamp(velocity, -200f, 200f);
    }

    public boolean isSettled(float epsilon) {
        return Math.abs(position) <= epsilon && Math.abs(velocity) <= epsilon;
    }

    public static boolean finite(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
