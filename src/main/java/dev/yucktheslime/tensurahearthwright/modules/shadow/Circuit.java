package dev.yucktheslime.tensurahearthwright.modules.shadow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Lines that crawl over the floor like the wires of a circuit: they leave one place on all sides, run straight, bend by 45 degrees, split, and end in
 * small nodes. They lie on the real ground and climb its steps. Built once for every effect. No Minecraft in here.
 */
public final class Circuit {
    /** The height of the floor at a place near y, or NaN where there is none. */
    public interface Ground { double at(double x, double y, double z); }

    /** x, y, z of each point, and how far the light has to travel to get there. */
    public record Line(float[] p, float[] far, boolean node, float phase) {}

    public final List<Line> lines = new ArrayList<>();
    public final double reach;

    public Circuit(double x, double y, double z, double radius, int trunks, long seed, Ground ground) {
        Random dice = new Random(seed);
        double step = Math.max(.5, radius / 24);
        for (int i = 0; i < trunks; i++) {
            double a = Math.PI * 2 * (i + dice.nextDouble() * .6) / trunks;
            grow(x, y, z, x + Math.cos(a) * .35, z + Math.sin(a) * .35, y, (int) Math.round(a / (Math.PI / 4)), .35, radius, radius * (.6 + .4 * dice.nextDouble()), step, 0, dice, ground);
        }
        double most = 1;
        for (Line l : lines) most = Math.max(most, l.far[l.far.length - 1]);
        reach = most;
    }

    private void grow(double cx, double cy, double cz, double x, double z, double y, int dir, double gone, double radius, double end, double step, int depth, Random dice, Ground ground) {
        List<float[]> all = new ArrayList<>();
        double h = ground.at(x, y, z);
        if (Double.isNaN(h)) return;
        y = h;
        all.add(new float[] {(float) x, (float) y, (float) z, (float) gone});
        for (int guard = 0; guard < 60 && lines.size() < 240; guard++) {
            int run = 1 + dice.nextInt(depth == 0 ? 4 : 3);
            double dx = Math.cos(dir * Math.PI / 4), dz = Math.sin(dir * Math.PI / 4);
            boolean over = false;
            for (int i = 0; i < run; i++) {
                double nx = x + dx * step, nz = z + dz * step, ny = ground.at(nx, y, nz);
                if (Double.isNaN(ny) || Math.abs(ny - y) > 3) { over = true; break; }
                if (Math.abs(ny - y) > .05) { // straight up or down the side of the step
                    double mx = (x + nx) / 2, mz = (z + nz) / 2;
                    all.add(new float[] {(float) mx, (float) y, (float) mz, (float) (gone + step / 2)});
                    gone += Math.abs(ny - y);
                    all.add(new float[] {(float) mx, (float) ny, (float) mz, (float) (gone + step / 2)});
                }
                x = nx; z = nz; y = ny; gone += step;
                all.add(new float[] {(float) x, (float) y, (float) z, (float) gone});
                if (Math.hypot(x - cx, z - cz) > end) { over = true; break; }
            }
            if (over) break;
            int out = (int) Math.round(Math.atan2(z - cz, x - cx) / (Math.PI / 4)), turn = Math.floorMod(dir - out + 4, 8) - 4;
            int bend = turn > 0 ? -1 : turn < 0 ? 1 : dice.nextBoolean() ? 1 : -1;
            if (depth < 3 && dice.nextInt(100) < 34) grow(cx, cy, cz, x, z, y, dir - bend, gone, radius, Math.min(radius, Math.hypot(x - cx, z - cz) + radius * (.12 + .4 * dice.nextDouble())), step, depth + 1, dice, ground);
            dir += bend;
        }
        if (all.size() < 2) return;
        float[] p = new float[all.size() * 3], far = new float[all.size()];
        for (int i = 0; i < far.length; i++) { System.arraycopy(all.get(i), 0, p, i * 3, 3); far[i] = all.get(i)[3]; }
        lines.add(new Line(p, far, dice.nextInt(100) < 70, dice.nextFloat()));
    }
}
