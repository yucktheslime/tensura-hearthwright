import dev.yucktheslime.tensurahearthwright.client.weapon.*;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import java.util.*;

/** Runs every effect through its whole life with ordinary and extreme input. No Minecraft needed. */
public final class LegendVfxTest {
    static long checks;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }

    /** A small stand-in for one of Tensura's effect models: a turning parent with a flat piece and a box, and every clip name our effects ask for. */
    static final String[] CLIPS = {"animation.haki.loop", "animation.shadow_bind.start", "animation.shadow_bind.loop", "animation.shadow_bind.stop", "animation.death_tornado.loop", "animation.flare_circle.start", "animation.flare_circle.loop",
        "animation.flare_circle.stop", "animation.magic_sphere.circling", "animation.magic_sphere.loop", "animation.jail_sphere.start_fast", "animation.jail_sphere.loop_fast", "animation.jail_sphere.end", "animation.magic_shield.hit",
        "animation.magic_shield.destroy", "animation.black_lightning.start", "animation.hell_flare.start", "animation.disintegration.start", "animation.absolute_severance.start", "animation.absolute_severance.loop", "animation.absolute_severance.stop",
        "animation.gluttony_mist.start", "animation.gluttony_mist.loop", "animation.gluttony_mist.stop", "animation.blossom.start", "animation.blossom.loop", "animation.blossom.end", "animation.marionette_lines.start", "animation.marionette_lines.loop",
        "animation.marionette_lines.stop"};
    static Object geo() {
        Map<String, Object> flat = Map.of("origin", List.of(-8d, 0d, 0d), "size", List.of(16d, 16d, 0d), "uv", List.of(0d, 0d)), box = Map.of("origin", List.of(-4d, 4d, -4d), "size", List.of(8d, 8d, 8d), "pivot", List.of(0d, 8d, 0d),
            "rotation", List.of(0d, 45d, 0d), "inflate", .5, "uv", Map.of("north", Map.of("uv", List.of(0d, 0d), "uv_size", List.of(8d, 8d)), "up", Map.of("uv", List.of(8d, 16d), "uv_size", List.of(8d, -8d))));
        return Map.of("minecraft:geometry", List.of(Map.of("description", Map.of("texture_width", 32d, "texture_height", 32d), "bones", List.of(Map.of("name", "all", "pivot", List.of(0d, 0d, 0d)), Map.of("name", "part", "parent", "all", "pivot", List.of(0d, 8d, 0d), "cubes", List.of(flat, box))))));
    }
    static Object moves() {
        Map<String, Object> clips = new HashMap<>();
        Map<String, Object> turn = new LinkedHashMap<>(); turn.put("0.0", Map.of("vector", List.of(0d, 0d, 0d))); turn.put("0.5", Map.of("post", Map.of("vector", List.of(0d, "query.anim_time * -100", 0d)), "lerp_mode", "catmullrom")); turn.put("1.0", List.of(0d, 360d, 0d));
        for (String c : CLIPS) clips.put(c, Map.of("animation_length", 1d, "bones", Map.of("all", Map.of("rotation", turn, "scale", Map.of("vector", List.of("1+math.sin(query.anim_time * 5000) * 0.02", 1d, "(2-1)*1"))), "part", Map.of("position", List.of(0d, "-2+4/2", 0d)), "gone", Map.of())));
        return Map.of("animations", clips);
    }
    static void bad(Object geo, Object move, String what) { boolean threw = false; try { LegendVfxModel.read(geo, move); } catch (RuntimeException e) { threw = true; } check(threw, what + " should be refused"); }

    static void look(LegendVfxMesh m, String power) {
        for (int l = 0; l < LegendVfxMesh.LISTS; l++) {
            long[] order = m.farToNear(l); float last = Float.MAX_VALUE; BitSet once = new BitSet();
            for (int k = 0; k < m.quads[l]; k++) {
                int q = (int) order[k]; check(q >= 0 && q < m.quads[l] && !once.get(q), power + " order"); once.set(q); float x = 0, y = 0, z = 0;
                for (int v = q * 4; v < q * 4 + 4; v++) {
                    float a = m.xyzuv[l][v * 5 + 3], b = m.xyzuv[l][v * 5 + 4]; if (!(a >= 0 && a <= 1 && b >= 0 && b <= 1)) throw new AssertionError(power + " uv " + a + "," + b);
                    for (int e = 0; e < 3; e++) if (!Float.isFinite(m.xyzuv[l][v * 5 + e])) throw new AssertionError(power + " position");
                    x += m.xyzuv[l][v * 5]; y += m.xyzuv[l][v * 5 + 1]; z += m.xyzuv[l][v * 5 + 2]; checks += 2;
                }
                float d = x * x + y * y + z * z; check(d <= last * 1.0001f, power + " not drawn from far to near"); last = d;
                int alpha = m.argb[l][q * 4] >>> 24; check(alpha >= 25, power + " invisible quad");
                if (m.own) { float r = (float) Math.sqrt(d) / 4; if (r < 3.1f) check(alpha <= 128, power + " blocks the wielder's own view: " + alpha + " at " + r); if (r < 1.4f) throw new AssertionError(power + " sits in the wielder's face"); }
            }
        }
    }

    public static void main(String[] a) throws Exception {
        LegendVfxModel fake = LegendVfxModel.read(geo(), moves()); check(fake.size() == 4, "fake model has " + fake.size() + " quads"); check(Math.abs(fake.length(CLIPS[0]) - 1) < 1e-9 && fake.has(CLIPS[3]) && !fake.has("nothing"), "clips");
        bad(Map.of(), null, "empty model"); bad(geo(), Map.of(), "empty movement"); bad(List.of(), null, "list"); bad(Map.of("minecraft:geometry", List.of()), null, "no geometry"); bad("text", null, "text"); bad(null, null, "nothing");

        Random r = new Random(99); LegendVfxMesh m = new LegendVfxMesh(); LegendVfxScenes s = new LegendVfxScenes(m);
        int most = 0; String heaviest = ""; Map<String, long[]> look = new HashMap<>();
        double[][] places = {{0, 64, 0}, {-29999000, 300, 29999000}, {100000.5, -60, -100000.5}};
        for (String power : LegacyWeaponRules.MAJOR_IDS) for (int phase = 0; phase < 3; phase++) {
            int life = LegendVfxCue.life(power, phase), again = LegendVfxCue.again(power, phase); check(life >= 12 && life <= 80, power + " life " + life); check(again >= 0 && again < life - 8, power + " again " + again);
            long seen = 0, colour = 0;
            for (int round = 0; round < 24; round++) {
                Arrays.fill(m.have, round >= 12); Arrays.fill(m.models, round >= 12 && round % 6 != 5 ? fake : null); // second half: as if Tensura is installed, now and then with unreadable models
                double[] o = places[round % 3]; int n = new int[] {0, 1, 4, 24}[round % 4]; double[] p = new double[n * 3];
                for (int i = 0; i < p.length; i++) p[i] = o[i % 3] + r.nextGaussian() * 6;
                if (n > 1) { p[3] = p[0]; p[4] = p[1]; p[5] = p[2]; } // two things in the same place
                boolean same = round % 5 == 0, own = round % 4 == 2; float h = new float[] {1.95f, .3f, 12f, 0f}[round % 4], w = new float[] {.6f, .3f, 16f, 0f}[round % 4];
                LegendVfxCue c = new LegendVfxCue(power, phase, 7, -1, o[0], o[1], o[2], 1.8f, same ? o[0] : o[0] + 3, o[1], same ? o[2] : o[2] - 1, h, w, round * 3, r.nextFloat() * 720 - 360, r.nextInt(), p);
                if (own) s.camera(o[0], o[1] + 1.62, o[2]); else s.camera(o[0] + r.nextGaussian() * 5, o[1] + 1.6, o[2] + r.nextGaussian() * 5);
                s.detail(round % 3 == 0 ? .3f : 1f, round % 2 == 0, own);
                double q = r.nextDouble() * 6.283; m.rx = (float) Math.cos(q); m.ry = 0; m.rz = (float) Math.sin(q); m.ux = 0; m.uy = 1; m.uz = 0;
                for (float t = 0; t < life + 2; t += .5f) {
                    m.clear(); s.draw(c, t, t + (round % 7) * 40, round % 7 == 0 ? t : t * .5f, 0, 0, 0);
                    if (t >= life) check(m.total() == 0, power + " still drawn after its life");
                    check(m.total() < 9000, power + " too heavy: " + m.total()); if (m.total() > most) { most = m.total(); heaviest = power + "/" + phase + " with " + n + " others"; }
                    seen += m.total(); look(m, power); for (int l = 0; l < LegendVfxMesh.LISTS; l++) for (int k = 0; k < m.quads[l]; k++) colour += (long) (m.xyzuv[l][k * 20 + 3] * 4096) * 31 + m.argb[l][k * 4];
                }
            }
            check(seen > 0, power + "/" + phase + " draws nothing"); look.computeIfAbsent(power, x -> new long[3])[phase] = colour * 31 + seen;
        }
        // far away or on low settings the same effect costs clearly less, and nothing ever goes past the shared budget
        double[] crowd = new double[72]; for (int i = 0; i < 72; i++) crowd[i] = i % 3 == 1 ? .95 : r.nextGaussian() * 6;
        for (String power : List.of("genocide", "world_eaters_echo", "thunder_chain", "storm_vortex", "second_dawn")) {
            long[] sum = new long[2]; Arrays.fill(m.have, false); Arrays.fill(m.models, null); s.camera(-6, 4, 6);
            for (int low = 0; low < 2; low++) for (float t = 0; t < LegendVfxCue.life(power, 0); t++) { m.clear(); s.detail(low == 0 ? 1f : .3f, false, false); s.draw(new LegendVfxCue(power, 0, -1, -1, 0, 0, 0, 1.8f, 3, 0, 0, 1.95f, .6f, 8, 0, 5, crowd), t, t, t, 0, 0, 0); sum[low] += m.total(); }
            check(sum[1] < sum[0] * .8, power + " saves too little on low settings: " + sum[1] + " of " + sum[0]);
        }
        int usual = m.limit; m.limit = 500; m.clear(); s.detail(1, false, false); for (int i = 0; i < 20; i++) s.draw(new LegendVfxCue("genocide", 0, -1, -1, 0, 0, 0, 1.8f, 3, 0, 0, 1.95f, .6f, 8, 0, i, crowd), 14, 14, 14, 0, 0, 0); check(m.total() == 500 && m.used() >= 1f, "budget " + m.total()); m.limit = usual;
        Set<Long> different = new HashSet<>(); for (var e : look.values()) different.add(e[0]);
        check(different.size() == LegacyWeaponRules.MAJOR_IDS.size(), "two powers look the same");
        for (int i = 0; i < 3; i++) { m.clear(); s.draw(new LegendVfxCue("genocide", 0, -1, -1, Double.NaN, 0, 0, 1, 0, 0, 0, 1, 1, 5, 0, 1, new double[] {Double.NaN, 1, 1}), 6, 6, 6, 0, 0, 0); check(m.total() >= 0, "NaN"); }
        m.clear(); s.draw(new LegendVfxCue("nonsense", 0, -1, -1, 0, 0, 0, 1, 0, 0, 0, 1, 1, 5, 0, 1, new double[0]), 6, 6, 6, 0, 0, 0); check(m.total() == 0, "unknown power");
        // the sheet and the table that says where its pieces are come from the same run of the texture tool
        var png = javax.imageio.ImageIO.read(new java.io.File("src/main/resources/assets/tensura_hearthwright/textures/vfx/legend_pixels.png")); var table = Class.forName("dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxCells");
        var f = new HashMap<String, Integer>(); for (String n : List.of("W", "H", "BLOCK_W", "BLOCK_H", "COLS")) { var x = table.getDeclaredField(n); x.setAccessible(true); f.put(n, x.getInt(null)); } var rf = table.getDeclaredField("RECT"); rf.setAccessible(true); short[] rect = (short[]) rf.get(null);
        check(png.getWidth() == f.get("W") && png.getHeight() == f.get("H"), "the sheet does not fit its table"); for (int i = 0; i < rect.length; i += 4) check(rect[i] > 0 && rect[i + 1] > 0 && rect[i] + rect[i + 2] < f.get("BLOCK_W") && rect[i + 1] + rect[i + 3] < f.get("BLOCK_H"), "piece " + i / 4 + " leaves its block");
        for (int i = 0; i < rect.length; i += 4) { long solid = 0; for (int y = 0; y < rect[i + 3]; y++) for (int x = 0; x < rect[i + 2]; x++) if (png.getRGB(rect[i] + x, rect[i + 1] + y) >>> 24 > 25) solid++; check(solid > 8, "piece " + i / 4 + " is empty"); }

        for (String yes : List.of("bow", "elven_longbow", "shotgun", "flintlock_pistol", "blaze_staff", "wizard_wand", "ak47_rifle", "hand_cannon", "ice_grimoire", "crossbow_heavy", "gun_m4")) check(LegacyWeaponRules.shooterName(yes), yes + " should shoot");
        for (String no : List.of("bowl", "rainbow_sword", "iron_sword", "quarterstaff", "gunpowder", "wandering_blade", "great_axe", "elbow_blade", "katana", "", "stafford_knife")) check(!LegacyWeaponRules.shooterName(no), no + " should not shoot");
        check(!LegacyWeaponRules.shooterName(null), "null");
        System.out.println("LegendVfxTest: " + checks + " checks passed; heaviest frame " + most + " quads (" + heaviest + ")");
    }
}
