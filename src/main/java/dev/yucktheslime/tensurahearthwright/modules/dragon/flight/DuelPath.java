package dev.yucktheslime.tensurahearthwright.modules.dragon.flight;

/**
 * How two dragons fight in the air, taken from falcons and eagles: one hunts, the other weaves and banks away; the hunter climbs above, folds its
 * wings and dives; the hunted one rolls on its back and shows its claws; they lock and fall, whirling round each other; then they tear apart, pull
 * up, and the hunted one becomes the hunter. No Minecraft in here, so it can be tested and drawn on its own.
 */
public final class DuelPath {
    public enum Part { CHASE, CLIMB, STOOP, LOCK, BREAK }
    /** What the body does: normal flight, wings folded in a dive, on its back with the claws up, or upright with claws locked. The one that rolled over
     *  stays rolled: nose up and belly to the other, but heading away from it (LOCK_BACK). */
    public enum Pose { FLY, STOOP, TALONS, LOCK, LOCK_BACK }

    public static final int CHASE = 110, CLIMB = 70, STOOP = 60, LOCK = 62, BREAK = 34;

    public static final class Flyer {
        public double x, y, z, vx, vy, vz, size = 1.35, floor;
        public float yaw;
        public Pose pose = Pose.FLY;
        /** How fast it may turn its body this tick, in degrees. */
        public float turn = 6;
        /** False for dragons whose model can't be turned on its back. */
        public boolean rolls = true;
        /** Set in the tick in which its claws strike. */
        public boolean strikes;

        double speed() { return Math.sqrt(vx * vx + vy * vy + vz * vz); }
    }

    public Part part = Part.CHASE;
    public int time;
    public boolean firstHunts;
    private double centerX, centerZ, path, spin;
    private boolean placed;

    public DuelPath(boolean firstHunts) { this.firstHunts = firstHunts; }

    /** Where they circle. Moved when the fight is taken elsewhere. */
    public void around(double x, double z) { centerX = x; centerZ = z; placed = true; }

    public double centerX() { return centerX; }
    public double centerZ() { return centerZ; }

    private void next(Part p) { part = p; time = 0; }

    /** One tick for both. Sets their speed, heading and pose; the caller moves them. */
    public void step(Flyer a, Flyer b) {
        Flyer hunter = firstHunts ? a : b, prey = firstHunts ? b : a;
        double size = Math.max(a.size, b.size), floor = Math.max(a.floor, b.floor);
        if (!placed) { around((a.x + b.x) / 2, (a.z + b.z) / 2); path = nearest(prey, size); }
        a.strikes = b.strikes = false;
        a.pose = b.pose = Pose.FLY;
        a.turn = b.turn = 6;
        time++;
        double dx = prey.x - hunter.x, dy = prey.y - hunter.y, dz = prey.z - hunter.z, far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        switch (part) {
            case CHASE -> {
                weave(prey, size, floor, 1.0);
                double[] back = flat(prey);
                fly(hunter, prey.x - back[0] * 13 * size, prey.y + 3 * size, prey.z - back[1] * 13 * size, 1.25, 0.09);
                if (time > CHASE && far < 60 * size) next(Part.CLIMB);
                else if (time > CHASE * 3) next(Part.CLIMB);
            }
            case CLIMB -> {
                weave(prey, size, floor, 0.8);
                double[] back = flat(prey);
                double high = 24 * size;
                fly(hunter, prey.x - back[0] * 15 * size, prey.y + high, prey.z - back[1] * 15 * size, 1.45, 0.10);
                if (hunter.y > prey.y + high * 0.75 && time > 20 || time > CLIMB) next(Part.STOOP);
            }
            case STOOP -> {
                double lead = Math.min(12, far / 2.4);
                hunter.pose = Pose.STOOP;
                hunter.turn = 9;
                fly(hunter, prey.x + prey.vx * lead, prey.y + prey.vy * lead, prey.z + prey.vz * lead, 2.5, time < 8 ? 0.10 : 0.22);
                if (far < 24 * size) { // on its back, claws up, looking at what comes down
                    if (prey.rolls) prey.pose = Pose.TALONS;
                    prey.vx *= 0.97; prey.vz *= 0.97; prey.vy += (0.05 - prey.vy) * 0.1;
                } else weave(prey, size, floor, 0.75);
                if (far < 9.5 * size) {
                    hunter.strikes = prey.strikes = true;
                    spin = Math.atan2(hunter.z - prey.z, hunter.x - prey.x);
                    next(Part.LOCK);
                } else if (time > STOOP) next(Part.BREAK); // missed: it shoots past and pulls up
            }
            case LOCK -> {
                double mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2, mz = (a.z + b.z) / 2;
                double k = Math.min(1, time / 12.0), low = my - floor;
                spin += 0.05 + 0.13 * k; // the whirl builds up
                double r = 4.6 * size, fall = low > 14 * size ? -0.25 - 0.55 * k : Math.max(-0.8, -0.08 * Math.max(0, low - 8 * size)), ease = 0.25 + 0.55 * k;
                double carryX = (a.vx + b.vx) / 2 * 0.9, carryZ = (a.vz + b.vz) / 2 * 0.9;
                hold(hunter, mx + Math.cos(spin) * r, my, mz + Math.sin(spin) * r, carryX, fall, carryZ, ease, prey, false);
                hold(prey, mx - Math.cos(spin) * r, my, mz - Math.sin(spin) * r, carryX, fall, carryZ, ease, hunter, true);
                hunter.strikes = time % 14 == 0;
                prey.strikes = time % 14 == 7;
                if (time > LOCK || low < 9 * size && time > 16) next(Part.BREAK);
            }
            case BREAK -> {
                double out = Math.hypot(dx, dz) < 0.1 ? 1 : Math.hypot(dx, dz), ox = dx / out, oz = dz / out;
                double k = Math.min(1, time / (double) BREAK);
                // flung apart sideways, still falling a little, then both pull up hard
                double side = 0.7, up = Math.max(-0.35 + 1.5 * k, (9 * size - Math.min(a.y, b.y) + floor) * 0.05);
                push(prey, ox - oz * side, up, oz + ox * side, 1.15);
                push(hunter, -ox - (-oz) * side, up, -oz + (-ox) * side, 1.15);
                a.turn = b.turn = 11;
                if (time > BREAK) { firstHunts = !firstHunts; path = nearest(hunter, size); next(Part.CHASE); }
            }
        }
        for (Flyer f : new Flyer[] {a, b}) {
            double least = f.floor + (part == Part.LOCK ? 6 : 9) * f.size;
            if (f.y < least) f.vy = Math.max(f.vy, Math.min(0.6, (least - f.y) * 0.12));
            if (part != Part.LOCK && f.vx * f.vx + f.vz * f.vz > 0.01 && f.pose != Pose.TALONS) f.yaw = FlightPlan.turn(f.yaw, heading(f.vx, f.vz), f.turn);
            if (f.pose == Pose.TALONS) f.yaw = FlightPlan.turn(f.yaw, heading(f.vx, f.vz), 2);
        }
    }

