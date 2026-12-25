package dev.yucktheslime.tensurahearthwright.entity.dragon;

/**
 * Ground locomotion-only debounce in game ticks, independent of FPS. Action and flight selections
 * still take priority. Never touch network, entity position, or combat state.
 */
final class DragonMovementLatch {
    private static final int ENTER_TICKS = 2, EXIT_TICKS = 4;
    private int lastTick = Integer.MIN_VALUE, candidateSince;
    private boolean stable, candidate;

    boolean update(boolean moving, int tick) {
        // First appearance, respawn, or long render gap: take current state, not a stale motion pose.
        if (lastTick == Integer.MIN_VALUE || tick < lastTick || (long) tick - lastTick > 20) {
            lastTick = candidateSince = tick;
            return stable = candidate = moving;
        }
        // Many frames in one tick must not accelerate the debounce.
        if (moving != candidate) { candidate = moving; candidateSince = tick; }
        lastTick = tick;
        if (candidate != stable && (long) tick - candidateSince >= (candidate ? ENTER_TICKS : EXIT_TICKS))
            stable = candidate;
        return stable;
    }
}
