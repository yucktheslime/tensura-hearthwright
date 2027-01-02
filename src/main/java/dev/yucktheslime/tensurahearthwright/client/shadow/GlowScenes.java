package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;

/**
 * What the Shadow Slime's powers look like: the world goes dark, thin lines of blue-violet light crawl over the floor like a circuit, everything is
 * drawn into one point, it is quiet for a moment, and then the point opens. Soft light that adds up, nothing blocky. No Minecraft in here, so
 * tools/shadow/GlowPreview.java films exactly this code.
 */
public final class GlowScenes extends GlowPieces {
    /** Whether the one who looks is the one who does it. */
    public boolean mine;
    /** How quiet it is right now, 0 to 1: in the pause before the last word even the light holds its breath. */
    public double hush;
    private double moveX, moveY, moveZ;

    /** Which strike an effect belongs to, or null. Their cue says in its height how long it takes until they open. */
    public static Strike strike(LegendVfxCue c) { return switch (c.power()) { case "shadow_atomic" -> Strike.ATOMIC; case "shadow_quiet" -> Strike.QUIET; case "shadow_box_blast" -> Strike.BOX; case "shadow_biome" -> Strike.BIOME; case "shadow_recovery" -> Strike.RECOVERY; case "shadow_world" -> Strike.WORLD; case "shadow_galaxy" -> Strike.GALAXY; default -> null; }; }
    /** Whether the words are said before it. */
    public static boolean speaks(LegendVfxCue c) { Strike s = strike(c); return s != null && c.height() > ShadowRules.lead(s) + 1; }
    /** How quiet this one makes the world at that age. */
    public static double quiet(LegendVfxCue c, double age) {
        Strike s = strike(c); if (s == null || !speaks(c) || !ShadowRules.speaks(s)) return 0;
        return ease((age - ShadowRules.silence(s) + 5) / 5) * (1 - ease((age - c.height()) / 3));
    }

    public GlowScenes(GlowMesh mesh) { super(mesh); }

    // ---- the scenes ----
    public void draw(LegendVfxCue c, Circuit floor, double age, double running, double mx, double my, double mz) {
        draw(c, floor, age, running, mx, my, mz, c.life());
    }

    /** Sustained charge has a renewable deadline, but its animation clock never rewinds. */
    public void draw(LegendVfxCue c, Circuit floor, double age, double running, double mx, double my, double mz, double visualLife) {
        Strike strike = strike(c); double lead = strike == null ? 0 : Math.max(0, c.height() - ShadowRules.lead(strike));
        t = age - lead; clock = running; life = visualLife - lead; seed = c.seed();
        if (!(age >= 0) || t >= life) return;
        moveX = mx; moveY = my; moveZ = mz; hx = c.fx() + mx; hy = c.fy() + my; hz = c.fz() + mz; hh = Math.max(.6, c.holderHeight()); tx = c.tx() + mx; ty = c.ty() + my; tz = c.tz() + mz;
        fx = Math.cos(Math.toRadians(c.yaw())); fz = Math.sin(Math.toRadians(c.yaw())); R = Math.max(1, c.radius());
        if (t < 0) { still(c, strike, floor, age, lead); return; }
        switch (c.power()) {
            case "shadow_cocoon" -> cocoon(floor);
            case "shadow_rise" -> rise(floor);
            case "shadow_hush" -> hush(floor);
            case "shadow_latent" -> latent(floor);
            case "shadow_arms" -> arms();
            case "shadow_charge" -> charge(floor);
            case "shadow_atomic" -> { fly(); open(floor, tx, ty, tz, R, 13, 26, 52); }
            case "shadow_quiet" -> { fly(); open(floor, tx, ty, tz, R * .55, 13, 19, 26); }
            case "shadow_box" -> { double up = out(0, 11); lines(floor, up, held()); box(tx, ty, tz, R, up, k(9, 18), 1 - k(30, 40), 0); }
            case "shadow_box_blast" -> boxed(floor);
            case "shadow_biome" -> biome(floor);
            case "shadow_recovery" -> mend(floor);
            case "shadow_cut" -> cut();
            case "shadow_whirl" -> whirl();
            case "shadow_bullet" -> bullet();
            case "shadow_chains" -> chains(c.points());
            case "shadow_threads" -> threads(c.points());
            case "shadow_dragons" -> dragons(c.points());
            case "shadow_slow" -> slow();
            case "shadow_afterimage" -> image();
            case "shadow_sense" -> sense(floor);
            default -> {}
        }
    }

    /** How much floor each scene needs: radius, and the number of lines that leave the middle. */
    public static double floorRadius(LegendVfxCue c) { return switch (c.power()) { case "shadow_charge" -> c.radius() >= 3 ? 16 : 8.5; case "shadow_atomic", "shadow_recovery" -> c.radius() * 1.6; case "shadow_box", "shadow_box_blast" -> c.radius() * 1.05; case "shadow_biome", "shadow_world" -> c.radius(); case "shadow_galaxy" -> 60; case "shadow_sense" -> 14; case "shadow_rise" -> 11; case "shadow_cocoon", "shadow_latent" -> 4.5; case "shadow_hush", "shadow_quiet" -> 6; default -> 0; }; }
    public static int trunks(LegendVfxCue c) { return switch (c.power()) { case "shadow_atomic", "shadow_rise", "shadow_recovery" -> 18; case "shadow_box", "shadow_box_blast", "shadow_biome", "shadow_world", "shadow_galaxy" -> 26; case "shadow_charge", "shadow_sense" -> 14; default -> 9; }; }
    /** The strikes write on the floor where they land, all others where the player stands. */
    public static boolean atTarget(String power) { return switch (power) { case "shadow_atomic", "shadow_quiet", "shadow_box", "shadow_box_blast", "shadow_biome", "shadow_recovery", "shadow_world", "shadow_galaxy" -> true; default -> false; }; }

    private double held() { return Math.min(k(0, 7), 1 - k(life - 8, life)); }

    /** While the words are said: the light waits. In the pause it nearly goes out, and with every syllable of the whisper it beats once. */
    private void still(LegendVfxCue c, Strike s, Circuit floor, double age, double lead) {
        double q = quiet(c, age), w = ShadowRules.whisper(s), px = hx + fx * .45, pz = hz + fz * .45, py = hy + hh * .95 + .5; veil(hx, hy, hz, 60, .30 * ease(age / 10) + .52 * q);
        if (s == Strike.BOX) { lines(floor, 1, 1 - .7 * q); box(tx, ty, tz, R, 1, 1, 1 - .62 * q, 0); }
        double beat = 0; for (double at : new double[] {w + 2, w + 7, w + 14}) beat = Math.max(beat, Math.exp(-Math.abs(age - at) / 1.6)); if (age < w) beat = 0;
        dot(px, py, pz, .22 + .5 * beat, .22 + .5 * beat, WHITE, .55 + .45 * beat); dot(px, py, pz, 1.1 + 3.4 * beat, .9 + 3.4 * beat, VIOLET, .35 + .6 * beat); dot(px, py, pz, 5 * beat, .07, LILAC, beat);
        if (beat > .05) ring(hx, hy + .1, hz, 1.2 + 5 * (1 - beat), .06, LILAC, beat * .7);
    }

