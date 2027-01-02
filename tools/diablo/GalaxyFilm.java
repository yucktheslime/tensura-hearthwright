import dev.yucktheslime.tensurahearthwright.client.shadow.*;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/** The world buster of the Shadow Slime in the small world of Film: java GalaxyFilm textures-folder film|ground out.rgb [first last every] */
public final class GalaxyFilm {
    public static void main(String[] a) throws Exception {
        BufferedImage b = ImageIO.read(new File(a[0], "vfx/glow.png")); Film.tw = b.getWidth(); Film.tex = b.getRGB(0, 0, Film.tw, Film.tw, null, 0, Film.tw); boolean film = a[1].equals("film"); int W = Film.W, H = Film.H;
        Film.world(30, true); Film.Body hero = Film.put(0, 0, 0, Film.shadow(true, 0)); double wait = ShadowRules.wait(Strike.GALAXY, true), R = 120; double[] foes = new double[24]; for (int i = 0; i < 8; i++) { double g = i * 2.4 + .4, d = 8 + i * 2.6, x = Math.cos(g) * d, z = Math.sin(g) * d; Film.put(x, z, 180 + Math.toDegrees(g), i % 2 == 0 ? Film.zombie() : Film.bones()); foes[i * 3] = x; foes[i * 3 + 1] = Film.floor(x, z) + 1; foes[i * 3 + 2] = z; }
        LegendVfxCue c = new LegendVfxCue("shadow_galaxy", 0, 1, -1, 0, 0, 0, 1.8f, 0, 0, 0, (float) wait, .6f, (float) R, 0, 4242, foes); Circuit floor = new Circuit(0, 0, 0, R, 26, 4242, (x, y, z) -> Film.floor(x, z));
        GlowMesh m = new GlowMesh(); GalaxyScenes s = new GalaxyScenes(m); double first = a.length > 3 ? Double.parseDouble(a[3]) : 0, last = a.length > 4 ? Double.parseDouble(a[4]) : c.life(), step = a.length > 5 ? Double.parseDouble(a[5]) : 1; int[] most = new int[3]; double carved = -1;
        try (var out = new BufferedOutputStream(new FileOutputStream(a[2]), 1 << 20)) { for (double t = first; t < last - 1e-6; t += step) {
            AlmightyCamera.Shot q = film ? GalaxyCamera.at(t, wait, R, 0) : new AlmightyCamera.Shot(-62, 7, 30, 0, 40 * Math.min(1, t / 130), 0, 74, 0); s.film = film; s.space = film && GalaxyCamera.space(t, wait);
            Film.ex = q.x(); Film.ey = Math.max(q.y(), Film.floor(q.x(), q.z()) + 1.5); Film.ez = q.z(); Film.foc = H / 2.0 / Math.tan(Math.toRadians(q.fov()) / 2); Film.look(q.lx(), q.ly(), q.lz()); hero.y = s.space ? t >= ShadowRules.GALAXY_FAR && t < wait ? -999 : GalaxyCamera.HIGH : 0;
            if (t >= wait) for (int i = 1; i < 9; i++) Film.bodies.get(i).y = -99; if (s.space) hero.y = GalaxyCamera.away(t, wait) ? -999 : GalaxyCamera.HIGH;
            s.caught = t < wait ? new double[8][] : new double[0][]; for (int i = 0; i < s.caught.length; i++) { Film.Body z = Film.bodies.get(i + 1); double[] h = GalaxyCamera.hung(i, 8, t, 0); z.x = s.space ? h[0] : foes[i * 3]; z.z = s.space ? h[2] : foes[i * 3 + 2]; z.y = s.space ? GalaxyCamera.HIGH + h[1] : foes[i * 3 + 1] - 1 + ShadowRules.hang(t); s.caught[i] = new double[] {foes[i * 3], foes[i * 3 + 1] + ShadowRules.hang(t), foes[i * 3 + 2], .6, 1.95}; if (s.space && t >= ShadowRules.GALAXY_BURST) z.y = -99; }
            Film.render(t); m.clear(); s.camX = Film.ex; s.camY = Film.ey; s.camZ = Film.ez; s.rx = Film.r[0]; s.ry = Film.r[1]; s.rz = Film.r[2]; s.ux = Film.u[0]; s.uy = Film.u[1]; s.uz = Film.u[2];
            s.draw(c, floor, t); for (int i = 0; i < 3; i++) most[i] = Math.max(most[i], m.quads[i]); Film.splat(m);
            byte[] o = new byte[W * H * 3]; for (int i = 0; i < o.length; i++) o[i] = (byte) (int) (255 * Math.pow(Math.min(1, Math.max(0, Film.col[i])), .92)); out.write(o); } }
        System.err.println("most pieces: dark " + most[0] + ", solid " + most[1] + ", light " + most[2]);
    }
}
