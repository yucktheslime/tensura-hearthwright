package dev.yucktheslime.tensurahearthwright.client.weapon;

import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

/**
 * What each of the 44 legendary powers looks like. Everything is placed on the wielder, the target and the ground, never on the
 * weapon's model, so it looks the same on a vanilla sword, a modded greatsword, a bow, a gun or a staff.
 * No Minecraft classes: tools/legend_vfx/Preview.java draws exactly this code to pictures.
 */
public final class LegendVfxScenes extends LegendVfxBrush {
    private double hx, hy, hz, hh, tx, ty, tz, cy, th, tw, yaw, R;
    private double[] pts;
    private int icon, life, circle;
    private static final int FIGURE = 44;

    public LegendVfxScenes(LegendVfxMesh mesh) { super(mesh); }

    public void camera(double x, double y, double z) { camX = x; camY = y; camZ = z; }
    public void detail(float q, boolean noFlashes) { quality = q; calm = noFlashes; }

    /** sx, sy, sz: how far the followed entity has moved since the effect began. */
    public void draw(LegendVfxCue c, float ticks, double sx, double sy, double sz) {
        age = ticks; seed = c.seed(); life = c.life();
        if (age < 0 || age >= life) return;
        hx = c.fx() + sx; hy = c.fy() + sy; hz = c.fz() + sz; hh = Math.max(.6, c.holderHeight());
        tx = c.tx() + sx; ty = c.ty() + sy; tz = c.tz() + sz;
        th = Math.max(.6, Math.min(9, c.height())); tw = Math.max(.5, Math.min(7, c.width()));
        cy = ty + th * .55; yaw = c.yaw(); R = Math.max(1.5, c.radius()); pts = c.points();
        icon = LegacyWeaponRules.MAJOR_IDS.indexOf(c.power());
        if (icon < 0) return;
        circle = LegendVfxArt.circle(c.power());
        fade = 1 - k(life - 5, life);
        if (c.phase() == LegendVfxCue.HELD) { fade = Math.min(k(0, 10), 1 - k(life - 10, life)) * .8f; held(c.power()); return; }
        boolean second = c.phase() == LegendVfxCue.SECOND;
        switch (c.power()) {
            case "genocide" -> genocide();
            case "true_edge" -> trueEdge();
            case "life_reaver" -> lifeReaver();
            case "abyssal_feast" -> abyssalFeast();
            case "death_sentence" -> { if (second) execution(); else sentence(); }
            case "glacial_prison" -> glacialPrison();
            case "storm_vortex" -> stormVortex();
            case "inferno_eruption" -> infernoEruption();
            case "thunder_chain" -> thunderChain();
            case "void_rift" -> voidRift();
            case "seismic_pulse" -> seismicPulse();
            case "tidal_cage" -> tidalCage();
            case "echo_strike" -> echoStrike();
            case "adaptive_aegis" -> adaptiveAegis();
            case "death_ward" -> deathWard();
            case "law_of_collapse" -> lawOfCollapse();
            case "stormcaller" -> stormcaller();
            case "winters_grasp" -> { if (second) wintersShatter(); else wintersTouch(); }
            case "ashen_wake" -> ashenWake();
            case "gravity_well" -> gravityWell();
            case "blood_tempo" -> bloodTempo();
            case "second_dawn" -> secondDawn();
            case "final_judgment" -> finalJudgment();
            case "crimson_pact" -> crimsonPact();
            case "plague_bearer" -> { if (second) plagueSpread(); else plagueTouch(); }
            case "starfall" -> starfall();
            case "mirage" -> mirage();
            case "bulwark" -> bulwark();
            case "absolute_severance" -> absoluteSeverance();
            case "mirror_reflection" -> mirrorReflection();
            case "predators_gluttony" -> predatorsGluttony();
            case "shadow_step" -> shadowStep();
            case "eternal_oath" -> eternalOath();
            case "magicule_feedback" -> magiculeFeedback();
            case "world_eaters_echo" -> worldEatersEcho();
            case "spirit_bane" -> spiritBane();
            case "aegis_shatter" -> aegisShatter();
            case "rulers_command" -> rulersCommand();
            default -> held(c.power());
        }
    }

    // ---------------------------------------------------------------- shared pieces
    private interface Spot { void at(int i, double x, double y, double z); }
    private void eachPoint(Spot s) { for (int i = 0; i + 2 < pts.length; i += 3) s.at(i / 3, pts[i], pts[i + 1], pts[i + 2]); }
    /** Seal on the ground: symbol in the middle, rune band turning around it. */
    private void seal(double x, double y, double z, double r, int c, int bright, double alpha, double speed) {
        double t = age * speed;
        shade(x, y, z, r * 1.25, alpha * .5);
        if (circle(x, y, z, r * 1.12, alpha)) return;
        glow(c, alpha, c, alpha * .75); ring(RUNES, x, y + .05, z, r, r * .74, 5, t);
        glow(bright, alpha * .9); flat(RING, x, y + .06, z, r * .9, -t * 1.4);
        glow(bright, alpha); iconFlat(icon, x, y + .07, z, r * .56, -90 + yaw);
    }
    /** Tensura's own magic circle for this power's element: three layers turning against each other, as its spells show it. */
    private boolean circle(double x, double y, double z, double r, double alpha) {
        if (!m.have[circle]) return false;
        artFlat(LegendVfxArt.outer(circle), x, y + .05, z, r, age * 2.2, alpha);
        artFlat(LegendVfxArt.middle(circle), x, y + .065, z, r, -age * 3, alpha);
        artFlat(LegendVfxArt.inner(circle), x, y + .08, z, r, age * 4, alpha);
        return true;
    }
    /** A person's shape, for afterimages. */
    private void figure(double x, double feet, double z, double height, int c, int bright, double alpha) {
        dark(c, alpha * .8, c, alpha * .35); emblemStand(FIGURE, x, feet + height * .5, z, height * .56);
        glow(bright, alpha * .3, c, alpha * .15); emblemStand(FIGURE, x, feet + height * .5, z, height * .56);
    }
    private void emblemStand(int cell, double x, double y, double z, double r) { iconStand(cell, x, y, z, r); }
    /** Shockwave along the ground from radius a to b. */
    private void wave(double x, double y, double z, double a, double b, float t, double thick, int c, int inner, double alpha) {
        if (t <= 0 || t >= 1) return;
        double r = a + (b - a) * t, f = alpha * (1 - t) * Math.min(1, t * 8);
        glow(c, f, inner, 0); ring(SLASH, x, y + .08, z, r, Math.max(0, r - thick * (1.2 - t * .5)), 6, 0);
    }
    private void flash(double x, double y, double z, double r, int c, double start, double dur) {
        float t = (float) ((age - start) / dur);
        if (t <= 0 || t >= 1) return;
        double f = (1 - t) * (calm ? .35 : 1), low = Math.max(.35, y - Math.min(hy, ty)) * 1.35;
        glow(c, f * .8); board(GLOW, x, y, z, Math.min(low, r * (.6 + .6 * t))); // not into the ground, that would show a hard edge
        glow(0xFFFFFF, f); board(STAR, x, y, z, r * (1.1 - .5 * t), r * (1.1 - .5 * t), 0);
    }
    private void floatIcon(double x, double y, double z, double r, int c, int bright, float show) {
        if (show <= 0) return;
        dark(0x000000, show * .45); board(GLOW, x, y, z, r * 1.35);
        glow(c, show * .55); board(GLOW, x, y, z, r * 1.5);
        glow(bright, show); icon(icon, x, y, z, r, 0);
    }