    int chargeDirection; // 0: unarmed/native FX, +/-1: genuine held blade sweep direction
    private void charge(Circuit floor) {
        boolean huge = R >= 3, recovery = R > 2 && R < 3;
        double b=held(), entrance=chargeDirection==0?1:ease((clock-ShadowChargePose.LENGTH)/5);
        if(chargeDirection!=0&&clock<ShadowChargePose.LENGTH){
            // Existing halo's three colored light strata, progressively traced by the same arm clock.
            double progress=ShadowChargePose.arc(clock);
            if(progress>0) chargeArc(hx,hy+3.7,hz,1.8+.9*(1-progress),.06,b,Math.atan2(fz,fx),progress*chargeDirection,recovery?recoveryRingColor:VIOLET,recovery?recoveryRingColor:PINK);
            return;
        }
        double g = b*entrance * (1 - .86 * hush), full = clamp(clock / (huge ? 80 : recovery ? 110 : R >= 2 ? 60 : 50)), slow = ease(full), px = hx + fx * .45, pz = hz + fz * .45, py = hy + hh * .95 + .5;
        veil(hx, hy, hz, huge ? 40 : 14, (huge ? .72 : .55) * b*entrance * slow);
        if (huge) { runes(hx, hy + .09, hz, 7.5 * ease((clock - 18) / 30), -clock * .012, g * slow, LILAC); climb(hx, hy, hz, 11, 26, 40, 28 * ease((clock - 20) / 50), 0, g, .05); burn(hx, hy, hz, 9.5, 3.4 * slow, 110, g * slow); pillar(hx, hy, hz, .5 * slow * (1 + .2 * Math.sin(clock * .9)), 80 * ease((clock - 34) / 40), g * slow); halo(hx, hy + 9, hz, 5 * ease((clock - 44) / 25), .12, g * ease((clock - 44) / 25)); }
        crawl(floor, .5 + (huge ? 20 : 11) * slow, 0, -1 - full, g, .028 + .012 * full);
        flat(GlowMesh.LIGHT, DOT, hx, hy + .05, hz, 2.2 + 2.2 * slow, DEEP, .55 * g * slow);
        climb(hx, hy, hz, 5.2, 13, 34, 15 * ease((clock - 14) / 46), 0, g, .026);
        runes(hx, hy + .07, hz, 2.6 * out(0, 9), clock * .03, g * .8, VIOLET);
        double halo = chargeDirection==0 ? ease((clock - 22) / 16) * g : b*(1-.86*hush);
        if (recovery) halo(hx, hy + 3.7, hz, 1.8 + .9 * (1 - halo), .06, halo, recoveryRingColor, recoveryRingColor); else halo(hx, hy + 3.7, hz, 1.8 + .9 * (1 - halo), .06, halo);
        dot(hx, hy + .4, hz, 8 * slow, 3.2 * slow, PINK, .42 * g * slow); dot(hx, hy + 2.5, hz, 13 * slow, 9 * slow, VIOLET, .40 * g * slow); dot(hx, hy, hz, 5 * slow, 1.3 * slow, WHITE, .35 * g * slow);
        for (int i = 0; i < 5; i++) { double q = rnd(i, 71) * 6.283 + clock * .004, e = q + 2.2 + rnd(i, 72), d = 7; beam(LINE, p(hx + Math.cos(q) * d, hy, hz + Math.sin(q) * d), p(hx + Math.cos(e) * d * .6, hy + 9, hz + Math.sin(e) * d * .6), .05, PINK, .5 * g * slow, .2 * g * slow); }
        burn(hx, hy, hz, 4.8, 1.9 * slow, 90, g * slow * .8);
        spiral(hx, hy + .05, hz, 1.5 - .35 * slow, 2.7, many(5), .8, .07 + .13 * full, .022 + .012 * full, g * (.35 + .65 * slow) * .8, .75);
        motes(46, 3 + 3.5 * slow, px, py, pz, 34 - 14 * full, .022, g * (.4 + .6 * slow));
        double s = (.10 + .30 * slow) * g * (1 + .08 * Math.sin(clock * 1.3)); // the point everything goes into
        dot(px, py, pz, s * 4.5, s * 4.5, DEEP, .8 * g); dot(px, py, pz, s * 1.7, s * 1.7, WHITE, g); dot(px, py, pz, s * 11 * slow, s * .5, LILAC, .8 * g);
        beam(LINE, p(px, py, pz), p(px, py + 7 * slow, pz), .05 + .05 * slow, LILAC, g * slow, 0);
        if (full >= 1) { double q = (clock % 18) / 18; ring(hx, hy + .08, hz, 6 * (1 - q) * (1 - q) + .3, .10, LILAC, g * q); }
    }
    /** Same native halo beam layers/width/color; only the visible angular extent is animated. */
    private void chargeArc(double x,double y,double z,double r,double w,double a,double from,double fraction,int outer,int inner){
        if(a<.01||Math.abs(fraction)<.001)return;
        int n=Math.max(1,(int)Math.ceil(Math.max(24,many(56))*Math.abs(fraction)));
        double[] A=p(x+Math.cos(from)*r,y,z+Math.sin(from)*r);
        for(int i=1;i<=n;i++){
            double angle=from+2*Math.PI*fraction*i/n;
            double[] B=p(x+Math.cos(angle)*r,y,z+Math.sin(angle)*r);
            beam(LINE,A,B,w*4,outer,a*.6,a*.6);beam(LINE,A,B,w*1.6,inner,a,a);beam(LINE,A,B,w*.7,WHITE,a,a);A=B;
        }
    }
    /** The point leaves the blade: a hair of light, there before one can see it move. */
    private void fly() {
        double sx = hx + fx * .5, sy = hy + hh * .75, sz = hz + fz * .5, go = out(0, 4), left = into(6, 13), a = 1 - k(6, 13);
        double[] A = p(sx + (tx - sx) * left, sy + (ty + .6 - sy) * left, sz + (tz - sz) * left), B = p(sx + (tx - sx) * go, sy + (ty + .6 - sy) * go, sz + (tz - sz) * go);
        beam(LINE, A, B, .22, VIOLET, .3 * a, a); beam(LINE, A, B, .05, WHITE, .6 * a, a);
        double s = 1 - k(0, 5); dot(sx, sy, sz, 1.8 * s, 1.8 * s, LILAC, s);
    }
    /** boom: when the point opens. grown: when it has its full size. leave: when it begins to thin out. */
    private void open(Circuit floor, double x, double y, double z, double r, double boom, double grown, double leave) {
        double before = k(2, boom - 1) * (1 - k(boom, boom + 4)), gone = k(leave, life - 1), a = 1 - gone, big = out(boom, grown) , core = big * (1 - k(boom + 3, leave));
        veil(x, y, z, r + 26, .58 * k(0, boom - 2) * (1 - k(leave - 6, life)));
        crawl(floor, floor == null ? 0 : .5 + floor.reach * (.55 * out(2, boom) + .45 * out(boom, grown)), floor == null ? 0 : (floor.reach + 2) * into(leave - 4, life), 2, 1, .034 + r * .0045);
        // the breath before: one point, everything around it pulled in
        dot(x, y + .7, z, .25 + .9 * before, .25 + .9 * before, LILAC, before); dot(x, y + .7, z, r * .9 * before, .10, WHITE, before);
        if (t < boom) { for (int i = 0; i < 3; i++) { double q = clamp((t - 2 - i * 2.5) / (boom - 5)); ring(x, y + .1, z, r * (1 - q) * .9, .06 + r * .006, LILAC, q * (1 - q) * 3); } return; }
        double hot = calm ? .5 : 1, size = r * big * (1 + .05 * gone), cy = y;
        ball(x, cy, z, size, PINK, .85 * a, .55 * a, .07 * a, clock * .012); ball(x, cy, z, size * .9, VIOLET, .5 * a, .6 * a, .10 * a, -clock * .019);
        burn(x, y, z, size, r * .42 * a, 110, a); burn(x, y, z, size * .45, r * .75 * core, 46, core); climb(x, y, z, r * 1.25, r * 1.9, 44, r * 2.1 * out(boom - 5, grown + 4), r * 2 * into(leave, life), a, .02 + r * .003);
        runes(x, y + .09, z, r * .8 * out(3, boom), clock * .03, a, VIOLET); double up = out(boom + 3, grown + 4) * a; runes(x, y + r * 1.35, z, r * .62 * up, -clock * .04, up, PINK); halo(x, y + r * 1.35, z, r * .64 * up, r * .012, up); halo(x, y + r * 1.35, z, r * .27 * up, r * .008, up * .8);
        dot(x, cy + r * .12, z, r * 1.25 * core, r * 1.05 * core, WHITE, core * hot * .9); dot(x, cy, z, r * 2.6 * big, r * 2.6 * big, DEEP, .6 * a * (1 - .5 * gone));
        double wide = out(boom, boom + 9) * (1 - k(leave - 12, life - 6)); pillar(x, y, z, r * .15 * wide, Math.min(90, r * 9) * out(boom, boom + 6), wide);
        double flash = 1 - k(boom, boom + 9); dot(x, cy, z, r * 5 * flash, r * .22 * flash, WHITE, flash * hot); // one flat line of light through everything
        for (int i = 0; i < 3; i++) { double q = clamp((t - boom - i * 5) / (22 + i * 6)), e = 1 - (1 - q) * (1 - q) * (1 - q); if (q > 0 && q < 1) { ring(x, y + .12, z, r * (.3 + (1.7 + .25 * i) * e), r * (.13 - .03 * i) * (1 - q) + .05, i == 1 ? LILAC : VIOLET, (1 - q) * .95); } }
        for (int i = 0; i < 2; i++) { double q = out(boom + 2 + i * 3, grown + 6) * a, g = clock * (i == 0 ? .05 : -.07), tilt = .35 + .4 * i, rr = r * (1.12 + .13 * i) * q; if (q < .05) continue; // two thin orbits
            thread(s -> { double w = s * Math.PI * 2, ox = Math.cos(w) * rr, oz = Math.sin(w) * rr, oy = ox * Math.sin(tilt); ox *= Math.cos(tilt); return p(x + ox * Math.cos(g) - oz * Math.sin(g), cy + r * .15 + oy, z + ox * Math.sin(g) + oz * Math.cos(g)); }, s -> q * (.25 + .75 * Math.pow(.5 + .5 * Math.sin(s * 12.57 + clock * .3), 3)), 60, .02 + r * .006, LILAC); }
        rays(70, x, cy, z, r * .3, r * 2.1, boom, 26, .02 + r * .008, 1);
        for (int i = 0, n = many(60); i < n; i++) { double q = clamp((t - boom - 4 - rnd(i, 31) * 16) / 44); if (q <= 0 || q >= 1) continue; double g = rnd(i, 32) * 6.283 + q, d = r * (.25 + .85 * rnd(i, 33)), s = .05 + r * .012 * rnd(i, 34); dot(x + Math.cos(g) * d, y + .2 + q * r * (.5 + 1.1 * rnd(i, 35)), z + Math.sin(g) * d, s, s, i % 2 == 0 ? LILAC : VIOLET, Math.sin(Math.PI * q)); }
    }
    private void cocoon(Circuit floor) {
        double g = held(), beat = .5 + .5 * Math.sin(clock * .09);
        veil(hx, hy, hz, 8, .5 * g); crawl(floor, .5 + 6 * ease(clock / 40), 0, -1, g * (.6 + .4 * beat), .024);
        spiral(hx, hy, hz, 1.45, 2.9, many(8), .7, .035, .018, g * .8, .55); runes(hx, hy + .08, hz, 2 + .06 * beat, clock * .02, g * (.6 + .3 * beat), VIOLET); climb(hx, hy, hz, 3, 6, 16, 7 * ease(clock / 40), 0, g * .7, .018); motes(22, 3, hx, hy + 1.2, hz, 60, .02, g * .8);
    }
    private void rise(Circuit floor) {
        double a = 1 - k(30, 47), b = out(3, 9) * a;
        veil(hx, hy, hz, 16, .6 * a); crawl(floor, 14 * out(2, 22), 15 * into(26, 48), 2, 1, .036); ball(hx, hy + 1, hz, 3 * out(3, 12), VIOLET, a * (1 - k(8, 22)), .6 * (1 - k(8, 22)), 0, clock * .02);
        pillar(hx, hy, hz, .42 * b, 38 * out(3, 9), b); runes(hx, hy + .08, hz, 4 * out(1, 8), clock * .04, a, VIOLET); climb(hx, hy, hz, 4.2, 12, 34, 13 * out(3, 20), 0, a, .028); burn(hx, hy, hz, 2.6, 1.6 * b, 60, b); { double q = out(8, 16) * a; halo(hx, hy + 3.7, hz, 1.8 * q, .06, q); } spiral(hx, hy, hz, 1.6, 5, many(9), 1, .2, .03, b, .4); rays(40, hx, hy + 1, hz, .5, 8, 3, 22, .05, 1); for (int i = 0; i < 2; i++) { double q = clamp((t - 4 - i * 6) / 20); if (q > 0 && q < 1) ring(hx, hy + .1, hz, 9 * (1 - (1 - q) * (1 - q)), .6 * (1 - q) + .05, i == 0 ? LILAC : VIOLET, 1 - q); }
    }
    private void hush(Circuit floor) {
        double left = 1 - k(4, 22), s = k(12, 22) * (1 - k(24, 33)), y = hy + hh * .62;
        veil(hx, hy, hz, 8, .45 * (1 - k(16, 33))); crawl(floor, .3 + 8 * left, 0, -3, .4 + .6 * left, .026); spiral(hx, hy, hz, 1.8 * left + .1, 2.4, many(6), .8, .3, .02, left, .6); ring(hx, hy + .08, hz, 5 * left, .10, LILAC, left);
        dot(hx, y, hz, .8 * s, .8 * s, LILAC, s); dot(hx, y, hz, 2.4 * s, .06, WHITE, s);
    }
    private void latent(Circuit floor) {
        double g = k(0, 5) * (1 - k(22, 33)); crawl(floor, 7 * out(0, 14), 8 * into(18, 33), 2, 1, .028); spiral(hx, hy, hz, .85, 3, many(9), .55, .22, .026, g, .3); flat(GlowMesh.LIGHT, DOT, hx, hy + .06, hz, 2.6, VIOLET, .7 * g); dot(hx, hy + hh * .5, hz, 1.3, 1.9, DEEP, .55 * g);
        for (int s = -1; s <= 1; s += 2) { double ex = hx + fx * .33 - fz * .11 * s, ez = hz + fz * .33 + fx * .11 * s, y = hy + hh * .9; dot(ex, y, ez, .30 * g, .05 * g, WHITE, g); }
    }
    private void arms() {
        double up = k(0, 15), g = k(0, 4) * (1 - k(16, 23)), y = hy + hh * up; ring(hx, y, hz, .62, .10, LILAC, g); ring(hx, y, hz, .62, .30, DEEP, g); spiral(hx, hy, hz, .7, hh, many(5), 1.1, .25, .018, g, .1);
        double sx = hx + fx * .35 - fz * .42, sz = hz + fz * .35 + fx * .42, l = 1.7 * out(9, 15), a = k(8, 12) * (1 - k(16, 23)); beam(STREAK, p(sx, hy + .7, sz), p(sx + fx * l * .5, hy + .7 + l, sz + fz * l * .5), .13, LILAC, a, a);
    }
    private void cut() {
        double sx = hx + fx * .4, sy = hy + hh * .72, sz = hz + fz * .4, go = out(0, 3), back = into(4, 13), a = 1 - k(5, 13), dx = tx - sx, dy = ty - sy, dz = tz - sz;
        double[] A = p(sx + dx * back * .8, sy + dy * back * .8, sz + dz * back * .8), B = p(sx + dx * go, sy + dy * go, sz + dz * go); beam(STREAK, A, B, .55 * a, DEEP, a, a); beam(STREAK, A, B, .20 * a, LILAC, a, a); beam(STREAK, A, B, .06, WHITE, a, a);
        double l = Math.hypot(dx, dz) + 1e-6, nx = -dz / l, nz = dx / l; // and a wide thin arc where it ends
        thread(q -> { double w = (q - .5) * 2.4, e = Math.cos(w); return p(sx + dx * go + nx * Math.sin(w) * 1.7 - dx / l * (1 - e) * 1.7, sy + dy * go + Math.sin(w) * .5, sz + dz * go + nz * Math.sin(w) * 1.7 - dz / l * (1 - e) * 1.7); }, q -> a * Math.sin(Math.PI * q), 22, .05, LILAC);
    }

