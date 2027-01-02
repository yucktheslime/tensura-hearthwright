package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

/** The galaxy, the biggest attack of the Shadow Slime: its order of things, its film, its words, and that nothing older changed its place. */
public final class GalaxyTest {
    static int n;
    static void check(boolean ok, String what) { n++; if (!ok) throw new AssertionError(what); }

    public static void main(String[] a) throws Exception {
        double wait = ShadowRules.wait(Strike.GALAXY, true), lead = ShadowRules.lead(Strike.GALAXY);
        int[] order = {0, ShadowRules.GALAXY_PULL, ShadowRules.GALAXY_RISE, ShadowRules.GALAXY_SPACE, ShadowRules.GALAXY_LINES[1], ShadowRules.GALAXY_LINES[2], ShadowRules.GALAXY_LINES[3], ShadowRules.GALAXY_I, ShadowRules.GALAXY_AM, ShadowRules.GALAXY_NAME, ShadowRules.GALAXY_HUSH, ShadowRules.GALAXY_BURST, ShadowRules.GALAXY_FAR, ShadowRules.GALAXY_DROP, ShadowRules.GALAXY_OPENS};
        for (int i = 1; i < order.length; i++) check(order[i] > order[i - 1], "order " + i);
        for (int i = 0; i < 4; i++) check(ShadowRules.GALAXY_LINES[i] + ShadowRules.GALAXY_LASTS[i] <= (i < 3 ? ShadowRules.GALAXY_LINES[i + 1] : ShadowRules.GALAXY_I), "lines never lie on each other");
        check(wait == ShadowRules.GALAXY_OPENS && wait - lead == ShadowRules.GALAXY_DROP && ShadowRules.wait(Strike.GALAXY, false) == lead, "one clock for server and picture");
        // the older strikes are what they were
        check(Strike.BIOME.ordinal() == 4 && Strike.WORLD.ordinal() == 5 && Strike.GALAXY.ordinal() == 6 && !Strike.GALAXY.land(), "strikes"); check(ShadowRules.wait(Strike.BIOME, true) == 116 && ShadowRules.spread(Strike.BIOME) == 200 && ShadowRules.wait(Strike.ATOMIC, true) == 58 && ShadowRules.silence(Strike.RECOVERY) == 89 && ShadowRules.whisper(Strike.BOX) == 96, "older timing");
        check(LegendVfxCue.SHADOW.indexOf("shadow_sense") == 20 && LegendVfxCue.SHADOW.indexOf("shadow_world") == 21 && LegendVfxCue.SHADOW.indexOf("shadow_galaxy") == 22, "message numbers");
        check(ShadowRules.gathered(0) == 1 && ShadowRules.gathered(500) == 1.5, "the energy of a crowd has an end"); check(ShadowRules.damage(Strike.GALAXY, 1e6, 1, true) > ShadowRules.damage(Strike.WORLD, 1e6, 1, true), "the strongest of them");
        double was = -1; for (int i = 0; i <= 200; i++) { double f = ShadowRules.front(Strike.GALAXY, i / 200.0); check(f >= was && f <= 1.0000001, "front"); was = f; } check(Math.abs(was - 1) < 1e-9, "all the way");

        double[] foes = {9, 1, 3, -7, 1, 12}; LegendVfxCue c = new LegendVfxCue("shadow_galaxy", 0, 1, -1, 0, 64, 0, 1.8f, 0, 64, 0, (float) wait, .6f, 120, 30, 77, foes), shortly = new LegendVfxCue("shadow_galaxy", 0, 1, -1, 0, 64, 0, 1.8f, 0, 64, 0, (float) lead, .6f, 120, 30, 77, foes);
        check(c.life() - wait >= GalaxyCamera.BACK + 30, "seen until he comes down");
        Circuit floor = new Circuit(0, 64, 0, 120, 26, 77, (x, y, z) -> 64); GlowMesh m = new GlowMesh(); GalaxyScenes s = new GalaxyScenes(m); int most = 0, solid = 0;
        for (LegendVfxCue q : new LegendVfxCue[] {c, shortly}) for (int film = 0; film < 2; film++) for (double t = 0; t < q.life(); t += 1.5) {
            AlmightyCamera.Shot v = GalaxyCamera.at(t, q.height(), 120, 30); for (double d : new double[] {v.x(), v.y(), v.z(), v.lx(), v.ly(), v.lz(), v.fov(), v.roll()}) check(Double.isFinite(d), "camera " + t); check(v.fov() > 40 && v.fov() < 90 && v.y() > .5, "camera height " + t);
            s.caught = new double[film == 1 ? 16 : 3][]; for (int i = 0; i < s.caught.length; i++) s.caught[i] = new double[] {4 + 2 * i, 66, 5 - i, .6, i == 0 ? 9 : 1.9};
            s.film = film == 1; s.space = film == 1 && GalaxyCamera.space(t, q.height());
            if (s.space) { double deep = GalaxyCamera.HIGH - GalaxyCamera.DEEP + GalaxyCamera.HALF; check(v.y() > deep + 3, "never inside the world " + t); check(Math.hypot(Math.hypot(v.x(), v.y() - GalaxyCamera.HIGH), v.z()) < 45, "the world is within the stars"); }
            s.camX = v.x(); s.camY = 64 + v.y(); s.camZ = v.z(); s.rx = 1; s.uy = 1; m.clear(); s.draw(q, floor, t); most = Math.max(most, m.quads[GlowMesh.LIGHT]); solid = Math.max(solid, m.quads[GlowMesh.SOLID]);
            check(m.quads[GlowMesh.LIGHT] < GlowMesh.MOST && m.quads[GlowMesh.SOLID] < 4990, "fits " + t); for (int l = 0; l < 3; l++) for (int i = 0; i < m.quads[l] * 20; i++) check(Float.isFinite(m.at[l][i]), "finite " + t);
            double[] p = GalaxyCamera.pose(t, q.height()); for (double d : p) check(Double.isFinite(d) && Math.abs(d) < 3.5, "arms " + t);
        }
        check(GalaxyCamera.pose(c.life() - 1, wait)[4] < .05, "in the end his arms are his again");
        for (int i = 0; i < 4; i++) check(ShadowWords.speech(Strike.GALAXY, ShadowRules.GALAXY_LINES[i] + 20, wait).size() == 1, "line " + i);
        check(ShadowWords.at(Strike.GALAXY, ShadowRules.GALAXY_AM + 5, wait).size() == 2 && !ShadowWords.speech(Strike.GALAXY, ShadowRules.GALAXY_NAME + 20, wait).isEmpty() && !ShadowWords.speech(Strike.GALAXY, ShadowRules.GALAXY_BURST + 2, wait).isEmpty() && ShadowWords.speech(Strike.GALAXY, ShadowRules.GALAXY_BURST - 2, wait).isEmpty(), "who he is");
        check(ShadowWords.speech(Strike.BIOME, 130, 200).isEmpty() && ShadowWords.at(Strike.GALAXY, 20, lead).isEmpty(), "nobody else says it, and not without words");
        for (Strike k : Strike.values()) for (double t = 0; t < 700; t += 2) for (var l : new java.util.List[] {ShadowWords.at(k, t, ShadowRules.wait(k, true)), ShadowWords.speech(k, t, ShadowRules.wait(k, true))}) for (Object o : l) { ShadowWords.Word w = (ShadowWords.Word) o; check(w.u() >= 0 && w.u() + w.w() <= 1024 && w.v() + w.h() <= 1024 && w.size() > 0, "word " + k + t); }
        for (int i = 0; i < 4; i++) { double last = 0; for (double q = 0; q < ShadowRules.GALAXY_LASTS[i]; q += .5) { double k = ShadowRules.said(i, q); check(k >= last && k <= 1, "said " + i); last = k; } }
        check(ShadowRules.GALAXY_BURST == ShadowRules.GALAXY_VOICE + 568, "the yell is where the lines run out");
        System.out.println("GalaxyTest PASS " + n + " checks, most light " + most + ", most solid " + solid);
    }
}