    // ---------------------------------------------------------------- the powers
    /** Red seal under the fallen, threads run to every one of its kind, and a red scythe falls on each. */
    private void genocide() {
        float open = out(0, 8);
        seal(tx, ty, tz, (1.6 + tw * .8) * open, 0xC00018, 0xFF5A4A, .95, 3);
        floatIcon(tx, ty + th + 1.1 + age * .012, tz, .95 * open, 0xD00020, 0xFFB0A0, 1 - k(36, 48));
        glow(0xFF1830, .9 * (1 - k(16, 30)), 0x500010, 0); wall(CURTAIN, tx, ty, tz, 1.1, 1.7, 5 * open, 4, age * 4);
        eachPoint((i, x, y, z) -> {
            double w = 2 + Math.min(6, i * .4);
            glow(0xFF1028, .85 * (1 - k(16, 30))); path(BEAM, bow(tx, cy, tz, x, y, z, 1.3, rnd(i, 1) * 2 - 1, 0, out(w - 2, w + 5)), .10, .16, .05, 4, -age * .12);
            float s = in(w + 4, w + 9);
            glow(0xFFD0C0, 1.0 * (1 - k(w + 10, w + 20)), 0xC00018, .8 * (1 - k(w + 10, w + 20))); cut(SLASH, x, y + .1, z, rnd(i, 2) * 360, 78, 1.45, .75, 210, s, .95f);
            flash(x, y, z, 1.3, 0xFF2030, w + 8, 7);
            if (age > w + 8) { dark(0x1A0006, .8); burst(SMOKE, 5, x, y, z, 1.1, -.8, .5, w + 8, 20); glow(0xFF3040, .9); burst(NEEDLE, 6, x, y, z, 1.8, .7, .16, w + 8, 14); }
        });
    }
    /** One clean white-gold line straight through, then the light splits apart along it. */
    private void trueEdge() {
        float s = out(0, 4), go = 1 - k(6, 16);
        glow(0xFFFFFF, go, 0xFFC860, .7 * go); cut(SLASH, tx, cy, tz, yaw + 90, 62, 1.7 + tw * .6, .8, 235, s, 1f); glow(0xFFD070, .8 * go); cut(BEAM, tx, cy, tz, yaw + 90, 62, 1.95 + tw * .6, .7, 235, s, 1f);
        double gap = out(4, 16) * .35, l = 1.5 + tw * .7;
        for (int side = -1; side <= 1; side += 2) {
            double nx = cos(yaw + 90) * gap * side, nz = sin(yaw + 90) * gap * side;
            glow(0xFFE7B0, .9 * go * k(3, 5)); line(BOLT, tx - cos(yaw + 90) * l + nx, cy + l * .9 + gap * side * .6, tz - sin(yaw + 90) * l + nz, tx + cos(yaw + 90) * l + nx, cy - l * .9 + gap * side * .6, tz + sin(yaw + 90) * l + nz, .06, .06, 2, 0);
        }
        flash(tx, cy, tz, 1.5, 0xFFD890, 3, 7);
        glow(0xFFE9B8, 1); burst(NEEDLE, 9, tx, cy, tz, 1.7, .5, .11, 3, 12);
    }
    /** Red life tears loose from the fallen, streams home, and a heart blooms on the wielder. */
    private void lifeReaver() {
        glow(0xFF3050, .9 * (1 - k(6, 14)), 0x700018, 0); cut(SLASH, tx, cy, tz, yaw, 25, 1.7 + tw * .4, .8, 250, out(0, 6), .9f);
        double y1 = hy + hh * .6;
        for (int i = 0; i < 3; i++) {
            float a = k(3 + i * 2, 14 + i * 2), b = k(9 + i * 2, 22 + i * 2);
            if (a - b > .02f) { glow(0xE01038, .9); path(BEAM, bow(tx, cy, tz, hx, y1, hz, 1 + i * .4, (i - 1) * 1.3, b, a), .04, .3, .16, 3, -age * .1); }
        }
        glow(0xFF4060, 1); stream(DROP, 12, tx, cy, tz, hx, y1, hz, .8, .2, 2, 22);
        float bloom = env(14, 19, 24, 31);
        wave(hx, hy, hz, .3, 2.1, k(15, 29), .8, 0xFF3355, 0xFF8090, .9);
        floatIcon(hx, hy + hh + .75, hz, .5 + .1 * out(14, 20), 0xE01038, 0xFFB0B8, bloom);
        glow(0xFF5570, .9 * bloom); rise(NEEDLE, 10, hx, hy, hz, .7, 2.2, .16, 14, 0);
    }
    /** A black mouth opens in the ground, teeth close over the body, and its power is swallowed into the wielder. */
    private void abyssalFeast() {
        float open = out(0, 7), bite = in(7, 13), gone = 1 - k(20, 32);
        double r = (1.2 + tw * .7) * open;
        dark(0x07000F, .95 * gone); flat(GLOW, tx, ty + .04, tz, r * 1.5, 0); flat(GLOW, tx, ty + .05, tz, r * 1.1, 0);
        if (!artFlat(LegendVfxArt.GLUTTONY_SWIRL, tx, ty + .09, tz, r * 1.1, -age * 14, gone)) { glow(0x8A28FF, .9 * gone); flat(SWIRL, tx, ty + .07, tz, r * 1.15, -age * 14); }
        if (!circle(tx, ty, tz, r * 1.5, gone)) { glow(0xC060FF, .9 * gone, 0x5010A0, .5 * gone); ring(RUNES, tx, ty + .08, tz, r * 1.35, r * 1.12, 4, age * 3); }
        double h = (.7 + th * .55) * open;
        for (int i = 0; i < 12; i++) {
            double q = i * 30 + 8, in = .15 + bite * .85, c = cos(q), s = sin(q);
            dark(0xE6DCFF, .95 * gone, 0x3A1470, .95 * gone); spike(ROCK, tx + c * r, ty - .1, tz + s * r, -c * in * 1.1, 1.25 - bite * .35, -s * in * 1.1, h * (.85 + .25 * (i % 2)), .2 + tw * .05, 4, q);
            glow(0xB080FF, .55 * gone, 0x5018B0, .5 * gone); spike(ROCK, tx + c * r, ty - .1, tz + s * r, -c * in * 1.1, 1.25 - bite * .35, -s * in * 1.1, h * (.86 + .25 * (i % 2)), .21 + tw * .05, 4, q);
        }
        flash(tx, cy, tz, 1.5, 0x9A40FF, 12, 7);
        glow(0xA048FF, 1); stream(GLOW, 14, tx, cy, tz, hx, hy + hh * .6, hz, 1.0, .22, 13, 20);
        glow(0xE8C8FF, 1); stream(STAR, 7, tx, cy, tz, hx, hy + hh * .6, hz, .7, .2, 14, 19);
        wave(hx, hy, hz, .3, 1.8, k(24, 35), .7, 0x9A40FF, 0xD8A0FF, .8);
    }
    /** The mark: an hourglass over the head, chains turning around the body. The next hit is the last. */
    private void sentence() {
        float s = env(0, 5, 36, 44), beat = .75f + .25f * (float) Math.sin(age * .55);
        floatIcon(tx, ty + th + .75, tz, .55 * out(0, 6) + .04 * beat, 0xB00020, 0xFFE0D8, s * beat);
        for (int i = 0; i < 2; i++) {
            double r = tw * .5 + .55 + (1 - out(0, 9)) * 1.6, y = ty + th * (.3 + .35 * i);
            dark(0xD6D0D8, .95 * s); wall(CHAIN, tx, y - .2, tz, r, r, .4, 5, age * (i == 0 ? 4 : -4));
            glow(0xD01028, .55 * s); wall(BEAM, tx, y - .3, tz, r, r, .6, 3, age * 3);
        }
        if (!circle(tx, ty, tz, tw * .5 + 1, s)) { glow(0xD01028, .8 * s); flat(RING, tx, ty + .06, tz, tw * .5 + .8, age * 2); }
    }
    /** The hourglass runs out: a blade drops from above and black smoke takes the soul. */
    private void execution() {
        float fall = in(0, 6), s = 1 - k(14, 25);
        double y = ty + th * .55 + 4.2 * (1 - fall);
        dark(0x18040A, .8 * s); stand(SWORD, tx, y + 1.1, tz, 1.25, 2.3, 0);
        glow(0xFF2034, .95 * s); stand(SWORD, tx, y + 1.1, tz, 1.2, 2.2, 0);
        glow(0xFFD8D0, .7 * s * k(4, 7)); stand(SWORD, tx, y + 1.1, tz, 1.05, 2.05, 0);
        glow(0xFF1830, .8 * (1 - k(5, 13))); line(BEAM, tx, ty + 7, tz, tx, ty, tz, .05, .28, 3, -age * .2);
        flash(tx, cy, tz, 2.2, 0xFF2438, 5, 7);
        wave(tx, ty, tz, .3, 3.2, out(6, 20), 1.1, 0xE01028, 0x600010, 1);
        dark(0x000000, .85 * s); flat(CRACK, tx, ty + .05, tz, 1.7 * out(5, 8), 40);
        dark(0x12020A, .85); burst(SMOKE, 12, tx, cy, tz, 1.7, -1.2, .7, 5, 20);
        glow(0xFF7060, .9); burst(NEEDLE, 10, tx, cy, tz, 2.4, 1, .16, 6, 14);
    }
    /** Ice crystals burst from the ground and lean together over the target. */
    private void glacialPrison() {
        float g = out(0, 7), s = 1 - k(38, 46);
        double r = tw * .5 + .55, h = th * 1.15 + .35;
        shade(tx, ty, tz, r * 2, .3 * s);
        if (!circle(tx, ty, tz, r * 2.4 * g, s)) { glow(0x9BE4FF, .85 * s); flat(SNOW, tx, ty + .06, tz, r * 2.3 * g, 15); flat(RING, tx, ty + .05, tz, r * 2.1 * g, age); }
        for (int i = 0; i < 9; i++) {
            double q = i * 40 + rnd(i, 1) * 16, c = cos(q), z = sin(q), l = h * (.7 + .5 * rnd(i, 2)) * out(rnd(i, 3) * 4, 6 + rnd(i, 3) * 4);
            dark(0xE9FAFF, .72 * s, 0x4AA8E8, .8 * s); spike(ICE, tx + c * r, ty - .08, tz + z * r, -c * .22, 1, -z * .22, l, .24 + .05 * tw, 5, q);
            glow(0x8FE0FF, .4 * s, 0x2070D0, .35 * s); spike(ICE, tx + c * r, ty - .08, tz + z * r, -c * .22, 1, -z * .22, l * 1.02, .27 + .05 * tw, 5, q);
            dark(0xD8F4FF, .7 * s, 0x58B0E8, .75 * s); spike(ICE, tx + c * (r + .35), ty - .05, tz + z * (r + .35), c * .6, 1, z * .6, l * .38, .14, 4, q + 20);
        }
        flash(tx, ty + th * .4, tz, 1.8, 0xA8ECFF, 1, 7);
        glow(0xE8FBFF, .95 * s); rise(SNOW, 16, tx, ty, tz, r + 1, th + 1.4, .16, 30, 90);
        glow(0xFFFFFF, .9); burst(NEEDLE, 10, tx, ty + .3, tz, 2.6, .8, .13, 2, 16);
    }
    /** A standing whirlwind with leaves of cloud and small lightning inside. */
    private void stormVortex() {
        float g = out(0, 10), s = 1 - k(38, 46);
        double H = (th + 3.4) * g;
        shade(tx, ty, tz, 3.2 * g, .35 * s);
        for (int i = 0; i < 8; i++) {
            double t = i / 7.0, r = (.55 + tw * .3 + t * t * 2.7) * g, w = Math.sin(age * .17 + i * .7) * .18 * (1 + t), y = ty + t * H;
            double ox = tx + w, oz = tz + Math.cos(age * .15 + i * .6) * .18 * (1 + t);
            dark(0x9FB9C8, .5 * s, 0x5F7C90, .28 * s); wall(SLASH, ox, y, oz, r * .88, r, H / 6.2, 2, age * (24 - i * 1.6) + i * 47);
            glow(0xC8F0FF, .62 * s, 0x3F88B8, 0); wall(SLASH, ox, y + .1, oz, r * .92, r * 1.04, H / 8, 3, age * (27 - i * 1.6) + i * 90);
        }
        glow(0xDDF6FF, .8 * s); for (int i = 0; i < many(16); i++) {
            double t = (age * .03 + rnd(i, 1)) % 1, q = age * 22 + i * 73, r = (.8 + t * t * 2.9) * g; board(NEEDLE, tx + cos(q) * r, ty + t * H, tz + sin(q) * r, .05, .22, 70);
        }
        if ((int) (age / 5) % 2 == 0 || calm) bolt(tx + 1.2, ty + H, tz - .6, tx - .3, ty + .6, tz + .3, .05, 0x9ADCFF, .9 * s, (int) (age / 10));
        if (!circle(tx, ty, tz, 2.7 * g, s)) { glow(0xBFEFFF, .7 * s); flat(SWIRL, tx, ty + .07, tz, 2.4 * g, -age * 20); }
        artFlat(LegendVfxArt.GREY_SWIRL, tx, ty + H * .98, tz, 3.1 * g, -age * 16, .8 * s);
    }
    /** The ground splits with lava light, then a crown of fire roars up. */
    private void infernoEruption() {
        float g = out(0, 6), s = 1 - k(22, 32);
        double r = Math.min(R, 4.2);
        dark(0x120400, .75 * s); flat(GLOW, tx, ty + .03, tz, r * 1.25 * g, 0); circle(tx, ty, tz, r * 1.05 * g, s);
        glow(0xFF6A10, 1 * s); flat(CRACK, tx, ty + .06, tz, r * 1.1 * g, 20); glow(0xFFD060, .8 * s); flat(CRACK, tx, ty + .07, tz, r * .8 * g, 110);
        for (int l = 0; l < 3; l++) for (int i = 0; i < many(9 - l * 2); i++) {
            double q = i * 360.0 / many(9 - l * 2) + l * 17, d = r * (.78 - l * .3), born = 3 + rnd(i, l) * 5, t = (age - born) / 9 % 1.0, w = env(born, born + 3, 22, 30);
            if (age < born) continue;
            double hgt = (1.25 + l * .85) * (.75 + .5 * rnd(i, 5 + l)) * w, y = ty + hgt * .82 + Math.sin(age * .8 + i) * .08;
            dark(0x7A1400, .55 * w); stand(FLAME, tx + cos(q) * d, y, tz + sin(q) * d, hgt * .52, hgt, Math.sin(age * .5 + i * 2) * 8);
            glow(0xFF5A08, .95 * w, 0xFFB020, .95 * w); stand(FLAME, tx + cos(q) * d, y, tz + sin(q) * d, hgt * .46, hgt * .95, Math.sin(age * .5 + i * 2) * 8);
            glow(0xFFE890, .8 * w, 0xFFFFE0, .8 * w); stand(FLAME, tx + cos(q) * d, y - hgt * .3, tz + sin(q) * d, hgt * .26, hgt * .58, Math.sin(age * .7 + i) * 9);
        }
        glow(0xFFA030, .8 * env(3, 7, 14, 24), 0xFF4000, .9 * env(3, 7, 14, 24)); wall(CURTAIN, tx, ty, tz, r * .5, r * .75, 4.4 * g, 5, age * 6);
        flash(tx, ty + 1, tz, 3, 0xFF8020, 2, 7); wave(tx, ty, tz, .5, R * 1.05, out(3, 18), 1.6, 0xFF7A18, 0xFF3000, 1);
        glow(0xFFB040, 1); burst(GLOW, 20, tx, ty + .5, tz, 4.5, -1.2, .13, 3, 26);
        dark(0x201412, .6); burst(SMOKE, 9, tx, ty + 2, tz, 2.6, -2, .95, 10, 20);
    }
    /** Golden lightning to everyone at once, with a spinning ring of sparks where it lands. */
    private void thunderChain() {
        float s = 1 - k(12, 24);
        flash(tx, cy, tz, 1.6, 0xFFD840, 0, 6);
        circle(tx, ty, tz, 1.7 * out(0, 5), s); glow(0xFFC820, .9 * s); board(RING, tx, cy, tz, .9 + tw * .4, .9 + tw * .4, age * 18);
        glow(0xFFF0A0, .8 * s); front(SWIRL, tx, cy, tz, .8 + tw * .4, -age * 25, tw * .6 + .2);
        eachPoint((i, x, y, z) -> {
            bolt(tx, cy, tz, x, y, z, .075, 0xFFC010, s, i + 1);
            flash(x, y, z, 1, 0xFFD040, 1, 7);
            glow(0xFFD848, .9 * s); board(RING, x, y, z, .75, .75, -age * 20); flat(RING, x, y - .8, z, .9 * out(1, 8), age * 9);
            glow(0xFFF6C0, 1); burst(STAR, 5, x, y, z, 1.2, .5, .2, 1, 16);
        });
        if (pts.length == 0) { glow(0xFFF6C0, 1); burst(STAR, 9, tx, cy, tz, 1.6, .5, .22, 0, 18); }
    }
    /** A hole in the world with a burning violet disc around it. It pulls, then snaps shut and blasts. */
    private void voidRift() {
        float g = out(0, 7), shut = in(18, 24), r = (float) ((.75 + tw * .25) * g * (1 - shut));
        double y = ty + Math.max(1.3, th * .75);
        shade(tx, ty, tz, 3.4 * g, .55 * (1 - k(24, 34))); circle(tx, ty, tz, 3.2 * g * (1 - shut * .8f), 1 - k(20, 28));
        if (r > .02f) {
            glow(0x7A20E0, .8); board(GLOW, tx, y, tz, Math.min(r * 3.4, (y - ty) * 1.35));
            for (int i = 0; i < 3; i++) { double tilt = 18 + i * 9, w = r * (2.9 - i * .55); // tilted discs
                glow(i == 0 ? 0x6A18D8 : i == 1 ? 0xC050FF : 0xFFC8FF, .95);
                double q = age * (16 + i * 7), c = cos(q), s = sin(q), ct = cos(tilt), st = sin(tilt);
                plate(SWIRL, tx, y, tz, c * w, s * st * w, s * ct * w, -s * w, c * st * w, c * ct * w);
            }
            top(); dark(0x000000, 1); for (int i = 0; i < 3; i++) front(GLOW, tx, y, tz, r * 1.5, 0, r + .3);
            glow(0xF0B8FF, 1); front(RING, tx, y, tz, r * 1.05, age * 5, r + .32); below();
        }
        glow(0xB060FF, .9); gather(NEEDLE, 26, tx, y, tz, 4.6, .24, 1, 22);
        eachPoint((i, x, py, z) -> { float a = k(2, 12), b = k(10, 20); if (a - b > .02f) { glow(0x9A38FF, .9); path(BEAM, bow(x, py, z, tx, y, tz, .8, rnd(i, 1) * 2 - 1, b, a), .02, .13, .06, 3, -age * .15); } });
        flash(tx, y, tz, 3.4, 0xB860FF, 22, 8);
        wave(tx, ty, tz, .4, Math.min(R, 8), out(23, 36), 2, 0xA040FF, 0x4010A0, 1);
        glow(0xD898FF, 1); burst(NEEDLE, 18, tx, y, tz, 4.5, .4, .2, 23, 13);
    }
    /** The earth jumps: slabs of rock tilt up in a widening ring. */
    private void seismicPulse() {
        float s = 1 - k(22, 32);
        circle(tx, ty, tz, 3.3 * out(0, 6), s * .9); dark(0x1A0F06, .9 * s); flat(CRACK, tx, ty + .05, tz, 3.6 * out(0, 6), 0);
        glow(0xFFA040, .8 * (1 - k(8, 24))); flat(CRACK, tx, ty + .06, tz, 3.5 * out(0, 6), 0);
        for (int l = 0; l < 3; l++) {
            int n = 7 + l * 4; double d = 1.1 + l * 1.45 + tw * .3, born = 1 + l * 3.2;
            float up = out(born, born + 4) * (1 - k(born + 12, born + 20));
            if (up <= .01f) continue;
            for (int i = 0; i < n; i++) {
                double q = i * 360.0 / n + l * 13 + rnd(i, l) * 12, c = cos(q), z = sin(q), h = (1.35 - l * .22) * (.7 + .6 * rnd(i, 4 + l)) * up;
                dark(0xC9A67A, .98, 0x5B4029, .98); spike(ROCK, tx + c * d, ty - .25, tz + z * d, c * .75, 1, z * .75, h + .25, .34 + .1 * rnd(i, 7), 4, q + 45);
            }
        }
        wave(tx, ty, tz, .4, Math.min(R, 9), out(1, 16), 1.8, 0xFFC070, 0x9A5A20, 1); wave(tx, ty, tz, .3, Math.min(R, 7), out(5, 20), 1.2, 0xFFD8A0, 0x9A5A20, .7);
        dark(0xC8B498, .45 * s * k(1, 5)); rise(SMOKE, 16, tx, ty + .1, tz, 4.2, .8, 1.1, 26, 12);
        dark(0x6B5138, 1); burst(PLATE, 14, tx, ty + .4, tz, 3.4, 1.6, .16, 1, 22);
    }
    /** A ball of deep water closes around the target while waves run around it. */
    private void tidalCage() {
        float g = out(0, 9), s = 1 - k(37, 46);
        double r = (Math.max(tw, th) * .62 + .6) * g, y = ty + th * .55;
        shade(tx, ty, tz, r * 1.5, .35 * s);
        dark(0x1560B8, .42 * s, 0x083070, .6 * s); dome(WATER, tx, y, tz, r, age * 2.5, 360 + age * 2.5, -90, 90, 4, 2);
        glow(0x58D0FF, .5 * s, 0x1050B0, .3 * s); dome(WATER, tx, y, tz, r * 1.03, -age * 3.5, 360 - age * 3.5, -90, 90, 3, 2);
        for (int i = 0; i < 3; i++) {
            double w = r * 1.28, yy = y - .28 + (i - 1) * r * .55, f = Math.sqrt(Math.max(.05, 1 - Math.pow((i - 1) * .55, 2)));
            dark(0x2F86DC, .75 * s, 0x1040A0, .15 * s); wall(CREST, tx, yy, tz, w * f, w * f * 1.1, .6, 4, age * (i % 2 == 0 ? 7 : -7));
            glow(0xC8F6FF, .6 * s, 0x2080D0, 0); wall(CREST, tx, yy + .02, tz, w * f * 1.01, w * f * 1.11, .6, 4, age * (i % 2 == 0 ? 7 : -7));
        }
        glow(0x9AE8FF, .9 * s); rise(BUBBLE, 16, tx, ty, tz, r * .8, r * 2, .13, 18, 60);
        if (!circle(tx, ty, tz, r * 1.9, s)) { glow(0x70D8FF, .8 * s); ring(CREST, tx, ty + .07, tz, r * 1.9, r * 1.2, 5, -age * 4); }
        glow(0xD8FAFF, .9); burst(DROP, 14, tx, y, tz, 3, 1.8, .15, 2, 20);
    }
    /** The same cut again and again, each copy fainter, a beat behind the real one. */
    private void echoStrike() {
        int[] c = {0xFF50D0, 0xA060FF, 0x40D8FF};
        for (int i = 0; i < 3; i++) {
            double st = i * 3.2, off = (i - 1) * .35; float s = out(st, st + 4), go = 1 - k(st + 5, st + 11);
            glow(new int[] {0xFF90E0, 0xC898FF, 0x90ECFF}[i], .95 * go, c[i], .95 * go); cut(SLASH, tx + cos(yaw) * off, cy + off * .4, tz + sin(yaw) * off, yaw + 180, 28 - i * 28, 1.5 + tw * .4 + i * .25, .7, 220, s, .9f);
            float t = out(st + 1, st + 10); double r = .5 + t * (1.6 + i * .4);
            glow(c[i], .8 * (1 - t) * k(st, st + 1)); plate(RING, tx, cy, tz, -sin(yaw) * r, 0, cos(yaw) * r, 0, r, 0);
        }
        flash(tx, cy, tz, 1.1, 0xE070FF, 5, 7);
    }
    /** Hexagon plates light up where the blow landed. */
    private void adaptiveAegis() {
        double r = hh * .62 + .45, y = hy + hh * .52; float s = env(0, 1.5, 6, 16), w = out(0, 6);
        double span = 38 + 34 * w;
        dark(0x103A78, .25 * s); dome(HEX, hx, y, hz, r, yaw - span, yaw + span, -span * .8, span * .8, 2, 2);
        glow(0x60C0FF, .8 * s, 0x2060E0, .8 * s); dome(HEX, hx, y, hz, r * 1.01, yaw - span, yaw + span, -span * .8, span * .8, 2, 2);
        double fx = hx + cos(yaw) * r * 1.05, fz = hz + sin(yaw) * r * 1.05, q = .55 + .25 * w;
        glow(0xE0F6FF, 1 * s); plate(PLATE, fx, y, fz, -sin(yaw) * q, 0, cos(yaw) * q, 0, q, 0);
        flash(fx, y, fz, .8, 0x80D0FF, 0, 5);
        glow(0xA8E4FF, 1); burst(PLATE, 6, fx, y, fz, 1.1, .4, .12, 1, 13);
    }
    /** Pale green soul fire rings you, the ankh rises, and the chain that held you snaps. */
    private void deathWard() {
        float g = out(0, 7), s = 1 - k(26, 36);
        seal(hx, hy, hz, 1.9 * g, 0x18B890, 0xB0FFE8, .9 * s, -3);
        for (int i = 0; i < 10; i++) { double q = i * 36 + age * 3, w = env(i * .3, 4 + i * .3, 24, 34) * (.9 + .15 * Math.sin(age * .6 + i));
            glow(0x18C8A0, .9 * w, 0xA8FFE0, .9 * w); stand(FLAME, hx + cos(q) * 1.5, hy + .62 * w, hz + sin(q) * 1.5, .34 * w, .68 * w, Math.sin(age * .5 + i) * 8); }
        glow(0x70FFD8, .5 * s, 0x18A080, .7 * s); wall(CURTAIN, hx, hy, hz, 1.05, .8, 3 * g, 3, age * 5);
        double up = hy + hh * .7 + out(0, 18) * 1.1;
        floatIcon(hx, up + .5, hz, .75 * g, 0x20D0A8, 0xF0FFFA, env(1, 6, 24, 34));
        double br = 1.1 + out(5, 18) * 1.9; dark(0xC8D8D4, .95 * (1 - k(10, 20))); for (int i = 0; i < 4; i++) { double q = i * 90 + 30, w = 24; // broken chain flies outward
            double x0 = hx + cos(q - w) * br, z0 = hz + sin(q - w) * br, x1 = hx + cos(q + w) * br, z1 = hz + sin(q + w) * br; line(CHAIN, x0, hy + 1.1 - out(5, 20) * .5, z0, x1, hy + 1.0, z1, .13, .13, 1, 0); }
        flash(hx, hy + hh * .5, hz, 1.9, 0x70FFD8, 3, 8);
        glow(0xC8FFF0, .95 * s); rise(NEEDLE, 14, hx, hy, hz, 1.4, 3.2, .18, 16, 30);
    }
    /** Square frames fold inward onto the target, the air cracks like glass, and it all bursts back out. */
    private void lawOfCollapse() {
        for (int i = 0; i < 4; i++) {
            float t = in(i * 1.2, 7 + i * .5); double r = 2.1 * (1 - t) + .3;
            if (t < 1) { glow(i % 2 == 0 ? 0xFF5098 : 0xFFE0F0, .95 * k(i * 1.2, i * 1.2 + 2)); board(FRAME, tx, cy + 1.2 * (1 - t), tz, r, r, i * 22 + t * 45); }
        }
        float b = out(8, 20), s = 1 - k(12, 25);
        if (age > 8) {
            glow(0xFFE0F0, .95 * s); front(GLASS, tx, cy + b * .7, tz, .8 + b * 1.0, 0, 1); dark(0x90184E, .5 * s); board(GLASS, tx, cy + b * .7, tz, .9 + b * 1.1, .9 + b * 1.1, 14);
            for (int i = 0; i < 16; i++) { double q = i * 22.5 + rnd(i, 1) * 15, up = rnd(i, 2) * 70 - 20, d = .5 + b * (1.8 + 1.9 * rnd(i, 3));
                dark(0xFFF4FA, .8 * s, 0xD04A88, .8 * s); spike(ICE, tx + cos(q) * cos(up) * d, cy + sin(up) * d - b * b * .5, tz + sin(q) * cos(up) * d, cos(q + age * 9), sin(up), sin(q + age * 9), .55, .13, 3, age * 20 + i * 40); }
        }
        flash(tx, cy, tz, 2.4, 0xFF80B8, 7, 7);
        wave(tx, ty, tz, .4, R * 1.05, out(8, 22), 1.7, 0xFFB0D0, 0xC02868, 1);
    }
    /** A bolt out of the sky, then it leaps from enemy to enemy. */
    private void stormcaller() {
        float s = 1 - k(9, 18);
        // Tensura's black lightning when it is there, our own bolt when it is not.
        if (!artPath(LegendVfxArt.BLACK_BOLT, new double[] {tx + .9, ty + 13, tz - .6, tx, ty, tz}, 1.0, .95, .8, calm ? s : s * (.75 + .25 * Math.sin(age * 3)))) bolt(tx + 1.4, ty + 13, tz - 1, tx, cy, tz, .16, 0x38B8FF, s, 1);
        if (!calm) bolt(tx - .8, ty + 13, tz + .6, tx, cy, tz, .07, 0x70D0FF, 1 - k(4, 9), 2);
        flash(tx, cy, tz, 2.1, 0x60C8FF, 0, 7);
        if (!circle(tx, ty, tz, 2.3 * out(0, 6), s)) { glow(0x50C0FF, .9 * s); flat(CRACK, tx, ty + .06, tz, 1.9 * out(0, 5), 60); flat(RING, tx, ty + .07, tz, 2.1 * out(0, 9), 0); }
        double px = tx, py = cy, pz = tz;
        for (int i = 0; i + 2 < pts.length; i += 3) {
            double st = 2 + i, x = pts[i], y = pts[i + 1], z = pts[i + 2];
            if (age > st) { bolt(px, py, pz, x, y, z, .09 - i * .008, 0x40B8FF, 1 - k(st + 7, st + 14), 5 + i); flash(x, y, z, 1.2, 0x70D0FF, st, 7);
                glow(0x80D8FF, .9 * (1 - k(st + 6, st + 14))); board(RING, x, y, z, .8 * out(st, st + 6), .8 * out(st, st + 6), age * 12); glow(0xD0F2FF, 1); burst(NEEDLE, 5, x, y, z, 1.3, .6, .13, st, 13); }
            px = x; py = y; pz = z;
        }
        glow(0xD0F2FF, 1); burst(NEEDLE, 12, tx, cy, tz, 2.2, .8, .16, 0, 16);
    }
    /** Frost blooms where the blade touched. */
    private void wintersTouch() {
        float g = out(0, 6), s = 1 - k(13, 22);
        glow(0x9AE6FF, .95 * s); front(SNOW, tx, cy, tz, (.75 + tw * .4) * g, 20 * g, tw * .6 + .2); if (!circle(tx, ty, tz, 1.5 * g, s)) flat(SNOW, tx, ty + .06, tz, 1.5 * g, 10);
        dark(0xD8F4FF, .6 * s, 0x5AB4F0, .65 * s); for (int i = 0; i < 6; i++) { double q = i * 60 + 12; spike(ICE, tx + cos(q) * (tw * .4 + .2), ty - .05, tz + sin(q) * (tw * .4 + .2), cos(q) * .5, 1, sin(q) * .5, .65 * g, .13, 4, q); }
        glow(0xE8FAFF, .95); burst(SNOW, 9, tx, cy, tz, 1.7, .6, .17, 1, 20);
        flash(tx, cy, tz, .9, 0xA8ECFF, 0, 6);
    }
    /** What died frozen turns to a block of ice for a heartbeat, then flies apart. */
    private void wintersShatter() {
        float hold = 1 - k(6, 7), b = out(6, 22), s = 1 - k(20, 34);
        if (hold > 0) { dark(0xCFF0FF, .8 * hold, 0x3E90D8, .85 * hold); for (int i = 0; i < 5; i++) spike(ICE, tx, ty - .05, tz, cos(i * 72) * .28, 1, sin(i * 72) * .28, th * 1.2 * out(0, 4), tw * .42, 5, i * 30); }
        else for (int i = 0; i < 24; i++) {
            double q = rnd(i, 1) * 360, up = rnd(i, 2) * 85 - 15, d = .3 + b * (1.6 + 3.4 * rnd(i, 3)), z = .35 + .55 * rnd(i, 4);
            dark(0xE8FAFF, .85 * s, 0x4AA4EC, .85 * s); spike(ICE, tx + cos(q) * cos(up) * d, Math.max(ty + .05, cy + sin(up) * d - b * b * 1.5), tz + sin(q) * cos(up) * d, cos(q + age * 6), Math.sin(up + age * .2), sin(q + age * 6), z, .1 + .1 * rnd(i, 5), 4, age * 14);
        }
        flash(tx, cy, tz, 2.6, 0xB0EEFF, 6, 7);
        wave(tx, ty, tz, .4, 5.4, out(6, 22), 1.7, 0xC8F4FF, 0x3890E0, 1);
        shade(tx, ty, tz, 4, .25 * s); if (!circle(tx, ty, tz, 4 * b, s)) { glow(0x90E0FF, .8 * s); flat(SNOW, tx, ty + .06, tz, 4.2 * b, 0); }
        dark(0xE8F6FF, .5); burst(SMOKE, 9, tx, cy, tz, 3, .3, .85, 6, 22); glow(0xF0FCFF, .95); burst(SNOW, 14, tx, cy, tz, 4.2, .8, .18, 6, 27);
    }
    /** Grey ash rolls out with a burning edge, and wings of ember lift from the body. */
    private void ashenWake() {
        float t = out(0, 18), s = 1 - k(20, 32);
        dark(0x241E1C, .8 * s); flat(SMOKE, tx, ty + .05, tz, 5.6 * t, age * 2); flat(GLOW, tx, ty + .04, tz, 4 * t, 0); circle(tx, ty, tz, 2.6 * out(1, 9), s);
        wave(tx, ty, tz, .4, 5.6, t, 1.6, 0xFF7A20, 0xFF2A00, 1);
        double y = ty + .7 + out(2, 24) * 2.4, open = out(2, 10), beat = Math.sin(age * .35) * 14;
        double fx = cos(yaw + 90), fz = sin(yaw + 90);
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 7; i++) {
            double q = 12 + i * 15 + beat * (.3 + i * .08), l = (1.75 - i * .15) * open, c = cos(q) * side, sn = sin(q), ux = fx * c, uz = fz * c, wx = -sn * fx * side, wz = -sn * fz * side, w = .3;
            double mx = tx + ux * l * .95, my = y + sn * l * .95, mz = tz + uz * l * .95;
            glow(0xFF5A10, .9 * s, 0xFFC050, .95 * s); plate(FEATHER, mx, my, mz, wx * w, Math.abs(c) * w, wz * w, ux * l * .8, sn * l * .8, uz * l * .8);
        }
        glow(0xFFD890, .9 * s); board(GLOW, tx, y, tz, .8); board(FLAME, tx, y + .35, tz, .5, 1, 0);
        flash(tx, cy, tz, 1.9, 0xFF8030, 0, 7);
        eachPoint((i, x, py, z) -> { float w = env(5, 9, 20, 31); glow(0xFF6010, .9 * w, 0xFFC040, .9 * w); for (int j = 0; j < 3; j++) stand(FLAME, x + cos(j * 120) * .35, py - .1, z + sin(j * 120) * .35, .4 * w, .85 * w, Math.sin(age * .6 + i + j) * 9); });
        glow(0xFF9A40, 1); rise(GLOW, 18, tx, ty, tz, 3.8, 3, .1, 20, 40); dark(0x3A3230, .8); rise(PETAL, 14, tx, ty, tz, 4, 2.6, .11, 24, 60);
    }
    /** Space sags like a funnel of light and everything slides toward its bottom. */
    private void gravityWell() {
        float g = out(0, 8), s = 1 - k(26, 36); double r = Math.min(R, 7.5) * g;
        shade(tx, ty, tz, r, .55 * s); circle(tx, ty, tz, 2.6 * g, s);
        for (int i = 0; i < 6; i++) { float t = (age * .035f + i / 6f) % 1; double q = r * Math.pow(1 - t, 1.5) + .25; float w = Math.min(1, t * 5) * Math.min(1, (1 - t) * 6);
            glow(0x5A78FF, .9 * w * s); ring(BOLT, tx, ty + .1 + Math.pow(1 - q / (r + .3), 3) * 1.4, tz, q + .13, q - .13, 6, age * 2); }
        for (int i = 0; i < 12; i++) { double[] p = new double[27]; for (int j = 0; j < 9; j++) { double t = j / 8.0, q = r * Math.pow(1 - t, 1.5) + .25, a = i * 30 + t * 55 + age * 2; p[j * 3] = tx + cos(a) * q; p[j * 3 + 1] = ty + .1 + Math.pow(1 - q / (r + .3), 3) * 1.4; p[j * 3 + 2] = tz + sin(a) * q; }
            glow(0x3048D8, .75 * s); path(BOLT, p, .05, .05, .03, 4, -age * .08); }
        double y = ty + 1.55; glow(0x5060FF, .9 * s); board(GLOW, tx, y, tz, 1.7 * g);
        top(); dark(0x02030C, 1 * s); for (int i = 0; i < 3; i++) front(GLOW, tx, y, tz, .85 * g, 0, .6); glow(0xC8D4FF, 1 * s); front(RING, tx, y, tz, .62 * g, age * 6, .62); below();
        glow(0xC0CCFF, .95 * s); gather(STAR, 24, tx, y, tz, r * .9, .2, 1, 30);
        eachPoint((i, x, py, z) -> { glow(0x8898FF, .9 * env(2, 6, 14, 24)); line(BEAM, x, py, z, tx, y, tz, .12, .03, 4, -age * .16); });
    }
    /** A heartbeat you can see: two red pulses, and blades of tempo circling the wielder. */
    private void bloodTempo() {
        float s = 1 - k(24, 32);
        circle(hx, hy, hz, 1.5, s * .8);
        for (int i = 0; i < 4; i++) { double st = (i / 2) * 13 + (i % 2) * 3.5; wave(hx, hy, hz, .3, i % 2 == 0 ? 2.8 : 2.1, out(st, st + 11), .8, 0xFF2030, 0xFF7050, 1); }
        for (int i = 0; i < 3; i++) { double q = i * 120 + age * 17; glow(0xFFB0A0, .9 * s, 0xD00820, .7 * s); cut(SLASH, hx, hy + hh * (.35 + .2 * i), hz, q, 12 * (i - 1), 1.25, .3, 120, 1f, 1f); }
        float beat = Math.max(env(0, 1.5, 2, 8), env(13, 14.5, 15, 22));
        floatIcon(hx, hy + hh + .7, hz, .5 + .14 * beat, 0xE01028, 0xFFC0B8, s * (.65f + .35f * beat));
        glow(0xFF4040, .95 * s); rise(NEEDLE, 12, hx, hy, hz, .9, 2.3, .17, 11, 0);
        shade(hx, hy, hz, 1.7, .3 * s);
    }
    /** The sun comes up behind you: a huge disc with turning rays, and gold light pouring off the ground. */
    private void secondDawn() {
        float g = out(4, 18), s = 1 - k(38, 50); double y = hy + .3 + g * (hh * .75), bx = m.ry * m.uz - m.rz * m.uy, bz = m.rx * m.uy - m.ry * m.ux, l = Math.max(1e-4, Math.sqrt(bx * bx + bz * bz)); // away from the viewer
        double dx = camX - hx, dz = camZ - hz; if (bx * dx + bz * dz > 0) { bx = -bx; bz = -bz; }
        double sx = hx + bx / l * .9, sz = hz + bz / l * .9;
        shade(hx, hy, hz, 4.6 * g, .4 * s);
        dark(0xB04A00, .35 * s * g); board(GLOW, sx, y, sz, 3.6);
        glow(0xFF9A28, .75 * s * g); board(RAYS, sx, y, sz, 3.9 * g, 3.9 * g, age * 1.6); glow(0xFFE090, .75 * s * g); board(RAYS, sx, y, sz, 2.9 * g, 2.9 * g, -age * 2.4);
        glow(0xFFD070, 1 * s * g); board(GLOW, sx, y, sz, 1.9); glow(0xFFF6D8, .9 * s * g); board(RING, sx, y, sz, 1.55 * g, 1.55 * g, 0);
        if (!circle(hx, hy, hz, 3.4 * g, s)) { glow(0xFFF0C0, .95 * s * g); iconFlat(icon, hx, hy + .08, hz, 1.9 * g, -90 + yaw); glow(0xFFB040, .95 * s, 0xFF7A20, .7 * s); ring(RUNES, hx, hy + .06, hz, 3.3 * g, 2.6 * g, 7, age * 1.5); }
        glow(0xFFC860, .35 * s, 0xFFB040, .75 * s); wall(CURTAIN, hx, hy, hz, 3.0 * g, 3.4 * g, 2.6 * g, 6, age * 2);
        flash(hx, hy + 1, hz, 4, 0xFFC050, 5, 9); wave(hx, hy, hz, .5, 7, out(6, 26), 2.2, 0xFFD070, 0xFF8020, 1);
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 6; i++) { double q = 20 + i * 17, len = (1.7 - i * .14) * g, rx = m.rx * side, rz = m.rz * side, c = cos(q), sn = sin(q); // wings of light, open to the viewer
            glow(0xFFE8B0, .85 * s * g, 0xFFB850, .8 * s * g); plate(FEATHER, sx + rx * c * len, y + .1 + sn * len, sz + rz * c * len, -rx * sn * .28, c * .28, -rz * sn * .28, rx * c * len * .8, sn * len * .8, rz * c * len * .8); }
        glow(0xFFE8A8, 1 * s); rise(STAR, 22, hx, hy, hz, 3, 4, .2, 24, 20);
    }
    /** Golden scales tip, and a sword of light the size of a tree comes down. */
    private void finalJudgment() {
        float fall = in(4, 10), s = 1 - k(20, 32);
        floatIcon(tx, ty + th + 1.6, tz, 1.05 * out(0, 5), 0xFFB820, 0xFFF6D0, env(0, 3, 10, 17));
        double y = ty + 2.9 + 10 * (1 - fall);
        glow(0xFFA820, 0, 0xFFB830, .55 * env(2, 6, 14, 24)); wall(CURTAIN, tx, ty, tz, 1.1 + tw * .3, 1.1 + tw * .3, 7, 3, age * 3);
        dark(0x7A4A00, .5 * s); stand(SWORD, tx, y, tz, 3.3, 3.3, 0); glow(0xFFC030, 1 * s); stand(SWORD, tx, y, tz, 3.2, 3.2, 0); glow(0xFFF4C0, .45 * s); stand(SWORD, tx, y, tz, 2.95, 3.1, 0);
        flash(tx, ty + 1, tz, 3.6, 0xFFD060, 9, 8);
        for (int i = 0; i < 3; i++) artFlat(LegendVfxArt.LIGHT_WHEEL, tx, ty + 2.2 + i * 1.7, tz, (1.9 - i * .35) * out(1 + i, 6 + i), age * (i % 2 == 0 ? 5 : -5), 1 - k(16, 26));
        glow(0xFFD870, .95 * s); flat(CRACK, tx, ty + .06, tz, 2.7 * out(9, 13), 30);
        if (age > 9) { seal(tx, ty, tz, 2.4 * out(9, 15), 0xFFB828, 0xFFF0B8, .9 * s, 2); wave(tx, ty, tz, .5, 5, out(9, 24), 1.6, 0xFFE090, 0xFFA020, 1); }
        glow(0xFFF0B0, 1); burst(NEEDLE, 18, tx, ty + 1, tz, 3.4, .5, .2, 9, 18);
    }
    /** A pact seal flickers under the wounded and the blood comes to you. */
    private void crimsonPact() {
        float s = env(0, 2, 9, 16);
        shade(tx, ty, tz, 1.4, .4 * s); if (!circle(tx, ty, tz, 1.5 * out(0, 5), s)) { glow(0xE01030, .95 * s); iconFlat(icon, tx, ty + .07, tz, 1.45 * out(0, 5), age * 6); }
        double y1 = hy + hh * .6; float a = k(0, 8), b = k(6, 14);
        if (a - b > .02f) for (int i = -1; i <= 1; i += 2) { glow(0xD80828, .95); path(BEAM, bow(tx, cy, tz, hx, y1, hz, .5, i * .7, b, a), .04, .24, .14, 3, -age * .15); }
        glow(0xFF3048, .95); stream(DROP, 10, tx, cy, tz, hx, y1, hz, .6, .24, 0, 15);
        glow(0xFF3050, .8 * env(8, 11, 12, 16)); board(GLOW, hx, y1, hz, .8); glow(0xFFA0A8, .8 * env(8, 11, 12, 16)); rise(STAR, 6, hx, hy + .4, hz, .5, 1.6, .16, 8, 0);
    }
    /** Sick green breath and spores around the wound. */
    private void plagueTouch() {
        float s = 1 - k(13, 22);
        dark(0x1E3A08, .65); burst(SMOKE, 8, tx, cy, tz, 1.1, -.5, .55, 0, 21); glow(0x7ADC20, .8); burst(BUBBLE, 9, tx, cy, tz, 1.3, -.7, .12, 0, 20);
        glow(0x90F030, .9 * s); iconFront(icon, tx, cy, tz, (.7 + tw * .2) * out(0, 5), age * 5, tw * .6 + .2); flat(RING, tx, ty + .06, tz, 1.2 * out(0, 6), -age * 3);
    }
    /** The body bursts into a green cloud, and living strands leap to the next four. */
    private void plagueSpread() {
        float g = out(0, 8), s = 1 - k(24, 34);
        dark(0x16300A, .7); burst(SMOKE, 16, tx, cy, tz, 2.3, -.8, 1.0, 0, 32); seal(tx, ty, tz, 2 * g, 0x58B010, 0xC0FF60, .85 * s, 4);
        floatIcon(tx, ty + th + .9, tz, .8 * g, 0x60C010, 0xD8FF90, env(2, 6, 20, 32));
        glow(0x9AF038, .9 * s); rise(BUBBLE, 18, tx, ty, tz, 1.8, 2.8, .16, 18, 40);
        eachPoint((i, x, y, z) -> {
            double st = 4 + i * 1.5; float a = k(st, st + 8), b = k(st + 12, st + 22);
            if (a - b > .02f) for (int j = -1; j <= 1; j += 2) { dark(0x2C5A0A, .9); path(BEAM, bow(tx, cy, tz, x, y, z, 1.7, j * .7, b, a), .05, .22, .06, 5, -age * .08); glow(0x8CF020, .85); path(WAVES, bow(tx, cy, tz, x, y, z, 1.7, j * .7, b, a), .1, .24, .1, 6, -age * .12); }
            float w = env(st + 7, st + 10, 26, 34); glow(0x8CE828, .9 * w); icon(icon, x, y + .9, z, .45, age * 6); dark(0x1E3A08, .6 * w); board(SMOKE, x, y, z, .9, 1.1, age * 4); glow(0xB0FF50, .8 * w); rise(BUBBLE, 5, x, y - .8, z, .6, 1.8, .11, 14, 0);
        });
    }
    /** A star with a long tail comes down at a slant and bursts into smaller ones. */
    private void starfall() {
        float fall = in(0, 9), s = 1 - k(24, 36); double q = yaw + 140, d = 9 * (1 - fall), y = ty + .5 + 13 * (1 - fall), x = tx + cos(q) * d, z = tz + sin(q) * d;
        shade(tx, ty, tz, 3.4 * k(0, 9), .5 * s); glow(0xFFE8A0, .9 * env(0, 4, 8, 10)); flat(RING, tx, ty + .06, tz, 3.4 - 1.8 * fall, age * 5);
        if (age < 11) {
            double bx = cos(q) * 4.2, bz = sin(q) * 4.2; glow(0x7090FF, .9); line(BEAM, x + bx, y + 6, z + bz, x, y, z, .05, .75, 2, -age * .2); glow(0xFFE090, 1); line(BEAM, x + bx * .7, y + 4.2, z + bz * .7, x, y, z, .02, .42, 2, -age * .3);
            glow(0xFFC850, 1); board(GLOW, x, y, z, 1.5); glow(0xFFFFFF, 1); board(STAR, x, y, z, 2.1, 2.1, age * 20); board(STAR, x, y, z, 1.5, 1.5, 45 - age * 20);
        }
        if (age > 9) {
            flash(tx, ty + .6, tz, 4, 0xFFD870, 9, 8); wave(tx, ty, tz, .5, R, out(9, 24), 2.1, 0xFFE8A0, 0x5070FF, 1); wave(tx, ty, tz, .3, R * .7, out(12, 28), 1.2, 0x90A8FF, 0x3040C0, .9);
            seal(tx, ty, tz, 2.2 * out(9, 14), 0x7088FF, 0xFFF0B0, .95 * s, 3); glow(0xFFE090, 1); burst(STAR, 26, tx, ty + .5, tz, 5, 1.2, .6, 9, 26); glow(0x90B0FF, 1); burst(NEEDLE, 14, tx, ty + .5, tz, 4, .6, .2, 9, 20);
        }
    }
    /** Tensura's Mirage: illusions of you step out in every direction, and nobody can tell which one was real. */
    private void mirage() {
        float t = out(0, 24); int[] c = {0x4A78C8, 0x7A5AD0, 0x3FA8C8, 0x8A6AE0, 0x5090E0};
        shade(hx, hy, hz, 1.8, .35); if (!circle(hx, hy, hz, 2.1 * out(0, 6), 1 - k(20, 32))) { glow(0xA0F0FF, .8 * (1 - k(8, 20))); flat(SWIRL, hx, hy + .07, hz, 2.2 * t, age * 9); }
        for (int i = 0; i < 5; i++) { double q = i * 72 + yaw + 36, d = t * 2.6, w = (1 - k(14 + i * 2, 30)) * (.8 + .2 * Math.sin(age * .8 + i * 2)), sh = Math.sin(age * .5 + i) * .05;
            for (int j = 2; j >= 0; j--) figure(hx + cos(q) * (d - j * .22) + sh, hy + .02, hz + sin(q) * (d - j * .22), hh * 1.03, c[i], 0xD8F0FF, w * (j == 0 ? 1 : .3 / j));
            glow(0xB8E0FF, .6 * w); flat(RING, hx + cos(q) * d, hy + .06, hz + sin(q) * d, .55, age * 6 + i * 40); }
        dark(0x1A2038, .45); burst(SMOKE, 10, hx, hy + hh * .5, hz, 1.6, -.2, .7, 0, 24); glow(0xD8FFFF, 1); burst(STAR, 12, hx, hy + hh * .5, hz, 2.6, -.3, .18, 0, 28);
    }
    /** Four golden tower shields rise and circle you, then sink into your hearts. */
    private void bulwark() {
        float g = out(0, 9), s = 1 - k(28, 36); double r = 1.35 - k(24, 35) * .8;
        seal(hx, hy, hz, 1.7 * g, 0xE09018, 0xFFE8A0, .8 * s, 2);
        for (int i = 0; i < 4; i++) { double q = i * 90 + age * 4 + yaw, c = cos(q), z = sin(q), y = hy + .85 * g + .1, w = .58, h = .85 * g;
            double x0 = hx + c * r, z0 = hz + z * r;
            dark(0x8A5608, .85 * s, 0x4A2A00, .9 * s); plate(PLATE, x0, y, z0, -z * w, 0, c * w, 0, h, 0); glow(0xFFC040, .8 * s, 0xE07A10, .8 * s); plate(PLATE, x0 + c * .02, y, z0 + z * .02, -z * w, 0, c * w, 0, h, 0); plate(HEX, x0 + c * .03, y, z0 + z * .03, -z * w * .6, 0, c * w * .6, 0, h * .7, 0); }
        glow(0xFFD060, .4 * s, 0xE08010, .6 * s); wall(CURTAIN, hx, hy, hz, 1.1, 1.2, 2 * g, 3, -age * 3);
        flash(hx, hy + hh * .5, hz, 1.4, 0xFFD060, 1, 7); glow(0xFFE8A0, 1); burst(PLATE, 9, hx, hy + 1, hz, 1.9, .3, .13, 4, 20);
        floatIcon(hx, hy + hh + .7, hz, .5, 0xF0A020, 0xFFF4C8, env(6, 11, 26, 35));
    }
    /** Tensura's Absolute Severance: two great white-gold crescents cross on the target and fly on, leaving a violet tear behind. */
    private void absoluteSeverance() {
        float s = 1 - k(12, 20), fly = in(5, 18) * 3.2f; double fx = cos(yaw), fz = sin(yaw), sx = cos(yaw + 90), sz = sin(yaw + 90), l = 1.7 + tw * .8;
        float open = out(2, 7) * (1 - k(12, 19));
        for (int i = -1; i <= 1; i += 2) { // the tear: a dark slit with a violet rim along each cut
            double[] p = bow(tx - sx * l, cy + i * l * .8, tz - sz * l, tx + sx * l, cy - i * l * .8, tz + sz * l, .15, 0, 0, out(0, 4));
            glow(0x9A30F0, .9 * s); path(BEAM, p, .05, .55 * open + .12, .05, 3, age * .05);
            top(); dark(0x08000F, .95 * s); for (int j = 0; j < 2; j++) path(BOLT, p, .01, .5 * open, .01, 2, 0); below();
        }
        for (int i = 0; i < 2; i++) {
            float born = i * 2.2f, g = out(born, born + 4), go = k(born, born + 1.5) * (1 - k(13 + i, 20)); double d = fly - .4 + i * .15, r = l * (.55 + .5 * g), flip = i == 0 ? 1 : -1;
            double x = tx + fx * d, y = cy + r * .32, z = tz + fz * d;
            boolean real = art(LegendVfxArt.SEVERANCE, x, y, z, sx * r * flip, 0, sz * r * flip, 0, r, 0, go);
            if (real) { glow(0xFFB050, .35 * go); front(GLOW, x, y, z, Math.min(r, (y - ty) * 1.3), 0, 0); }
            else { glow(0xFFF6E4, go, 0xFFA040, .95 * go); cut(SLASH, x, cy, z, yaw + 180, i == 0 ? 48 : -48, l * 1.15, .7, 215, out(born, born + 4), 1f); }
            for (int j = 0; j < 3 && real; j++) { double q = age * 20 + j * 120 + i * 60, w = .5 * go; artBoard(LegendVfxArt.SEVERANCE_HEAD, x + sx * cos(q) * r * .7, y + sin(q) * r * .7, z + sz * cos(q) * r * .7, .32, q, 0, w); }
        }
        flash(tx, cy, tz, 1.8, 0xFFC880, 2, 7);
        glow(0xFFE2A8, 1); burst(NEEDLE, 14, tx, cy, tz, 2.6, .4, .16, 3, 15); dark(0x14061E, .9); burst(FRAME, 9, tx, cy, tz, 2.1, .5, .13, 4, 16); glow(0xB860FF, .9); burst(FRAME, 9, tx, cy, tz, 2.1, .5, .12, 4, 16);
    }
    /** A silver mirror takes the shot and sends it back in rainbow shards. */
    private void mirrorReflection() {
        double q = Math.toDegrees(Math.atan2(tz - hz, tx - hx)), x = hx + cos(q) * .95, z = hz + sin(q) * .95, y = hy + hh * .58; float g = out(0, 3), s = 1 - k(11, 20); double w = 1.0 * g, h = 1.2 * g;
        dark(0xB8C8D8, .55 * s, 0x506078, .6 * s); plate(PLATE, x, y, z, -sin(q) * w, 0, cos(q) * w, 0, h, 0); glow(0xE8F6FF, .95 * s); plate(PLATE, x, y, z, -sin(q) * w, 0, cos(q) * w, 0, h, 0); glow(0xA0D0FF, .55 * s); plate(GLASS, x, y, z, -sin(q) * w * .8, 0, cos(q) * w * .8, 0, h * .8, 0);
        flash(x, y, z, 1.3, 0xD8F0FF, 1, 6);
        float a = k(2, 7), b = k(5, 12); int[] c = {0xFF6080, 0xFFE060, 0x60FFB0, 0x60A8FF, 0xC070FF};
        if (a - b > .02f) for (int i = 0; i < 5; i++) { glow(c[i], .9); path(BEAM, bow(x, y, z, tx, cy, tz, (i - 2) * .14, (i - 2) * .3, b, a), .06, .2, .08, 2, -age * .2); }
        glow(0xFFFFFF, 1); if (a - b > .02f) path(BOLT, bow(x, y, z, tx, cy, tz, 0, 0, b, a), .02, .09, .06, 2, 0);
        flash(tx, cy, tz, 1.3, 0xE0D0FF, 7, 7);
        for (int i = 0; i < 5; i++) { glow(c[i], 1); burst(NEEDLE, 3, tx, cy, tz, 1.9, .5, .15, 7 + i * .3, 12); glow(c[i], .9); burst(PLATE, 2, x, y, z, 1.2, .5, .11, 2 + i * .4, 14); }
    }
    /** Tensura's Predator and Gluttony in one: black mist pours from your hand over the fallen, teeth close around a burning core, and all of it is dragged back into you. */
    private void predatorsGluttony() {
        double y1 = hy + hh * .58, dx = tx - hx, dy = cy - y1, dz = tz - hz, l = Math.max(.01, Math.sqrt(dx * dx + dz * dz)), sz = .85 + tw * .5;
        float reach = out(0, 7), pull = in(13, 25), s = 1 - k(24, 32), body = reach * (1 - pull);
        double fx = dx / l, fz = dz / l;
        shade(tx, ty, tz, 2.4 * sz * body, .7 * s);
        // the mist: a funnel that opens toward the target
        for (int i = 0; i < 9; i++) {
            double t = (i + .5) / 9, e = t * reach * (1 - pull), r = (.18 + t * t * 1.35 * sz) * (1 - pull * .6), q = age * 24 + i * 47;
            double x = hx + dx * e, y = y1 + dy * e, z = hz + dz * e;
            dark(i % 3 == 0 ? 0x1C1440 : 0x04030A, .85 * s); front(SMOKE, x + cos(q) * r * .25, y + sin(q) * r * .25, z, r * 1.25, q, 0);
            double cq = cos(-q) * r, sq = sin(-q) * r; // the turning swirl stands across the stream
            LegendVfxArt.Part swirl = i % 2 == 0 ? LegendVfxArt.GLUTTONY_SWIRL : LegendVfxArt.PREDATOR_SWIRL;
            if (i % 2 == 0 && !art(swirl, x, y, z, -fz * cq, sq, fx * cq, fz * sq, cq, -fx * sq, s)) { glow(0x6A48F0, .85 * s); plate(SWIRL, x, y, z, -fz * cq, sq, fx * cq, fz * sq, cq, -fx * sq); }
            else if (i % 2 == 1) art(swirl, x, y, z, -fz * cq, sq, fx * cq, fz * sq, cq, -fx * sq, s);
        }
        for (int i = 0; i < 5; i++) { // strands along the funnel
            double[] p = new double[27]; for (int j = 0; j < 9; j++) { double t = j / 8.0, e = t * reach * (1 - pull), r = t * t * 1.15 * sz * (1 - pull * .6), q = i * 72 + t * 210 - age * 17; p[j * 3] = hx + dx * e - fz * cos(q) * r; p[j * 3 + 1] = y1 + dy * e + sin(q) * r; p[j * 3 + 2] = hz + dz * e + fx * cos(q) * r; }
            if (!artPath(i % 2 == 0 ? LegendVfxArt.GLUTTONY_STRAND : LegendVfxArt.PREDATOR_STRAND, p, .06, .2, .34, s)) { dark(0x07040F, .95 * s); path(BEAM, p, .05, .22, .34, 3, -age * .1); }
            if (i % 2 == 0) { glow(0x8A60FF, .7 * s); path(BOLT, p, .02, .05, .08, 4, -age * .15); }
        }
        // the bite: a burning core and a ring of teeth that shuts on it
        float bite = in(6, 13), core = env(4, 9, 15, 23); double cx = tx - dx * pull, ky = cy - dy * pull, cz = tz - dz * pull, ring = (1.55 - bite * 1.0) * sz * (1 - pull * .7);
        glow(0xFF2A10, .9 * core); front(GLOW, cx, ky, cz, Math.min(1.1 * sz, (ky - ty) * 1.2 + .3), 0, tw * .5 + .3); glow(0xFFE070, .9 * core); front(GLOW, cx, ky, cz, .45 * sz, 0, tw * .5 + .35);
        double[] c = {cx, ky, cz}; double vx = camX - cx, vy = camY - ky, vz = camZ - cz, vl = Math.max(1, Math.sqrt(vx * vx + vy * vy + vz * vz)), nb = (tw * .5 + .4) / vl;
        for (int i = 0; i < 12; i++) { double q = i * 30 + 15, a = cos(q), b = sin(q), w = .3 * sz, h = .5 * sz * (.8 + .3 * (i % 2)), rr = ring + h * .5;
            double x = c[0] + vx * nb + (m.rx * a + m.ux * b) * rr, y = c[1] + vy * nb + (m.ry * a + m.uy * b) * rr, z = c[2] + vz * nb + (m.rz * a + m.uz * b) * rr;
            dark(0x2A0505, .9 * core); board(FANG, x, y, z, w * 1.15, h * 1.1, q + 90); dark(0xFFFAF2, core, 0xE0B8A0, core); board(FANG, x, y, z, w, h, q + 90); }
        flash(cx, ky, cz, 1.5, 0xFF5030, 12, 6);
        glow(0xE8E0FF, .95); stream(STAR, 10, tx, cy, tz, hx, y1, hz, .7, .17, 14, 16); wave(hx, hy, hz, .3, 2.2, out(23, 32), .8, 0x7A50FF, 0x100820, .9);
        circle(hx, hy, hz, 1.4 * out(2, 8), .8 * s);
    }
    /** Tensura's Shadow Step: you sink into your own shadow, it races along the ground, and you rise behind them with a cut. */
    private void shadowStep() {
        double ax = hx, ay = hy, az = hz, bx = tx, by = ty, bz = tz; if (pts.length >= 6) { ax = pts[0]; ay = pts[1] - hh * .5; az = pts[2]; bx = pts[3]; by = pts[4] - hh * .5; bz = pts[5]; }
        float s = 1 - k(16, 26), sink = in(0, 6), rise = out(4, 10); double[] spot = {ax, ay, az, bx, by, bz};
        for (int i = 0; i < 2; i++) { double x = spot[i * 3], y = spot[i * 3 + 1], z = spot[i * 3 + 2], r = 1.25 * (i == 0 ? env(0, 2, 9, 18) : env(3, 6, 16, 26));
            if (!artFlat(LegendVfxArt.SHADOW_POOL, x, y + .06, z, r * 1.2, age * 3, 1)) { dark(0x000000, .95); flat(GLOW, x, y + .05, z, r * 1.5, 0); flat(GLOW, x, y + .06, z, r * 1.2, 0); }
            glow(0x7030D0, .85 * s); flat(RING, x, y + .08, z, r * 1.02, -age * 7);
            for (int j = 0; j < 5; j++) { double q = j * 72 + age * 9, h = .5 * r; dark(0x08040F, .85 * s); stand(FLAME, x + cos(q) * r * .7, y + h * .8, z + sin(q) * r * .7, h * .5, h, sin(age * 25 + j * 60) * 10); } }
        figure(ax, ay - sink * hh, az, hh, 0x0A0616, 0x6030C0, 1 - k(4, 7)); figure(bx, by - (1 - rise) * hh, bz, hh * 1.02, 0x0A0616, 0x8048E0, env(3, 5, 9, 15));
        float a = k(1, 6), b = k(4, 12); if (a - b > .02f) for (int i = -1; i <= 1; i++) { double[] p = bow(ax, ay + .09 + i * .01, az, bx, by + .09 + i * .01, bz, 0, i * .35, b, a); dark(0x030108, .95); path(BEAM, p, .15, .5, .25, 2, -age * .1); glow(0x7030D0, .7); path(BOLT, p, .02, .07, .04, 2, 0); }
        float go = 1 - k(11, 19), sw = out(7, 11); double q = yaw + 180, sx = cos(q + 90), sz = sin(q + 90);
        if (sw > 0) { boolean real = art(LegendVfxArt.DIMENSION_CUT, bx + cos(q) * .9, by + hh * .6, bz + sin(q) * .9, sx * 1.0 * sw, .25, sz * 1.0 * sw, -sx * .2, 1.35 * sw, -sz * .2, go); if (real) go *= .55f; glow(0xE0C0FF, .95 * go, 0x5010B0, .8 * go); cut(SLASH, bx, by + hh * .5, bz, yaw, 35, 1.55, .6, 230, sw, .9f); }
        dark(0x08040F, .7); burst(SMOKE, 9, bx, by + .4, bz, 1.2, -.3, .5, 4, 20); glow(0xB070FF, .9); burst(NEEDLE, 8, bx, by + hh * .5, bz, 1.6, .3, .14, 8, 14);
    }
    /** Golden ties run from you to everyone you swore to, and light falls on them like petals. */
    private void eternalOath() {
        float g = out(0, 8), s = 1 - k(27, 36); double y0 = hy + hh * .6;
        seal(hx, hy, hz, 1.8 * g, 0xF0B040, 0xFFF0C0, .85 * s, 2);
        floatIcon(hx, hy + hh + .8, hz, .75 * g, 0xF0B040, 0xFFF8E0, env(2, 7, 24, 34));
        eachPoint((i, x, y, z) -> {
            float a = k(3, 12), w = env(10, 14, 26, 35); double[] p = bow(hx, y0, hz, x, y, z, .9, 0, 0, a);
            glow(0xFFC050, .7 * s); path(BEAM, p, .05, .16, .06, 4, -age * .06); glow(0xFFF0C0, .95 * s); path(WAVES, p, .16, .16, .16, 7, -age * .05);
            glow(0xFFD880, .9 * w); flat(RING, x, y - .9, z, 1.0, age * 3); glow(0xFFE8B0, .45 * w, 0xFFB840, .7 * w); wall(CURTAIN, x, y - .95, z, .7, .75, 2.4, 3, age * 3);
            glow(0xFFE0D0, .95 * w); rise(PETAL, 7, x, y - .9, z, .7, 2.3, .13, 20, 80);
        });
        glow(0xFFE8C0, .95 * s); rise(PETAL, 14, hx, hy, hz, 1.5, 2.9, .15, 24, 90);
    }
    /** Two spiralling lines of raw magicules, violet and cyan, wound out of them and into you. */
    private void magiculeFeedback() {
        double y1 = hy + hh * .6, dx = hx - tx, dy = y1 - cy, dz = hz - tz, l = Math.max(.01, Math.sqrt(dx * dx + dz * dz)); float a = k(0, 10), b = k(12, 24);
        if (a - b > .02f) for (int j = 0; j < 2; j++) { double[] p = new double[25 * 3]; for (int i = 0; i < 25; i++) { double t = b + (a - b) * i / 24, q = t * 560 - age * 26 + j * 180, r = .42 * Math.sin(Math.PI * t); p[i * 3] = tx + dx * t - dz / l * cos(q) * r; p[i * 3 + 1] = cy + dy * t + sin(q) * r; p[i * 3 + 2] = tz + dz * t + dx / l * cos(q) * r; }
            glow(j == 0 ? 0xA040FF : 0x30D8FF, .95); path(BEAM, p, .06, .15, .08, 6, -age * .1); glow(0xFFFFFF, .85); path(BOLT, p, .01, .05, .03, 6, 0); }
        glow(0xC0A0FF, 1); stream(PLATE, 9, tx, cy, tz, hx, y1, hz, .55, .13, 1, 22); glow(0x90F0FF, 1); stream(STAR, 9, tx, cy, tz, hx, y1, hz, .4, .2, 2, 22);
        float s = env(0, 4, 12, 22); circle(tx, ty, tz, 1.5, s); glow(0xB060FF, .9 * s); front(PLATE, tx, cy, tz, .6 + tw * .4, age * 8, tw * .6 + .2); glow(0x60E0FF, .9 * env(9, 13, 18, 26)); board(RING, hx, y1, hz, 1.0, 1.0, -age * 10); icon(icon, hx, hy + hh + .6, hz, .42, 0); glow(0x7090FF, .7 * env(9, 13, 18, 26)); board(GLOW, hx, y1, hz, 1.1);
    }
    /** The last heartbeat of a boss: a dark globe swells over everything, ringed with teeth. */
    private void worldEatersEcho() {
        float t = out(6, 30), pull = in(0, 7), s = 1 - k(34, 50); double r = .6 + t * Math.min(R, 14) * .72;
        glow(0xFF6A30, .95 * (1 - k(6, 8))); gather(NEEDLE, 30, tx, cy, tz, 6, .32, 0, 8); if (age < 8) { dark(0x000000, 1); board(GLOW, tx, cy, tz, 2.2 * pull + .4); board(GLOW, tx, cy, tz, 1.8 * pull + .3); glow(0xFFA050, 1); board(RING, tx, cy, tz, 1.4 * pull + .2, 1.4 * pull + .2, age * 9); }
        dark(0x0A0206, .85 * s); flat(GLOW, tx, ty + .04, tz, r * 1.2, 0); glow(0xD83010, .9 * s); flat(CRACK, tx, ty + .07, tz, r * .95, 10); if (!circle(tx, ty, tz, Math.min(6, r * .7), s)) { glow(0xFFB060, .9 * s); iconFlat(icon, tx, ty + .1, tz, Math.min(4.5, r * .5), -90 + yaw); }
        if (age > 6) {
            dark(0x14040A, .5 * (1 - k(16, 34)), 0x000000, .75 * (1 - k(16, 34))); dome(HEX, tx, ty, tz, r, 0, 360, 0, 88, 8, 2); glow(0xFF5020, .6 * (1 - k(16, 36)), 0xFF9040, .85 * (1 - k(16, 36))); dome(GLASS, tx, ty, tz, r * 1.01, age, 360 + age, 0, 88, 6, 2);
            int n = 22; double up = env(8, 14, 26, 42); for (int i = 0; i < n; i++) { double q = i * 360.0 / n, h = (1.5 + r * .16) * up * (.8 + .4 * (i % 2)); dark(0xF0D8C8, .97, 0x4A1410, .97); spike(ROCK, tx + cos(q) * r * .96, ty - .15, tz + sin(q) * r * .96, -cos(q) * .55, 1, -sin(q) * .55, h, .28 + r * .02, 4, q); }
        }
        wave(tx, ty, tz, .5, Math.min(R, 14) * .8, t, 2.6, 0xFF8040, 0xA01000, 1); flash(tx, cy, tz, 5, 0xFF6A30, 6, 10);
        eachPoint((i, x, y, z) -> { flash(x, y, z, 1.6, 0xFF7030, 12 + i % 4, 8); glow(0xFF9050, 1); burst(NEEDLE, 5, x, y, z, 1.7, .5, .18, 12 + i % 4, 16); });
        glow(0xFFA860, .95 * s); rise(GLOW, 26, tx, ty, tz, r * .9, 4, .15, 26, 30);
    }
    /** Two holy cuts cross, and the spirit is torn up out of the body. */
    private void spiritBane() {
        for (int i = 0; i < 2; i++) { float go = 1 - k(9 + i, 18); glow(0xD8CCFF, go, 0x7A50FF, .95 * go); cut(SLASH, tx, cy, tz, yaw + 180, i == 0 ? 45 : -45, 1.5 + tw * .45, .5, 200, out(i * 2.5, 4 + i * 2.5), .95f); }
        float s = 1 - k(12, 20); glow(0xC8B8FF, .9 * s); wall(RUNES, tx, cy - .2, tz, tw * .6 + .75, tw * .6 + .75, .42, 4, age * 9); double u = out(4, 20) * 1.7;
        for (int i = 0; i < 3; i++) { double[] p = new double[27]; for (int j = 0; j < 9; j++) { double t = j / 8.0; p[j * 3] = tx + Math.sin(t * 5 + age * .3 + i * 2) * .3 * t; p[j * 3 + 1] = cy + t * u + .2; p[j * 3 + 2] = tz + Math.cos(t * 5 + age * .3 + i * 2) * .3 * t; } glow(i == 0 ? 0xFFFFFF : 0x90B0FF, .8 * s); path(BEAM, p, .3, .2, .02, 2, -age * .08); }
        glow(0xF0E8FF, .95 * env(5, 8, 13, 20)); icon(icon, tx, cy + u + .5, tz, .6, 0); flash(tx, cy, tz, 1.5, 0xC0B0FF, 4, 7); glow(0xE0D8FF, 1); burst(STAR, 9, tx, cy, tz, 1.9, -.4, .22, 4, 15);
    }
    /** Their guard shows for an instant as a wall of plates, and breaks. */
    private void aegisShatter() {
        double q = Math.toDegrees(Math.atan2(hz - tz, hx - tx)), d = tw * .5 + .35, x = tx + cos(q) * d, z = tz + sin(q) * d; float hit = 1 - k(3, 4), b = out(3, 17), s = 1 - k(11, 20);
        for (int i = 0; i < 7; i++) {
            double sx = i == 0 ? 0 : cos(i * 60 + 30) * .62, sy = i == 0 ? 0 : sin(i * 60 + 30) * .62, o = b * (.9 + rnd(i, 1)), fx = x + (-sin(q)) * sx * (1 + o * 1.7) + cos(q) * (o * (rnd(i, 2) * 1.5)), fy = cy + sy * (1 + o * 1.7) - b * b * 1.1, fz = z + cos(q) * sx * (1 + o * 1.7) + sin(q) * (o * rnd(i, 2) * 1.5), r = .4, tilt = b * 260 * (rnd(i, 3) - .5);
            double ax = -sin(q) * cos(tilt), ay = sin(tilt), az = cos(q) * cos(tilt); dark(0x5A2A08, .6 * s); plate(PLATE, fx, fy, fz, ax * r, ay * r, az * r, sin(q) * sin(tilt) * r, cos(tilt) * r, -cos(q) * sin(tilt) * r); glow(0xFFA030, .95 * s, 0xFF6010, .95 * s); plate(PLATE, fx, fy, fz, ax * r, ay * r, az * r, sin(q) * sin(tilt) * r, cos(tilt) * r, -cos(q) * sin(tilt) * r);
        }
        glow(0xFFFFFF, .9 * hit); board(STAR, x, cy, z, 1.6, 1.6, 0); flash(x, cy, z, 1.9, 0xFFA040, 2, 7); float w = out(3, 12); glow(0xFFC070, .95 * (1 - w) * k(2, 4)); board(CRACK, x, cy, z, .7 + w * 1.3, .7 + w * 1.3, 20); plate(RING, x, cy, z, -sin(q) * w * 2, 0, cos(q) * w * 2, 0, w * 2, 0);
        glow(0xFFD090, 1); burst(NEEDLE, 13, x, cy, z, 2.4, .9, .17, 3, 15);
    }
    /** Rings of voice roll out from you; over each enemy a crown and a weight of light that says: kneel. */
    private void rulersCommand() {
        for (int i = 0; i < 3; i++) { float t = out(i * 3, 14 + i * 3); if (t > 0 && t < 1) { glow(0xFFD060, .95 * (1 - t), 0x9030D0, 0); ring(RUNES, hx, hy + .08 + i * .02, hz, .6 + t * 5.4, .2 + t * 4.7, 6, i * 20 + age * 2); } }
        float s = 1 - k(24, 32); floatIcon(hx, hy + hh + .85, hz, .85 * out(0, 5), 0x9030D0, 0xFFE8A0, env(0, 3, 18, 28)); shade(hx, hy, hz, 2, .3 * s); circle(hx, hy, hz, 2.2 * out(0, 6), s);
        Spot kneel = (i, x, y, z) -> { float p = in(5, 11), w = env(4, 6, 22, 31); double top = y + 2.3 - p * 1.0;
            glow(0xC060FF, .55 * w, 0xFFC850, .85 * w); wall(CURTAIN, x, y - .95, z, .75, .55, 2.6, 3, age * 2); glow(0xFFE090, 1 * w); icon(icon, x, top, z, .5, 0); glow(0xFFD060, .95 * w); flat(CRACK, x, y - .88, z, 1.2 * out(10, 13), i * 50); flat(RING, x, y - .87, z, 1.05 * out(10, 15), 0);
            for (int j = 0; j < 4; j++) { double q = j * 90 + 45, h = (1 - p) * 1.2; glow(0xFFE8B0, .95 * w); line(BEAM, x + cos(q) * .6, y + 1.6 + h, z + sin(q) * .6, x + cos(q) * .6, y - .85 + h * .5, z + sin(q) * .6, .03, .09, 2, -age * .1); } };
        if (pts.length == 0) kneel.at(0, tx, cy, tz); else eachPoint(kneel);
    }

    // ---------------------------------------------------------------- quiet looks while the weapon is held. Low to the ground, so they never block the view.
    private void held(String power) {
        double t = age / life; float beat = (float) Math.pow(Math.max(0, Math.sin(age * .22)), 3);
        switch (power) {
            case "sovereign_vitality" -> { ground(1.5, 0x30C060, 0xFFE890, 1.2); wave(hx, hy, hz, .3, 2, (float) (age / 28 % 1), .7, 0x60F080, 0x20A040, .8); glow(0xA0FFB0, .9); rise(PETAL, 9, hx, hy, hz, 1.1, 2.1, .11, 22, 60); glow(0xFFF0A0, .8); rise(STAR, 5, hx, hy, hz, .9, 2.2, .14, 18, 0); }
            case "skyfall" -> { ground(1.3, 0x70C8FF, 0xF0FCFF, -2.5); for (int i = 0; i < 3; i++) { double q = i * 120 + age * 15; glow(0xE0F6FF, .75, 0x70B8F0, 0); cut(SLASH, hx, hy + .25 + i * .3, hz, q, 8, 1.05 - i * .1, .28, 150, 1f, 1f); } glow(0xF4FCFF, .9); rise(FEATHER, 8, hx, hy, hz, 1.2, 2, .17, 30, 200); }
            case "sovereign_rally" -> { ground(Math.min(R, 3.2), 0x3070FF, 0xFFE8A0, 1); for (int i = 0; i < 8; i++) { double q = i * 45 + age * .8, r = 2.9, up = .75 + .15 * Math.sin(age * .15 + i); glow(0xFFD870, .6); stand(NEEDLE, hx + cos(q) * r, hy + up, hz + sin(q) * r, .22, .9, 0); }
                eachPoint((i, x, y, z) -> { glow(0x80A8FF, .55, 0x3070FF, .75); wall(CURTAIN, x, y - .95, z, .6, .6, 1.6, 3, age * 2); glow(0xFFE8A0, .9); icon(icon, x, y + 1.35, z, .3, 0); }); glow(0xFFE8B0, .9); rise(NEEDLE, 9, hx, hy, hz, 2.6, 1.7, .14, 24, 0); }
            case "demon_lords_ambition" -> { double r = Math.min(R, 6) * (.7 + .3 * k(0, 14)); dark(0x1A0008, .55); flat(SMOKE, hx, hy + .05, hz, r, age * .7); flat(SMOKE, hx, hy + .08, hz, r * .75, -age); ground(1.7, 0xB00828, 0xFF6040, -1); glow(0xC00828, .55, 0x500010, 0); ring(SLASH, hx, hy + .09, hz, r, r - 1.1, 5, age * 1.2);
                // Demon Lord's Haki, rolling outward low over the ground
                for (int i = 0; i < 6; i++) { double q = i * 60 + age * 1.5, d = 1.1 + (age * .07 + i * .37) % 1 * (r - 1.6), w = Math.sin(Math.PI * ((age * .07 + i * .37) % 1)); artBoard(LegendVfxArt.HAKI, hx + cos(q) * d, hy + .45, hz + sin(q) * d, 1.0, 0, 0, w); }
                dark(0x20000C, .6); rise(SMOKE, 9, hx, hy, hz, r * .75, 1.2, .5, 30, 20); glow(0xFF4030, .9); rise(NEEDLE, 9, hx, hy, hz, 1.8, 1.6, .15, 20, 0); eachPoint((i, x, y, z) -> { glow(0xD01030, .8); flat(RING, x, y - .87, z, .8, -age * 3); dark(0x20000C, .6); board(SMOKE, x, y - .6, z, .7, .4, 0); }); }
            case "all_seeing" -> { ground(1.6, 0x20C8C0, 0xD0FFF8, .6); float w = (float) t; glow(0x50F0E0, .7 * (1 - w), 0x107080, 0); ring(SLASH, hx, hy + .1, hz, 1 + w * 15, Math.max(0, w * 15 - .6), 8, 0); double op = Math.min(1, Math.abs(Math.sin(age * .11)) * 3); eye(op);
                glow(0x90FFF0, .8); rise(STAR, 6, hx, hy, hz, 1.4, 1.8, .13, 26, 0); }
            case "warlords_banner" -> { ground(Math.min(R, 2.6), 0xD03018, 0xFFD890, .7); double q = yaw + 180, bx = hx + cos(q) * .75, bz = hz + sin(q) * .75; banner(bx, hy, bz); eachPoint((i, x, y, z) -> { glow(0xFFB040, .9); icon(icon, x, y + 1.4, z, .3, 0); glow(0xE04020, .7); flat(RING, x, y - .87, z, .8, age * 2); }); glow(0xFFB060, .9); rise(GLOW, 9, hx, hy, hz, 2.2, 1.8, .09, 24, 20); }
            case "blood_tempo" -> { shade(hx, hy, hz, 1.6, .3); glow(0xFF2838, .5 + .5 * beat); flat(RING, hx, hy + .06, hz, 1 + .25 * beat, age * 5); glow(0xFFA090, .8, 0xC00820, .5); for (int i = 0; i < 2; i++) cut(SLASH, hx, hy + .3 + i * .35, hz, i * 180 + age * 14, 6, 1.05, .2, 110, 1f, 1f); glow(0xFF5050, .9); rise(NEEDLE, 8, hx, hy, hz, .9, 1.7, .14, 12, 0); }
            case "predators_gluttony" -> { ground(1.4, 0x5A40D0, 0xE0D8FF, -1.4);
                for (int i = 0; i < 5; i++) { double q = age * 7 + i * 72, y = hy + .3 + .25 * Math.sin(age * .12 + i * 1.3); dark(i % 2 == 0 ? 0x04030A : 0x1C1440, .7); board(SMOKE, hx + cos(q) * 1.05, y, hz + sin(q) * 1.05, .42, .3, q); if (i % 2 == 0) artBoard(LegendVfxArt.GLUTTONY_SWIRL, hx + cos(q) * 1.05, y, hz + sin(q) * 1.05, .3, -age * 18, .1, .85); }
                glow(0x9A78FF, .85); rise(STAR, 6, hx, hy, hz, 1.1, 1.5, .14, 22, 40); }
            default -> ground(1.4, 0xC09040, 0xFFF0C0, 1);
        }
    }
    private void ground(double r, int c, int bright, double speed) {
        double t = age * speed; shade(hx, hy, hz, r * 1.2, .3);
        if (circle(hx, hy, hz, r * 1.15, .8)) return;
        glow(c, .7, c, .5); ring(RUNES, hx, hy + .05, hz, r, r * .8, 5, t); glow(bright, .6); iconFlat(icon, hx, hy + .06, hz, r * .6, -90 + yaw);
    }
    private void eye(double open) { if (open > .15) { glow(0xA0FFF4, .9); iconStand(icon, hx, hy + hh + .65, hz, .36); } }
    /** A real cloth banner behind the wielder, moving in the wind. */
    private void banner(double x, double y, double z) {
        dark(0x4A2C14, 1); line(CLOTH, x, y, z, x, y + 3.1, z, .05, .05, 1, 0);
        double sx = cos(yaw + 90), sz = sin(yaw + 90), top = y + 3.0; int n = 10; double[] p = new double[(n + 1) * 3];
        for (int i = 0; i <= n; i++) {
            double d = i * .136, w = Math.sin(age * .28 - i * .56) * .2 * i / n;
            p[i * 3] = x + sx * d + cos(yaw) * w; p[i * 3 + 1] = top; p[i * 3 + 2] = z + sz * d + sin(yaw) * w;
        }
        dark(0xD02018, .97, 0x7A100A, .97); sheet(CLOTH, p, 1.2);
        double w = Math.sin(age * .28 - 2.8) * .09; glow(0xFFD070, .95); emblem(x + sx * .68 + cos(yaw) * (w + .05), top - .6, z + sz * .68 + sin(yaw) * (w + .05), sx * .42, sz * .42, .42);
    }
    private void emblem(double x, double y, double z, double ax, double az, double h) { iconPlate(icon, x, y, z, ax, 0, az, 0, h, 0); }
}