    /** Light in the middle does not blind the one who stands in it: a quarter of it close by, all of it from outside. */
    private double away(double x, double y, double z, double r) { double d = Math.sqrt((x - camX) * (x - camX) + (y - camY) * (y - camY) + (z - camZ) * (z - camZ)); return .22 + .78 * ease((d - r * .35) / (r * .9)); }

    // ---- the box ----
    private void lines(Circuit floor, double come, double a) { if (floor != null) crawl(floor, (floor.reach + 1) * come, 0, 1, a, .05); }

    /** Four walls and a roof of circuits. up: how far they stand, roof: how far it has closed, hit: how hard the light beats against them from inside. */
    private void box(double x, double y, double z, double half, double up, double roof, double a, double hit) {
        double h = half * 1.25 * up; if (a < .01 || h < .1) return;
        double[][] c = {p(x - half, y - 1.2, z - half), p(x + half, y - 1.2, z - half), p(x + half, y - 1.2, z + half), p(x - half, y - 1.2, z + half)}; double all = h + 1.2, w = .05 + half * .004;
        for (int i = 0; i < 4; i++) {
            double[] A = c[i], B = c[(i + 1) % 4]; int side = i;
            wall(A, p(B[0] - A[0], 0, B[2] - A[2]), p(0, all, 0), hit > .3 ? PINK : VIOLET, (u, v) -> { double run = Math.pow(.5 + .5 * Math.sin(v * all * .42 - clock * .30 + side * 1.9 + Math.sin(u * 9) * .9), 6), top = Math.exp(-(1 - v) * all / 1.6) * (1 - roof * .6), far = Math.hypot((u - .5) * 2, v * 1.2 - .25), beat = hit * (.10 + .55 * Math.sin(far * 9 - clock * .8)); return a * (.17 + .55 * run + .6 * top * (up < 1 ? 1 : .3) + Math.max(0, beat) + hit * .12 * Math.max(0, 1 - far)); });
            edge(A, p(A[0], A[1] + all, A[2]), w, LILAC, a); edge(p(A[0], y + h, A[2]), p(B[0], y + h, B[2]), w, LILAC, a); edge(p(A[0], y + .12, A[2]), p(B[0], y + .12, B[2]), w, VIOLET, a * .9);
            dot(A[0], y + h, A[2], .9, .9, LILAC, a); dot(A[0], y + .2, A[2], .9, .9, VIOLET, a);
        }
        if (roof > .01) wall(p(x - half, y + h, z - half), p(half * 2, 0, 0), p(0, 0, half * 2), hit > .3 ? PINK : VIOLET, (u, v) -> { double rim = 2 * Math.min(Math.min(u, 1 - u), Math.min(v, 1 - v)); return rim > roof * 1.02 ? 0 : a * (.16 + .7 * Math.exp(-(roof - rim) * 7) * (1 - roof * .7) + .4 * Math.pow(.5 + .5 * Math.sin(rim * 11 + clock * .25), 6) + hit * Math.max(0, .1 + .4 * Math.sin(rim * 8 - clock * .7))); });
        double seal = roof * a; runes(x, y + h - .15, z, half * .8 * roof, clock * .015, seal, PINK); runes(x, y + .1, z, half * .82 * up, -clock * .012, a * .9, VIOLET);
    }

