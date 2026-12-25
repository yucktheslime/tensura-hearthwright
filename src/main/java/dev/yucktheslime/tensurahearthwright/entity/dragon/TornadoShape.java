package dev.yucktheslime.tensurahearthwright.entity.dragon;

/** Pure tornado math shared by the server pull and the client funnel, so what you see is what grabs you. */
public final class TornadoShape {
    private TornadoShape() {}

    /** Funnel radius at a height, h = 0 at the ground and 1 at the top. */
    public static double radius(double h, double topRadius) {
        h = Math.max(0, Math.min(1, h));
        return topRadius * (0.16 + 0.84 * Math.pow(h, 1.5));
    }

    /** The funnel bends slowly. This is how far its middle is from straight up. */
    public static double bendX(double h, double topRadius, double ticks) {
        return topRadius * 0.35 * h * Math.sin(ticks * 0.045 + h * 3.2);
    }

    public static double bendZ(double h, double topRadius, double ticks) {
        return topRadius * 0.35 * h * Math.cos(ticks * 0.038 + h * 2.7);
    }

    /** 0..1: grows in over the first 15 ticks and fades out over the last 20. */
    public static double strength(double age, double life) {
        return Math.max(0, Math.min(1, Math.min(age / 15.0, (life - age) / 20.0)));
    }

    /** New velocity for something caught at offset dx, dz from the middle and height h. */
    public static double[] swirl(double vx, double vy, double vz, double dx, double dz, double h, double wallRadius, double power) {
        double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), nx = dx / d, nz = dz / d;
        double inward = d > wallRadius ? 0.16 : -0.03, spin = 0.42, lift = h < 0.75 ? 0.17 : 0.02;
        if (h > 0.92) { inward = -0.55; lift = 0.12; } // thrown out at the top
        return new double[] {
            vx * (1 - 0.45 * power) + (-nz * spin - nx * inward) * power,
            Math.min(0.75, vy * (1 - 0.15 * power) + lift * power),
            vz * (1 - 0.45 * power) + (nx * spin - nz * inward) * power};
    }
}
