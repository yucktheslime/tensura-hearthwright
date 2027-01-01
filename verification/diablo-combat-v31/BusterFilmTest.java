package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Exactly four films; every shot and every frame of them stays finite and within what the renderer hands to the game. */
public final class BusterFilmTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] args) {
        int films = 0; for (Page p : Page.values()) if (BusterCamera.films(p)) films++; check(films == 4 && BusterCamera.films(Page.GRAVITY_ABYSS) && BusterCamera.films(Page.WHITE_NOVA) && BusterCamera.films(Page.ABYSSAL_THRONE) && BusterCamera.films(Page.ANNIHILATION_SPHERE), "four films, not " + films);
        for (Page p : Page.values()) if (BusterCamera.films(p)) for (double span : new double[] {0, 3, 20, 60}) for (int seed : new int[] {1, -77, 4242}) for (boolean calm : new boolean[] {false, true}) {
            boolean here = p == Page.ABYSSAL_THRONE, chain = p == Page.GRAVITY_ABYSS; if (chain && span == 0) continue; int ticks = chain ? 144 : here ? 200 : p == Page.WHITE_NOVA ? 64 : 80, end = ticks + (chain ? 130 : BusterCamera.after(p)); double r = here ? 48 : p == Page.WHITE_NOVA ? 64 : 0; double[] a = {100.5, 64, -30.5}, b = here ? a : new double[] {100.5 + span * .6, chain ? 65.3 : 61, -30.5 + span * .8};
            GlowMesh m = new GlowMesh(); BusterScenes s = new BusterScenes(m); s.calm = calm; if (chain) s.struck = new double[][] {b, {b[0] + 3, b[1], b[2] + 1}}; s.victims = new double[][] {{104, 64, -30, .6, 1.95}, {96, 64, -38, 1.4, 2.9}}; int solid = 0, light = 0;
            for (double t = 0; t < end; t += .5) {
                BusterCamera.Shot c = BusterCamera.shot(p, t, ticks, a, b, 0, 1, r); for (double v : new double[] {c.x(), c.y(), c.z(), c.lx(), c.ly(), c.lz(), c.fov(), c.roll()}) check(Double.isFinite(v), p + " camera at " + t);
                for (double v : new double[] {c.bars(), c.white(), c.black()}) check(v >= 0 && v <= 1.0001, p + " screen at " + t + ": " + v); check(c.fov() > 25 && c.fov() < 90, p + " view at " + t); check(Math.hypot(Math.hypot(c.x() - c.lx(), c.y() - c.ly()), c.z() - c.lz()) > .5, p + " looks at nothing at " + t); check(c.y() > Math.min(a[1], chain ? b[1] - 1.3 : b[1]) + .2, p + " camera in the ground at " + t);
                double dx = c.lx() - c.x(), dy = c.ly() - c.y(), dz = c.lz() - c.z(), l = Math.sqrt(dx * dx + dy * dy + dz * dz), h = Math.hypot(dx, dz) + 1e-9; s.camX = c.x(); s.camY = c.y(); s.camZ = c.z(); s.rx = -dz / h; s.ry = 0; s.rz = dx / h; s.ux = -dx * dy / l / h; s.uy = h / l; s.uz = -dz * dy / l / h;
                m.clear(); s.draw(p, t < ticks ? 2 : 3, seed, t < ticks ? t : t - ticks, ticks, r, a[0], a[1], a[2], 0, 1, b[0], b[1], b[2]);
                for (int k = 0; k < 3; k++) for (int i = 0; i < m.quads[k] * 20; i++) check(Float.isFinite(m.at[k][i]), p + " piece at " + t); solid = Math.max(solid, m.quads[1]); light = Math.max(light, m.quads[2]);
            }
            check(solid < 5000, p + " solid " + solid); check(light < 12000, p + " light " + light); check(solid > 100 && light > 300, p + " shows nothing");
        }
        System.out.println("PASS four films");
    }
}
