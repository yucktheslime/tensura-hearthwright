import dev.yucktheslime.tensurahearthwright.client.shadow.*;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** Films GlowScenes without Minecraft: java GlowPreview glow.png power radius targetDistance camDist camHeight lookHeight first last step day|night out.rgb  (first and last in ticks; run=held) */
public final class GlowPreview {
    static final int W = Integer.getInteger("w", 640), H = Integer.getInteger("h", 360);
    static float[] col = new float[W * H * 3], dep = new float[W * H]; static int[] tex; static int tw;
    static double ex, ey, ez; static double[] f = new double[3], r = new double[3], u = new double[3]; static double foc = H * 1.15;
    static double ground(double x, double z) { return (x > 6 && z > 3.5 ? 1 : 0) + (x > 9 && z > 6 ? 1 : 0) + (x < -4 && z < -4 ? 1 : 0); }
    public static void main(String[] a) throws Exception {
        BufferedImage b = ImageIO.read(new File(a[0])); tw = b.getWidth(); tex = b.getRGB(0, 0, tw, tw, null, 0, tw);
        String power = a[1]; float rad = Float.parseFloat(a[2]); double far = Double.parseDouble(a[3]), dist = Double.parseDouble(a[4]), high = Double.parseDouble(a[5]), at = Double.parseDouble(a[6]); boolean day = a[10].equals("day"), charge = power.equals("shadow_charge") || power.equals("shadow_cocoon");
        double[][] foes = switch (power) { case "shadow_chains", "shadow_dragons" -> new double[][] {{far, 0, 0}, {far + 2.4, 0, 2.2}, {far + 1.2, 0, -2.6}}; case "shadow_threads", "shadow_bullet" -> new double[][] {{far, 0, 0}}; case "shadow_box", "shadow_box_blast", "shadow_whirl", "shadow_slow" -> new double[][] {{4, 0, 2}, {-3, 0, 4}, {2, 0, -5}, {-6, 0, -3}}; default -> new double[0][]; };
        double[] points = power.equals("shadow_threads") ? new double[] {far + 1.4, 1, 0} : new double[power.equals("shadow_dragons") ? 27 : power.equals("shadow_chains") ? 18 : 0];
        for (int i = 0; i < points.length / 3 && !power.equals("shadow_threads"); i++) { boolean ch = power.equals("shadow_chains"); double[] w = foes[(ch ? i / 2 : i) % 3]; boolean second = ch && i % 2 == 1; points[i * 3] = w[0] + (second ? .6 : 0); points[i * 3 + 1] = 1 + (second ? 1.9 : 0); points[i * 3 + 2] = w[2]; }
        slime = power.equals("aura_slime"); java.util.List<double[]> all = new java.util.ArrayList<>(); if (slime) all.add(new double[] {-.42, 0, -.42, .42, .55, .42, 0x101018}); else all.addAll(java.util.List.of(BODY));
        for (double[] w : foes) for (double[] q : BODY) all.add(new double[] {q[0] + w[0], q[1], q[2] + w[2], q[3] + w[0], q[4], q[5] + w[2], q[6] == 0xC49A78 ? 0x5E8C4A : 0x3A6A72}); bodies = all.toArray(new double[0][]);
        LegendVfxCue c = new LegendVfxCue(power, 0, -1, -1, 0, 0, 0, 1.8f, far, power.equals("shadow_cut") ? 1.2 : power.equals("shadow_threads") || power.equals("shadow_bullet") ? 1 : 0, 0, 1.8f, .6f, rad, 0, 4242, points);
        double q = GlowScenes.floorRadius(c); boolean there = GlowScenes.atTarget(power);
        Circuit floor = q <= 0 ? null : new Circuit(there ? far : 0, 0, 0, q, GlowScenes.trunks(c), 4242, (x, y, z) -> ground(x, z));
        GlowMesh m = new GlowMesh(); GlowScenes s = new GlowScenes(m); int most = 0;
        try (var out = new BufferedOutputStream(new FileOutputStream(a[11]))) {
            for (double t = Double.parseDouble(a[7]); t < Double.parseDouble(a[8]); t += Double.parseDouble(a[9])) {
                double turn = Math.toRadians(-118 + t * .12), mx = far * .55; ex = mx + Math.cos(turn) * dist; ez = Math.sin(turn) * dist; ey = high; look(mx, at, 0);
                java.util.Arrays.fill(dep, 1e9f); world(day);
                m.clear(); s.camX = ex; s.camY = ey; s.camZ = ez; s.rx = r[0]; s.ry = r[1]; s.rz = r[2]; s.ux = u[0]; s.uy = u[1]; s.uz = u[2];
                double age = charge ? t < 8 ? t : 8 + (t - 8) % 10 : t; s.mine = true;
                if (power.startsWith("aura")) s.aura(0, 0, 0, slime ? .84 : .6, slime ? .55 : 1.8, rad, slime, false, t, 7, (x, y, z) -> ground(x, z)); else if (power.equals("wings")) { s.aura(0, 0, 0, .6, 1.8, 1, false, false, t, 7, (x, y, z) -> ground(x, z)); s.wings(0, 0, 0, -90, rad, Math.sin(t * .35), t, 1); } else s.draw(c, floor, age, t, 0, 0, 0); most = Math.max(most, m.quads[GlowMesh.LIGHT]);
                for (int l = 0; l < GlowMesh.LISTS; l++) for (int i = 0; i < m.quads[l]; i++) { tri(m, l, i * 4, i * 4 + 1, i * 4 + 2); tri(m, l, i * 4, i * 4 + 2, i * 4 + 3); }
                byte[] o = new byte[W * H * 3]; for (int i = 0; i < o.length; i++) o[i] = (byte) (int) Math.min(255, col[i] * 255); out.write(o);
            }
        }
        System.out.println(power + " pieces " + most);
    }
    static boolean slime; static double[][] bodies;
    static void look(double x, double y, double z) { f = new double[] {x - ex, y - ey, z - ez}; norm(f); r = new double[] {-f[2], 0, f[0]}; norm(r); u = new double[] {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]}; }
    static void norm(double[] v) { double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); for (int i = 0; i < 3; i++) v[i] /= l; }
    static final double[][] BODY = {{-.13, 0, -.13, .13, .75, .13, 0x23232B}, {-.13, .75, -.25, .13, 1.4, .25, 0x15151C}, {-.12, .78, -.38, .12, 1.4, -.25, 0x1B1B24}, {-.12, .78, .25, .12, 1.4, .38, 0x1B1B24}, {-.22, 1.42, -.22, .22, 1.86, .22, 0xC49A78}};
    static void world(boolean day) {
        for (int py = 0; py < H; py++) for (int px = 0; px < W; px++) {
            double a = (px - W / 2.0) / foc, b = (H / 2.0 - py) / foc; double[] d = {f[0] + r[0] * a + u[0] * b, f[1] + r[1] * a + u[1] * b, f[2] + r[2] * a + u[2] * b}; int i = py * W + px;
            float s = (float) Math.max(0, d[1]); float cr = day ? .62f - s * .25f : .05f, cg = day ? .76f - s * .2f : .06f, cb = day ? .96f : .13f; double hit = 1e9;
            if (d[1] < 0) for (double k = (2.02 - ey) / d[1], n = 0; k < 90 && n < 400; k += .06, n++) { double x = ex + d[0] * k, y = ey + d[1] * k, z = ez + d[2] * k; if (k > 45) { k = -ey / d[1]; x = ex + d[0] * k; z = ez + d[2] * k; y = -1e-6; } if (k > 0 && y <= ground(x, z)) { hit = k; long h = (long) Math.floor(x * 16) * 73428767L ^ (long) Math.floor(z * 16) * 912931L; float v = .85f + .15f * ((h >> 5 & 15) / 15f); boolean side = ground(x, z) - y > .07; float l = day ? 1 : .30f; if (side) l *= .7f; boolean dirt = side && ground(x, z) - y > .2; cr = (dirt ? .45f : .36f) * v * l; cg = (dirt ? .32f : .56f) * v * l; cb = (dirt ? .2f : .24f) * v * l; float fog = (float) Math.min(1, k / 90); cr += ((day ? .6f : .05f) - cr) * fog; cg += ((day ? .75f : .06f) - cg) * fog; cb += ((day ? .95f : .13f) - cb) * fog; break; } }
            for (double[] q : bodies) { double t0 = 0, t1 = 1e9; int ax = 0; double[] o = {ex, ey, ez}; for (int k = 0; k < 3; k++) { double p = (q[k] - o[k]) / d[k], w = (q[k + 3] - o[k]) / d[k]; if (p > w) { double x = p; p = w; w = x; } if (p > t0) { t0 = p; ax = k; } t1 = Math.min(t1, w); } if (t0 < t1 && t0 < hit && t0 > 0) { hit = t0; int c = (int) q[6]; float l = (ax == 1 ? 1 : ax == 0 ? .8f : .65f) * (day ? 1 : .5f); cr = (c >> 16 & 255) / 255f * l; cg = (c >> 8 & 255) / 255f * l; cb = (c & 255) / 255f * l; } }
            col[i * 3] = cr; col[i * 3 + 1] = cg; col[i * 3 + 2] = cb; dep[i] = (float) hit;
        }
    }
    static void tri(GlowMesh m, int l, int A, int B, int C) {
        int[] id = {A, B, C}; double[][] v = new double[3][]; 
        for (int i = 0; i < 3; i++) { int k = id[i] * 5; double x = m.at[l][k], y = m.at[l][k + 1], z = m.at[l][k + 2], d = x * f[0] + y * f[1] + z * f[2]; if (d < .05) d = .05; int c = m.argb[l][id[i]]; double w = 1 / d; v[i] = new double[] {W / 2.0 + (x * r[0] + y * r[1] + z * r[2]) * w * foc, H / 2.0 - (x * u[0] + y * u[1] + z * u[2]) * w * foc, w, m.at[l][k + 3] * w, m.at[l][k + 4] * w, (c >> 16 & 255) / 255.0 * w, (c >> 8 & 255) / 255.0 * w, (c & 255) / 255.0 * w, (c >>> 24) / 255.0 * w}; }
        double area = (v[1][0] - v[0][0]) * (v[2][1] - v[0][1]) - (v[2][0] - v[0][0]) * (v[1][1] - v[0][1]); if (Math.abs(area) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.floor(Math.min(v[0][0], Math.min(v[1][0], v[2][0])))), x1 = (int) Math.min(W - 1, Math.ceil(Math.max(v[0][0], Math.max(v[1][0], v[2][0])))), y0 = (int) Math.max(0, Math.floor(Math.min(v[0][1], Math.min(v[1][1], v[2][1])))), y1 = (int) Math.min(H - 1, Math.ceil(Math.max(v[0][1], Math.max(v[1][1], v[2][1]))));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            double px = x + .5, py = y + .5, a = ((v[1][0] - px) * (v[2][1] - py) - (v[2][0] - px) * (v[1][1] - py)) / area, b = ((v[2][0] - px) * (v[0][1] - py) - (v[0][0] - px) * (v[2][1] - py)) / area, c = 1 - a - b;
            if (a < 0 || b <= 0 || c <= 0) continue; double w = a * v[0][2] + b * v[1][2] + c * v[2][2], d = 1 / w; int i = y * W + x; if (l != GlowMesh.DARK && d > dep[i] + .02) continue;
            double tu = (a * v[0][3] + b * v[1][3] + c * v[2][3]) * d * tw - .5, tv = (a * v[0][4] + b * v[1][4] + c * v[2][4]) * d * tw - .5; int iu = (int) Math.floor(tu), iv = (int) Math.floor(tv); double fu = tu - iu, fv = tv - iv;
            double al = (px(iu, iv) * (1 - fu) + px(iu + 1, iv) * fu) * (1 - fv) + (px(iu, iv + 1) * (1 - fu) + px(iu + 1, iv + 1) * fu) * fv; al *= (a * v[0][8] + b * v[1][8] + c * v[2][8]) * d; if (al < .002) continue;
            for (int k = 0; k < 3; k++) { double s = (a * v[0][5 + k] + b * v[1][5 + k] + c * v[2][5 + k]) * d; int j = i * 3 + k; col[j] = l != GlowMesh.LIGHT ? (float) (col[j] * (1 - al) + s * al) : (float) Math.min(1, col[j] + s * al); }
        }
    }
    static double px(int x, int y) { return (tex[Math.max(0, Math.min(tw - 1, y)) * tw + Math.max(0, Math.min(tw - 1, x))] & 255) / 255.0; }
}
