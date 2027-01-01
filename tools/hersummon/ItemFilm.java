import dev.yucktheslime.tensurahearthwright.client.shadow.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** The Earth items in the small world of Film: java ItemFilm textures-folder laser|spray|lighter|bandage|pharmacy out.rgb [first last every]. The first 20 ticks are him getting ready. */
public final class ItemFilm {
    static double l(double a, double b, double q) { q = q < 0 ? 0 : q > 1 ? 1 : q; q = q * q * (3 - 2 * q); return a + (b - a) * q; }
    public static void main(String[] a) throws Exception {
        BufferedImage b = ImageIO.read(new File(a[0], "vfx/glow.png")); Film.tw = b.getWidth(); Film.tex = b.getRGB(0, 0, Film.tw, Film.tw, null, 0, Film.tw); String clip = a[1]; boolean heal = clip.equals("bandage") || clip.equals("pharmacy");
        Film.world(clip.equals("laser") ? 20 : 18, false); Film.Body hero = Film.put(0, 0, 0, Film.shadow(false, 0)), other = heal ? null : Film.put(10, 0, 180, Film.zombie()); if (clip.equals("bandage")) Film.put(-5, 0, 0, Film.shadow(false, 0)); if (clip.equals("spray") || clip.equals("lighter")) for (int i = 0; i < 4; i++) Film.put(9 + i * 1.3, (i % 2 == 0 ? 1 : -1) * (1.6 + i * .5), 180, Film.zombie());
        double[] hand = {.55, 1.35, .30}, dir = {1, 0, 0}, target = {10, 1.5, 0}, feet = {0, 0, 0}; double[][] scar = new double[25][]; double most = 0;
        for (int i = 0; i < 25; i++) { double g = (i / 24.0 - .5) * 1.1, d = 30; for (; d < 150; d += .5) { double x = Math.cos(g) * d, z = Math.sin(g) * d; if (Film.floor(x, z) > 1 + (d - 30) * .02 + 3 * (.5 + .5 * Math.sin(i * .35))) break; } scar[i] = new double[] {Math.cos(g) * d, Film.floor(Math.cos(g) * d, Math.sin(g) * d), Math.sin(g) * d}; }
        GlowMesh m = new GlowMesh(); EarthItemScenes s = new EarthItemScenes(m); int[] top = new int[3]; int W = Film.W, H = Film.H, stay = switch (clip) { case "laser" -> EarthItemScenes.LASER; case "spray" -> EarthItemScenes.SPRAY; case "lighter" -> EarthItemScenes.LIGHTER; case "bandage" -> EarthItemScenes.BANDAGE; default -> EarthItemScenes.PHARMACY; };
        double first = a.length > 3 ? Double.parseDouble(a[3]) : 0, last = a.length > 4 ? Double.parseDouble(a[4]) : stay + 20, step = a.length > 5 ? Double.parseDouble(a[5]) : 20 / Film.FPS;
        try (var out = new BufferedOutputStream(new FileOutputStream(a[2]), 1 << 20)) { for (double t = first; t < last - 1e-6; t += step) {
            double age = t - 20;
            switch (clip) { // where somebody next to him would stand, a little behind
                case "laser" -> { Film.ex = l(-2.2, -6.5, (age - 4) / 14); Film.ey = l(2.1, 5.2, (age - 4) / 14); Film.ez = l(1.9, 3.4, (age - 4) / 14); Film.look(l(4, 40, (age - 2) / 12), l(1.3, 5, (age - 2) / 12), 0); }
                case "spray" -> { double q = (age - 9) / 16; Film.ex = l(2.5, -14, q); Film.ey = l(1.9, 7.5, q); Film.ez = l(5.5, 20, q); Film.look(l(5.5, 9, q), l(1.2, 4, q), 0); }
                case "lighter" -> { Film.ex = -4.2; Film.ey = 3.4; Film.ez = 4.6; Film.look(7, .8, 0); }
                case "bandage" -> { Film.ex = 1.6; Film.ey = 2.0; Film.ez = 5.2; Film.look(-1.6, 1.0, 0); }
                default -> { double q = (age - 15) / 16; Film.ex = l(5.2, 17, q); Film.ey = l(1.9, 1.4, q); Film.ez = l(4, 11, q); Film.look(0, l(1.5, 9.5, q), 0); } }
            Film.ey = Math.max(Film.ey, Film.floor(Film.ex, Film.ez) + .4); Film.foc = H / 2.0 / Math.tan(Math.toRadians(70) / 2); double shake = (clip.equals("laser") && age > 17 || clip.equals("spray") && age > 12) ? .25 * Math.exp(-(age - 12) / 14) : 0; Film.ey += shake * Math.sin(t * 3.3);
            if (!heal) for (Film.Body q : Film.bodies) if (q != hero && age > (clip.equals("laser") ? 9 : clip.equals("spray") ? 12 : 16)) q.y = -99;
            Film.render(t); m.clear(); s.camX = Film.ex; s.camY = Film.ey; s.camZ = Film.ez; s.rx = Film.r[0]; s.ry = Film.r[1]; s.rz = Film.r[2]; s.ux = Film.u[0]; s.uy = Film.u[1]; s.uz = Film.u[2];
            if (age < 0) { if (clip.equals("laser")) s.laserReady(t / 20, hand, dir, 7); if (clip.equals("spray")) s.sprayReady(t / 20, hand, dir, 7); }
            else switch (clip) { case "laser" -> s.laser(age, hand, target, scar, 7); case "spray" -> s.spray(age, hand, target, 0, 7); case "lighter" -> s.lighter(age, hand, target, 0, 7); case "bandage" -> s.bandage(age, new double[] {-4.4, 1.35, .4}, feet, 7); default -> s.pharmacy(age, feet, 7); }
            for (int i = 0; i < 3; i++) top[i] = Math.max(top[i], m.quads[i]); Film.splat(m); byte[] o = new byte[W * H * 3]; for (int i = 0; i < o.length; i++) o[i] = (byte) (int) (255 * Math.pow(Math.min(1, Math.max(0, Film.col[i])), .92)); out.write(o); } }
        System.err.println(clip + " most pieces: dark " + top[0] + ", solid " + top[1] + ", light " + top[2]);
    }
}
