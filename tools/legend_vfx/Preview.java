import dev.yucktheslime.tensurahearthwright.client.weapon.*;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Draws the real effect code (LegendVfxScenes) to pictures without Minecraft: same sheet, same order, same depth, same 10% alpha cut-off.
 * Figures and ground are plain stand-ins. It shows the look, it does not prove that the game itself draws it.
 *   java -cp OUT:gson.jar Preview sheets DIR           one contact sheet per 8 powers
 *   java -cp OUT:gson.jar Preview shots DIR power@tick ...   chosen moments, large
 *   java -cp OUT:gson.jar Preview frames DIR power..   numbered frames for a clip
 */
public final class Preview {
    static int W = Integer.getInteger("w", 480), H = Integer.getInteger("h", 360);
    static float[] col, dep;
    static int[][] tex = new int[LegendVfxMesh.LISTS][]; static int[] tw = new int[LegendVfxMesh.LISTS], th = new int[LegendVfxMesh.LISTS], still = new int[LegendVfxMesh.LISTS];
    /** Tensura's pictures, read from a jar you own: -Dtensura=/path/to/tensura.jar. Without it you see the fallback drawings. */
    static boolean[] have = new boolean[LegendVfxMesh.LISTS - LegendVfxMesh.OWN];
    static double[] eye = new double[3], f = new double[3], r = new double[3], u = new double[3];
    static double focal;
    static boolean night;
    /** -Drun=60: how long an effect that is held open by further hits has already been there. */
    static final int HELD_OPEN = Integer.getInteger("run", 0);
    /** -Dfirst=true: seen through the wielder's own eyes. */
    static final boolean FIRST = Boolean.getBoolean("first");

    record Shot(LegendVfxCue cue, double x, double y, double z) {}

    public static void main(String[] a) throws Exception {
        String base = "src/main/resources/assets/tensura_hearthwright/textures/vfx/";
        load(0, ImageIO.read(new File(base + "legend_pixels.png")), 1);
        if (System.getProperty("tensura") != null) try (var zip = new java.util.zip.ZipFile(System.getProperty("tensura"))) {
            for (int i = 0; i < have.length; i++) {
                String p = "assets/tensura/textures/entity/" + LegendVfxMesh.artFile(i) + ".png"; var e = zip.getEntry(p); if (e == null) { System.out.println("missing " + p); continue; }
                BufferedImage b = ImageIO.read(zip.getInputStream(e)); boolean moves = zip.getEntry(p + ".mcmeta") != null;
                load(1 + i, b, moves ? b.getHeight() / b.getWidth() : 1); have[i] = true;
            }
            for (int i = 0; i < models.length; i++) {
                String n = LegendVfxModel.name(i); Object geo = json(zip, LegendVfxModel.geo(n)), move = json(zip, LegendVfxModel.animation(n));
                models[i] = LegendVfxModel.read(geo, move);
            }
        }
        new File(a[1]).mkdirs();
        if (a[0].equals("sheets")) {
            List<String> ids = a.length > 2 ? Arrays.asList(a).subList(2, a.length) : LegacyWeaponRules.MAJOR_IDS;
            int cols = 6, w = W, h = H, per = 8;
            for (int s = 0; s * per < ids.size(); s++) {
                int n = Math.min(per, ids.size() - s * per);
                BufferedImage out = new BufferedImage(cols * w / 2, n * h / 2, 1);
                for (int i = 0; i < n; i++) {
                    String id = ids.get(s * per + i); int total = length(id);
                    night = (i & 1) == 1;
                    for (int c = 0; c < cols; c++) { float[] at = {.1f, .22f, .36f, .52f, .7f, .87f}; BufferedImage fr = frame(id, total * at[c]); out.getGraphics().drawImage(fr.getScaledInstance(w / 2, h / 2, java.awt.Image.SCALE_AREA_AVERAGING), c * w / 2, i * h / 2, null); }
                }
                ImageIO.write(out, "png", new File(a[1], "sheet" + s + ".png")); System.out.println("sheet" + s + " " + ids.subList(s * per, s * per + n));
            }
            System.out.println("most quads in one frame: " + most);
        } else if (a[0].equals("shots")) { // shots DIR power@tick ...
            int cols = Integer.getInteger("cols", 4), n = a.length - 2; BufferedImage out = new BufferedImage(cols * W, (n + cols - 1) / cols * H, 1);
            for (int i = 0; i < n; i++) { String[] q = a[2 + i].split("@"); night = NIGHT.contains(q[0]); out.getGraphics().drawImage(frame(q[0], Float.parseFloat(q[1]) + 4), i % cols * W, i / cols * H, null); }
            ImageIO.write(out, "png", new File(a[1], "shots.png"));
        } else {
            List<String> ids = a.length > 2 ? Arrays.asList(a).subList(2, a.length) : LegacyWeaponRules.MAJOR_IDS;
            night = false;
            ids.parallelStream(); // frames share buffers, so one at a time
            for (String id : ids) { File d = new File(a[1], id); d.mkdirs(); int n = length(id); night = NIGHT.contains(id);
                for (int i = 0; i < n * 3 / 2; i++) ImageIO.write(frame(id, i / 1.5f), "bmp", new File(d, String.format("%03d.bmp", i))); }
        }
    }
    static final LegendVfxModel[] models = new LegendVfxModel[new LegendVfxMesh().models.length];
    static Object json(java.util.zip.ZipFile zip, String path) throws Exception { try (var r = new java.io.InputStreamReader(zip.getInputStream(zip.getEntry(path)), "UTF-8")) { return new com.google.gson.Gson().fromJson(r, Object.class); } }
    /** frames: how many pictures stand on top of each other in an animated file. */
    static void load(int list, BufferedImage b, int frames) { tw[list] = b.getWidth(); th[list] = b.getHeight() / frames; still[list] = frames; tex[list] = b.getRGB(0, 0, b.getWidth(), b.getHeight(), null, 0, b.getWidth()); }
    static int shown;
    static final Set<String> NIGHT = Set.of("shadow_rise", "shadow_charge", "shadow_atomic", "shadow_all_range", "all_seeing", "stormcaller", "death_ward", "shadow_step", "genocide", "starfall", "demon_lords_ambition", "thunder_chain", "plague_bearer", "spirit_bane", "void_rift", "mirage", "magicule_feedback", "death_sentence");
    static final Set<String> AURA = Set.of("sovereign_vitality", "skyfall", "sovereign_rally", "demon_lords_ambition", "all_seeing", "warlords_banner"), TWO = Set.of("death_sentence", "winters_grasp", "plague_bearer");
    static final Set<String> SELF = Set.of("death_ward", "second_dawn", "blood_tempo", "mirage", "bulwark", "adaptive_aegis", "shadow_cocoon", "shadow_rise", "shadow_hush", "shadow_latent", "shadow_arms", "shadow_charge", "shadow_all_range");
    static final Set<String> ALLIES = Set.of("sovereign_rally", "warlords_banner", "eternal_oath");
    static int most;