    /** All of an Atomic, and not one bit of it gets out. */
    private void boxed(Circuit floor) {
        double boom = 16, leave = 70, a = 1 - k(leave, life - 1), burst = out(boom, 30), rage = burst * (1 - k(leave - 8, leave + 14)), high = R * 1.25, before = k(1, boom - 1) * (1 - k(boom, boom + 3)), hot = (calm ? .5 : 1) * away(tx, ty + 1, tz, R);
        veil(tx, ty, tz, R + 30, .66 * k(0, 12) * (1 - k(leave, life - 4)));
        lines(floor, 1, a); box(tx, ty, tz, R, 1, 1, 1 - k(leave + 6, life - 1), rage * (.75 + .25 * Math.sin(clock * 1.1)));
        dot(tx, ty + 1, tz, .3 + 1.2 * before, .3 + 1.2 * before, LILAC, before); dot(tx, ty + 1, tz, R * .9 * before, .12, WHITE, before);
        if (t < boom) { for (int i = 0; i < 4; i++) { double q = clamp((t - i * 2.4) / (boom - 6)); ring(tx, ty + .15, tz, R * (1 - q), .10, LILAC, q * (1 - q) * 3.4); } spiral(tx, ty, tz, R * .5 * (1 - ease(t / boom)) + .2, R * .7, many(7), .7, .25, .05, before, .8); return; }
        double cy = ty + 1; Wall held = (nx, ny, nz) -> Math.min(Math.min((R - .25) / Math.max(1e-6, Math.abs(nx)), (R - .25) / Math.max(1e-6, Math.abs(nz))), (ny > 0 ? high - 1.3 : 1.2) / Math.max(1e-6, Math.abs(ny)));
        double size = R * 1.9 * burst; ball(tx, cy, tz, size, VIOLET, .22 * rage, .34 * rage, .05 * rage, clock * .02, held); ball(tx, cy, tz, size * .72, PINK, .20 * rage, .30 * rage, .03 * rage, -clock * .03, held); ball(tx, cy, tz, size * .42, LILAC, .30 * rage, .30 * rage, .05 * rage, clock * .05, held);
        double core = burst * (1 - k(leave - 30, leave)); dot(tx, cy + R * .15, tz, R * .85 * core, R * .75 * core, WHITE, core * hot * .8); dot(tx, cy, tz, R * 1.7 * burst, R * 1.4 * burst, DEEP, .40 * rage);
        burn(tx, ty, tz, R * .92, R * .5 * rage, 90, rage * .45); burn(tx, ty, tz, R * .45, R * .9 * core, 50, core * .5); pillar(tx, ty, tz, R * .12 * core, high * burst, core * hot);
        for (int i = 0, n = many(16); i < n; i++) { double q = rnd(i, 81) * 6.283 + clock * .01, d = R * (.25 + .6 * rnd(i, 82)), beat = Math.pow(.5 + .5 * Math.sin(clock * (.4 + .4 * rnd(i, 83)) + i * 2), 3) * rage; beam(LINE, p(tx + Math.cos(q) * d, ty, tz + Math.sin(q) * d), p(tx + Math.cos(q) * d, ty + high, tz + Math.sin(q) * d), .10 + R * .016 * rnd(i, 84), i % 2 == 0 ? PINK : LILAC, beat, beat); } // lances between floor and roof
        for (int i = 0; i < 4; i++) { double q = clamp((t - boom - i * 9) / 16), e = 1 - (1 - q) * (1 - q); if (q > 0 && q < 1) ring(tx, ty + .15, tz, R * .98 * e, R * .08 * (1 - q) + .05, i % 2 == 0 ? LILAC : PINK, 1 - q); }
        double flash = 1 - k(boom, boom + 8); dot(tx, cy, tz, R * 1.9 * flash, R * .16 * flash, WHITE, flash * hot);
        for (int i = 0, n = many(90); i < n; i++) { double q = clamp((t - leave + 4 - rnd(i, 91) * 8) / 24); if (q <= 0 || q >= 1) continue; int s = (int) (rnd(i, 92) * 4); double u = (rnd(i, 93) * 2 - 1) * R, v = rnd(i, 94) * high, px = s < 2 ? u : s == 2 ? R : -R, pz = s < 2 ? s == 0 ? R : -R : u; double g = .12 + .2 * rnd(i, 95); beam(STREAK, p(tx + px, ty + v + q * 3, tz + pz), p(tx + px, ty + v + q * 3 + g * 3, tz + pz), g * .5, i % 2 == 0 ? LILAC : VIOLET, Math.sin(Math.PI * q), Math.sin(Math.PI * q)); } // the walls come apart upward
    }

    // ---- the land ----
    private static final double OPENS = 26, GROWS = 200;
    /** How far the pillar has come, in blocks. t: ticks since its own part of the picture began. */
    public static double pillar(double t, double r) { return t < OPENS ? 0 : r * ShadowRules.front(Strike.BIOME, (t - OPENS) / GROWS); }