    // ---- the ways to fly

    private double[] spot(double at, double size) {
        double r = 27 * size;
        return new double[] {centerX + Math.cos(at) * r, centerZ + Math.sin(2 * at) * r * 0.62};
    }

    /** Along a lying eight, up and down on the way: always in a turn, first to one side, then to the other. */
    private void weave(Flyer f, double size, double floor, double speed) {
        double[] now = spot(path, size), ahead = spot(path + 0.02, size);
        double step = Math.hypot(ahead[0] - now[0], ahead[1] - now[1]) / 0.02, behind = Math.hypot(now[0] - f.x, now[1] - f.z);
        path += speed / step * (behind > 22 * size ? 0.25 : behind < 9 * size ? 1.5 : 1);
        double[] to = spot(path, size);
        fly(f, to[0], floor + 24 + 7 * size + Math.sin(path * 3) * 7 * size, to[1], speed * 1.12, 0.11);
    }

    private double nearest(Flyer f, double size) {
        double best = 0, least = Double.MAX_VALUE;
        for (int i = 0; i < 64; i++) {
            double at = i * Math.PI / 32;
            double[] p = spot(at, size), q = spot(at + 0.05, size);
            double cost = Math.hypot(p[0] - f.x, p[1] - f.z) - 12 * ((q[0] - p[0]) * f.vx + (q[1] - p[1]) * f.vz);
            if (cost < least) { least = cost; best = at; }
        }
        return best + 0.25;
    }

    /** Turns its flight towards the goal. It never stops dead and never turns on the spot: that is what makes it look like flying. */
    private static void fly(Flyer f, double x, double y, double z, double top, double grip) {
        double dx = x - f.x, dy = y - f.y, dz = z - f.z, far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far < 1e-6) return;
        double want = Math.max(top * 0.55, Math.min(top, far * 0.12));
        f.vx += (dx / far * want - f.vx) * grip;
        f.vy += (dy / far * want - f.vy) * grip;
        f.vz += (dz / far * want - f.vz) * grip;
    }

    private static void push(Flyer f, double x, double y, double z, double speed) {
        double l = Math.hypot(x, z);
        f.vx += (x / l * speed - f.vx) * 0.14;
        f.vz += (z / l * speed - f.vz) * 0.14;
        f.vy += (y - f.vy) * 0.14;
    }

    private static void hold(Flyer f, double x, double y, double z, double cx, double fall, double cz, double ease, Flyer other, boolean hunted) {
        boolean back = hunted && f.rolls;
        double dx = (x - f.x) * ease, dy = (y - f.y) * ease, dz = (z - f.z) * ease, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l > 1.8) { dx *= 1.8 / l; dy *= 1.8 / l; dz *= 1.8 / l; }
        f.vx = dx + cx; f.vy = dy + fall; f.vz = dz + cz;
        f.pose = back ? Pose.LOCK_BACK : Pose.LOCK;
        f.turn = 22;
        f.yaw = FlightPlan.turn(f.yaw, heading(back ? f.x - other.x : other.x - f.x, back ? f.z - other.z : other.z - f.z), f.turn);
    }

    private static double[] flat(Flyer f) {
        double l = Math.hypot(f.vx, f.vz);
        if (l > 0.05) return new double[] {f.vx / l, f.vz / l};
        double r = Math.toRadians(f.yaw);
        return new double[] {-Math.sin(r), Math.cos(r)};
    }

    static float heading(double vx, double vz) { return (float) Math.toDegrees(Math.atan2(-vx, vz)); }
}
