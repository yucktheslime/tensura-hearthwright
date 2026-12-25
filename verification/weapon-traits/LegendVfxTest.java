import dev.yucktheslime.tensurahearthwright.client.weapon.*;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import java.util.*;

/** Runs every effect through its whole life with ordinary and extreme input. No Minecraft needed. */
public final class LegendVfxTest {
    static long checks;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    public static void main(String[] a) {
        Random r = new Random(99); LegendVfxMesh m = new LegendVfxMesh(); LegendVfxScenes s = new LegendVfxScenes(m);
        int most = 0; String heaviest = ""; Map<String, long[]> look = new HashMap<>();
        double[][] places = {{0, 64, 0}, {-29999000, 300, 29999000}, {100000.5, -60, -100000.5}};
        for (String power : LegacyWeaponRules.MAJOR_IDS) for (int phase = 0; phase < 3; phase++) {
            int life = LegendVfxCue.life(power, phase); check(life >= 12 && life <= 80, power + " life " + life);
            long seen = 0, colour = 0;
            for (int round = 0; round < 24; round++) { Arrays.fill(m.have, round >= 12); // second half: as if Tensura is installed
                double[] o = places[round % 3]; int n = new int[] {0, 1, 4, 24}[round % 4]; double[] p = new double[n * 3];
                for (int i = 0; i < p.length; i++) p[i] = o[i % 3] + r.nextGaussian() * 6;
                if (n > 1) { p[3] = p[0]; p[4] = p[1]; p[5] = p[2]; } // two things in the same place
                boolean same = round % 5 == 0; float h = new float[] {1.95f, .3f, 12f, 0f}[round % 4], w = new float[] {.6f, .3f, 16f, 0f}[round % 4];
                LegendVfxCue c = new LegendVfxCue(power, phase, -1, o[0], o[1], o[2], 1.8f, same ? o[0] : o[0] + 3, o[1], same ? o[2] : o[2] - 1, h, w, round * 3, r.nextFloat() * 720 - 360, r.nextInt(), p);
                s.camera(o[0] + r.nextGaussian() * 5, o[1] + 1.6, o[2] + r.nextGaussian() * 5); s.detail(round % 3 == 0 ? .3f : 1f, round % 2 == 0);
                double q = r.nextDouble() * 6.283; m.rx = (float) Math.cos(q); m.ry = 0; m.rz = (float) Math.sin(q); m.ux = 0; m.uy = 1; m.uz = 0;
                for (float t = 0; t < life + 2; t += .5f) {
                    m.clear(); s.draw(c, t, 0, 0, 0);
                    if (t >= life) check(m.total() == 0, power + " still drawn after its life");
                    check(m.total() < 6000, power + " too heavy: " + m.total()); if (m.total() > most) { most = m.total(); heaviest = power + "/" + phase + " with " + n + " others"; }
                    seen += m.total();
                    for (int l = 0; l < LegendVfxMesh.LISTS; l++) for (int k = 0; k < m.quads[l] * 4; k++) {
                        float u = m.xyzuv[l][k * 5 + 3], v = m.xyzuv[l][k * 5 + 4]; if (!(u >= 0 && u <= 1 && v >= 0 && v <= 1)) throw new AssertionError(power + " uv " + u + "," + v);
                        for (int e = 0; e < 3; e++) if (!Float.isFinite(m.xyzuv[l][k * 5 + e])) throw new AssertionError(power + " position");
                        colour += m.argb[l][k] & 0xFFFFFF; checks += 2;
                    }
                }
            }
            check(seen > 0, power + "/" + phase + " draws nothing"); look.computeIfAbsent(power, x -> new long[3])[phase] = colour * 31 + seen;
        }
        Set<Long> different = new HashSet<>(); for (var e : look.values()) different.add(e[0]);
        check(different.size() == LegacyWeaponRules.MAJOR_IDS.size(), "two powers look the same");
        for (int i = 0; i < 3; i++) { m.clear(); s.draw(new LegendVfxCue("genocide", 0, -1, Double.NaN, 0, 0, 1, 0, 0, 0, 1, 1, 5, 0, 1, new double[] {Double.NaN, 1, 1}), 6, 0, 0, 0); check(m.total() >= 0, "NaN"); }
        for (String yes : List.of("bow", "elven_longbow", "shotgun", "flintlock_pistol", "blaze_staff", "wizard_wand", "ak47_rifle", "hand_cannon", "ice_grimoire", "crossbow_heavy", "gun_m4")) check(LegacyWeaponRules.shooterName(yes), yes + " should shoot");
        for (String no : List.of("bowl", "rainbow_sword", "iron_sword", "quarterstaff", "gunpowder", "wandering_blade", "great_axe", "elbow_blade", "katana", "", "stafford_knife")) check(!LegacyWeaponRules.shooterName(no), no + " should not shoot");
        check(!LegacyWeaponRules.shooterName(null), "null");
        System.out.println("LegendVfxTest: " + checks + " checks passed; heaviest frame " + most + " quads (" + heaviest + ")");
    }
}