    /** Nothing holds it back: a hair of light into the sky, and then it gets bigger, and bigger, and bigger. The earth goes out of its way. */
    private void biome(Circuit floor) {
        double q = clamp((t - OPENS) / GROWS), front = pillar(t, R), leave = OPENS + GROWS + 44, gone = k(leave, life - 2), a = 1 - gone, before = k(1, OPENS - 2) * (1 - k(OPENS, OPENS + 6)), near = Math.hypot(camX - tx, camZ - tz), inside = clamp((front - near) / (R * .08 + 2)), hot = (calm ? .5 : 1) * (1 - .72 * inside), push = clamp((pillar(t + 1, R) - front) / (R * .012));
        veil(tx, ty, tz, R + 260, (.80 - .30 * inside) * k(0, 18) * (1 - k(leave + 6, life)));
        if (floor != null) crawl(floor, floor.reach * (.30 * ease(t / OPENS) + .70 * clamp((front + R * .12) / R)) + 1, (floor.reach + 4) * into(leave + 30, life), 2, 1, .06 + R * .0024);
        dot(tx, ty + 1.2, tz, .5 + 2.2 * before, .5 + 2.2 * before, LILAC, before); dot(tx, ty + 1.2, tz, R * .45 * before, .25, WHITE, before); double hair = ease((t - 12) / 12) * (1 - k(OPENS + 20, OPENS + 60)); beam(LINE, p(tx, ty, tz), p(tx, ty + 340, tz), .12 + .5 * k(OPENS - 4, OPENS + 6), LILAC, hair, hair * .5); beam(LINE, p(tx, ty, tz), p(tx, ty + 340, tz), .05 + .2 * k(OPENS - 4, OPENS + 6), WHITE, hair, hair * .5);
        if (t < OPENS) { for (int i = 0; i < 5; i++) { double e = clamp((t - i * 3) / (OPENS - 10)); ring(tx, ty + .4, tz, R * .7 * (1 - e) * (1 - e * .3), .3 + R * .004, i % 2 == 0 ? LILAC : VIOLET, e * (1 - e) * 3.6); } return; }
        double h = 360, up = clock * .035; tube(tx, ty - 8, tz, front, h, PINK, PLASMA, .95 * a, .62 * a, .05 * a, up, clock * .004); tube(tx, ty - 8, tz, front * .90, h, VIOLET, PLASMA, .55 * a, .70 * a, .06 * a, up * 1.5, -clock * .007); tube(tx, ty - 8, tz, front * .72, h, DEEP, PANEL, .30 * a, .85 * a, .04 * a, up * .8, clock * .010); tube(tx, ty - 8, tz, front * .42, h, LILAC, PLASMA, .45 * a, .55 * a, .10 * a * hot, up * 2.4, -clock * .014);
        double core = a * (.65 + .35 * Math.sin(clock * .7)); beam(LINE, p(tx, ty - 6, tz), p(tx, ty + h, tz), front * .55 + .6, VIOLET, core * hot, core * hot * .4); beam(LINE, p(tx, ty - 6, tz), p(tx, ty + h, tz), front * .22 + .4, WHITE, core * hot, core * hot * .5); dot(tx, ty + front * .10, tz, front * 1.5 + 3, front * .55 + 3, WHITE, .75 * core * hot); dot(tx, ty, tz, front * 2.4, front * 1.1, VIOLET, .5 * a);
        // the foot of it, where it eats into the land
        burn(tx, ty, tz, front, front * .10 + 3 + 5 * push, 150, a); burn(tx, ty, tz, front * .97, front * .20 + 4, 70, a * .7); wave(tx, ty, tz, front, (1.2 + R * .055) * push * a + .4 * a * (1 - q), 3 + R * .07, a * clamp(push * 1.6)); for (int i = 0, n = many(64); i < n; i++) { double g = i * 6.2832 / n + rnd(i, 71), w = front * (1.02 + .09 * rnd(i, 72)), z = (R * .035 + front * .05) * (.6 + .8 * rnd(i, 73)); dot(tx + Math.cos(g) * w, ty + z * .45, tz + Math.sin(g) * w, z * 1.5, z, i % 3 == 0 ? 0xB58CC8 : 0x6A4C8E, .20 * a * (.4 + push)); }
        // Optional cosmetic fragments only; terrain uses direct state conversion, never item drops.
        if (cosmeticDebris) for (int i = 0, n = many(170); i < n; i++) { double at = .06 + .94 * Math.sqrt(rnd(i, 81)), lift = born(at), e = t - lift; if (e < 0 || e > 70) continue; double g = rnd(i, 82) * 6.2832, v = (.35 + .8 * rnd(i, 83)) * (.5 + R / 130), w = (.55 + .9 * rnd(i, 84)) * (.6 + R / 150), d = R * at + 1 + v * e, y = ty + w * e - .022 * e * e; if (y < ty - 6) continue; block(tx + Math.cos(g) * d, y, tz + Math.sin(g) * d, (.5 + 2.1 * rnd(i, 85) * rnd(i, 86)) * (.6 + R / 160), e * .12 * (rnd(i, 87) - .5) * 4, e * .1 * rnd(i, 88) * 3, EARTH[i % EARTH.length], 1 - clamp((e - 54) / 16)); }
        // three times it tears further, and each time a ring runs over the land and one through the sky
        for (int i = 0; i < 3; i++) { double at = OPENS + GROWS * ShadowRules.SURGE[i], e = clamp((t - at) / (40 + 14 * i)), o = 1 - (1 - e) * (1 - e) * (1 - e), far = R * (.34 + .55 * i); if (e <= 0 || e >= 1) continue; ring(tx, ty + .8, tz, far * (.12 + 1.15 * o), R * .06 * (1 - e) + .3, LILAC, (1 - e) * .95); halo(tx, ty + 34 + 30 * i, tz, far * (.1 + 1.0 * o), .4 + R * .006 * (1 - e), (1 - e) * .9); double flash = 1 - ease((t - at) / 12); dot(tx, ty + 3, tz, far * 3.2 * flash, far * .10 * flash, WHITE, flash * hot); dot(tx, ty + 3, tz, far * 1.6 * flash, far * 1.2 * flash, PINK, flash * hot * .5); rays(46, tx, ty, tz, far * .2, far * 1.7, at, 50, .10 + R * .006, 1); }
        for (int i = 0; i < 3; i++) { double e = ease((t - OPENS - 24 - i * 46) / 40) * a, y = ty + 46 + 44 * i + R * .2; runes(tx, y, tz, (front * 1.12 + 6 + 5 * i) * e, (i % 2 == 0 ? 1 : -1) * clock * .012, e, i == 1 ? PINK : VIOLET); halo(tx, y, tz, (front * 1.18 + 7 + 5 * i) * e, .22 + R * .003, e); }
        for (int i = 0, n = many(130); i < n; i++) { double e = clamp((t - leave + 30 - rnd(i, 31) * 50) / 80); if (e <= 0 || e >= 1) continue; double g = rnd(i, 32) * 6.283 + e, d = R * Math.sqrt(rnd(i, 33)) * .95, w = .12 + R * .004 * rnd(i, 34); dot(tx + Math.cos(g) * d, ty - R * .1 + e * R * (.2 + .4 * rnd(i, 35)), tz + Math.sin(g) * d, w, w, i % 2 == 0 ? LILAC : VIOLET, Math.sin(Math.PI * e)); }
    }
    /** When the edge gets to that part of its way. */
    private double born(double part) { double lo = 0, hi = 1; for (int i = 0; i < 12; i++) { double m = (lo + hi) / 2; if (ShadowRules.front(Strike.BIOME, m) < part) lo = m; else hi = m; } return OPENS + GROWS * hi; }

    /** The same light, turned to healing: soft, no edge to it, and it stays a while. */
    private void mend(Circuit floor) {
        double boom = 12, front = R * out(boom, 30), a = 1 - k(36, life - 1), before = k(0, boom - 1) * (1 - k(boom, boom + 4));
        crawl(floor, floor == null ? 0 : floor.reach * (.3 * ease(t / boom) + .7 * out(boom, 30)), floor == null ? 0 : (floor.reach + 2) * into(40, life), 1, .9 * a + .1, .045);
        dot(tx, ty + 1, tz, .3 + before, .3 + before, WHITE, before); ball(tx, ty, tz, front, LILAC, .55 * a, .16 * a, .05 * a, clock * .008); runes(tx, ty + .1, tz, R * .7 * out(3, 16), clock * .02, a, LILAC); halo(tx, ty + 3.4 + k(12, 40), tz, 2.2 * out(8, 18), .07, a * k(6, 14), recoveryRingColor, recoveryRingColor);
        for (int i = 0; i < 3; i++) { double q = clamp((t - boom - i * 7) / 24); if (q > 0 && q < 1) ring(tx, ty + .15, tz, R * (1 - (1 - q) * (1 - q)), .5 * (1 - q) + .06, i == 1 ? WHITE : LILAC, (1 - q) * .8); }
        for (int i = 0, n = many(120); i < n; i++) { double q = clamp((t - boom - rnd(i, 31) * 22) / 30); if (q <= 0 || q >= 1) continue; double g = rnd(i, 32) * 6.283 + q * .8, d = R * Math.sqrt(rnd(i, 33)), s = .05 + .09 * rnd(i, 34), x = tx + Math.cos(g) * d, z = tz + Math.sin(g) * d, y = ty + .2 + q * (2 + 3 * rnd(i, 35)), f = Math.sin(Math.PI * q); dot(x, y, z, s * 1.6, s * 1.6, i % 3 == 0 ? WHITE : LILAC, f); beam(STREAK, p(x, y - .5 * f, z), p(x, y + .5 * f, z), .035, LILAC, f * .7, f * .7); }
    }

