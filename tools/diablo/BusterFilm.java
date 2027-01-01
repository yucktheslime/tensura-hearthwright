import dev.yucktheslime.tensurahearthwright.client.shadow.*;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** The Diablo cutscenes in the small world of tools/shadow/Film: java BusterFilm textures-folder annihilation|nova|throne|gravity out.rgb [first last every] */
public final class BusterFilm {
    public static void main(String[] a) throws Exception {
        BufferedImage b = ImageIO.read(new File(a[0], "vfx/glow.png")); Film.tw = b.getWidth(); Film.tex = b.getRGB(0, 0, Film.tw, Film.tw, null, 0, Film.tw);
        Page page = switch (a[1]) { case "annihilation" -> Page.ANNIHILATION_SPHERE; case "nova" -> Page.WHITE_NOVA; case "gravity" -> Page.GRAVITY_ABYSS; default -> Page.ABYSSAL_THRONE; }; boolean chain = page == Page.GRAVITY_ABYSS; int ticks = chain ? 144 : page == Page.ANNIHILATION_SPHERE ? 80 : page == Page.WHITE_NOVA ? 64 : 200, end = ticks + BusterCamera.after(page); double r = chain ? 8 : page == Page.ANNIHILATION_SPHERE ? 0 : page == Page.WHITE_NOVA ? 64 : 48; double[] A = {0, 0, 0}, B = page == Page.ABYSSAL_THRONE ? A : new double[] {page == Page.WHITE_NOVA ? 20 : chain ? 16 : 15, chain ? 1.35 : 0, 0};
        Film.world(page == Page.ABYSSAL_THRONE ? 52 : 26, false); Film.Body hero = Film.put(0, 0, 0, Film.shadow(false, 0)); double[][] v = new double[0][];
        if (chain) { double[][] big = Film.zombie(); for (double[] q : big) for (int i = 0; i < 6; i++) q[i] *= 1.4; Film.put(B[0], 0, 180, big); Film.put(B[0] + 5, 1, 180, Film.bones()); } else if (page == Page.ANNIHILATION_SPHERE) { double[][] big = Film.zombie(); for (double[] q : big) for (int i = 0; i < 6; i++) q[i] *= 1.7; Film.put(B[0], 0, 180, big); } else if (page == Page.WHITE_NOVA) for (int i = 0; i < 9; i++) Film.put(B[0] + Math.cos(i * .7) * (7 + i), Math.sin(i * .7) * (7 + i), 180 + i * 20, i % 2 == 0 ? Film.zombie() : Film.bones());
        else { v = new double[7][]; for (int i = 0; i < 7; i++) { double x = 9 + 2.4 * (i % 3), z = (i - 3) * 2.4; Film.put(x, z, 180, i % 2 == 0 ? Film.zombie() : Film.bones()); v[i] = new double[] {x, 0, z, .6, 1.95}; } }
        GlowMesh m = new GlowMesh(); BusterScenes s = new BusterScenes(m); s.dome = true; s.victims = v; if (chain) s.struck = new double[][] {B, {B[0] + 5, 1, 1}}; double first = a.length > 3 ? Double.parseDouble(a[3]) : 0, last = a.length > 4 ? Double.parseDouble(a[4]) : end, step = a.length > 5 ? Double.parseDouble(a[5]) : 20 / Film.FPS; int[] most = new int[3]; int W = Film.W, H = Film.H;
        try (var out = new BufferedOutputStream(new FileOutputStream(a[2]), 1 << 20)) { for (double t = first; t < last - 1e-6; t += step) {
            BusterCamera.Shot c = BusterCamera.shot(page, t, ticks, A, B, 1, 0, r); double shake = chain ? t > 100 ? .35 * Math.exp(-(t - 100) / 9) : 0 : page == Page.ABYSSAL_THRONE ? 0 : t > ticks + 2 ? .5 * Math.exp(-(t - ticks - 2) / 12) * (r > 0 ? 1.6 : .5) : 0;
            Film.ex = c.x() + shake * Math.sin(t * 3.1); Film.ey = Math.max(c.y() + shake * Math.sin(t * 3.9 + 1), Film.floor(c.x(), c.z()) + .25); Film.ez = c.z(); Film.look(c.lx(), c.ly(), c.lz()); double g = Math.toRadians(c.roll()), cs = Math.cos(g), sn = Math.sin(g); for (int i = 0; i < 3; i++) { double x = Film.r[i], y = Film.u[i]; Film.r[i] = x * cs + y * sn; Film.u[i] = y * cs - x * sn; } Film.foc = H / 2.0 / Math.tan(Math.toRadians(c.fov()) / 2);
            for (Film.Body q : Film.bodies) if (q != hero && (page == Page.ANNIHILATION_SPHERE && t > 52 || page == Page.WHITE_NOVA && t > ticks + 3 || page == Page.ABYSSAL_THRONE && t > 177)) q.y = -99;
            Film.render(t); m.clear(); s.camX = Film.ex; s.camY = Film.ey; s.camZ = Film.ez; s.rx = Film.r[0]; s.ry = Film.r[1]; s.rz = Film.r[2]; s.ux = Film.u[0]; s.uy = Film.u[1]; s.uz = Film.u[2];
            s.draw(page, t < ticks ? 2 : 3, 4242, t < ticks ? t : t - ticks, ticks, r, 0, 0, 0, 1, 0, B[0], B[1], B[2]); for (int i = 0; i < 3; i++) most[i] = Math.max(most[i], m.quads[i]); Film.splat(m);
            byte[] o = new byte[W * H * 3]; int bar = (int) Math.round(H * c.bars()); for (int i = 0; i < o.length; i++) { int y = i / 3 / W; double k = Math.pow(Math.min(1, Math.max(0, Film.col[i])), .92); k = k * (1 - c.black()); k += (1 - k) * c.white(); o[i] = (byte) (int) (y < bar || y >= H - bar ? 0 : 255 * k); } out.write(o); } }
        System.err.println(a[1] + " most pieces: dark " + most[0] + ", solid " + most[1] + ", light " + most[2]);
    }
}
