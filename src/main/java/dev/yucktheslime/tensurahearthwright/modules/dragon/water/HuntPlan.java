package dev.yucktheslime.tensurahearthwright.modules.dragon.water;

import net.minecraft.world.phys.Vec3;

/** Flight plan for hunting like an osprey: climb, hang, dive, grab, carry up while biting, then slam. No world access, so it can be tested alone. */
final class HuntPlan {
    enum Phase { CLIMB, HOVER, STOOP, CHASE, CARRY, SLAM, REST }
    enum Event { NONE, SCREAM, GRAB, BITE, SLAMMED, DROP }

    static final double HEIGHT = 26, CLIMB_SPEED = 0.95, STOOP_SPEED = 2.0, CHASE_SPEED = 0.95, CARRY_SPEED = 0.6, SLAM_SPEED = 1.9;
    static final int REST_TICKS = 120, BITE_EVERY = 24;

    Phase phase = Phase.CLIMB;
    int time;
    Vec3 velocity = Vec3.ZERO;
    /** Where the catch gets slammed. Null until the slam starts. */
    Vec3 slam;

    boolean holding() { return phase == Phase.CARRY || phase == Phase.SLAM; }

    private void go(Phase next) { phase = next; time = 0; }

    /**
     * @param grab    where the claws must get to
     * @param surface top of the water above the prey
     * @param blocked the last move ran into something
     * @param spot    the ground or water to slam onto, null when there is nothing below
     * @param wet     the dragon is in the water
     */
    Event step(Vec3 me, Vec3 grab, double surface, double reach, boolean blocked, boolean wet, Vec3 spot) {
        time++;
        Vec3 to = grab.subtract(me);
        switch (phase) {
            case CLIMB -> {
                double flat = Math.sqrt(to.x * to.x + to.z * to.z), back = Math.min(1, 14 / Math.max(0.01, flat)); // comes in at a slant
                Vec3 goal = new Vec3(grab.x - to.x * back, Math.max(surface, grab.y) + HEIGHT, grab.z - to.z * back);
                steer(goal.subtract(me), CLIMB_SPEED, 0.12);
                if (goal.distanceTo(me) < 4 || time > 160 || (blocked && time > 15)) { go(Phase.HOVER); return Event.SCREAM; }
            }
            case HOVER -> {
                velocity = velocity.scale(0.8);
                if (time >= 14) go(Phase.STOOP);
            }
            case STOOP -> {
                steer(to, Math.min(STOOP_SPEED, 0.7 + time * 0.09), 0.45);
                if (to.length() < reach) { go(Phase.CARRY); return Event.GRAB; }
                if (time > 80 || (wet && me.y < surface - 5) || (blocked && time > 5)) go(Phase.CHASE);
            }
            case CHASE -> { // the prey went deep: swim after it
                steer(to, CHASE_SPEED, 0.2);
                if (to.length() < reach) { go(Phase.CARRY); return Event.GRAB; }
                if (time > 200) go(Phase.REST);
            }
            case CARRY -> {
                Vec3 on = new Vec3(velocity.x, 0, velocity.z);
                on = on.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : on.normalize();
                steer(new Vec3(on.x * 0.45, 1, on.z * 0.45), CARRY_SPEED, 0.15);
                if (me.y > surface + 22 || time > 110 || (blocked && time > 20)) {
                    slam = spot;
                    if (spot == null) { go(Phase.REST); return Event.DROP; }
                    go(Phase.SLAM);
                } else if (time % BITE_EVERY == 12) return Event.BITE;
            }
            case SLAM -> {
                steer(slam.subtract(me), Math.min(SLAM_SPEED, 0.6 + time * 0.1), 0.45);
                if (slam.distanceTo(me) < 2.4 || me.y <= slam.y + 0.5 || (blocked && time > 3) || time > 90) { go(Phase.REST); velocity = new Vec3(0, 0.25, 0); return Event.SLAMMED; }
            }
            case REST -> { if (time > REST_TICKS) go(Phase.CLIMB); }
        }
        return Event.NONE;
    }

    /** Turns toward the goal instead of snapping to it, and never overshoots. */
    private void steer(Vec3 to, double speed, double turn) {
        double far = to.length();
        Vec3 want = far < 1e-3 ? Vec3.ZERO : to.scale(Math.min(speed, far) / far);
        velocity = velocity.scale(1 - turn).add(want.scale(turn));
        if (velocity.length() > speed) velocity = velocity.normalize().scale(speed);
    }
}
