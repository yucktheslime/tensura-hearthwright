package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * 40-tick airborne stuck-velocity watchdog for True Dragons and Gale Wyverns.
 * If an airborne dragon moves less than 0.1 blocks over 40 ticks, triggers an
 * upward climb + target vector recalculation so narrow ravines/pillars never stall flight.
 */
public final class FlightStuckWatchdog {
    public static final int CHECK_WINDOW_TICKS = 40;
    public static final double MIN_MOVEMENT_BLOCKS = 0.1;

    private boolean initialized = false;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private int ticksInWindow = 0;

    public boolean tickAndCheckStuck(boolean airborne, double x, double y, double z) {
        if (!airborne) {
            reset();
            return false;
        }
        if (!initialized) {
            anchorX = x;
            anchorY = y;
            anchorZ = z;
            ticksInWindow = 0;
            initialized = true;
            return false;
        }
        ticksInWindow++;
        if (ticksInWindow < CHECK_WINDOW_TICKS) {
            return false;
        }
        double dx = x - anchorX;
        double dy = y - anchorY;
        double dz = z - anchorZ;
        double horizDistSqr = dx * dx + dz * dz;
        double totalDistSqr = horizDistSqr + dy * dy;
        double minSqr = MIN_MOVEMENT_BLOCKS * MIN_MOVEMENT_BLOCKS;

        // Reset anchor for the next 40-tick window
        anchorX = x;
        anchorY = y;
        anchorZ = z;
        ticksInWindow = 0;

        return totalDistSqr < minSqr || horizDistSqr < minSqr;
    }

    public void reset() {
        initialized = false;
        ticksInWindow = 0;
    }
}