    static int length(String id) { return 4 + (AURA.contains(id) ? 56 : LegendVfxCue.life(id, 0)) + (TWO.contains(id) ? LegendVfxCue.life(id, 1) : 0) + 4; }
    static float radius(String id) { return switch (id) { case "world_eaters_echo" -> 16; case "void_rift", "sovereign_rally", "storm_vortex", "seismic_pulse" -> 8; case "demon_lords_ambition", "gravity_well" -> 7; case "all_seeing" -> 20; case "inferno_eruption" -> 6; case "shadow_cocoon" -> 2.2f; case "shadow_rise", "shadow_atomic" -> 9; case "shadow_hush" -> 3; case "shadow_all_range" -> 24; default -> 5; }; }

    static final double[][] OTHERS = {{5.4, 0, -1.9}, {5.6, 0, 1.5}, {3.3, 0, -3.2}, {2.6, 0, 2.9}};
    static LegendVfxCue cue(String id, int phase) {
        boolean ally = ALLIES.contains(id), self = AURA.contains(id) || SELF.contains(id);
        double[] p = new double[12];
        for (int i = 0; i < 4; i++) { double[] o = other(id, i); p[i * 3] = o[0]; p[i * 3 + 1] = .95; p[i * 3 + 2] = o[2]; }
        if (id.equals("shadow_step")) p = new double[] {0, .9, 0, 4.1, .9, 0};
        if (Set.of("true_edge", "life_reaver", "abyssal_feast", "death_sentence", "glacial_prison", "storm_vortex", "inferno_eruption", "seismic_pulse", "tidal_cage", "echo_strike", "sovereign_vitality", "skyfall", "all_seeing").contains(id) || id.startsWith("shadow_") && !id.equals("shadow_step")) p = new double[0];
        return new LegendVfxCue(id, phase, -1, -1, 0, 0, 0, 1.8f, self ? 0 : id.equals("shadow_atomic") || id.equals("shadow_quiet") ? 14 : id.equals("shadow_cut") ? 8 : 3, id.equals("shadow_cut") ? 1.2 : 0, 0, self ? 1.8f : 1.95f, .6f, radius(id), id.equals("shadow_step") ? 180 : 0, 4242, p);
    }
    static double[] other(String id, int i) { return ALLIES.contains(id) ? new double[][] {{-1.6, 0, -1.6}, {-1.9, 0, 1.4}, {.9, 0, -2.4}, {1.2, 0, 2.2}}[i] : OTHERS[i]; }