    // ---- the blade ----
    /** Three turns of a blade that is many times longer than it should be. */
    private void whirl() {
        double turn = Math.atan2(fz, fx) + t / 13 * Math.PI * 5, g = k(0, 2) * (1 - k(13, 20)), y = hy + hh * .55; int n = many(46);
        for (int i = 0; i < n; i++) {
            double q0 = i / (double) n, q1 = (i + 1.0) / n, w0 = turn - q0 * 4.4, w1 = turn - q1 * 4.4, b0 = Math.pow(1 - q0, 1.7) * g, b1 = Math.pow(1 - q1, 1.7) * g, l0 = Math.sin(w0 * .5) * .5, l1 = Math.sin(w1 * .5) * .5, in = .9;
            double[] A = p(hx + Math.cos(w0) * in, y + l0 * .15, hz + Math.sin(w0) * in), B = p(hx + Math.cos(w0) * R, y + l0, hz + Math.sin(w0) * R), C = p(hx + Math.cos(w1) * R, y + l1, hz + Math.sin(w1) * R), D = p(hx + Math.cos(w1) * in, y + l1 * .15, hz + Math.sin(w1) * in);
            slime(A, B, C, D, SLIME, b0 * .55, b1 * .55); int far0 = color(LILAC, b0 * .55), far1 = color(LILAC, b1 * .55), no = color(DEEP, .02); quad(GlowMesh.LIGHT, FULL, A, B, C, D, 0, 1, no, far0, far1, no);
            beam(LINE, B, C, .13, LILAC, b0, b1); beam(LINE, B, C, .04, WHITE, b0, b1); double[] E = lerp(A, B, .62), F = lerp(D, C, .62); beam(LINE, E, F, .06, VIOLET, b0 * .8, b1 * .8);
        }
        double[] hand = p(hx + Math.cos(turn) * .5, y, hz + Math.sin(turn) * .5), tip = p(hx + Math.cos(turn) * (R + .2), y + Math.sin(turn * .5) * .5, hz + Math.sin(turn) * (R + .2)); link(hand, tip, .09, .03, 0, g); edge(hand, tip, .035, LILAC, g); ring(hx, hy + .08, hz, R * out(0, 13), .16, VIOLET, g * .7);
    }
    private void bullet() {
        double sx = hx + fx * .45 - fz * .35, sy = hy + hh * .74, sz = hz + fz * .45 + fx * .35, go = clamp(t / 1.6), from = clamp((t - .8) / 3.4), a = 1 - k(3, 7); double[] S = p(sx, sy, sz), T = p(tx, ty, tz), A = lerp(S, T, from), B = lerp(S, T, go);
        beam(STREAK, A, B, .14, VIOLET, a, a); beam(LINE, lerp(A, B, .6), B, .045, WHITE, 0, a); dot(sx, sy, sz, .5 * a, .5 * a, LILAC, a * .8); double hit = clamp((t - 1.4) / 5); if (hit > 0) for (int i = 0; i < 7; i++) { double g = rnd(i, 22) * 6.283, up = rnd(i, 23) * 1.6 - .5, d = .9 * hit; dot(tx + Math.cos(g) * d, ty + up * d - hit * hit * .4, tz + Math.sin(g) * d, .10 * (1 - hit), .10 * (1 - hit), i % 2 == 0 ? LILAC : VIOLET, 1 - hit); }
        dot(tx, ty, tz, .8 * (1 - hit), .8 * (1 - hit), LILAC, (1 - hit) * k(1, 2));
    }

    /** points: for every victim its middle, and its middle moved by its width and height. */
    private void chains(double[] q) {
        double come = out(0, 7), g = 1 - k(life - 7, life);
        for (int i = 0; i + 5 < q.length; i += 6) {
            double x = q[i], y = q[i + 1], z = q[i + 2], w = Math.max(.5, q[i + 3] - x), h = Math.max(.7, q[i + 4] - y), floor = y - h / 2, pull = .02 * Math.sin(clock * 1.7 + i);
            for (int j = 0; j < 5; j++) { double d = rnd(i * 7 + j, 3) * .9 + j * 1.2566, far = w * .5 + 1.5 + rnd(i * 7 + j, 4), gx = x + Math.cos(d) * far, gz = z + Math.sin(d) * far, high = floor + h * (.25 + .6 * rnd(i * 7 + j, 5)); chain(p(gx, floor - .15, gz), p(x + Math.cos(d + .7) * w * .42, high + pull, z + Math.sin(d + .7) * w * .42), come, .13 + w * .035, g); flat(GlowMesh.LIGHT, NODE, gx, floor + .06, gz, .75 * come, VIOLET, g); dot(gx, floor + .1, gz, .5, .3, LILAC, g * (1 - k(2, 12))); }
            for (int e = 0; e < 2; e++) { double cy = floor + h * (.36 + .32 * e), rad = w * .62 + .06, shut = out(4 + e * 2, 10 + e * 2); int n = 12; for (int j = 0; j < n * shut; j++) { double a0 = j * 6.2832 / n, a1 = a0 + 6.2832 / n * 1.15, tilt = .16 * (e == 0 ? 1 : -1); link(p(x + Math.cos(a0) * rad, cy + Math.cos(a0) * tilt, z + Math.sin(a0) * rad), p(x + Math.cos(a1) * rad, cy + Math.cos(a1) * tilt, z + Math.sin(a1) * rad), .06 + w * .02, .025, j & 1, g); } ring(x, cy, z, rad, .10, VIOLET, g * shut * (.5 + .3 * Math.sin(clock * .3))); }
            flat(GlowMesh.LIGHT, DOT, x, floor + .07, z, w + 2, DEEP, .8 * g * come); if (t < 14) ring(x, floor + .1, z, (w + 2) * (1 - k(0, 9)), .1, LILAC, (1 - k(6, 14)));
        }
    }

    /** A ball of threads that gets smaller and smaller, and then it shuts. */
    private void threads(double[] q) {
        double small = q.length > 0 ? Math.max(.8, q[0] - tx) : 1.4, r = R + (small - R) * clamp(t / 56), shut = k(58, 61), a = k(0, 5) * (1 - k(60, 68)); r *= 1 - .85 * shut; int n = 16; double rr = r;
        veil(tx, ty, tz, 14, .35 * a);
        for (int i = 0; i < n; i++) { // rings through both poles of a tilted axis, each its own
            double ax = rnd(i, 61) * 6.283, tilt = Math.acos(1 - 2 * (i + .5) / n), spin = clock * (.015 + .02 * rnd(i, 62)) * (i % 2 == 0 ? 1 : -1), ux0 = Math.cos(ax + spin), uz0 = Math.sin(ax + spin), vx = -uz0 * Math.cos(tilt), vy = Math.sin(tilt), vz = ux0 * Math.cos(tilt); int e = i; double come = ease((t - i * .25) / 7);
            thread(s -> { double w = s * 6.2832 * come + e, c = Math.cos(w) * rr, d = Math.sin(w) * rr; return p(tx + ux0 * c + vx * d, ty + vy * d, tz + uz0 * c + vz * d); }, s -> a * (.42 + .58 * Math.pow(.5 + .5 * Math.sin(s * 12.57 - clock * .5 + e), 5)), 30, .020 + R * .0018, i % 3 == 0 ? LILAC : VIOLET);
        }
        for (int i = 0; i < 7; i++) { double cut = (t - 7 - i * 8) / 5; if (cut <= 0 || cut >= 1) continue; double g = rnd(i, 71) * 6.283, up = rnd(i, 72) - .5, c = 1 - Math.abs(cut * 2 - 1); beam(STREAK, p(tx + Math.cos(g) * r, ty + up * r, tz + Math.sin(g) * r), p(tx - Math.cos(g) * r, ty - up * r, tz - Math.sin(g) * r), .16 * c, WHITE, c, c); } // every time it cuts
        double snap = k(58, 60) * (1 - k(61, 71)); dot(tx, ty, tz, 3.2 * snap, 3.2 * snap, LILAC, snap); dot(tx, ty, tz, 7 * snap, .14, WHITE, snap); rays(34, tx, ty, tz, .3, 5, 59, 12, .04, 1); if (t > 59) ring(tx, ty, tz, 6 * out(59, 70), .3 * (1 - k(59, 71)), LILAC, 1 - k(59, 71));
        flat(GlowMesh.LIGHT, DOT, tx, ty - .9, tz, r * .9, DEEP, .6 * a);
    }

