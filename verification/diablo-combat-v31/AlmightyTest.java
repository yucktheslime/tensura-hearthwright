package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

/** The world buster of the Shadow Slime: its order of things, its film, its words, and that nothing older changed its place. */
public final class AlmightyTest {
    static int n;
    static void check(boolean ok, String what) { n++; if (!ok) throw new AssertionError(what); }

    public static void main(String[] a) throws Exception {
        double wait = ShadowRules.wait(Strike.WORLD, true), lead = ShadowRules.lead(Strike.WORLD);
        int[] order = {0, ShadowRules.WORLD_PULL, ShadowRules.WORLD_RISE, ShadowRules.WORLD_SPACE, ShadowRules.WORLD_LINES[0], ShadowRules.WORLD_LINES[1], ShadowRules.WORLD_LINES[2], ShadowRules.WORLD_I, ShadowRules.WORLD_AM, ShadowRules.WORLD_NAME, ShadowRules.WORLD_HUSH, ShadowRules.WORLD_WHISPER, ShadowRules.WORLD_DROP, ShadowRules.WORLD_OPENS};
        for (int i = 1; i < order.length; i++) check(order[i] > order[i - 1], "order " + i);
        for (int i = 0; i < 3; i++) check(ShadowRules.WORLD_LINES[i] + ShadowRules.WORLD_LINE <= (i < 2 ? ShadowRules.WORLD_LINES[i + 1] : ShadowRules.WORLD_I), "lines never lie on each other");
        check(wait == ShadowRules.WORLD_OPENS && wait - lead == ShadowRules.WORLD_DROP && ShadowRules.wait(Strike.WORLD, false) == lead, "one clock for server and picture");
        // the older strikes are what they were
        check(Strike.BIOME.ordinal() == 4 && Strike.WORLD.ordinal() == 5, "strikes"); check(ShadowRules.wait(Strike.BIOME, true) == 116 && ShadowRules.spread(Strike.BIOME) == 200 && ShadowRules.wait(Strike.ATOMIC, true) == 58 && ShadowRules.silence(Strike.RECOVERY) == 89 && ShadowRules.whisper(Strike.BOX) == 96, "older timing");
        check(LegendVfxCue.SHADOW.indexOf("shadow_sense") == 20 && LegendVfxCue.SHADOW.indexOf("shadow_world") == 21, "message numbers");
        check(ShadowRules.gathered(0) == 1 && ShadowRules.gathered(500) == 1.5, "the energy of a crowd has an end"); check(ShadowRules.damage(Strike.WORLD, 1e6, 1, true) > ShadowRules.damage(Strike.BIOME, 1e6, 1, true), "the strongest of them");
        double was = -1; for (int i = 0; i <= 200; i++) { double f = ShadowRules.front(Strike.WORLD, i / 200.0); check(f >= was && f <= 1.0000001, "front"); was = f; } check(Math.abs(was - 1) < 1e-9, "all the way");

        double[] foes = {9, 1, 3, -7, 1, 12}; LegendVfxCue c = new LegendVfxCue("shadow_world", 0, 1, -1, 0, 64, 0, 1.8f, 0, 64, 0, (float) wait, .6f, 120, 30, 77, foes), shortly = new LegendVfxCue("shadow_world", 0, 1, -1, 0, 64, 0, 1.8f, 0, 64, 0, (float) lead, .6f, 120, 30, 77, foes);
        check(c.life() - wait >= ShadowRules.spread(Strike.WORLD) + 80, "seen until he comes down");
        Circuit floor = new Circuit(0, 64, 0, 120, 26, 77, (x, y, z) -> 64); GlowMesh m = new GlowMesh(); AlmightyScenes s = new AlmightyScenes(m); int most = 0, solid = 0;
        for (LegendVfxCue q : new LegendVfxCue[] {c, shortly}) for (int film = 0; film < 2; film++) for (double t = 0; t < q.life(); t += 1.5) {
            AlmightyCamera.Shot v = AlmightyCamera.at(t, q.height(), 120, 30); for (double d : new double[] {v.x(), v.y(), v.z(), v.lx(), v.ly(), v.lz(), v.fov(), v.roll()}) check(Double.isFinite(d), "camera " + t); check(v.fov() > 40 && v.fov() < 90 && v.y() > .5, "camera height " + t);
            s.film = film == 1; s.space = film == 1 && AlmightyCamera.space(t, q.height());
            if (s.space) { double deep = AlmightyCamera.HIGH - AlmightyCamera.DEEP + AlmightyCamera.HALF; check(v.y() > deep + 3, "never inside the world " + t); check(Math.hypot(Math.hypot(v.x(), v.y() - AlmightyCamera.HIGH), v.z()) < 45, "the world is within the stars"); }
            s.camX = v.x(); s.camY = 64 + v.y(); s.camZ = v.z(); s.rx = 1; s.uy = 1; m.clear(); s.draw(q, floor, t); most = Math.max(most, m.quads[GlowMesh.LIGHT]); solid = Math.max(solid, m.quads[GlowMesh.SOLID]);
            check(m.quads[GlowMesh.LIGHT] < GlowMesh.MOST && m.quads[GlowMesh.SOLID] < 4990, "fits " + t); for (int l = 0; l < 3; l++) for (int i = 0; i < m.quads[l] * 20; i++) check(Float.isFinite(m.at[l][i]), "finite " + t);
            double[] p = AlmightyCamera.pose(t, q.height()); for (double d : p) check(Double.isFinite(d) && Math.abs(d) < 3.5, "arms " + t);
        }
        check(AlmightyCamera.pose(c.life() - 1, wait)[4] < .05, "in the end his arms are his again");
        for (int i = 0; i < 3; i++) check(ShadowWords.speech(Strike.WORLD, ShadowRules.WORLD_LINES[i] + 20, wait).size() == 1, "line " + i);
        check(ShadowWords.at(Strike.WORLD, ShadowRules.WORLD_AM + 5, wait).size() == 2 && !ShadowWords.speech(Strike.WORLD, ShadowRules.WORLD_NAME + 20, wait).isEmpty() && !ShadowWords.at(Strike.WORLD, ShadowRules.WORLD_WHISPER + 8, wait).isEmpty(), "who he is");
        check(ShadowWords.speech(Strike.BIOME, 130, 200).isEmpty() && ShadowWords.at(Strike.WORLD, 20, lead).isEmpty(), "nobody else says it, and not without words");
        for (Strike k : Strike.values()) for (double t = 0; t < 700; t += 2) for (var l : new java.util.List[] {ShadowWords.at(k, t, ShadowRules.wait(k, true)), ShadowWords.speech(k, t, ShadowRules.wait(k, true))}) for (Object o : l) { ShadowWords.Word w = (ShadowWords.Word) o; check(w.u() >= 0 && w.u() + w.w() <= 1024 && w.v() + w.h() <= (k == Strike.GALAXY ? 1024 : 576) && w.size() > 0, "word " + k + t); }
        System.out.println("AlmightyTest PASS " + n + " checks, most light " + most + ", most solid " + solid);
    }
}