    static BufferedImage frame(String id, float tick) {
        float t = tick - 4;
        boolean wide = id.equals("world_eaters_echo"), self = AURA.contains(id) || SELF.contains(id);
        double mx = id.equals("shadow_atomic") || id.equals("shadow_quiet") ? 10 : id.equals("shadow_cut") ? 4 : self ? .3 : id.equals("shadow_step") ? 2 : 2.0, dist = id.equals("shadow_all_range") ? 74 : id.equals("shadow_atomic") ? 34 : id.equals("shadow_quiet") ? 20 : id.equals("shadow_rise") ? 13 : id.equals("shadow_cut") ? 11 : wide ? 21 : id.equals("starfall") || id.equals("final_judgment") || id.equals("stormcaller") ? 12.5 : id.equals("second_dawn") ? 9.5 : id.equals("all_seeing") ? 10 : self ? 6.4 : 8.6;
        look(mx - dist * .72, 1.3 + dist * .27, dist * .62, mx, id.equals("shadow_all_range") ? 12 : id.equals("shadow_atomic") ? 6 : id.equals("shadow_rise") ? 3 : wide ? 1.4 : id.equals("starfall") ? 3.4 : dist > 11 ? 2.5 : 1.15, 0);
        if (FIRST) look(.05, 1.62, 0, 3, 1.25, 0);
        focal = H * (FIRST ? .72 : 1.25); col = new float[W * H * 3]; dep = new float[W * H]; Arrays.fill(dep, 1e9f);
        ground();
        boolean dead = tick > 4 && Set.of("genocide", "life_reaver", "abyssal_feast", "ashen_wake", "predators_gluttony", "world_eaters_echo").contains(id) || id.equals("death_sentence") && t > 44 + 6 || id.equals("final_judgment") && t > 10 || id.equals("winters_grasp") && t > 22 + 6 || id.equals("plague_bearer") && t > 22;
        boolean stepped = id.equals("shadow_step") && t > 2;
        if (!FIRST && !(id.equals("mirage") && t > 1 && t < 30)) figure(stepped ? 4.1 : 0, 0, stepped ? -1 : 1, 0x3A5BA8, 0xE0B090, 0x2C3350);
        if (!self && !dead && !id.startsWith("shadow_") || id.equals("shadow_step") && !dead) figure(3, 0, -1, 0x2F7F86, 0x5E9A4A, 0x343A78);
        if (cue(id, 0).points().length > 6) for (int i = 0; i < 4; i++) { double[] o = other(id, i); boolean gone = id.equals("genocide") && t > 13; if (!gone) figure(o[0], o[2], -1, ALLIES.contains(id) ? 0x9A7A30 : 0x2F7F86, ALLIES.contains(id) ? 0xD8A880 : 0x5E9A4A, 0x343A48); }
        if (t >= 0) {
            LegendVfxMesh m = new LegendVfxMesh(); System.arraycopy(have, 0, m.have, 0, have.length); System.arraycopy(models, 0, m.models, 0, models.length); m.rx = (float) r[0]; m.ry = (float) r[1]; m.rz = (float) r[2]; m.ux = (float) u[0]; m.uy = (float) u[1]; m.uz = (float) u[2];
            LegendVfxScenes s = new LegendVfxScenes(m); s.camera(eye[0], eye[1], eye[2]); s.detail(1, false, FIRST);
            int first = LegendVfxCue.life(id, 0); shown = (int) (t / 2);
            if (AURA.contains(id)) s.draw(cue(id, 2), t, t, t, 0, 0, 0); else { s.draw(cue(id, 0), t, t + HELD_OPEN, t, 0, 0, 0); if (TWO.contains(id)) s.draw(cue(id, 1), t - first, t - first, t - first, 0, 0, 0); }
            most = Math.max(most, m.total());
            for (int n = 1; n <= LegendVfxMesh.LISTS; n++) { int l = n % LegendVfxMesh.LISTS; long[] order = m.farToNear(l); for (int k = 0; k < m.quads[l]; k++) { int q = (int) order[k]; float[] p = m.xyzuv[l]; int[] c = m.argb[l]; tri(p, c, q, 0, 1, 2, l); tri(p, c, q, 0, 2, 3, l); } }
        }
        BufferedImage b = new BufferedImage(W, H, 1);
        for (int i = 0; i < W * H; i++) b.setRGB(i % W, i / W, (int) (Math.min(1, col[i * 3]) * 255) << 16 | (int) (Math.min(1, col[i * 3 + 1]) * 255) << 8 | (int) (Math.min(1, col[i * 3 + 2]) * 255));
        return b;
    }
    static void look(double ex, double ey, double ez, double tx, double ty, double tz) {
        eye = new double[] {ex, ey, ez}; f = norm(new double[] {tx - ex, ty - ey, tz - ez}); r = norm(cross(f, new double[] {0, 1, 0})); u = cross(r, f);
    }
    static double[] cross(double[] a, double[] b) { return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] norm(double[] a) { double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); return new double[] {a[0] / l, a[1] / l, a[2] / l}; }

    static void ground() {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double sx = (x + .5 - W / 2.0) / focal, sy = -(y + .5 - H / 2.0) / focal, dx = f[0] + r[0] * sx + u[0] * sy, dy = f[1] + r[1] * sx + u[1] * sy, dz = f[2] + r[2] * sx + u[2] * sy; int i = y * W + x;
            float br, bg, bb;
            if (dy < -1e-3) {
                double t = -eye[1] / dy, gx = eye[0] + dx * t, gz = eye[2] + dz * t; dep[i] = (float) t;
                int h = (int) Math.floor(gx * 8) * 734287 ^ (int) Math.floor(gz * 8) * 912271; h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15; float n = .82f + .22f * ((h & 255) / 255f);
                double ex = gx - Math.floor(gx), ez = gz - Math.floor(gz); if (ex < .03 || ez < .03) n *= .93f; float fog = (float) Math.min(1, t / 70);
                br = .40f * n * (1 - fog) + .70f * fog; bg = .60f * n * (1 - fog) + .82f * fog; bb = .27f * n * (1 - fog) + .97f * fog;
            } else { float k = (float) Math.min(1, dy * 2.2); br = .70f - .22f * k; bg = .82f - .18f * k; bb = 1f - .03f * k; dep[i] = 1e8f; }
            if (night) { br *= .26f; bg *= .30f; bb *= .46f; }
            col[i * 3] = br; col[i * 3 + 1] = bg; col[i * 3 + 2] = bb;
        }
    }
    /** A blocky person looking along +x (side 1) or -x (side -1). */
    static void figure(double x, double z, int side, int shirt, int skin, int legs) {
        box(x - .12, 0, z - .24, x + .12, .72, z + .24, legs); box(x - .12, .72, z - .24, x + .12, 1.42, z + .24, shirt); box(x - .24, 1.42, z - .24, x + .24, 1.9, z + .24, skin);
        box(x - .1 + side * .1, .74, z + .24, x + .1 + side * .1, 1.4, z + .46, skin); box(x - .1, .74, z - .46, x + .1, 1.4, z - .24, skin);
        if (side == 1 && shirt == 0x3A5BA8 || shirt == 0x3A5BA8) box(x + side * .15, .85, z + .32, x + side * 1.0, .95, z + .38, 0xD0D8E0);
    }
    static void box(double x0, double y0, double z0, double x1, double y1, double z1, int c) {
        if (x1 < x0) { double t = x0; x0 = x1; x1 = t; }
        double[][] v = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] q = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 5, 6, 2}, {3, 2, 6, 7}, {0, 1, 5, 4}}; float[] sh = {.72f, .82f, .62f, .62f, 1f, .5f};
        for (int i = 0; i < 6; i++) solid(v[q[i][0]], v[q[i][1]], v[q[i][2]], v[q[i][3]], c, sh[i] * (night ? .42f : 1));
    }
    static void solid(double[] a, double[] b, double[] c, double[] d, int rgb, float s) {
        float[] p = new float[20]; double[][] v = {a, b, c, d}; for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) p[i * 5 + k] = (float) (v[i][k] - eye[k]);
        int k = 0xFF000000 | (int) ((rgb >> 16 & 255) * s) << 16 | (int) ((rgb >> 8 & 255) * s) << 8 | (int) ((rgb & 255) * s); int[] cs = {k, k, k, k}; tri(p, cs, 0, 0, 1, 2, -1); tri(p, cs, 0, 0, 2, 3, -1);
    }
    /** list -1 = the stand-in figures. Everything writes depth. */
    static void tri(float[] p, int[] c, int q, int i0, int i1, int i2, int list) {
        int[] ix = {i0, i1, i2}; List<double[]> in = new ArrayList<>(), poly = new ArrayList<>(); // x, y, z in view space, then u v a r g b
        for (int k = 0; k < 3; k++) { int o = q * 20 + ix[k] * 5, a = c[q * 4 + ix[k]]; double dx = p[o], dy = p[o + 1], dz = p[o + 2];
            in.add(new double[] {dx * r[0] + dy * r[1] + dz * r[2], dx * u[0] + dy * u[1] + dz * u[2], dx * f[0] + dy * f[1] + dz * f[2], p[o + 3], p[o + 4], (a >>> 24) / 255.0, (a >> 16 & 255) / 255.0, (a >> 8 & 255) / 255.0, (a & 255) / 255.0}); }
        for (int k = 0; k < 3; k++) { double[] v = in.get(k), w = in.get((k + 1) % 3); boolean vi = v[2] > .1, wi = w[2] > .1; if (vi) poly.add(v); if (vi != wi) { double s = (.1 - v[2]) / (w[2] - v[2]); double[] m = new double[9]; for (int e = 0; e < 9; e++) m[e] = v[e] + (w[e] - v[e]) * s; poly.add(m); } }
        for (int k = 2; k < poly.size(); k++) fill(poly.get(0), poly.get(k - 1), poly.get(k), list);
    }
    static void fill(double[] a0, double[] a1, double[] a2, int list) {
        double[][] vs = {a0, a1, a2}; double[] X = new double[3], Y = new double[3], Z = new double[3]; double[][] at = new double[3][];
        for (int k = 0; k < 3; k++) { double[] v = vs[k]; X[k] = W / 2.0 + v[0] / v[2] * focal; Y[k] = H / 2.0 - v[1] / v[2] * focal; Z[k] = 1 / v[2]; at[k] = Arrays.copyOfRange(v, 3, 9); }
        double area = (X[1] - X[0]) * (Y[2] - Y[0]) - (X[2] - X[0]) * (Y[1] - Y[0]); if (Math.abs(area) < 1e-6) return;
        int xa = (int) Math.max(0, Math.floor(Math.min(X[0], Math.min(X[1], X[2])))), xb = (int) Math.min(W - 1, Math.ceil(Math.max(X[0], Math.max(X[1], X[2])))), ya = (int) Math.max(0, Math.floor(Math.min(Y[0], Math.min(Y[1], Y[2])))), yb = (int) Math.min(H - 1, Math.ceil(Math.max(Y[0], Math.max(Y[1], Y[2]))));
        for (int y = ya; y <= yb; y++) for (int x = xa; x <= xb; x++) {
            double px = x + .5, py = y + .5, w0 = ((X[1] - px) * (Y[2] - py) - (X[2] - px) * (Y[1] - py)) / area, w1 = ((X[2] - px) * (Y[0] - py) - (X[0] - px) * (Y[2] - py)) / area, w2 = 1 - w0 - w1; if (w0 < 0 || w1 < 0 || w2 <= 0) continue;
            double iz = w0 * Z[0] + w1 * Z[1] + w2 * Z[2], z = 1 / iz; int i = y * W + x; if (z > dep[i] + 1e-3) continue;
            double[] v = new double[6]; for (int k = 0; k < 6; k++) v[k] = (w0 * Z[0] * at[0][k] + w1 * Z[1] * at[1][k] + w2 * Z[2] * at[2][k]) * z;
            if (list < 0) { dep[i] = (float) z; col[i * 3] = (float) v[3]; col[i * 3 + 1] = (float) v[4]; col[i * 3 + 2] = (float) v[5]; continue; }
            int down = still[list] > 1 ? shown % still[list] * th[list] : 0, t = tex[list][(down + Math.min(th[list] - 1, (int) (v[1] * th[list]))) * tw[list] + Math.min(tw[list] - 1, (int) (v[0] * tw[list]))]; float a = (float) ((t >>> 24) / 255.0 * v[2]); if (a < .1f) continue;
            float cr = (float) ((t >> 16 & 255) / 255.0 * v[3]), cg = (float) ((t >> 8 & 255) / 255.0 * v[4]), cb = (float) ((t & 255) / 255.0 * v[5]); dep[i] = (float) z;
            col[i * 3] = col[i * 3] * (1 - a) + cr * a; col[i * 3 + 1] = col[i * 3 + 1] * (1 - a) + cg * a; col[i * 3 + 2] = col[i * 3 + 2] * (1 - a) + cb * a;
        }
    }
}