    /** Nine of them leave the blade, each on its own way, with a head, a mane of light and a body of slime. */
    private void dragons(double[] q) {
        double sx = hx + fx * .5, sy = hy + hh * .8, sz = hz + fz * .5, rx0 = -fz, rz0 = fx; veil(hx, hy, hz, 14, .4 * k(0, 5) * (1 - k(26, life)));
        for (int i = 0; i < 9 && i * 3 + 2 < q.length; i++) {
            double hit = 8 + i * 2, a = 1 - k(hit + 3, hit + 12), g = clamp((t - (hit - 8) * .55) / (hit - (hit - 8) * .55)), side = (i - 4) / 4.0, X = q[i * 3], Y = q[i * 3 + 1], Z = q[i * 3 + 2], wide = 2.2 + 1.8 * rnd(i, 3), lift = 1.2 + 2.6 * (1 - Math.abs(side)) * rnd(i, 4) + .8; int e = i; if (g <= 0) continue;
            Way way = s -> { double b = Math.sin(Math.PI * s), wave = Math.sin(s * 11 + e * 1.7 - clock * .35) * .22 * b; return p(sx + (X - sx) * s + rx0 * (side * wide * b + wave), sy + (Y - sy) * s + lift * b * (.6 + .4 * Math.cos(s * 3)) + wave * .7, sz + (Z - sz) * s + rz0 * (side * wide * b + wave)); };
            double head = ease(g), tail = Math.max(0, head - .62 + .62 * into(hit, hit + 9)); int n = 20; double[] A = way.at(tail);
            for (int j = 1; j <= n; j++) { double s = tail + (head - tail) * j / n, k = j / (double) n, w = .05 + .20 * Math.pow(k, .8); double[] B = way.at(s); link(A, B, w * .8, w * .45, 0, a * (.35 + .6 * k)); beam(LINE, A, B, w * 2.6, i % 3 == 0 ? PINK : VIOLET, a * k * .8, a * k * .8); beam(LINE, A, B, w * .35, WHITE, a * k, a * k); A = B; }
            if (t < hit + 2) { double[] B = way.at(Math.min(1, head + .03)), C = way.at(Math.max(0, head - .05)); double dx = B[0] - C[0], dy = B[1] - C[1], dz = B[2] - C[2], l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6; dx /= l; dy /= l; dz /= l; double nx = -dz, nz = dx, nl = Math.hypot(nx, nz) + 1e-6; nx /= nl; nz /= nl; double[] H = A, M = p(H[0] + dx * .55, H[1] + dy * .55, H[2] + dz * .55); // jaws, horns, eyes
                link(H, p(M[0], M[1] + .10, M[2]), .20, .09, 0, a); link(H, p(M[0], M[1] - .16, M[2]), .15, .05, 0, a); for (int s = -1; s <= 1; s += 2) { double[] R0 = p(H[0] + nx * .14 * s, H[1] + .10, H[2] + nz * .14 * s); beam(STREAK, R0, p(R0[0] - dx * .7 + nx * .22 * s, R0[1] - dy * .7 + .34, R0[2] - dz * .7 + nz * .22 * s), .05, LILAC, a, a); dot(H[0] + dx * .2 + nx * .15 * s, H[1] + dy * .2 + .10, H[2] + dz * .2 + nz * .15 * s, .13, .09, WHITE, a); } dot(H[0], H[1], H[2], .8, .8, VIOLET, a * .7); }
            double bite = clamp((t - hit) / 8); if (bite > 0 && bite < 1) { double b = 1 - bite, u = rnd(i, 6) * 3.1416, l = 1.7 * out(hit, hit + 4); for (int s = 0; s < 3; s++) { double o = (s - 1) * .32; beam(STREAK, p(X + rx0 * (Math.cos(u) * l + o), Y + Math.sin(u) * l + o, Z + rz0 * (Math.cos(u) * l + o)), p(X - rx0 * (Math.cos(u) * l - o), Y - Math.sin(u) * l + o, Z - rz0 * (Math.cos(u) * l - o)), .11 * b, s == 1 ? WHITE : LILAC, b, b); } dot(X, Y, Z, 1.6 * b, 1.6 * b, LILAC, b); }
        }
    }

    // ---- the mind ----
    /** radius: how many ticks it lasts. What hangs in the air hangs there where it was when it began. */
    private void slow() {
        double g = Math.min(k(0, 9), 1 - k(life - 16, life)), reach = 24, sx = hx - moveX, sy = hy - moveY, sz = hz - moveZ;
        for (int i = 0; i < 3; i++) { double q = clamp((t - i * 4) / 20); if (q > 0 && q < 1) { ring(sx, sy + .12, sz, reach * (1 - (1 - q) * (1 - q)), .9 * (1 - q) + .06, i == 1 ? LILAC : VIOLET, 1 - q); ball(sx, sy + 1, sz, reach * (1 - (1 - q) * (1 - q)), DEEP, .5 * (1 - q), .25 * (1 - q), 0, .3); } }
        if (mine) veil(hx, hy, hz, 60, .24 * g);
        runes(hx, hy + .08, hz, 1.9, -clock * .006, g * .75, VIOLET); double hand = -clock * .02; bar(hx, hy + .09, hz, hx + Math.cos(hand) * 1.5, hz + Math.sin(hand) * 1.5, .03, WHITE, g); bar(hx, hy + .09, hz, hx + Math.cos(hand * 12) * 1.0, hz + Math.sin(hand * 12) * 1.0, .025, LILAC, g); // a clock that hardly moves
        ring(hx, hy + .1, hz, reach, .12, VIOLET, g * .55);
        for (int i = 0, n = many(170); i < n; i++) { double a = rnd(i, 32) * 6.283, d = reach * Math.sqrt(rnd(i, 33)), y = .3 + 5.5 * rnd(i, 35), s = .03 + .05 * rnd(i, 34), f = g * (.45 + .35 * Math.sin(i * 1.7 + clock * .02)); double x = sx + Math.cos(a) * d, z = sz + Math.sin(a) * d, yy = sy + y + clock * .0015; dot(x, yy, z, s, s, i % 3 == 0 ? WHITE : LILAC, f); if (i % 4 == 0) beam(STREAK, p(x, yy - .28, z), p(x, yy + .28, z), .018, LILAC, f * .8, f * .8); }
    }
    private void image() {
        double g = 1 - k(4, 21); ring(tx, ty + .1, tz, .5 + 1.6 * out(0, 14), .08, LILAC, g); flat(GlowMesh.LIGHT, DOT, tx, ty + .06, tz, 1.4, VIOLET, g * .8);
        for (int i = 0; i < 14; i++) { double a = rnd(i, 1) * 6.283, d = .15 + .4 * rnd(i, 2), up = hh * rnd(i, 3) + t * .03 * rnd(i, 4); beam(STREAK, p(tx + Math.cos(a) * d, ty + up, tz + Math.sin(a) * d), p(tx + Math.cos(a) * d, ty + up + .6, tz + Math.sin(a) * d), .035, i % 2 == 0 ? LILAC : VIOLET, g * .8, g * .8); }
    }
    private void sense(Circuit floor) {
        crawl(floor, 16 * out(0, 14), 17 * into(16, 34), 2, 1, .03); runes(hx, hy + .08, hz, 1.6 * out(0, 8), clock * .05, 1 - k(20, 34), VIOLET);
        for (int i = 0; i < 3; i++) { double q = clamp((t - i * 5) / 28), r = R * q, a = 1 - q; if (q <= 0 || q >= 1) continue; ring(hx, hy + .15, hz, r, .25 + .5 * q, i == 0 ? LILAC : VIOLET, a); Way low = s -> p(hx + Math.cos(s * 6.2832) * r, hy + 1.1, hz + Math.sin(s * 6.2832) * r); double[] A = low.at(0); int n = many(64); for (int j = 1; j <= n; j++) { double[] B = low.at(j / (double) n); int c0 = color(VIOLET, a * .30), c1 = color(DEEP, 0); quad(GlowMesh.LIGHT, FULL, p(A[0], A[1] + 1.6, A[2]), A, B, p(B[0], B[1] + 1.6, B[2]), 0, 1, c1, c0, c0, c1); A = B; } }
    }

