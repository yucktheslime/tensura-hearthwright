package dev.yucktheslime.tensurahearthwright.client.weapon;

import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

import static dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxArt.*;
import static dev.yucktheslime.tensurahearthwright.client.weapon.LegendVfxCells.*;

/**
 * What each of the 44 legendary powers looks like, built the way Tensura builds its attacks: a magic circle, one big solid shape that springs up,
 * turns against itself and shrinks away, hard flat colors, no soft glow. Where Tensura has an effect for the same idea, its own model is played
 * from the installed mod; without Tensura our own shapes take its place.
 * Everything is placed on the wielder, the target and the ground, never on the weapon's model, so it looks the same on a vanilla sword, a modded
 * greatsword, a bow, a gun or a staff. No Minecraft classes: tools/legend_vfx/Preview.java draws exactly this code to pictures.
 */
public final class LegendVfxScenes extends LegendVfxBrush {
    private double hx, hy, hz, hh, tx, ty, tz, cy, th, tw, yaw, fx, fz, R, lift;
    private double[] pts;
    private int life, round;
    private float since;

    public LegendVfxScenes(LegendVfxMesh mesh) { super(mesh); }
    public void camera(double x, double y, double z) { camX = x; camY = y; camZ = z; }
    /** own: the viewer is the one who holds the weapon and looks through their own eyes. */
    public void detail(float q, boolean noFlashes, boolean own) { quality = q; calm = noFlashes; m.own = own; }