    // ---- what stays: the effect on an awakened black slime, and its wings ----
    /** strong: how much of the strength is awake. w, h: the body. eyes: the picture is taken by the one it lies on, who should still see something. floor: null while in the air. */
    public void aura(double x, double y, double z, double w, double h, double strong, boolean slime, boolean eyes, double running, int who, Circuit.Ground floor) {
        if (strong <= .01) return;
        clock = running; seed = who * 7919; double a = Math.min(1, .35 + .65 * strong), beat = .75 + .25 * Math.sin(clock * .11);
        if (floor != null) print(x, y, z, 1.1 + 1.5 * Math.min(1.2, strong), a * (eyes ? .45 : .8), floor);
        flat(GlowMesh.LIGHT, DOT, x, y + .035, z, w * (slime ? 1.25 : 1.9) + .35, DEEP, .75 * a * beat); ring(x, y + .04, z, w * (slime ? .85 : 1.15) + .12 * beat, .035, VIOLET, .55 * a * beat);
        if (eyes) return;
        int veins = 4 + (int) Math.round(8 * Math.min(1, strong)); double rx0 = w * (slime ? .56 : .62) + .03, ry0 = h * (slime ? .52 : .54) + .03, my = y + h * .5;
        for (int i = 0; i < veins; i++) { // light that runs over the body, on a thin shell around it
            double at = rnd(i, 1) * 6.283, tilt = .35 + 1.1 * rnd(i, 2), long0 = 1.5 + 1.6 * rnd(i, 3), shift = clock * (.012 + .014 * rnd(i, 4)) * (i % 2 == 0 ? 1 : -1), run = rnd(i, 5) * 6.28;
            Way way = s -> { double g = at + shift + s * long0, la = Math.sin(s * long0 * 1.3 + run) * tilt, bend = Math.floor(s * 7 + run) % 2 * .05; return p(x + Math.cos(g) * Math.cos(la) * (rx0 + bend * .3), my + Math.sin(la) * ry0, z + Math.sin(g) * Math.cos(la) * (rx0 + bend * .3)); };
            thread(way, s -> a * Math.sin(Math.PI * s) * (.25 + .75 * Math.pow(.5 + .5 * Math.sin(s * 9 - clock * .32 + run), 5)), 12, .011 + .007 * strong, i % 3 == 0 ? LILAC : VIOLET);
        }
        int n = many(4 + (int) (12 * Math.min(1.2, strong))); for (int i = 0; i < n; i++) { double q = (clock / (38 + 20 * rnd(i, 11)) + rnd(i, 12)) % 1, g = rnd(i, 13) * 6.283 + q * 2, d = (w * .55 + .12) * (1 + .5 * q), s = .018 + .022 * rnd(i, 14), up = y + h * (.05 + 1.15 * q), f = a * Math.sin(Math.PI * q); dot(x + Math.cos(g) * d, up, z + Math.sin(g) * d, s * 1.7, s * 1.7, i % 3 == 0 ? PINK : LILAC, f); }
        if (strong >= .9) { double q = (clock % 70) / 26; if (q < 1) { double e = 1 - (1 - q) * (1 - q); ring(x, y + .05, z, w + 1.3 * e, .06 * (1 - q) + .015, LILAC, (1 - q) * .8 * a); } spiral(x, y, z, w * .8 + .1, h * 1.15, 2, .6, .05, .010, .5 * a, .35); }
    }

    /** The ground under them is a circuit that nobody sees until they stand on it: it lies still in the world, only the light moves along. */
    private void print(double x, double y, double z, double r, double a, Circuit.Ground floor) {
        double tile = 4, s = PANEL[2] / 512, pu = PANEL[0] / 512, pv = PANEL[1] / 512; int[] di = {0, 0, 1, 1}, dj = {0, 1, 1, 0};
        for (int i = (int) Math.floor((x - r) * 2); i <= Math.floor((x + r) * 2); i++) for (int j = (int) Math.floor((z - r) * 2); j <= Math.floor((z + r) * 2); j++) {
            double hx = i * .5, hz = j * .5, high = floor.at(hx + .25, y, hz + .25); if (Double.isNaN(high) || Math.abs(high - y) > 1.05 || !m.room(GlowMesh.LIGHT)) continue;
            int any = 0; int[] c = new int[4], dark = new int[4];
            for (int e = 0; e < 4; e++) { double d = Math.hypot(hx + di[e] * .5 - x, hz + dj[e] * .5 - z), g = a * Math.pow(clamp(1 - d / r), .8) * (.45 + .75 * Math.pow(.5 + .5 * Math.sin(d * 3.6 - clock * .16), 3)); c[e] = color(mix(VIOLET, LILAC, g * .6), g); dark[e] = color(0x0B0418, a * .62 * ease(1 - d / r)); any |= c[e] >>> 24; }
            if (any == 0) continue;
            double u = Math.floorMod(i, 8) / 8.0, v = Math.floorMod(j, 8) / 8.0;
            if (m.room(GlowMesh.SOLID)) { for (int e = 0; e < 4; e++) m.corner(GlowMesh.SOLID, e, hx + di[e] * .5 - camX, high + .022 - camY, hz + dj[e] * .5 - camZ, 64 / 512.0, 192 / 512.0, dark[e]); m.done(GlowMesh.SOLID); } // its shadow, so that the light can be seen by day
            for (int e = 0; e < 4; e++) m.corner(GlowMesh.LIGHT, e, hx + di[e] * .5 - camX, high + .03 - camY, hz + dj[e] * .5 - camZ, pu + s * (u + di[e] * .5 / tile), pv + s * (v + dj[e] * .5 / tile), c[e]);
            m.done(GlowMesh.LIGHT);
        }
    }

    /** Two wings of dark slime with light in their veins. yaw: where the back looks away from, in degrees. open: 0 folded, 1 spread. beat: -1 to 1. */
    public void wings(double x, double y, double z, double yaw, double open, double beat, double running, double a) {
        if (open < .02 || a < .02) return;
        clock = running; double f = Math.toRadians(yaw + 90), bx = -Math.cos(f), bz = -Math.sin(f), sx = -bz, sz = bx; // back, and to the side
        for (int side = -1; side <= 1; side += 2) {
            double ox = x + bx * .16 + sx * .12 * side, oy = y + 1.34, oz = z + bz * .16 + sz * .12 * side, raise = .55 + .40 * beat * open, s = side; double[] root = p(ox, oy, oz);
            // the arm goes up and out, five fingers hang from its end
            double wide = 1.05 * open + .12; double[] elbow = p(ox + (sx * s * wide + bx * .30), oy + .55 + .45 * raise * open, oz + (sz * s * wide + bz * .30)); int n = 5; double[][] tip = new double[n + 1][]; tip[0] = null;
            for (int i = 0; i < n; i++) { double q = i / (n - 1.0), len = (2.35 - 1.05 * q) * (.35 + .65 * open), g = (1.02 - 1.75 * q) + .42 * (raise - .55), out = Math.cos(g) * len * (.25 + .75 * open), up = Math.sin(g) * len, back = .28 + .25 * q + .18 * Math.sin(clock * .12 + i); tip[i] = p(elbow[0] + sx * s * out + bx * back, elbow[1] + up - .15 * q, elbow[2] + sz * s * out + bz * back); }
            tip[n] = p(ox + bx * .22, oy - .95, oz + bz * .22);
            for (int i = 0; i < n; i++) { // skin between two fingers, hollow at its lower edge
                double[] A = tip[i], B = tip[i + 1], from = i == n - 1 ? root : elbow, M = lerp(lerp(A, B, .5), elbow, .24); slime(elbow, A, M, elbow, 0x150C2A, .90 * a, .80 * a); slime(from, elbow, M, B, 0x120A24, .90 * a, .80 * a);
                double pulse = .55 + .45 * Math.sin(clock * .16 - i * .9); beam(LINE, elbow, A, .035, VIOLET, a, a * .75); beam(LINE, elbow, A, .011, WHITE, a * pulse, a * pulse * .6); beam(LINE, A, M, .024, LILAC, a * .8, a * .5); beam(LINE, M, B, .024, LILAC, a * .5, a * .8);
                for (int j = 1; j < 3; j++) { double[] u = lerp(elbow, A, j / 3.0), v = lerp(elbow, M, j / 2.6); beam(LINE, u, v, .012, VIOLET, a * pulse * .8, a * .2); }
            }
            link(root, elbow, .055, .045, 0, a); beam(LINE, root, elbow, .05, VIOLET, a, a); beam(LINE, root, elbow, .014, WHITE, a, a); dot(elbow[0], elbow[1], elbow[2], .18, .18, LILAC, a);
        }
    }
}