    /**
     * ticks: how far the effect is, 0 to its life. running: how long it has been there, which is more when it was held open by further hits;
     * sinceHit: ticks since the last of those hits.
     * sx, sy, sz: how far the followed entity has moved since the effect began.
     */
    public void draw(LegendVfxCue c, float ticks, float running, float sinceHit, double sx, double sy, double sz) {
        age = ticks; clock = running; since = sinceHit; seed = c.seed(); life = c.life();
        if (!(age >= 0) || age >= life || !LegendVfxCue.known(c.power())) return;
        boolean stays = LegendVfxCue.onTarget(c.power(), c.phase()); // then the shift belongs to the target alone
        hx = c.fx() + (stays ? 0 : sx); hy = c.fy() + (stays ? 0 : sy); hz = c.fz() + (stays ? 0 : sz); hh = Math.max(.6, c.holderHeight());
        tx = c.tx() + sx; ty = c.ty() + sy; tz = c.tz() + sz;
        th = Math.max(.6, Math.min(9, c.height())); tw = Math.max(.5, Math.min(7, c.width()));
        cy = ty + th * .55; yaw = c.yaw(); fx = cos(yaw); fz = sin(yaw); R = Math.max(1.5, c.radius()); pts = c.points();
        round = circle(c.power()); lift = (seed & 15) * .004; solid = 1;
        if (c.phase() == LegendVfxCue.HELD) { solid = Math.min(k(0, 8), 1 - k(life - 8, life)) * .85f; held(c.power()); return; }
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
            case "shadow_cocoon" -> shadowCocoon();
            case "shadow_rise" -> shadowRise();
            case "shadow_hush" -> shadowHush();
            case "shadow_latent" -> shadowLatent();
            case "shadow_arms" -> shadowArms();
            case "shadow_charge" -> shadowCharge();
            case "shadow_atomic" -> shadowAtomic();
            case "shadow_quiet" -> shadowQuiet();
            case "shadow_all_range" -> shadowAllRange();
            case "shadow_cut" -> shadowCut();
            default -> held(c.power());
        }
    }

    // ---------------------------------------------------------------- shared pieces
    /** What flies off at every hit, also when the effect itself is already there and only held open. */
    private void hit(Runnable pieces) { float keep = age; age = since; pieces.run(); age = keep; }
    /** An effect that is already there swells for a moment when it is hit again. */
    private double swell() { return since < age - .01f || clock > age + .01f ? 1 + .12 * (1 - clamp(since / 6)) : 1; }
    private interface Spot { void at(int i, double x, double y, double z); }
    private void eachPoint(Spot s) { for (int i = 0; i + 2 < pts.length; i += 3) s.at(i / 3, pts[i], pts[i + 1], pts[i + 2]); }
    /**
     * A magic circle in three layers that open one after the other, turn against each other, and close in reverse. Tensura's own for this power's element,
     * or ours in the current palette.
     */
    private void seal(double x, double y, double z, double r, double start, double end) {
        for (int i = 0; i < 3; i++) {
            double s = r * pop(start + i * 1.2, start + 5 + i * 1.6) * (1 - into(end + (2 - i) * 1.2, end + 4 + (2 - i) * 1.2)), turn = clock * (i == 0 ? 4 : i == 1 ? -3 : 2.2) + (1 - s / r) * 150, h = y + .04 + lift + i * .016;
            if (s < .03) continue;
            if (m.have[round]) artFlat(i == 0 ? inner(round) : i == 1 ? middle(round) : outer(round), x, h, z, s, turn);
            else flat(i == 0 ? RING_IN : i == 1 ? RING_MID : RING_OUT, x, h, z, s * (i == 0 ? .62 : 1), turn);
        }
    }
    /** Torn ring that runs along the ground from radius a to b and gets thinner. */
    private void wave(double x, double y, double z, double a, double b, double start, double dur, double thick) {
        float t = clamp((float) ((age - start) / dur)); if (t <= 0 || t >= 1) return;
        double e = 1 - (1 - t) * (1 - t) * (1 - t), r = a + (b - a) * e, w = thick * (1 - t) * Math.min(1, t * 6); int cell = frame(BAND0, 3, 2), tiles = Math.max(4, Math.min(14, (int) (r * 2.2)));
        ring(cell, x, y + .07 + lift, z, Math.max(.02, r - w), r + w * .4, 14, tiles, clock * 3); tube(cell, x, y, z, r, r * 1.02, w * .7, 14, tiles, -clock * 4);
    }
    /** Crowd of flames standing in a ring. */
    private void fireRing(double x, double y, double z, double r, double flare, double h, double turn) { tube(frame(FLAMES0, 4, 2), x, y - .04, z, r, r * flare, h, 10, Math.max(4, (int) (r * 3.2)), turn); }
    /** Half a ball with fangs on its rim. up 1: the lower jaw, -1: the upper one. y is the height of the rim. */
    private void jaw(int palette, double x, double y, double z, double r, int up, double shut) {
        double[] lat = {0, 30, 60, 90}; in(palette);
        for (int i = 0; i < 3; i++) hoop(SKIN0 + i % 2, x, y, z, cos(lat[i + 1]) * r, -up * sin(lat[i + 1]) * r, cos(lat[i]) * r, -up * sin(lat[i]) * r, 12, i == 2 ? 3 : 6, clock * 7 * (i % 2 == 0 ? up : -up) + i * 20, 0, 0, i * .3, i * .3 + .4);
        in(palette); belt(frame(BAND0, 3, 2), x, y, z, r * 1.03, r * .26, clock * 9 * up, 0, 0);
        in(EARTH); double tip = r * (.92 - shut * .16), l = r * .62;
        if (up > 0) hoop(FANGS, x, y, z, r * .98, 0, tip, l, 12, 4, 12, 0, 0); else hoop(FANGS, x, y, z, tip, -l, r * .98, 0, 12, 4, 27, 0, 0, 1, 0);
    }
    /** Two jaws that open, close over a place and hold. Returns how far they are shut. */
    private float maw(int palette, double x, double y, double z, double r, double open, double bite, double leave, double gone) {
        float shut = into(open + (bite - open) * .35, bite); double g = r * pop(open, open + 5) * (1 - into(leave, gone)), gap = (1 - shut) * r * .95 + .02;
        if (g < .03) return shut;
        jaw(palette, x, y - gap, z, g, 1, shut); jaw(palette, x, y + gap, z, g, -1, shut); return shut;
    }
    /** Seven barrier plates in a honeycomb, standing before a place and facing yaw. apart moves them outward, turn tumbles them. */
    private void plates(double x, double y, double z, double face, double r, double apart, double tumble) {
        double sx = -sin(face), sz = cos(face), px = cos(face), pz = sin(face);
        for (int i = 0; i < 7; i++) {
            double q = i * 60 + 30, d = i == 0 ? 0 : r * 1.52 * (1 + apart), a = i == 0 ? 0 : cos(q - 60) * d, b = i == 0 ? 0 : sin(q - 60) * d, back = -(a * a + b * b) * .10 / r + apart * (i % 3 - 1) * .4, w = r * .88 * (1 - tumble * .7), roll = tumble * (90 + 60 * i), c = cos(roll), s = sin(roll);
            sheet(PLATE, x + sx * a + px * back, y + b - apart * apart * .5, z + sz * a + pz * back, (sx * c + px * s) * w, tumble * .3 * w, (sz * c + pz * s) * w, 0, w, 0);
        }
    }
    /** Blocks of energy that fly home to the wielder, and the ring that rises around them when it arrives. */
    private void drink(int palette, double start, double arrive, int n) {
        double y1 = hy + hh * .6; in(palette); stream(CORE, n, tx, cy, tz, hx, y1, hz, .8, .13, start, arrive - start + 4, true);
        float t = clamp((float) ((age - arrive) / 11)); if (t > 0 && t < 1) { double w = Math.min(1, (1 - t) * 3) * Math.min(1, t * 8); belt(frame(BAND0, 3, 2), hx, hy + .1 + t * hh, hz, .75, .42 * w, clock * 22, yaw, 8); belt(frame(BAND0, 3, 3), hx, hy + .1 + t * hh * .6, hz, .92, .3 * w, -clock * 18, yaw + 90, 10); }
    }

    // ---------------------------------------------------------------- the Shadow Slime
    /** Three rings of runes on the ground that turn against each other. Always ours, never a circle of Tensura's elements. */
    private void shadowSeal(double x, double y, double z, double r, double g) {
        if (r * g < .05) return;
        in(SHADOW); flat(POOL, x, y + .035 + lift, z, r * .95 * g, clock * .6);
        in(VOID); flat(RING_OUT, x, y + .05 + lift, z, r * g, clock * 2.2); flat(RING_MID, x, y + .066 + lift, z, r * .82 * g, -clock * 3.1); flat(RING_IN, x, y + .082 + lift, z, r * .5 * g, clock * 4.4);
    }
    /** The upper half of a ball, made of four round strips that turn against each other. */
    private void dome(int cell, double x, double y, double z, double r, double speed, int salt) {
        if (r < .05) return;
        double[] lat = {0, 26, 50, 72, 90}; int sides = r > 14 ? 20 : 14;
        for (int i = 0; i < 4; i++) { double v = ((salt * 5 + i * 9) % 12) / 32.0; hoop(cell, x, y, z, cos(lat[i]) * r, sin(lat[i]) * r, cos(lat[i + 1]) * r, sin(lat[i + 1]) * r, sides, i == 3 ? 4 : r > 14 ? 10 : 7, clock * speed * (i % 2 == 0 ? 1 : -1) * (1 + .2 * i) + salt * 50, 0, 0, v, v + .62); }
    }
    /** A strand of slime that winds up around a body. */
    private void coil(double x, double y, double z, double r, double h, double from, double to, double turns, double turn, double w) {
        if (to - from < .02) return;
        int n = 13; double[] p = new double[n * 3];
        for (int i = 0; i < n; i++) { double t = from + (to - from) * i / (n - 1), a = turn + t * 360 * turns, q = r * (1 - .35 * t * t); p[i * 3] = x + cos(a) * q; p[i * 3 + 1] = y + t * h; p[i * 3 + 2] = z + sin(a) * q; }
        path(STRAND0 + (int) (turn / 90) % 2, p, w * .5, w, w * .2, 4, -clock * .08);
    }
    /** Held as long as the choice is open: a quiet ring, a few strands that never quite touch the cocoon, motes that rise. */
    private void shadowCocoon() {
        double g = Math.min(k(0, 9), 1 - k(life - 8, life)), beat = Math.sin(clock * .09);
        shadowSeal(hx, hy, hz, R + .06 * beat, g);
        in(VOID); belt(frame(BAND0, 3, 3), hx, hy + 1.15 + .25 * beat, hz, 1.62 * g, .13 * g, clock * 2.4, clock * .8, 12);
        in(SHADOW); for (int i = 0; i < 3; i++) coil(hx, hy, hz, 1.35, 2.5 * g, .05, .95, .55, i * 120 + clock * 1.6, .085 * g);
        in(VOID, g); rise(BIT, 16, hx, hy, hz, R * .95, 2.7, .06, 54, 60);
    }
    /** All of it at once: the cocoon tears, a pillar of violet light stands where it was, and three fronts run over the ground. */
    private void shadowRise() {
        double r = 1.5 * pop(0, 5) * (1 - into(5, 13)); in(SHADOW); shell(SKIN0, hx, hy + .9 - r * .9, hz, r * 1.1, 1, 16, 1); in(VOID); shell(TORN0, hx, hy + 1 - r * 1.2, hz, r * 1.45, 1, -22, 2);
        double p = out(3, 8) * (1 - into(27, 42)); in(VOID); tube(RAYS, hx, hy, hz, 1.25 * p, 1.6 * p, 15 * out(3, 9), 12, 6, clock * 6); tube(LIGHT_TORN, hx, hy, hz, .62 * p, .46 * p, 22 * out(4, 11), 8, 4, -clock * 9);
        shadowSeal(hx, hy, hz, 3.4, env(2, 9, 34, 46));
        for (int i = 0; i < 3; i++) { in(i == 1 ? SHADOW : VOID); wave(hx, hy, hz, .6, R * (1 + .12 * i), 4 + i * 5, 20, 1.25 - .2 * i); }
        in(SHADOW); burst(CORE_DARK, 22, hx, hy + 1, hz, 5.2, 2.6, .19, 4, 24, true); in(VOID); burst(SHARD, 16, hx, hy + 1.1, hz, 5.6, 1.4, .24, 5, 20, false);
        double c = env(12, 19, 34, 46); belt(frame(BAND0, 3, 2), hx, hy + hh + .75, hz, .95 * c, .2 * c, clock * 9, clock * 2, 9); belt(frame(BAND0, 3, 3), hx, hy + hh * .5, hz, 1.5 * c, .26 * c, -clock * 7, 60 + clock, 14);
        if (!calm) for (int i = 0; i < 4; i++) if (age > 5 + i * 3 && age < 12 + i * 3) { double a = i * 95 + 30; bolt(hx + cos(a) * .4, hy + 3 + i, hz + sin(a) * .4, hx + cos(a) * 3.6, hy + .1, hz + sin(a) * 3.6, .15, 20 + i); }
    }
    /** The opposite: everything draws back into the chest and is gone. */
    private void shadowHush() {
        double in = 1 - into(2, 20), cy1 = hy + hh * .62;
        shadowSeal(hx, hy, hz, R * in, k(0, 4));
        in(VOID); for (int i = 0; i < 3; i++) belt(frame(BAND0, 3, 2), hx, hy + hh * (.2 + .3 * i) * in + (cy1 - hy) * (1 - in), hz, (1.9 - .3 * i) * in, .2 * in, clock * (8 + 3 * i) * (i % 2 == 0 ? 1 : -1), i * 120, 12);
        in(SHADOW); for (int i = 0; i < 4; i++) coil(hx, hy, hz, 1.5 * in, hh, .1, .1 + .85 * in, .6, i * 90 - clock * 9, .1);
        in(VOID); gather(CORE, 18, hx, cy1, hz, 2.6, .11, 0, 24, true);
        double s = .34 * env(18, 22, 25, 33); board(STAR, hx + fx * .3, cy1, hz + fz * .3, s, s, clock * 8);
    }
    /** For a moment the background character stands in dark fire. */
    private void shadowLatent() {
        double g = env(0, 5, 22, 33); in(SHADOW); tube(frame(FLAMES0, 4, 2), hx, hy - .04, hz, .72 * g, .5 * g, 2.5 * g, 10, 5, clock * 5); in(VOID); tube(frame(FLAMES0, 4, 2), hx, hy - .04, hz, .95 * g, .75 * g, 1.7 * g, 10, 6, -clock * 6);
        shadowSeal(hx, hy, hz, 1.7, g); wave(hx, hy, hz, .4, 3.6, 0, 13, .8); in(VOID); rise(BIT, 14, hx, hy, hz, .8, 2.6 * g, .08, 20, 90);
        for (int s = -1; s <= 1; s += 2) { double ex = hx + fx * .34 - fz * .11 * s, ez = hz + fz * .34 + fx * .11 * s, y = hy + hh * .9; board(SPARK, ex, y, ez, .09 * g, .06 * g, 0); }
    }
    /** Slime runs up the body and closes to a suit; from the hand it goes on and becomes a blade. */
    private void shadowArms() {
        double a = k(5, 21), b = k(0, 14); in(SHADOW); for (int i = 0; i < 5; i++) coil(hx, hy, hz, .62, hh * 1.02, a, b, 1.1, i * 72 + clock * 7, .15); in(VOID); for (int i = 0; i < 2; i++) coil(hx, hy, hz, .7, hh * 1.05, a, b, 1.3, i * 180 + 40 - clock * 8, .05);
        double g = env(0, 5, 12, 22); in(SHADOW); flat(POOL, hx, hy + .05 + lift, hz, 1.15 * g, clock * 3); in(VOID); flat(RING_IN, hx, hy + .07 + lift, hz, .8 * g, -clock * 6); wave(hx, hy, hz, .3, 1.9, 9, 12, .45);
        double sx = hx + fx * .35 - fz * .42, sz = hz + fz * .35 + fx * .42, h = 1.5 * out(8, 14) * (1 - into(16, 23)); line(LIGHT, sx, hy + hh * .5, sz, sx + fx * h * .5, hy + hh * .5 + h, sz + fz * h * .5, .11, .02, 1, clock * .1);
        in(SHADOW); burst(DROP, 14, hx, hy + hh * .5, hz, 1.5, 1.5, .11, 10, 13, false);
    }
    /** While the key is held. Everything grows with the time it has been held, not with the age, which stays in the middle. */
    private void shadowCharge() {
        double g = Math.min(k(0, 7), 1 - k(life - 8, life)), full = clamp(clock / 58f), quick = 5 + 9 * full, y = hy + hh * .55, wide = 1.05 + 1.35 * full;
        shadowSeal(hx, hy, hz, 1.5 + 1.9 * full, g);
        in(VOID); for (int i = 0; i < 3; i++) belt(frame(BAND0, 3, 2), hx, y + (i - 1) * .52, hz, wide * (1 - .13 * Math.abs(i - 1)) * g, (.17 + .13 * full) * g, clock * quick * (i % 2 == 0 ? 1 : -1.2), i * 120 + clock * 1.5, 9 + 11 * full);
        in(SHADOW); belt(TORN0, hx, y, hz, wide * 1.22 * g, .34 * g, -clock * quick * .5, clock, 5);
        double h = (1 + 4.6 * full) * g; in(VOID); line(LIGHT, hx, hy + hh * .95, hz, hx, hy + hh * .95 + h, hz, .16 * g, .05 * g, 1, -clock * .12); in(VOID); line(LIGHT, hx, hy + hh * .95, hz, hx, hy + hh * .95 + h * .86, hz, .06 * g, .02 * g, 1, -clock * .2);
        in(VOID, g); double loop = clock % 26; float keep = age; age = (float) loop; gather(CORE, 14, hx, y, hz, 2.4 + 1.6 * full, .085, 0, 26, true); age = keep;
        if (full >= 1) { double t = (clock % 14) / 14.0, r = 1.6 + 3.2 * t, w = .5 * (1 - t); ring(frame(BAND0, 3, 2), hx, hy + .1 + lift, hz, r, r + w, 14, 8, clock * 4); if (!calm) sparksAround(hx, y, hz, wide * .55, 3); }
    }
    /** The front of a strike: swallows everything up to its edge, stands, and shrinks away. */
    private void swallow(double x, double y, double z, double r, double start, double grown, double leave, double gone) {
        double o = out(start, grown) * (1 - into(leave, gone)), a = r * o; if (a < .1) return;
        in(VOID); dome(RAYS, x, y - .05, z, a, 4, 1); dome(LIGHT_TORN, x, y - .05, z, a * .94, -6, 2); in(SHADOW); dome(SKIN1, x, y - .05, z, a * .82, 3, 3); // a curtain of light around something black
        in(VOID); flat(RING_OUT, x, y + .06 + lift, z, a * 1.12, clock * 1.8); flat(RING_MID, x, y + .08 + lift, z, a * .8, -clock * 2.6); belt(frame(BAND0, 3, 2), x, y + r * .07, z, a * 1.06, r * .11 * o, clock * 4, 0, 0);
    }
    /** A line of light goes to the place, and the place is gone: dome, pillar, three fronts, and what flies out of it. */
    private void shadowAtomic() {
        double y0 = hy + hh * .72, sx = hx + fx * .5, sz = hz + fz * .5, go = out(0, 6), left = into(9, 16), dx = tx - sx, dy = ty + .6 - y0, dz = tz - sz;
        if (go > left) for (int i = 0; i < 2; i++) { in(i == 0 ? VOID : SOUL); double w = i == 0 ? .34 : .13; line(LIGHT, sx + dx * left, y0 + dy * left, sz + dz * left, sx + dx * go, y0 + dy * go, sz + dz * go, w * .4, w, 3, -clock * .3); }
        in(VOID); cut(CUT, sx, y0, sz, yaw, 62, 40, 1.9, .8 * (1 - into(5, 11)), 200, out(0, 3), 1f);
        shadowSeal(tx, ty, tz, R * .9, env(3, 9, 42, 58)); swallow(tx, ty, tz, R, 7, 19, 38, 60);
        double p = out(7, 11) * (1 - into(30, 50)), top = R * 3.1 * out(7, 15); in(VOID); tube(RAYS, tx, ty, tz, R * .2 * p, R * .26 * p, top * .8, 12, 6, clock * 5); in(VOID); tube(LIGHT_TORN, tx, ty, tz, R * .09 * p, R * .07 * p, top, 8, 4, -clock * 8);
        for (int i = 0; i < 3; i++) { in(i == 1 ? SHADOW : VOID); wave(tx, ty, tz, R * .3, R * (1.45 + .3 * i), 9 + i * 6, 22, R * (.16 - .03 * i)); }
        double h = env(16, 24, 38, 54); in(VOID); hoop(frame(BAND0, 3, 2), tx, ty + R * 1.25, tz, R * .62 * h, -R * .04, R * .66 * h, R * .04, 16, 6, clock * 6, clock, 8);
        in(VOID); burst(CORE, 24, tx, ty + R * .2, tz, R * 1.35, 2.4, .1 + R * .022, 9, 34, true); in(SHADOW); burst(CORE_DARK, 18, tx, ty + R * .2, tz, R * 1.2, 3, .12 + R * .022, 10, 32, true); smoke(12, tx, ty + .4, tz, R * 1.1, R * .35, R * .13, 16, 40);
        if (!calm && age > 8 && age < 34) for (int i = 0; i < 4; i++) { double a = i * 90 + (int) (clock / 5) * 37; in(VOID); bolt(tx, ty + R * .8, tz, tx + cos(a) * R, ty + .1, tz + sin(a) * R, .1 + R * .014, 60 + i); }
    }
    /** Folded so small that nobody hears it. */
    private void shadowQuiet() {
        double y0 = hy + hh * .72, sx = hx + fx * .5, sz = hz + fz * .5, go = out(0, 6), left = into(6, 11); in(VOID);
        if (go > left) line(LIGHT, sx + (tx - sx) * left, y0 + (ty + .5 - y0) * left, sz + (tz - sz) * left, sx + (tx - sx) * go, y0 + (ty + .5 - y0) * go, sz + (tz - sz) * go, .02, .08, 2, -clock * .3);
        double close = R * (1 - into(5, 15)) * out(3, 6); if (close > .1) { in(SHADOW); ring(frame(BAND0, 3, 2), tx, ty + .06 + lift, tz, close * .86, close, 16, 8, clock * 6); in(VOID); ring(LIGHT, tx, ty + .08 + lift, tz, close * .96, close * 1.01, 16, 8, -clock * 6); }
        double p = env(12, 15, 18, 26); in(SHADOW); dome(TORN1, tx, ty, tz, R * .5 * p, 14, 1); in(VOID); tube(LIGHT_TORN, tx, ty, tz, .3 * p, .22 * p, 5 * p, 7, 3, clock * 10); burst(BIT, 14, tx, ty + .5, tz, R * .7, 1, .09, 13, 13, true);
    }
    /** From the player outwards, to the edge and beyond: the same light, but there is no place left that is not in it. */
    private void shadowAllRange() {
        shadowSeal(hx, hy, hz, R * .75, env(0, 8, 64, 84)); swallow(hx, hy, hz, R, 2, 18, 56, 86);
        double p = out(2, 8) * (1 - into(48, 74)), top = Math.min(70, R * 2.6) * out(2, 14); in(VOID); tube(RAYS, hx, hy, hz, R * .13 * p, R * .17 * p, top * .85, 14, 7, clock * 4); in(VOID); tube(LIGHT_TORN, hx, hy, hz, R * .055 * p, R * .045 * p, top, 10, 5, -clock * 7);
        for (int i = 0; i < 6; i++) { double w = 14 + i * 3, a = i * 60 + clock * .5, d = R * .62, q = out(w, w + 6) * (1 - into(w + 26, w + 44)); if (q < .02) continue; double px = hx + cos(a) * d, pz = hz + sin(a) * d; in(VOID); tube(LIGHT_TORN, px, hy, pz, R * .035 * q, R * .028 * q, R * 1.1 * q, 7, 3, clock * 9); flat(RING_IN, px, hy + .09 + lift, pz, R * .13 * q, -clock * 5); }
        for (int i = 0; i < 5; i++) { in(i % 2 == 1 ? SHADOW : VOID); wave(hx, hy, hz, R * .12, R * (1.2 + .1 * i), 3 + i * 9, 26, R * (.09 - .01 * i)); }
        for (int i = 0; i < 2; i++) { double h = env(16 + i * 5, 28 + i * 5, 54, 76); in(VOID); hoop(frame(BAND0, 3, 2 + i), hx, hy + R * (1.12 + .2 * i), hz, R * (.7 - .22 * i) * h, -R * .025, R * (.73 - .22 * i) * h, R * .025, 20, 8, clock * (i == 0 ? 3 : -4), clock * .5, 6); }
        in(VOID); burst(CORE, 26, hx, hy + 1, hz, R, 5, .34, 6, 48, true); in(SHADOW); burst(CORE_DARK, 22, hx, hy + 1, hz, R * .9, 6, .4, 8, 46, true); smoke(14, hx, hy + .5, hz, R * .95, R * .16, R * .06, 20, 52);
        if (!calm && age > 6 && age < 56) for (int i = 0; i < 5; i++) { double a = i * 72 + (int) (clock / 6) * 41; in(VOID); bolt(hx, hy + R * .7, hz, hx + cos(a) * R * .95, hy + .1, hz + sin(a) * R * .95, .3, 80 + i); }
    }
    /** The blade flows out to its full reach and back. */
    private void shadowCut() {
        double y0 = hy + hh * .72, sx = hx + fx * .35, sz = hz + fz * .35, go = out(0, 4) * (1 - into(6, 13)); if (go < .02) return;
        double ex = sx + (tx - sx) * go, ey = y0 + (ty - y0) * go, ez = sz + (tz - sz) * go; double[] p = bow(sx, y0, sz, ex, ey, ez, .22 * Math.sin(clock * .9), .3 * Math.sin(clock * .7), 0, 1);
        in(SHADOW); path(STRAND0, p, .15, .26, .02, 3, -clock * .15); in(VOID); path(LIGHT, p, .05, .08, .015, 2, -clock * .25);
        float s = out(0, 4); in(VOID); cut(CUT, ex, ey, ez, yaw, 80, 30, 1.2, .5 * (1 - into(4, 12)), 170, s, 1f); in(SHADOW); burst(DROP, 9, ex, ey, ez, 1.4, 1.5, .09, 3, 10, false);
    }

    // ---------------------------------------------------------------- the powers
    /** Red haki bursts from the fallen, threads run to every one of its kind, and a black scythe falls on each. */
    private void genocide() {
        in(BLOOD); seal(tx, ty, tz, 2.6 + tw, 0, 40);
        double g = env(0, 6, 26, 38);
        model(M_HAKI, T_HAKI_FEAR, "animation.haki.loop", clock / 20 % 2, tx, ty, tz, yaw, 0, 0, .8 * g); in(SHADOW); shell(TORN0, tx, ty - .1, tz, 1.2 * g, 1, 9, 1); in(BLOOD); shell(TORN1, tx, ty - .25, tz, 1.45 * g, 1, -13, 2);
        in(BLOOD); tube(RAYS, tx, ty, tz, 1.3 + tw * .3, 1.7 + tw * .3, 7 * out(0, 6) * (1 - into(18, 28)), 10, 5, clock * 9);
        double s = .72 * env(2, 8, 34, 44); board(SKULL, tx, ty + th + 1.5 + shiver(.02), tz, s, s, 0);
        eachPoint((i, x, y, z) -> {
            double w = 3 + Math.min(6, i * .4); float a = out(w - 2, w + 4), b = k(w + 8, w + 16);
            in(BLOOD); if (a - b > .02f) path(STRAND0 + i % 2, bow(tx, cy, tz, x, y, z, 1.6, rnd(i, 1) * 2 - 1, b, a), .08, .22, .1, 4, -clock * .12);
            float cut = into(w + 3, w + 7); double go = 1 - into(w + 11, w + 18);
            in(BLOOD); cut(CUT_DARK, x, y + .1, z, rnd(i, 2) * 360, 74, 20, 1.75, .85 * go, 215, cut, 1f);
            if (age > w + 7) { double u = 1 - into(w + 9, w + 18); in(BLOOD); tube(LIGHT_TORN, x, y - 1, z, .4 * u, .5 * u, 4.4 * out(w + 7, w + 11), 6, 3, clock * 12); wave(x, y - .95, z, .2, 1.7, w + 7, 11, .5); burst(BIT, 6, x, y, z, 1.8, .9, .13, w + 7, 15, true); in(SHADOW); smoke(4, x, y - .4, z, .8, 1.2, .38, w + 8, 18); }
        });
    }
    /** One clean white-gold crescent goes straight through and flies on; the cut behind it opens for a moment. */
    private void trueEdge() {
        float s = out(0, 3.5), fly = into(3, 15); double go = 1 - into(9, 16), l = 2.05 + tw * .7, x = tx + fx * (fly * 3.2 - .35), z = tz + fz * (fly * 3.2 - .35);
        in(GOLD); cut(CUT, x, cy, z, yaw, 64, 58, l, 1.15 * go, 190, s, 1f); cut(CUT, x + fx * .1, cy, z + fz * .1, yaw, -26, 0, l * .72, .3 * go, 120, s, 1f);
        double open = out(3, 6) * (1 - into(8, 15)), sx = -fz, sz = fx, q = l * .95;
        in(SILVER); path(STRAND0, bow(tx - sx * q * .44, cy - q * .9, tz - sz * q * .44, tx + sx * q * .44, cy + q * .9, tz + sz * q * .44, 0, 0, 0, out(1, 4)), .01, .17 * open, .01, 2, clock * .1);
        in(GOLD); burst(SHARD, 10, tx, cy, tz, 1.9, .6, .19, 3, 12, false); wave(tx, ty, tz, .2, 1.8, 3, 11, .4);
    }
    /** Blood bursts out of the fallen as a torn ball, streams home in blocks and strands, and a heart beats over you. */
    private void lifeReaver() {
        double r = (.75 + tw * .5) * pop(0, 5) * (1 - into(7, 15)); in(BLOOD); shell(SKIN0, tx, cy - r * .9, tz, r * .9, 1, 14, 1); shell(TORN0, tx, cy - r * 1.25, tz, r * 1.25, 1, -20, 2);
        cut(CUT, tx, cy, tz, yaw, 24, 34, 1.75 + tw * .4, .75 * (1 - into(6, 13)), 220, out(0, 5), 1f);
        double y1 = hy + hh * .6; for (int i = 0; i < 3; i++) { float a = k(3 + i * 2, 13 + i * 2), b = k(9 + i * 2, 21 + i * 2); if (a - b > .02f) path(STRAND0 + i % 2, bow(tx, cy, tz, hx, y1, hz, 1 + i * .4, (i - 1) * 1.3, b, a), .06, .3, .18, 3, -clock * .12); }
        drink(BLOOD, 3, 16, 14); in(BLOOD); wave(hx, hy, hz, .3, 2.4, 16, 14, .6);
        double b = .62 * env(14, 19, 26, 32) * (1 + .12 * Math.abs(Math.sin(clock * .55))); board(HEART, hx, hy + hh + .85, hz, b, b, 0); rise(BIT, 8, hx, hy, hz, .8, 2.2 * k(15, 18), .07, 12, 40);
    }
    /** The ground turns to a dark pool, two jaws come out of it and snap shut, and what is left is swallowed into you. */
    private void abyssalFeast() {
        double r = 1.15 + tw * .45, g = env(0, 6, 25, 34); in(VOID); seal(tx, ty, tz, r * 1.9, 0, 26);
        in(SHADOW); flat(POOL, tx, ty + .11 + lift, tz, r * 1.5 * g, clock * 2); double s = r * 1.35 * g; if (!artFlat(GLUTTONY_SWIRL, tx, ty + .125 + lift, tz, s, -clock * 14)) { in(VOID); flat(SWIRL, tx, ty + .125 + lift, tz, s, -clock * 14); }
        maw(HELL, tx, cy, tz, r, 1, 12, 17, 24);
        in(VOID); burst(CORE_DARK, 12, tx, cy, tz, 2.4, .8, .16, 12, 14, true); wave(tx, ty, tz, .4, 3.4, 12, 13, .7); drink(VOID, 15, 25, 12);
    }
    /** The mark: hands of shadow hold them, chains turn around them, and an hourglass runs over their head. The next hit is the last. */
    private void sentence() {
        double g = env(0, 6, 36, 44), size = Math.max(.7, Math.min(3, Math.max(tw / .6 * .75, th / 1.95))); in(VOID); seal(tx, ty, tz, .9 + tw * 1.4, 0, 36);
        if (!play(M_SHADOW, T_SHADOW, "animation.shadow_bind.start", "animation.shadow_bind.loop", "animation.shadow_bind.stop", 9, 35, 8, 1, tx, ty + .1, tz, yaw, 0, size)) {
            in(SHADOW); flat(POOL, tx, ty + .11 + lift, tz, (.8 + tw * .8) * g, 0);
            for (int i = 0; i < 5; i++) { double q = i * 72 + 20, d = .55 + tw * .8, w = .16 * size, h = th * (.55 + .1 * (i % 3)) * g; path(STRAND0 + i % 2, new double[] {tx + cos(q) * d, ty, tz + sin(q) * d, tx + cos(q + 12) * d * 1.25, ty + h * .5, tz + sin(q + 12) * d * 1.25, tx + cos(q + 30) * d * .9, ty + h, tz + sin(q + 30) * d * .9, tx + cos(q + 50) * tw * .35, ty + h * 1.02, tz + sin(q + 50) * tw * .35}, w * 1.3, w, w * .4, 2, clock * .05); }
        }
        in(BLOOD); double c = (tw * .62 + .42) * (1 + (1 - k(0, 8)) * 1.4) * (g > .01 ? 1 : 0), w = .2 * Math.min(1, g); for (int i = 0; i < 2; i++) hoop(CHAIN, tx, ty + th * (.34 + .3 * i) + shiver(.012), tz, c, -w, c, w, 12, Math.max(4, (int) (c * 7)), clock * (i == 0 ? 5 : -5), yaw + i * 90, 14);
        double h = .5 * g; in(BLOOD); board(HOURGLASS, tx, ty + th + .85, tz, h, h, (int) (clock / 11) % 2 * 180);
    }
    /** The hourglass runs out: a black and red great sword falls from the sky and the ground under it breaks. */
    private void execution() {
        float fall = into(0, 6); double s = 1 - into(17, 26), y = ty + 1.55 + 7 * (1 - fall), k = 1.75 * s; in(BLOOD); seal(tx, ty, tz, 2.4, 0, 17);
        if (s > .02) { in(BLOOD); cross(SWORD, tx, y + k * .4, tz, k * .56, k * 1.5, yaw + 45); }
        in(BLOOD); if (fall < 1) tube(LIGHT_TORN, tx, y + 1.2, tz, .45, .1, 5, 6, 3, clock * 20);
        if (age > 6) {
            double r = 2.1 * out(6, 12) * (1 - into(11, 20)); in(HELL); shell(TORN0, tx, ty - .3, tz, r * .8, 1, 16, 3); in(BLOOD); shell(TORN1, tx, ty - .4, tz, r, 1, -20, 4);
            in(SHADOW); flat(CRACK, tx, ty + .11 + lift, tz, 2.4 * out(6, 9) * s, 40); in(BLOOD); tube(RAYS, tx, ty, tz, 1.3 * s, 1.6 * s, 7 * out(6, 9) * (1 - into(13, 23)), 10, 5, clock * 14); wave(tx, ty, tz, .4, 4, 6, 14, .9);
            burst(CORE, 14, tx, cy, tz, 2.9, 1.4, .15, 6, 16, true); in(SHADOW); smoke(9, tx, ty + .4, tz, 1.7, 1.6, .55, 7, 19);
        }
        if (!calm && age > 4 && age < 12) { in(HELL); bolt(tx + .6, ty + 11, tz - .4, tx, ty + 2, tz, .42, 3); }
    }
    /** Towers of ice break out of the ground around the target and lean in over it, with a cold wind turning between them. */
    private void glacialPrison() {
        double d = tw * .5 + .62; in(ICE); seal(tx, ty, tz, d * 2.2, 0, 36); boolean real = can(M_SPIKE, T_ICICLE);
        for (int i = 0; i < 7; i++) {
            double q = i * 360.0 / 7 + rnd(i, 1) * 14, st = rnd(i, 3) * 3, up = pop(st, st + 5) * (1 - into(35 + st, 43 + st * .8)), h = th * (.95 + .5 * rnd(i, 2)) * up * swell(), c = cos(q), s = sin(q);
            if (up < .03) continue;
            if (real && i % 2 == 0) model(M_SPIKE, T_ICICLE, null, 0, tx + c * d, ty - .1 - (1 - up) * .5, tz + s * d, q + 180, 0, 0, h / 2.9);
            in(ICE); if (!real || i % 2 == 1) spire(CRYSTAL, tx + c * d, ty - .1, tz + s * d, -c * .20, 1, -s * .20, h * 1.12, .2 + tw * .1, q + 20, true);
            in(ICE); spire(CRYSTAL, tx + cos(q + 26) * d * 1.55, ty - .05, tz + sin(q + 26) * d * 1.55, cos(q + 26) * .5, 1, sin(q + 26) * .5, h * .34, .13 + tw * .04, q, false);
        }
        double g = env(2, 9, 34, 43), r = Math.max(tw, th) * .62 + .55; in(ICE); shell(WISP0, tx, cy - r, tz, r * g, 1, 15, 1); shell(WISP1, tx, cy - r * 1.12, tz, r * 1.12 * g, 1, -11, 2);
        rise(FLAKE, 14, tx, ty, tz, d * 1.7, th + 1.3, .13 * g, 26, 160);
        hit(() -> { burst(SHARD, 10, tx, ty + .4, tz, 2.8, 1, .2, 1, 15, false); wave(tx, ty, tz, .3, 3, 0, 12, .55); }); if (!m.have[round]) { in(ICE); flat(SNOW, tx, ty + .1 + lift, tz, d * 1.5 * g, 15); }
    }
    /** A standing tornado of dark blocks and torn white rings, lightning in it, everything turning its own way. */
    private void stormVortex() {
        double g = env(0, 9, 34, 45) * swell(), H = (th + 3.3) * g; in(WIND); seal(tx, ty, tz, 2.7, 0, 36); if (g < .03) return;
        boolean real = model(M_TORNADO, T_TORNADO, "animation.death_tornado.loop", clock / 20 * 1.6 % 2, tx, ty - .1, tz, yaw + clock * 5, 0, 0, .185 * g * (th + 3.3) / 5.2);
        for (int i = 0; i < 7; i++) {
            double t = i / 6.0, r = (.34 + tw * .2 + t * t * 1.9) * g, a = clock * .16 + i * .75, ox = tx + Math.sin(a) * .2 * (1 + t), oz = tz + Math.cos(a) * .2 * (1 + t), y = ty + t * H * .88, h = H / 6.2;
            if (!real) { in(HELL); tube(SKIN0 + i % 2, ox, y, oz, r * .74, r * .92, h, 8, 4, clock * (26 - i * 2) + i * 47); }
            in(i % 3 == 1 ? WIND : SILVER); hoop(i % 2 == 0 ? TORN0 : TORN1, ox, y, oz, r * 1.02, 0, r * 1.2, h * .62, 12, 4, -clock * (30 - i * 2) + i * 90, i * 77, 9, .1, .62);
        }
        in(WIND); for (int i = 0; i < 3; i++) belt(frame(BAND0, 3, 2), tx, ty + H * (.18 + .3 * i), tz, (.9 + i * .75) * g, .3, clock * (24 - i * 4), i * 120 + clock * 3, 13);
        in(STORM); if (!calm || (int) (clock / 12) % 2 == 0) { bolt(tx + 1.3 * g, ty + H, tz - .7, tx - .2, ty + .4, tz + .3, .2, (int) (clock / 9)); if ((int) (clock / 6) % 2 == 0) sparksAround(tx, ty + H * .5, tz, 1.1 * g, 5); }
        in(SILVER); rise(BIT, 14, tx, ty, tz, 1.7 * g, H, .07, 16, 700); hit(() -> { in(EARTH); smoke(8, tx, ty, tz, 2.2, .6, .4, 0, 24); in(SILVER); wave(tx, ty, tz, .5, 4, 0, 14, .6); });
    }
    /** Fire comes up through a burning circle: a pillar in three layers with rings of flame lashing around it. */
    private void infernoEruption() {
        double r = Math.min(R, 3.4); in(FIRE); seal(tx, ty, tz, r * 1.02, 0, 25);
        boolean real = play(M_FLARE, T_FLARE, "animation.flare_circle.start", "animation.flare_circle.loop", "animation.flare_circle.stop", 8, 22, 9.5, 1.3, tx, ty + .1, tz, yaw, 0, .07 * r);
        for (int l = 0; l < 3; l++) { double g = env(1 + l * 1.4, 7 + l * 1.4, 23 - l, 31 - l) * swell(), q = r * (.86 - l * .26); in(FIRE); if (g > .03) fireRing(tx, ty, tz, q * Math.min(1, g), l == 2 ? .8 : 1.06, (1.05 + l * (real ? .5 : 1.25)) * g, clock * (l % 2 == 0 ? 7 : -9)); }
        double g = env(3, 9, 21, 30); in(FIRE); if (!real) { tube(SKIN0, tx, ty, tz, .55 * g, .75 * g, 4.6 * g, 8, 3, clock * 13); for (int i = 0; i < 3; i++) belt(TORN0 + i % 2, tx, ty + (.8 + i * 1.35) * g + shiver(.03), tz, (1.75 - i * .3) * g, .75 * g, clock * (i % 2 == 0 ? 21 : -17), i * 130, 14); }
        hit(() -> { in(FIRE); burst(CORE, 14, tx, ty + .5, tz, 3.6, -.8, .17, 3, 24, true); wave(tx, ty, tz, .5, r * 1.45, 1, 15, 1); in(SHADOW); smoke(9, tx, ty + 2.6, tz, 1.7, 2.2, .6, 9, 21); });
    }
    /** A white block of thunder tumbles in the target, and golden lightning jumps from it to everyone at once. */
    private void thunderChain() {
        double g = env(0, 4, 13, 22); in(THUNDER); seal(tx, ty, tz, 1.9 + tw * .5, 0, 14);
        if (!model(M_SPHERE, T_THUNDER, "animation.magic_sphere.circling", clock / 20 % 1, tx, cy - .62 * g * 1.5, tz, yaw, 0, 0, 1.5 * g)) { in(THUNDER); cube(CORE, tx, cy, tz, .34 * g, clock * 15, clock * 11, clock * 7); sparksAround(tx, cy, tz, .95 * g, 1); }
        in(THUNDER); if (g > .1) sparksAround(tx, cy, tz, (1.05 + tw * .3) * g, 2); belt(frame(BAND0, 3, 2), tx, cy, tz, (1.15 + tw * .4) * g, .34 * g, clock * 26, yaw, 20); wave(tx, ty, tz, .3, 3, 0, 12, .6);
        eachPoint((i, x, y, z) -> {
            double s = env(i % 4, 3 + i % 4, 12, 21); in(THUNDER); if (s > .1) { bolt(tx, cy, tz, x, y, z, .24 * Math.min(1, s), i + 1); cube(CORE, x, y, z, .19 * s, clock * 17 + i * 30, clock * 12, i * 20); sparksAround(x, y, z, .62 * s, 7 + i); }
            wave(x, y - .95, z, .2, 1.5, 2 + i % 4, 12, .45); burst(BIT, 5, x, y, z, 1.4, .7, .1, 2, 14, true);
        });
        if (pts.length == 0) burst(CORE, 10, tx, cy, tz, 2, .8, .13, 1, 16, true);
    }
    /** A black sun with torn violet skins turning around it. It drags everything in, folds up, and blows out. */
    private void voidRift() {
        float shut = into(17, 23); double g = pop(0, 7) * (1 - shut), r = (.72 + tw * .22) * g, y = ty + Math.max(1.35, th * .72); in(VOID); seal(tx, ty, tz, 3.1, 0, 20);
        if (g > .03) {
            in(SHADOW); shell(SKIN1, tx, y - r, tz, r, 1, 6, 0); in(HELL); shell(TORN0, tx, y - r * 1.14, tz, r * 1.14, 1, 12, 1); in(VOID); shell(TORN1, tx, y - r * 1.3 + shiver(.02), tz, r * 1.3, 1, -17, 2);
            in(VOID); hoop(SQUARES, tx, y, tz, r * 1.45, 0, r * 2.7, 0, 12, 6, clock * 13, yaw + 90, 20); in(HELL); hoop(frame(BAND0, 3, 2), tx, y, tz, r * 1.7, 0, r * 2.35, 0, 12, 5, clock * 19, yaw + 90, 20.4);
        }
        in(VOID); gather(CORE_DARK, 20, tx, y, tz, 4.4, .16, 1, 21, true); gather(BIT, 14, tx, y, tz, 3.8, .1, 1, 21, false);
        eachPoint((i, x, py, z) -> { float a = k(2, 11), b = k(10, 19); in(VOID); if (a - b > .02f) path(STRAND0 + i % 2, bow(x, py, z, tx, y, tz, .8, rnd(i, 1) * 2 - 1, b, a), .05, .2, .1, 3, -clock * .18); });
        if (age > 22) { double e = out(22, 28), s = 1 - into(25, 34), q = 2.4 * e; in(HELL); shell(TORN0, tx, y - q * .8 * s, tz, q * .8 * s, 1, 14, 5); in(VOID); shell(SQUARES, tx, y - q * s, tz, q * s, 1, -10, 6); wave(tx, ty, tz, .4, Math.min(R, 7), 22, 14, 1.2); burst(CORE, 18, tx, y, tz, 4.2, .8, .16, 22, 13, true); }
    }
    /** The earth jumps: towers of rock tear up in rings that run outward, and blocks of ground fly. */
    private void seismicPulse() {
        in(EARTH); seal(tx, ty, tz, 3, 0, 22); boolean real = can(M_SPIKE, T_DRIPSTONE); in(FIRE); flat(CRACK, tx, ty + .1 + lift, tz, 3.4 * out(0, 5) * (1 - into(20, 30)), 0);
        for (int l = 0; l < 3; l++) {
            int n = 6 + l * 3; double d = 1.15 + l * 1.4 + tw * .3, born = 1 + l * 3; double up = pop(born, born + 4) * (1 - into(born + 12, born + 20)); if (up < .03) continue;
            for (int i = 0; i < n; i++) {
                double q = i * 360.0 / n + l * 17 + rnd(i, l) * 12, c = cos(q), s = sin(q), h = (1.75 - l * .3) * (.7 + .6 * rnd(i, 4 + l)) * up;
                if (real && (i + l) % 2 == 0) model(M_SPIKE, T_DRIPSTONE, null, 0, tx + c * d, ty - .15, tz + s * d, q, 0, 0, h / 2.4);
                else { in(EARTH); spire(STONE, tx + c * d, ty - .15, tz + s * d, c * .55, 1, s * .55, h * 1.15, .3 + .08 * rnd(i, 7), q + 45, true); }
            }
        }
        in(EARTH); wave(tx, ty, tz, .4, Math.min(R, 8), 1, 16, 1.4); wave(tx, ty, tz, .3, Math.min(R, 6), 5, 16, .9); burst(STONE, 16, tx, ty + .4, tz, 3.8, 2, .2, 1, 21, true); smoke(14, tx, ty + .1, tz, 3.8, .9, .6, 1, 28);
    }
    /** Water swings up from a circle into a turning ball around the target, with waves running around its foot. */
    private void tidalCage() {
        double r = (Math.max(tw, th) * .62 + .55) * swell(), g = 1 - into(37, 46), open = k(0, 9) * (1 - k(36, 45)), y = cy - r; in(WATER); seal(tx, ty, tz, r * 1.55, 0, 36);
        float keep = solid; solid = .62f; boolean real = play(M_JAIL, T_WATER_JAIL, "animation.jail_sphere.start_fast", "animation.jail_sphere.loop_fast", "animation.jail_sphere.end", 10, 35, 10, 1, tx, y, tz, yaw, 0, r / 2.05); solid = keep;
        in(WATER, .7); if (!real) shell(SKIN0, tx, y, tz, r * .97, open, 6, 1); in(WATER); shell(TORN1, tx, y - r * .06, tz, r * 1.06, open, -9, 2);
        for (int i = 0; i < 3; i++) { double q = r * (1.18 + i * .2) * Math.min(1, open * 1.4), h = (.62 - i * .12) * g; in(WATER); if (open > .05) tube(frame(CREST0, 2, 3), tx, ty - .05, tz, q * 1.04, q, h, 12, 5 + i, clock * (i % 2 == 0 ? 8 : -6)); }
        belt(frame(BAND0, 3, 2), tx, cy, tz, r * 1.2 * open, .5 * open, clock * 17, yaw + 40, 24); belt(frame(BAND0, 3, 2), tx, cy, tz, r * 1.24 * open, .4 * open, -clock * 14, yaw - 60, 28);
        rise(BUBBLE, 12, tx, ty, tz, r * .8, r * 2.1, .13 * g, 18, 60); hit(() -> { burst(CORE, 12, tx, cy, tz, 2.8, 2, .12, 1, 19, true); wave(tx, ty, tz, .4, 3.4, 0, 13, .7); });
    }
    /** The same cut three times, each in another color and a beat behind the last, with rings of sound running out. */
    private void echoStrike() {
        int[] c = {PINK, VOID, STORM};
        for (int i = 0; i < 3; i++) {
            double st = i * 3, go = 1 - into(st + 6, st + 13), l = 1.7 + tw * .5 + i * .18; float fly = into(st + 1, st + 13); double x = tx + fx * (fly * 3 - .8), z = tz + fz * (fly * 3 - .8);
            in(c[i]); cut(CUT, x, cy, z, yaw, 30 - i * 30, 36, l, 1.0 * go, 200, out(st, st + 3), 1f); cut(CUT, x, cy, z, yaw, 120 - i * 30, 0, l * .6, .24 * go, 120, out(st, st + 3), 1f);
            float t = clamp((float) ((age - st - 1) / 9)); if (t > 0 && t < 1) hoop(frame(BAND0, 3, 2), tx, cy, tz, .4 + t * (1.7 + i * .4), 0, .4 + t * (1.7 + i * .4) + .3 * (1 - t), 0, 12, 5, clock * 9, yaw, 90);
            burst(BIT, 4, tx, cy, tz, 1.6, .6, .1, st + 2, 11, true);
        }
    }
    /** Seven barrier plates snap up where the blow comes from, ring, and fold away. */
    private void adaptiveAegis() {
        double g = env(0, 3, 9, 16), d = hh * .32 + .55, x = hx + fx * d, z = hz + fz * d, y = hy + hh * .56, r = .46 * hh / 1.8; int color = can(M_SHIELD, T_SHIELD) ? VOID : STORM; in(color);
        if (!model(M_SHIELD, T_SHIELD, "animation.magic_shield.hit", Math.min(.499, age / 20 * .8), x, y, z, yaw, 0, 0, .62 * hh / 1.8 * g)) plates(x, y, z, yaw, r * g, .04 * Math.sin(age * 1.4) * (1 - k(2, 8)), 0);
        in(color); float t = clamp((float) (age / 10)); if (t > 0 && t < 1) hoop(frame(BAND0, 3, 2), x + fx * .08, y, z + fz * .08, 1.5 * t, 0, 1.5 * t + .3 * (1 - t), 0, 12, 5, clock * 8, yaw, 90);
        burst(SHARD, 8, x, y, z, 1.3, .5, .15, 1, 13, false);
    }
    /** Soul fire rings you, a shell of pale light opens from the top like an egg, and the chains that held you fly apart. */
    private void deathWard() {
        double g = env(0, 6, 26, 35), r = hh * .62; in(SOUL); seal(hx, hy, hz, 1.9, 0, 27); if (g > .03) { fireRing(hx, hy, hz, 1.25 * Math.min(1, g), 1.1, .75 * g, clock * 6); in(SOUL); fireRing(hx, hy, hz, .95 * Math.min(1, g), .95, 1.15 * g, -clock * 8); }
        double open = k(0, 5) * (1 - k(9, 22)); in(SOUL); shell(TORN0, hx, hy + hh * .52 - r, hz, r, open, 10, 1); shell(WISP0, hx, hy + hh * .52 - r * 1.15, hz, r * 1.15, open, -15, 2);
        double br = .8 + out(6, 18) * 2.2, w = .17 * (1 - into(13, 22)); in(SILVER); if (w > .01) for (int i = 0; i < 4; i++) { double q = i * 90 + 30 + age * 3, a = 24; line(CHAIN, hx + cos(q - a) * br, hy + 1.1 - k(5, 20) * .6, hz + sin(q - a) * br, hx + cos(q + a) * br, hy + 1 + k(5, 20) * .4, hz + sin(q + a) * br, w, w, 2, 0); }
        in(SOUL); double s = .6 * env(5, 11, 26, 34); board(ANKH, hx, hy + hh + .85 + out(5, 16) * .25, hz, s, s, 0); tube(RAYS, hx, hy, hz, .95, 1.15, 5 * out(4, 9) * (1 - into(18, 29)), 8, 4, clock * 10); wave(hx, hy, hz, .4, 3.6, 5, 15, .8); rise(BIT, 12, hx, hy, hz, 1.4, 3 * Math.min(1, g), .08, 16, 60);
    }
    /** Space around the target breaks into squares that fold into one point, and then everything is thrown out again. */
    private void lawOfCollapse() {
        float fold = into(0, 8); double r = 2.1 * (1 - fold) + .12; in(PINK); seal(tx, ty, tz, 2.6, 0, 16);
        if (age < 9) { in(PINK); shell(SQUARES, tx, cy - r, tz, r, 1, 9, 1); in(VOID); shell(SQUARES, tx, cy - r * .8, tz, r * .8, 1, -14, 2); in(PINK); cube(CORE, tx, cy, tz, .16 + .22 * fold, clock * 20, clock * 13, 0); gather(BIT, 16, tx, cy, tz, 3.2, .12, 0, 9, true); }
        else {
            double e = out(8, 14), s = 1 - into(12, 22), q = 2.2 * e * s; in(PINK); shell(SQUARES, tx, cy - q, tz, q, 1, 8, 3); in(VOID); shell(TORN0, tx, cy - q * .75, tz, q * .75, 1, -12, 4); in(PINK); front(CRACK, tx, cy, tz, 1.5 * e * (1 - into(14, 24)), 1.5 * e * (1 - into(14, 24)), 20, tw * .5 + .4);
            burst(CORE, 18, tx, cy, tz, 3.4, 1, .16, 8, 16, true); burst(BIT, 14, tx, cy, tz, 4, .8, .12, 8, 17, false); wave(tx, ty, tz, .4, R * .95, 8, 15, 1.1); wave(tx, ty, tz, .3, R * .6, 10, 14, .7);
        }
    }
    /** Black lightning out of a clear sky, then it leaps from enemy to enemy. */
    private void stormcaller() {
        in(HELL); seal(tx, ty, tz, 2.3, 0, 16); boolean real = !calm && (age > 8.4f && can(M_BLACK_LIGHTNING, T_BLACK_LIGHTNING) || model(M_BLACK_LIGHTNING, T_BLACK_LIGHTNING, "animation.black_lightning.start", .08 + age / 20, tx, ty + .1, tz, yaw + 60, 0, 0, .5)); // its first strike; the big white one after it would blind you on every hit
        double g = 1 - into(7, 14); in(HELL); if (g > .05) { if (!real) { bolt(tx + .8, ty + 13, tz - .6, tx, ty + .2, tz, .75 * g, 1); in(STORM); } bolt(tx - .7, ty + 12, tz + .6, tx, cy, tz, .34 * g, 2); }
        in(HELL); flat(CRACK, tx, ty + .1 + lift, tz, 2.3 * out(0, 4) * (1 - into(16, 25)), 60); wave(tx, ty, tz, .4, 4, 0, 13, .9); double r = 1.15 * env(0, 3, 6, 14); shell(TORN0, tx, cy - r, tz, r, 1, 20, 1); if (r > .1) sparksAround(tx, cy, tz, r * 1.2, 3); burst(CORE, 12, tx, cy, tz, 2.6, 1.2, .13, 1, 16, true);
        double px = tx, py = cy, pz = tz;
        for (int i = 0; i + 2 < pts.length; i += 3) {
            double st = 2 + i * .7, x = pts[i], y = pts[i + 1], z = pts[i + 2], w = 1 - into(st + 7, st + 13);
            if (age > st && w > .05) { in(HELL); bolt(px, py, pz, x, y, z, .32 * w, 5 + i); sparksAround(x, y, z, .75 * w, 9 + i); cube(CORE, x, y, z, .2 * w, clock * 18, clock * 11, 0); }
            in(HELL); wave(x, y - .95, z, .2, 1.6, st, 11, .5); burst(BIT, 5, x, y, z, 1.4, .8, .1, st, 13, true); px = x; py = y; pz = z;
        }
    }
    /** Frost bites where the weapon touched: a snow crystal, and small towers of ice at their feet. */
    private void wintersTouch() {
        double g = env(0, 5, 13, 21) * swell(), s = (.85 + tw * .4) * g; in(ICE); seal(tx, ty, tz, 1.4 + tw * .4, 0, 13); front(SNOW, tx, cy, tz, s, s, 15 * k(0, 8), tw * .6 + .25);
        for (int i = 0; i < 6; i++) { double q = i * 60 + 12, d = tw * .45 + .28, st = i * .4; in(ICE); spire(CRYSTAL, tx + cos(q) * d, ty - .05, tz + sin(q) * d, cos(q) * .4, 1, sin(q) * .4, (.6 + .4 * rnd(i, 1)) * pop(st, st + 4) * (1 - into(14, 21)), .12, q, i % 2 == 0); }
        hit(() -> { burst(FLAKE, 9, tx, cy, tz, 1.7, .7, .15, 1, 18, false); burst(SHARD, 5, tx, cy, tz, 1.4, 1, .15, 0, 13, false); wave(tx, ty, tz, .2, 1.8, 0, 11, .4); });
    }
    /** What died frozen stands as one block of ice for a heartbeat, then breaks, and towers of ice shoot outward. */
    private void wintersShatter() {
        in(ICE); seal(tx, ty, tz, 3.4, 4, 24);
        if (age < 7) { double g = pop(0, 4); for (int i = 0; i < 5; i++) spire(CRYSTAL, tx + cos(i * 72) * tw * .2, ty - .1, tz + sin(i * 72) * tw * .2, cos(i * 72) * .22, 1, sin(i * 72) * .22, th * 1.25 * g, tw * .42, i * 30, true); }
        else {
            for (int l = 0; l < 2; l++) for (int i = 0; i < 6 + l * 4; i++) { double n = 6 + l * 4, q = i * 360 / n + l * 20, d = .9 + tw * .3 + l * 1.5, st = 6 + l * 2, h = (1.9 - l * .5) * (.75 + .5 * rnd(i, l)) * pop(st, st + 4) * (1 - into(st + 13, st + 22)); in(ICE); spire(CRYSTAL, tx + cos(q) * d, ty - .1, tz + sin(q) * d, cos(q) * .75, 1, sin(q) * .75, h, .24, q, true); }
            double e = 1.9 * out(6, 12) * (1 - into(11, 20)); shell(TORN0, tx, cy - e * .9, tz, e, 1, 10, 1); shell(WISP0, tx, cy - e * 1.1, tz, e * 1.25, 1, -14, 2);
            burst(CRYSTAL, 18, tx, cy, tz, 4, 1.7, .22, 6, 22, true); burst(FLAKE, 14, tx, cy, tz, 4.2, .9, .17, 6, 26, false); smoke(9, tx, ty + .2, tz, 3, .8, .6, 6, 24);
        }
        wave(tx, ty, tz, .4, 5.2, 6, 16, 1.1); if (!m.have[round]) { in(ICE); flat(SNOW, tx, ty + .1 + lift, tz, 3 * out(6, 14) * (1 - into(24, 33)), 0); }
    }
    /** The body goes up as a ball of fire with a black crust, ash rolls out, and flames catch on everyone near. */
    private void ashenWake() {
        in(FIRE); seal(tx, ty, tz, 2.8, 0, 22); double g = pop(0, 7) * (1 - into(13, 24)), r = 1.55 * g;
        if (!model(M_HELL_FLARE, T_HELLFIRE, "animation.hell_flare.start", .75 + Math.min(1, age / 25) * 3.2, tx, ty - .2, tz, yaw, 0, 0, .19)) { in(FIRE); shell(SKIN0, tx, cy - r, tz, r, 1, 12, 1); in(SHADOW); shell(TORN0, tx, cy - r * 1.14, tz, r * 1.14, 1, -9, 2); in(FIRE); shell(TORN1, tx, cy - r * 1.28 + shiver(.03), tz, r * 1.28, 1, 16, 3); }
        in(FIRE); double f = env(2, 8, 20, 30); if (f > .03) fireRing(tx, ty, tz, 1.9 * Math.min(1, f), 1.12, 1.1 * f, clock * 6); wave(tx, ty, tz, .4, 5.4, 0, 18, 1.1); in(SHADOW); wave(tx, ty, tz, .3, 4.6, 3, 19, .9);
        in(FIRE); burst(CORE, 14, tx, cy, tz, 3.4, 1, .15, 2, 20, true); in(SHADOW); smoke(14, tx, ty + .3, tz, 3.4, 1.9, .6, 4, 27); burst(BIT, 14, tx, cy, tz, 3.8, -1.2, .1, 5, 27, false);
        eachPoint((i, x, y, z) -> { double w = env(5 + i % 3, 10 + i % 3, 20, 30); in(FIRE); if (w > .03) { for (int j = 0; j < 3; j++) cross(FLAME0 + (int) (clock / 2 + j) % 4, x + cos(j * 120 + 20) * .32, y - .95 + .78 * w, z + sin(j * 120 + 20) * .32, .42 * w, .8 * w, j * 40); fireRing(x, y - .95, z, .55, 1.1, .5 * w, clock * 8); } });
    }
    /** A black block hangs in the air, rings on the ground run toward it, and stones are pulled up and in. */
    private void gravityWell() {
        double g = env(0, 7, 26, 35), r = Math.min(R, 6.5), y = ty + Math.max(1.5, th * .8); in(HELL); seal(tx, ty, tz, 2.7, 0, 27);
        if (g > .03) {
            if (!model(M_SPHERE, T_GRAVITY, "animation.magic_sphere.loop", clock / 20 % 1, tx, y - .62 * 1.7 * g, tz, yaw, 0, 0, 1.7 * g)) { in(SHADOW); cube(CORE_DARK, tx, y, tz, .46 * g, clock * 6, clock * 4, clock * 3); in(VOID); shell(TORN0, tx, y - .95 * g, tz, .95 * g, 1, 12, 1); }
            in(VOID); shell(WISP0, tx, y - 1.3 * g, tz, 1.3 * g, 1, -16, 2); belt(frame(BAND0, 3, 2), tx, y, tz, 1.45 * g, .42 * g, clock * 18, yaw + clock * 2, 24); in(HELL); belt(frame(BAND0, 3, 2), tx, y, tz, 1.7 * g, .3 * g, -clock * 15, yaw + 90, 32);
        }
        for (int i = 0; i < 5; i++) { double t = (clock * .04 + i / 5.0) % 1, q = r * Math.pow(1 - t, 1.4) + .3, w = .42 * Math.min(1, t * 5) * Math.min(1, (1 - t) * 4) * Math.min(1, g); in(i % 2 == 0 ? HELL : VOID); if (w > .03) ring(BAND0 + i % 3, tx, ty + .09 + lift + i * .006, tz, Math.max(.05, q - w), q + w * .5, 14, Math.max(4, (int) (q * 2)), clock * (3 + 5 * t)); }
        for (int i = 0; i < many(12); i++) { double t = (clock * .028 + rnd(i, 1)) % 1, e = t * t, q = i * 137 + t * 260, d = r * .72 * (1 - e) + .3, s = .17 * (.6 + .7 * rnd(i, 2)) * Math.min(1, t * 5) * Math.min(1, (1 - t) * 5) * Math.min(1, g); in(EARTH); if (s > .02) cube(STONE, tx + cos(q) * d, ty + .2 + e * (y - ty - .2), tz + sin(q) * d, s, clock * 9 + i * 40, clock * 7, i * 25); }
        eachPoint((i, x, py, z) -> { in(VOID); double w = .17 * env(1, 5, 14, 24); if (w > .01) line(STRAND0 + i % 2, x, py, z, tx, y, tz, w, w * .4, 3, -clock * .2); });
    }
    /** A heartbeat you can see: rings of blood run out twice, and three blades of tempo circle you. */
    private void bloodTempo() {
        double g = env(0, 5, 23, 31); in(BLOOD); seal(hx, hy, hz, 1.6, 0, 23); for (int i = 0; i < 4; i++) wave(hx, hy, hz, .3, i % 2 == 0 ? 3.2 : 2.4, i / 2 * 12 + i % 2 * 3, 11, i % 2 == 0 ? .75 : .5);
        in(BLOOD); if (g > .03) for (int i = 0; i < 3; i++) cut(CUT, hx, hy + hh * (.35 + .2 * i), hz, i * 120 + clock * 19, 14 * (i - 1), 0, 1.35, .42 * g, 125, 1f, 1f);
        if (g > .03) fireRing(hx, hy, hz, .85, 1.1, .5 * g, clock * 9); double b = .5 * g * (1 + .3 * Math.max(env(0, 2, 2, 8), env(12, 14, 14, 21))); in(BLOOD); board(HEART, hx, hy + hh + .8, hz, b, b, 0); rise(BIT, 10, hx, hy, hz, .9, 2.3 * Math.min(1, g), .08, 11, 40);
    }
    /** The sun comes up behind you: pillar of light, burning ring, turning sun, wings of gold, and you stand again. */
    private void secondDawn() {
        double g = env(4, 13, 38, 49), y = hy + hh * .85, bx = m.ry * m.uz - m.rz * m.uy, bz = m.rx * m.uy - m.ry * m.ux, l = Math.max(1e-4, Math.sqrt(bx * bx + bz * bz)); if (bx * (camX - hx) + bz * (camZ - hz) > 0) { bx = -bx; bz = -bz; } // away from the viewer
        double sx = hx + bx / l * .9, sz = hz + bz / l * .9; in(GOLD); seal(hx, hy, hz, 3.3, 0, 40);
        double p = 10 * out(0, 6) * (1 - into(16, 28)), w = 1 - into(14, 28); tube(LIGHT_TORN, hx, hy, hz, 1.1 * w, 1.25 * w, p, 10, 5, clock * 9); tube(RAYS, hx, hy, hz, 2.1, 2.5, 7 * out(3, 10) * (1 - into(34, 46)), 12, 7, clock * 4); tube(RAYS, hx, hy, hz, 1.5, 1.7, 8 * out(3, 10) * (1 - into(34, 46)), 10, 5, -clock * 6);
        in(GOLD); if (g > .03) { board(SUN, sx, y + (g - 1) * 1.2, sz, 2.5 * g, 2.5 * g, clock * 1.6); fireRing(hx, hy, hz, 2.3 * Math.min(1, g), 1.08, .95 * g, clock * 4); in(FIRE); fireRing(hx, hy, hz, 2.65 * Math.min(1, g), 1.12, .55 * g, -clock * 5); }
        in(GOLD); double beat = Math.sin(clock * .3) * 6; for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 6; i++) { double q = 8 + i * 17 + beat * (1 - i * .1), len = (2.1 - i * .17) * g, rx = m.rx * side, rz = m.rz * side, c = cos(q), s = sin(q), h = .27 * g, o = .02 * i; if (len < .05) continue; // wings, open to the viewer
            sheet(FEATHER, sx + rx * c * len * .75 - bx / l * o, y + .1 + s * len * .75, sz + rz * c * len * .75 - bz / l * o, -rx * s * h, c * h, -rz * s * h, rx * c * len * .62, s * len * .62, rz * c * len * .62); }
        in(GOLD); wave(hx, hy, hz, .5, 7, 5, 20, 1.5); wave(hx, hy, hz, .4, 4.6, 9, 18, .9); rise(BIT, 18, hx, hy, hz, 2.8, 4 * Math.min(1, g), .09, 24, 20); burst(CORE, 16, hx, hy + 1, hz, 3.8, -.6, .14, 5, 26, true);
    }
    /** Wheels and chains of light close around the guilty, and a golden sword the size of a tree comes down. */
    private void finalJudgment() {
        float fall = into(4, 10); double s = 1 - into(20, 31), y = ty + 3 + 11 * (1 - fall); in(GOLD); seal(tx, ty, tz, 2.7, 0, 22);
        double t = age < 10 ? 1.2 + age * .83 : age < 20 ? 10.2 + (age - 10) * .28 : 13 + (age - 20) / 12 * 2.4; model(M_DISINTEGRATION, T_DISINTEGRATION, "animation.disintegration.start", t, tx, ty + .1, tz, yaw, 0, 0, .8 * Math.max(.8, th / 1.95));
        in(GOLD); if (s > .03) cross(SWORD, tx, y, tz, 1.25 * s, 3.3 * s, yaw + 45); double p = out(9, 12) * (1 - into(17, 28)); tube(RAYS, tx, ty, tz, 1.5 + tw * .3, 1.7 + tw * .3, 9 * p, 10, 5, clock * 8); tube(RAYS, tx, ty, tz, 1.0 + tw * .3, 1.1 + tw * .3, 9 * p, 8, 4, -clock * 10);
        for (int i = 0; i < 2; i++) { double g = env(1 + i, 6 + i, 18, 27); in(GOLD); hoop(RUNES, tx, ty + 1.1 + i * 2.1, tz, (1.9 - i * .4) * g, -.2, (1.9 - i * .4) * g, .2, 12, 3, clock * (i % 2 == 0 ? 6 : -6), 0, 0); }
        if (age > 9) { double e = 2.5 * out(9, 14) * (1 - into(14, 24)); in(GOLD); shell(TORN0, tx, ty - .2, tz, e, .42, 12, 1); flat(CRACK, tx, ty + .11 + lift, tz, 2.8 * out(9, 12) * s, 30); wave(tx, ty, tz, .5, 5.2, 9, 15, 1.1); wave(tx, ty, tz, .4, 3.4, 11, 14, .7); burst(CORE, 18, tx, ty + 1, tz, 3.6, .8, .15, 9, 18, true); }
    }
    /** A short red cut, and the blood comes to you. */
    private void crimsonPact() {
        in(BLOOD); seal(tx, ty, tz, 1.4 + tw * .3, 0, 8); cut(CUT, tx, cy, tz, yaw, -28, 34, 1.35 + tw * .4, .55 * (1 - into(6, 12)), 190, out(0, 3), 1f); double y1 = hy + hh * .6; float a = k(0, 7), b = k(6, 13);
        if (a - b > .02f) for (int i = -1; i <= 1; i += 2) path(STRAND0 + (i + 1) / 2, bow(tx, cy, tz, hx, y1, hz, .5, i * .7, b, a), .06, .24, .15, 3, -clock * .18);
        stream(CORE, 9, tx, cy, tz, hx, y1, hz, .6, .11, 0, 14, true); burst(BIT, 6, tx, cy, tz, 1.3, .9, .1, 0, 13, true); double g = env(7, 10, 11, 16); belt(frame(BAND0, 3, 2), hx, y1, hz, .8 * Math.min(1, g), .4 * g, clock * 24, yaw, 14);
    }
    /** Sick green skin bubbles up around the wound. */
    private void plagueTouch() {
        double r = (.7 + tw * .45) * env(0, 5, 11, 21) * swell(); in(PLAGUE); seal(tx, ty, tz, 1.4 + tw * .3, 0, 13); shell(TORN0, tx, cy - r, tz, r, 1, 9, 1); shell(TORN1, tx, cy - r * 1.15, tz, r * 1.15, 1, -12, 2);
        hit(() -> { burst(BUBBLE, 8, tx, cy, tz, 1.5, -1, .16, 0, 19, false); burst(CORE, 7, tx, cy, tz, 1.5, 1, .11, 1, 17, true); smoke(6, tx, ty + .3, tz, 1.1, 1.3, .42, 0, 21); });
    }
    /** The body bursts in a green cloud, and living strands jump to the next four. */
    private void plagueSpread() {
        double r = (1.1 + tw * .4) * env(0, 6, 9, 20); in(PLAGUE); seal(tx, ty, tz, 2.3, 0, 25); shell(SKIN1, tx, cy - r, tz, r, 1, 10, 1); shell(TORN0, tx, cy - r * 1.2, tz, r * 1.2, 1, -14, 2); smoke(16, tx, ty + .4, tz, 2.4, 2, .7, 2, 31); flat(POOL, tx, ty + .1 + lift, tz, 2 * env(2, 8, 24, 33), 0);
        double s = .75 * env(3, 9, 22, 32); board(SKULL, tx, ty + th + 1 + shiver(.02), tz, s, s, 0); burst(CORE, 16, tx, cy, tz, 3, 1.2, .14, 3, 22, true); rise(BUBBLE, 14, tx, ty, tz, 1.8, 2.8, .15, 18, 40); wave(tx, ty, tz, .4, 4.2, 3, 16, .9);
        eachPoint((i, x, y, z) -> {
            double st = 4 + i * 1.5, w = env(st + 6, st + 11, 26, 33); float a = k(st, st + 7), b = k(st + 12, st + 21); in(PLAGUE); if (a - b > .02f) for (int j = -1; j <= 1; j += 2) path(STRAND0 + (j + 1) / 2, bow(tx, cy, tz, x, y, z, 1.7, j * .7, b, a), .1, .28, .12, 4, -clock * .1);
            if (w > .03) { shell(TORN1, x, y - .9 * w, z, .9 * w, 1, 11, i); board(SKULL, x, y + 1.35, z, .36 * w, .36 * w, 0); smoke(4, x, y - .8, z, .7, 1.4, .36, st + 7, 20); }
        });
    }
    /** A circle opens in the sky, a burning star falls out of it at a slant, and where it lands light stands up in towers. */
    private void starfall() {
        float fall = clamp((age - .5f) / 9.5f); fall *= fall; double q = yaw + 140, d = 6.5 * (1 - fall), y = ty + .6 + 9 * (1 - fall), x = tx + cos(q) * d, z = tz + sin(q) * d; in(STORM); seal(tx, ty, tz, 2.9, 3, 25); double keep = lift; seal(tx + cos(q) * 6.6, ty + 9.7, tz + sin(q) * 6.6, 2.6, -3, 9); lift = keep;
        if (age < 10) {
            double tilt = Math.toDegrees(Math.atan2(6.5, 9)); in(GOLD); shell(SKIN0, x, y - .95, z, .95, 1, 24, 1); sparksAround(x, y, z, 1.2, 1); belt(frame(BAND0, 3, 2), x, y, z, 1.15, .4, clock * 28, q, tilt);
            in(STORM); hoop(frame(FLAMES0, 4, 1.5), x, y, z, .98, .35, .3, 5.6, 10, 5, clock * 14, q, tilt); in(FIRE); hoop(frame(FLAMES0, 4, 1.5), x, y, z, 1.08, .1, .7, 2.6, 10, 5, -clock * 18, q, tilt); in(HELL); hoop(TORN0, x, y, z, 1, 2.2, .45, 6.8, 10, 5, clock * 10, q, tilt);
            in(GOLD); for (int i = 0; i < many(8); i++) { double e = (clock * .11 + i / 8.0) % 1, u = 1.5 + e * 5, w = .16 * (1 - e); cube(CORE, x + cos(q) * u * .59 + (rnd(i, 1) - .5) * 1.4, y + u * .81, z + sin(q) * u * .59 + (rnd(i, 2) - .5) * 1.4, w, clock * 20 + i * 40, clock * 13, 0); }
        } else {
            double e = 2.5 * out(9, 14) * (1 - into(13, 23)), s = 1 - into(20, 30); in(GOLD); shell(SKIN0, tx, ty - e * .55, tz, e * .7, 1, 12, 1); in(STORM); shell(TORN0, tx, ty - e * .7, tz, e, 1, -15, 2);
            for (int i = 0; i < 9; i++) { double a = i * 40 + 10, g = 1.5 + tw * .3; in(i % 2 == 0 ? GOLD : STORM); spire(CRYSTAL, tx + cos(a) * g, ty - .1, tz + sin(a) * g, cos(a) * .7, 1, sin(a) * .7, (1.7 + .9 * rnd(i, 1)) * pop(9 + i % 3, 14 + i % 3) * s, .22, a, i % 2 == 0); }
            in(GOLD); wave(tx, ty, tz, .5, R, 9, 16, 1.3); in(STORM); wave(tx, ty, tz, .3, R * .7, 12, 16, .9); in(GOLD); burst(CORE, 18, tx, ty + .5, tz, 4.8, 1.6, .17, 9, 24, true); burst(STAR, 16, tx, ty + .5, tz, 5, 1, .3, 9, 26, false); in(SHADOW); smoke(8, tx, ty + .2, tz, 3, 1.4, .6, 11, 24);
        }
    }
    /** Copies of you step out in every direction, flicker, and fall apart into squares. Nobody can tell which one was real. */
    private void mirage() {
        in(STORM); seal(hx, hy, hz, 2.1, 0, 26); int[] c = {WATER, VOID, SOUL, HELL, PINK};
        for (int i = 0; i < 5; i++) {
            double q = i * 72 + yaw + 36, d = out(0, 14) * 2.5, st = 15 + i * 2, x = hx + cos(q) * d + shiver(.02), z = hz + sin(q) * d; float gone = into(st, st + 7); boolean blink = !calm && age > 6 && (int) (clock + i * 3) % 9 == 0; if (gone >= 1) continue;
            in(c[i], blink ? .3 : .72); person(gone > .02f ? SQUARES : CORE, x, hy + gone * .5, z, q, hh * (1 - gone * .75)); in(c[i]); burst(BIT, 7, x, hy + hh * .55, z, 1.1, -.5, .12, st, 13, true); ring(frame(BAND0, 3, 2), x, hy + .08 + lift, z, .45, .75, 10, 4, clock * 6);
        }
        double r = 1.3 * env(0, 4, 5, 14); in(HELL); shell(SQUARES, hx, hy + hh * .5 - r, hz, r, 1, 12, 1); in(SILVER); smoke(10, hx, hy + .3, hz, 1.8, 1.2, .5, 0, 24); wave(hx, hy, hz, .3, 3.4, 0, 15, .7);
    }
    /** Four golden tower shields rise out of the ground and circle you, then sink into your hearts. */
    private void bulwark() {
        double g = env(0, 8, 27, 35), r = 1.45 - k(24, 34) * .9; in(GOLD); seal(hx, hy, hz, 1.9, 0, 27);
        if (g > .03) for (int i = 0; i < 4; i++) { double q = i * 90 + clock * 5 + yaw, h = .95 * g; in(GOLD); slab(SHIELD, hx + cos(q) * r, hy + h + .1, hz + sin(q) * r, q, .72 * Math.min(1, g), h, .07); }
        in(GOLD); tube(RAYS, hx, hy, hz, 1.1, 1.3, 4 * out(1, 7) * (1 - into(16, 28)), 8, 4, -clock * 7); wave(hx, hy, hz, .3, 3.2, 1, 14, .8); burst(CORE, 10, hx, hy + .6, hz, 2.2, .6, .13, 2, 20, true); double b = .55 * env(7, 12, 27, 35); board(HEART, hx, hy + hh + .8, hz, b, b, 0);
    }
    /** Tensura's Absolute Severance: two great burning crescents cross on the target and fly on, and the air they cut stays open for a moment. */
    private void absoluteSeverance() {
        double l = 1.7 + tw * .8, sx = -fz, sz = fx, open = out(2, 6) * (1 - into(10, 19));
        for (int i = -1; i <= 1; i += 2) { double[] p = bow(tx - sx * l, cy + i * l * .8, tz - sz * l, tx + sx * l, cy - i * l * .8, tz + sz * l, .15, 0, 0, out(0, 4)); if (open < .02) continue; in(VOID); path(STRAND0, p, .05, .5 * open, .05, 2, clock * .06); in(SHADOW); double[] n = bow(tx - sx * l - fx * .06, cy + i * l * .8, tz - sz * l - fz * .06, tx + sx * l - fx * .06, cy - i * l * .8, tz + sz * l - fz * .06, .15, 0, 0, out(0, 4)); path(STRAND1, n, .02, .3 * open, .02, 2, -clock * .04); }
        for (int i = 0; i < 2; i++) {
            double st = i * 2.2, go = 1 - into(12 + i, 20), fly = into(st + 4, 19) * 4, x = tx + fx * (fly - .7), z = tz + fz * (fly - .7), t = age - st; if (t < 0) continue;
            String clip = t < 5 ? "start" : age < 16 ? "loop" : "stop"; double sec = t < 5 ? t / 5 * .4 : age < 16 ? clock / 20 % .375 : (age - 16) / 4 * .083;
            if (!model(M_SEVERANCE, T_SEVERANCE, "animation.absolute_severance." + clip, sec, x, cy - l * .5, z, yaw, 0, i == 0 ? 38 : -38, l * .46 * Math.min(1, go * 1.4))) { in(GOLD); cut(CUT, x, cy, z, yaw, i == 0 ? 48 : -48, 30, l * 1.15, .95 * go, 200, out(st, st + 4), 1f); cut(CUT, x, cy, z, yaw, i == 0 ? -42 : 42, 0, l * .7, .3 * go, 110, out(st, st + 4), 1f); }
        }
        in(GOLD); burst(SHARD, 12, tx, cy, tz, 2.6, .5, .2, 3, 14, false); in(VOID); burst(CORE_DARK, 10, tx, cy, tz, 2.3, .6, .13, 4, 15, true); in(GOLD); wave(tx, ty, tz, .3, 3.2, 3, 13, .7);
    }
    /** A wall of silver plates takes the shot and sends it back in five colors. */
    private void mirrorReflection() {
        double q = Math.toDegrees(Math.atan2(tz - hz, tx - hx)), x = hx + cos(q) * 1.05, z = hz + sin(q) * 1.05, y = hy + hh * .58, g = env(0, 3, 13, 20); in(SILVER); plates(x, y, z, q, .5 * g, .05 * Math.sin(age * 1.5) * (1 - k(2, 9)), 0);
        float a = k(2, 7), b = k(6, 13), t = clamp((float) ((age - 1) / 10)); int[] c = {BLOOD, GOLD, WIND, STORM, VOID}; if (t > 0 && t < 1) { in(SILVER); hoop(frame(BAND0, 3, 2), x + cos(q) * .1, y, z + sin(q) * .1, 1.9 * t, 0, 1.9 * t + .4 * (1 - t), 0, 12, 5, clock * 8, q, 90); }
        for (int i = 0; i < 5; i++) { in(c[i]); if (a - b > .02f) path(STRAND0 + i % 2, bow(x, y, z, tx, cy, tz, (i - 2) * .2, (i - 2) * .42, b, a), .1, .28, .14, 2, -clock * .2); burst(BIT, 3, tx, cy, tz, 1.9, .6, .13, 8 + i * .3, 11, true); burst(SHARD, 2, x, y, z, 1.4, .5, .17, 2 + i * .4, 13, false); }
        double r = 1.1 * env(7, 10, 11, 18); in(SILVER); shell(TORN0, tx, cy - r, tz, r, 1, 16, 1);
    }
    /** Tensura's Predator and Gluttony: the mist pours out of your hand over the fallen, jaws close in it, and all of it is dragged back into you. */
    private void predatorsGluttony() {
        double y1 = hy + hh * .62, dx = tx - hx, dy = cy - y1, dz = tz - hz, l = Math.max(.01, Math.sqrt(dx * dx + dz * dz)), sz = .85 + tw * .45; float reach = out(0, 7), pull = into(15, 28); double up = Math.toDegrees(Math.atan2(dy, l)), body = reach * (1 - pull); in(VOID); seal(hx, hy, hz, 1.5, 0, 24);
        boolean real = play(M_MIST, T_GLUTTONY, "animation.gluttony_mist.start", "animation.gluttony_mist.loop", "animation.gluttony_mist.stop", 9, 16, 15, 1.4, hx + dx / l * .5, y1, hz + dz / l * .5, yaw, up, Math.max(.1, (l + .4) / 20));
        if (!real) for (int i = 0; i < 6; i++) { double t0 = i / 6.0, t1 = (i + 1) / 6.0, w0 = (.12 + t0 * t0 * 1.35 * sz) * (1 - pull * .5), w1 = (.12 + t1 * t1 * 1.35 * sz) * (1 - pull * .5), len = (l + .4) * body; if (len < .1) break; in(i % 2 == 0 ? HELL : SHADOW); hoop(SKIN0 + i % 2, hx, y1, hz, w0, t0 * len, w1, t1 * len, 10, 4, clock * (i % 2 == 0 ? 16 : -13) + i * 30, yaw, 90 - up); in(i % 2 == 0 ? VOID : HELL); hoop(TORN0 + i % 2, hx, y1, hz, w0 * 1.22, t0 * len, w1 * 1.22, t1 * len, 10, 4, -clock * (18 + i) + i * 50, yaw, 90 - up); }
        double cx = tx - dx * pull, ky = cy - dy * pull, cz = tz - dz * pull; maw(HELL, cx, ky, cz, 1.2 * sz * (1 - pull * .8), 4, 13, 20, 29);
        for (int i = 0; i < 2; i++) { double s = (1.5 - i * .5) * sz * body, q = -clock * (15 + i * 8); double cq = cos(q) * s, sq = sin(q) * s, px = tx - dx * (pull + i * .28 * (1 - pull)), py = cy - dy * (pull + i * .28 * (1 - pull)), pz = tz - dz * (pull + i * .28 * (1 - pull)), nx = dx / l, nz = dz / l; if (s > .05 && !art(i == 0 ? GLUTTONY_SWIRL : PREDATOR_SWIRL, px, py, pz, -nz * cq, sq, nx * cq, nz * sq, cq, -nx * sq)) { in(HELL); sheet(SWIRL, px, py, pz, -nz * cq, sq, nx * cq, nz * sq, cq, -nx * sq); } }
        in(HELL); burst(CORE_DARK, 10, tx, cy, tz, 1.8, .6, .14, 13, 12, true); drink(VOID, 15, 26, 12); in(SHADOW); smoke(8, tx, ty + .3, tz, 1.4, .8, .5, 3, 22);
    }
    /** Tensura's Shadow Step: you sink into your own shadow, it runs along the ground, and you rise behind them with a black cut. */
    private void shadowStep() {
        double ax = hx, ay = hy, az = hz, bx = tx, by = ty, bz = tz; if (pts.length >= 6) { ax = pts[0]; ay = pts[1] - hh * .5; az = pts[2]; bx = pts[3]; by = pts[4] - hh * .5; bz = pts[5]; }
        float sink = into(0, 5), rise = out(4, 9); double[] spot = {ax, ay, az, bx, by, bz};
        for (int i = 0; i < 2; i++) {
            double x = spot[i * 3], y = spot[i * 3 + 1], z = spot[i * 3 + 2], r = 1.35 * (i == 0 ? env(0, 3, 9, 18) : env(3, 7, 16, 25)); if (r < .03) continue; in(SHADOW); if (!artFlat(SHADOW_POOL, x, y + .06 + lift, z, r * 1.15, clock * 3)) flat(POOL, x, y + .06 + lift, z, r * 1.15, clock * 3);
            in(VOID); ring(frame(BAND0, 3, 2), x, y + .08 + lift, z, r * .95, r * 1.2, 12, 6, -clock * 8); in(SHADOW); for (int j = 0; j < 6; j++) { double q = j * 60 + clock * 5, h = .62 * r / 1.35 * (.7 + .5 * rnd(j, i)); cross(FLAME0 + (int) (clock / 2 + j) % 4, x + cos(q) * r * .72, y + h * .9, z + sin(q) * r * .72, h * .55, h, q); }
        }
        in(SHADOW); if (sink < .98f) person(CORE_DARK, ax, ay - sink * hh, az, yaw, hh); double b = 1 - into(10, 16); if (rise > .02f && b > .05) person(CORE_DARK, bx, by - (1 - rise) * hh, bz, yaw + 180, hh * 1.01 * b);
        float a = k(1, 6), e = k(4, 12); if (a - e > .02f) for (int i = -1; i <= 1; i++) { double[] p = bow(ax, ay + .1 + lift + i * .02, az, bx, by + .1 + lift + i * .02, bz, 0, i * .4, e, a); in(SHADOW); path(STRAND1, p, .16, .5, .25, 2, -clock * .1); in(VOID); path(STRAND0, p, .04, .14, .08, 3, -clock * .15); }
        double go = 1 - into(11, 19), q = yaw + 180; float sw = out(6, 10); if (sw > .02f && go > .03) { in(VOID); cut(CUT_DARK, bx, by + hh * .5, bz, q, 38, 34, 1.75, .85 * go, 215, sw, 1f); cut(CUT_DARK, bx, by + hh * .5, bz, q, -52, 0, 1.1, .3 * go, 120, sw, 1f); }
        in(VOID); burst(CORE_DARK, 9, bx, by + hh * .5, bz, 1.8, .6, .13, 7, 14, true); in(SHADOW); smoke(9, bx, by + .2, bz, 1.4, 1, .45, 4, 21);
    }
    /** Golden ties run from you to everyone you swore to, and a great flower opens behind each of them. */
    private void eternalOath() {
        double y0 = hy + hh * .6, g = env(0, 7, 27, 35); in(GOLD); seal(hx, hy, hz, 1.9, 0, 27); if (g > .03) fireRing(hx, hy, hz, 1.05, 1.08, .5 * g, clock * 5);
        eachPoint((i, x, y, z) -> {
            float a = k(3, 11), b = k(26, 34); double w = env(9 + i % 4, 16 + i % 4, 26, 35), back = Math.toDegrees(Math.atan2(z - hz, x - hx)); in(GOLD); if (a - b > .02f) { path(STRAND0, bow(hx, y0, hz, x, y, z, .9, .12, b, a), .07, .19, .09, 4, -clock * .08); path(CHAIN, bow(hx, y0, hz, x, y, z, .9, -.12, b, a), .1, .1, .1, 7, -clock * .05); }
            if (i > 7 || w < .03) return;
            if (!play(M_BLOSSOM, T_BLOSSOM, "animation.blossom.start", "animation.blossom.loop", "animation.blossom.end", 17 + i % 4, 27, 9, 1, x - cos(back) * .5, y + .5, z - sin(back) * .5, back, 90, 1.7)) { in(PINK); for (int j = 0; j < 5; j++) { double q = j * 72 + clock * 1.5, d = .82 * w, c = cos(q), n = sin(q), s = .66 * w; sheet(PETAL, x + c * d, y - .74 + .1 * w, z + n * d, -n * s * .8, 0, c * s * .8, c * s, .3 * s, n * s); } }
            in(GOLD); wave(x, y - .95, z, .2, 1.8, 10, 14, .5); in(PINK); rise(PETAL, 6, x, y - .9, z, .9, 2.4 * Math.min(1, w), .14, 20, 90); in(GOLD); tube(RAYS, x, y - .95, z, .8, .92, 2.3 * out(10, 15) * (1 - into(18, 28)), 8, 3, clock * 6);
        });
        in(PINK); rise(PETAL, 12, hx, hy, hz, 1.6, 2.9 * Math.min(1, g), .15, 24, 100); double s = .5 * env(3, 9, 26, 34); in(GOLD); board(HEART, hx, hy + hh + .8, hz, s, s, 0);
    }
    /** Two strands of raw magicules, violet and blue, wind out of them and into you, full of tumbling blocks. */
    private void magiculeFeedback() {
        double y1 = hy + hh * .6, dx = hx - tx, dy = y1 - cy, dz = hz - tz, l = Math.max(.01, Math.sqrt(dx * dx + dz * dz)); float a = k(0, 9), b = k(12, 23); in(VOID); seal(tx, ty, tz, 1.5 + tw * .3, 0, 14);
        if (a - b > .02f) for (int j = 0; j < 2; j++) { double[] p = new double[63]; for (int i = 0; i < 21; i++) { double t = b + (a - b) * i / 20, q = t * 560 - clock * 26 + j * 180, r = .5 * Math.sin(Math.PI * t); p[i * 3] = tx + dx * t - dz / l * cos(q) * r; p[i * 3 + 1] = cy + dy * t + sin(q) * r; p[i * 3 + 2] = tz + dz * t + dx / l * cos(q) * r; } in(j == 0 ? VOID : STORM); path(STRAND0 + j, p, .08, .2, .1, 5, -clock * .12); }
        in(VOID); stream(CORE, 9, tx, cy, tz, hx, y1, hz, .55, .12, 1, 21, true); in(STORM); stream(CORE, 9, tx, cy, tz, hx, y1, hz, .4, .12, 2, 22, true); double r = (.7 + tw * .3) * env(0, 4, 8, 18); in(VOID); shell(TORN0, tx, cy - r, tz, r, 1, 14, 1);
        double g = env(9, 13, 18, 26); in(STORM); belt(frame(BAND0, 3, 2), hx, y1, hz, .95 * Math.min(1, g), .42 * g, clock * 20, yaw, 18); in(VOID); belt(frame(BAND0, 3, 2), hx, y1, hz, 1.1 * Math.min(1, g), .32 * g, -clock * 17, yaw + 90, 24); if (g > .05) { double c = clock * 9; in(STORM); cube(CORE, hx + cos(c) * 1.1, y1 + .2, hz + sin(c) * 1.1, .15 * g, clock * 14, clock * 9, 0); in(VOID); cube(CORE, hx - cos(c) * 1.1, y1 + .2, hz - sin(c) * 1.1, .15 * g, clock * 14, clock * 9, 0); }
    }
    /** The last heartbeat of a boss: the jaws of the World Eater close on the place, and a black star swells out of them over everything. */
    private void worldEatersEcho() {
        double big = Math.min(R, 14), e = out(9, 26), s = 1 - into(36, 49), r = (.5 + e * big * .46) * s; in(HELL); seal(tx, ty, tz, Math.min(6, big * .42), 0, 38); maw(HELL, tx, ty + 2.4, tz, 2.6, 0, 9, 9, 12);
        in(HELL); gather(CORE_DARK, 22, tx, ty + 2, tz, 6, .22, 0, 9, true);
        if (age > 8) {
            if (!model(M_HELL_FLARE, T_HELL_FLARE, "animation.hell_flare.start", 1 + Math.min(1, (age - 8) / 40) * 2.9, tx, ty - big * .16, tz, yaw, 0, 0, big * .062)) { in(HELL); shell(SKIN0, tx, ty - r * .7, tz, r, 1, 7, 1); in(SHADOW); shell(TORN0, tx, ty - r * .77, tz, r * 1.07, 1, -6, 2); in(HELL); shell(TORN1, tx, ty - r * .85, tz, r * 1.15, 1, 9, 3); }
            in(SHADOW); flat(CRACK, tx, ty + .1 + lift, tz, big * .55 * e * s, 10); in(HELL); wave(tx, ty, tz, .5, big * .85, 9, 22, 2.2); in(SHADOW); wave(tx, ty, tz, .5, big * .7, 13, 22, 1.8); int n = 14; double up = env(12, 18, 28, 42); in(EARTH); if (up > .03) for (int i = 0; i < n; i++) { double q = i * 360.0 / n, d = big * .5; spire(STONE, tx + cos(q) * d, ty - .2, tz + sin(q) * d, -cos(q) * .45, 1, -sin(q) * .45, (1.6 + big * .14) * up * (.8 + .4 * (i % 2)), .42, q + 45, true); }
        }
        in(HELL); burst(CORE, 20, tx, cy, tz, big * .5, 1.5, .24, 9, 26, true); eachPoint((i, x, y, z) -> { double w = env(12 + i % 4, 15 + i % 4, 17, 27); in(HELL); if (w > .03) { if (i < 8) shell(TORN0, x, y - .85 * w, z, .85 * w, 1, 18, i); else cube(CORE, x, y, z, .24 * w, clock * 18, clock * 12, i * 30); sparksAround(x, y, z, w, i); } burst(BIT, 5, x, y, z, 1.7, .8, .13, 13 + i % 4, 15, true); }); in(SHADOW); smoke(16, tx, ty + .4, tz, big * .45, 3, .9, 12, 34);
    }
    /** Two pale cuts cross, a band of signs locks around the spirit, and its soul is torn up out of the body. */
    private void spiritBane() {
        for (int i = 0; i < 2; i++) { double go = 1 - into(8 + i, 17), l = 1.55 + tw * .45, fly = into(i * 2.5 + 3, 17) * 1.8 - .5; in(i == 0 ? SILVER : SOUL); cut(CUT, tx + fx * fly, cy, tz + fz * fly, yaw, i == 0 ? 45 : -45, 34, l, .7 * go, 195, out(i * 2.5, 3.5 + i * 2.5), 1f); }
        double g = env(1, 5, 12, 19), c = tw * .6 + .85, u = out(4, 18) * 1.9; in(SOUL); hoop(RUNES, tx, cy, tz, c * Math.min(1, g), -.26 * g, c * Math.min(1, g), .26 * g, 12, 3, clock * 10, yaw, 10);
        in(SOUL); if (g > .03) for (int i = 0; i < 3; i++) { double[] p = new double[24]; for (int j = 0; j < 8; j++) { double t = j / 7.0; p[j * 3] = tx + Math.sin(t * 5 + clock * .35 + i * 2.1) * .42 * t; p[j * 3 + 1] = cy - .2 + t * u; p[j * 3 + 2] = tz + Math.cos(t * 5 + clock * .35 + i * 2.1) * .42 * t; } path(STRAND0 + i % 2, p, .1 * g, .28 * g, .14 * g, 2, -clock * .1); }
        double s = .55 * env(4, 8, 13, 20); board(SKULL, tx, cy + u + .35, tz, s, s, 0); burst(SHARD, 8, tx, cy, tz, 2.1, -.5, .17, 3, 15, false); burst(BIT, 8, tx, cy, tz, 1.8, -1, .11, 3, 16, true); wave(tx, ty, tz, .3, 2.6, 2, 13, .55);
    }
    /** Their guard shows as a wall of plates, holds for a breath, and breaks into tumbling pieces. */
    private void aegisShatter() {
        double x = tx - fx * (tw * .5 + .45), z = tz - fz * (tw * .5 + .45), y = cy, g = pop(0, 3), size = Math.max(.8, Math.min(2.6, th / 1.95)); boolean broke = age > 4; int color = can(M_SHIELD, T_SHIELD) ? VOID : STORM;
        if (!model(M_SHIELD, T_SHIELD, broke ? "animation.magic_shield.destroy" : "animation.magic_shield.hit", broke ? Math.min(.74, (age - 4) / 20 * 1.1) : .2, x, y, z, yaw + 180, 0, 0, .75 * size * g)) { in(STORM); float t = clamp((float) ((age - 4) / 13)); if (t < 1) plates(x, y, z, yaw + 180, .5 * size * g, t * 1.3, t); }
        in(FIRE); cut(CUT, x, y, z, yaw, 52, 36, 1.5 * size, .6 * (1 - into(8, 14)), 200, out(1, 4), 1f); if (broke) { in(color); burst(SHARD, 16, x, y, z, 2.8 * size, 1.4, .24, 4, 15, false); burst(CORE, 12, x, y, z, 2.4 * size, 1.6, .12, 4, 15, true); in(color); wave(tx, ty, tz, .3, 3.2, 4, 13, .7); }
    }
    /** Your crown lights up, a golden wave rolls out, and strings come down on everyone and hold them. */
    private void rulersCommand() {
        in(GOLD); seal(hx, hy, hz, 2, 0, 22); double g = env(0, 5, 24, 31), s = .62 * g; board(CROWN, hx, hy + hh + .75 + shiver(.012), hz, s, s, 0); wave(hx, hy, hz, .5, Math.min(R, 9), 1, 18, 1.2); wave(hx, hy, hz, .4, Math.min(R, 7), 5, 18, .8); in(GOLD); tube(RAYS, hx, hy, hz, 1, 1.25, 5 * out(0, 5) * (1 - into(12, 24)), 8, 4, clock * 9);
        Spot hold = (i, x, y, z) -> { double st = 3 + i % 4, w = env(st, st + 5, 23, 31), feet = y - .95; if (w < .03) return;
            if (i > 3 || !play(M_LINES, T_LINES, "animation.marionette_lines.start", "animation.marionette_lines.loop", "animation.marionette_lines.stop", st + 6, 24, 7, 1, x, feet, z, yaw, 0, .95)) { in(GOLD); for (int j = 0; j < 3; j++) { double q = j * 120 + 30 + i * 40; line(STRAND0 + j % 2, x + cos(q) * 1.1, y + 3.6, z + sin(q) * 1.1, x + cos(q) * .22, y + .2 + j * .2, z + sin(q) * .22, .09 * w, .07 * w, 4, -clock * .1); } }
            in(GOLD); hoop(RUNES, x, y + .1, z, .72, -.2 * w, .72, .2 * w, 12, 3, clock * 8, yaw, 8); };
        hold.at(0, tx, ty + .95, tz); eachPoint((i, x, y, z) -> hold.at(i + 1, x, y, z)); in(GOLD); rise(BIT, 8, hx, hy, hz, .9, 2.4 * Math.min(1, g), .08, 14, 40);
    }

    /** A ring that runs up (1) or down (-1) someone else whom a held power reaches. */
    private void others(int palette, double x, double y, double z, double show, int way) {
        if (show < .03) return;
        in(palette); double t = clamp((age - 9) / 17), h = y - .85 + (way > 0 ? t : 1 - t) * 1.8;
        ring(frame(BAND0, 3, 3), x, y - .87 + lift, z, .55 * show, .8 * show, 10, 4, clock * 5); belt(frame(BAND0, 3, 2), x, h, z, .55, .3 * show, clock * 14, yaw, 8);
    }

    // ---------------------------------------------------------------- while the weapon is held: quiet, low, and gone from your own eyes
    private void held(String power) {
        double beat = .5 + .5 * Math.sin(clock * .13), pulse = env(8, 13, 17, 28); // others are marked for a moment, whenever word of where they stand arrives
        switch (power) {
            case "sovereign_vitality" -> { in(WIND); seal(hx, hy, hz, 1.15, -9, 90); fireRing(hx, hy, hz, .72, 1.1, .34 + .08 * beat, clock * 5); belt(frame(BAND0, 3, 3), hx, hy + (clock * .035 % 1) * hh, hz, .72, .2 * Math.sin(Math.PI * (clock * .035 % 1)), clock * 12, yaw, 8); rise(BIT, 7, hx, hy, hz, .85, 2, .06, 26, 60); if (beat > .8) { in(WIND); board(HEART, hx, hy + hh + .5, hz, .16, .16, 0); } }
            case "skyfall" -> { in(WIND); seal(hx, hy, hz, 1.1, -9, 90); for (int i = 0; i < 3; i++) belt(i == 1 ? WISP0 : frame(BAND0, 3, 2), hx, hy + .2 + i * .42, hz, .62 + i * .1, .26, clock * (22 - i * 4), i * 120 + clock * 2, 13); rise(BIT, 6, hx, hy, hz, .9, 2.2, .05, 15, 500); }
            case "sovereign_rally" -> { in(GOLD); seal(hx, hy, hz, 1.4, -9, 90); board(CROWN, hx, hy + hh + .55 + beat * .06, hz, .3, .3, 0); fireRing(hx, hy, hz, .85, 1.08, .3, clock * 4); eachPoint((i, x, y, z) -> others(GOLD, x, y, z, pulse, 1)); }
            case "demon_lords_ambition" -> { if (!model(M_HAKI, T_HAKI_DEMON, "animation.haki.loop", clock / 20 % 2, hx, hy, hz, yaw, 0, 0, .42 + .03 * beat)) { in(SHADOW); fireRing(hx, hy, hz, .85, 1.15, 1, clock * 6); in(VOID); fireRing(hx, hy, hz, 1.05, 1.2, .62, -clock * 8); } in(VOID); seal(hx, hy, hz, 1.5, -9, 90); eachPoint((i, x, y, z) -> { if (pulse > .03) { in(SHADOW); flat(POOL, x, y - .88 + lift, z, .7 * pulse, 0); } others(VOID, x, y, z, pulse, -1); }); }
            case "all_seeing" -> { in(THUNDER); seal(hx, hy, hz, 1.05, -9, 90); board(EYE, hx, hy + hh + .5 + beat * .05, hz, .34, .34 * (clock % 47 < 3 ? .25 : 1), 0); double t = clock % 28 / 28, r = .8 + t * Math.min(R, 9), w = .3 * Math.min(1, t * 6) * (1 - t); in(THUNDER); if (w > .02) ring(BAND0 + 1, hx, hy + .08 + lift, hz, r - w, r + w * .5, 16, Math.max(4, (int) (r * 2)), clock * 2); }
            case "warlords_banner" -> { double bx = hx - fx * .55, bz = hz - fz * .55, w = Math.sin(clock * .12) * 9, c = cos(yaw + 90 + w), s = sin(yaw + 90 + w); in(BLOOD); seal(hx, hy, hz, 1.4, -9, 90); sheet(BANNER, bx, hy + hh + .55, bz, c * .55, 0, s * .55, 0, .82, 0); in(GOLD); line(CHAIN, bx, hy + .4, bz, bx, hy + hh + 1.45, bz, .05, .05, 6, 0); in(BLOOD); fireRing(hx, hy, hz, .9, 1.08, .3, clock * 5); eachPoint((i, x, y, z) -> others(BLOOD, x, y, z, pulse, 1)); }
            case "blood_tempo" -> { in(BLOOD); for (int i = 0; i < 2; i++) cut(CUT, hx, hy + hh * (.35 + .25 * i), hz, i * 180 + clock * 13, i * 20 - 10, 0, 1.05, .22, 110, 1f, 1f); fireRing(hx, hy, hz, .65, 1.1, .3 + .1 * beat, clock * 8); rise(BIT, 6, hx, hy, hz, .7, 1.8, .05, 14, 40); }
            case "predators_gluttony" -> { double bx = hx - fx * .5, bz = hz - fz * .5, s = .62 + .05 * beat, q = -clock * 6, cq = cos(q) * s, sq = sin(q) * s; if (!art(GLUTTONY_SWIRL, bx, hy + hh * .62, bz, -fz * cq, sq, fx * cq, fz * sq, cq, -fx * sq)) { in(HELL); sheet(SWIRL, bx, hy + hh * .62, bz, -fz * cq, sq, fx * cq, fz * sq, cq, -fx * sq); } in(SHADOW); smoke(4, hx, hy, hz, .8, .6, .26, 0, life); in(VOID); ring(frame(BAND0, 3, 3), hx, hy + .08 + lift, hz, .6, .85, 10, 4, clock * 6); }
            default -> { in(GOLD); seal(hx, hy, hz, 1.1, -9, 90); } // no power asks for this today
        }
    }
}
