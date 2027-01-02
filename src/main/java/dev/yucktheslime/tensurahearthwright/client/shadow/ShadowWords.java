package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;

import java.util.ArrayList;
import java.util.List;

/**
 * The words before an Atomic, and where they stand on the screen at which moment: "I" and "AM" slam in, broken and shaking; for All-Range "the all-range"
 * follows calmly, word by word, as if somebody had to be taught; then everything is cut off and it is quiet; then "atomic", letter by letter, hardly
 * more than a breath. The lettering comes from tools/shadow/make_words.py. No Minecraft in here.
 */
public final class ShadowWords {
    private ShadowWords() {}

    /** The size of the picture with the words. */
    public static final int WIDE = 1024, HIGH = 576;

    /** A part of that picture. x, y: its middle, measured from the middle of the screen in screen heights. size: its height, in screen heights. */
    public record Word(int u, int v, int w, int h, double x, double y, double size, double alpha) {}

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double ease(double v) { v = clamp(v); return v * v * (3 - 2 * v); }

    /** wait: ticks from letting go until it opens. */
    public static List<Word> at(Strike s, double age, double wait) {
        List<Word> out = new ArrayList<>();
        if (s == Strike.WORLD) return world(age, wait);
        if (s == Strike.GALAXY) return galaxy(age, wait);
        if (s == null || wait < ShadowRules.lead(s) + 2) return out;
        double quiet = ShadowRules.silence(s), whisper = ShadowRules.whisper(s);
        boolean lesson = s == Strike.BOX || s == Strike.BIOME;
        if (ShadowRules.speaks(s) && age < quiet + 1) {
            double cut = 1 - clamp(age - quiet), aside = lesson ? ease((age - ShadowRules.range(s) + 6) / 9) : 0, size = .30 * (1 - .36 * aside), up = -.03 - .11 * aside, seen = cut * (1 - .22 * aside);
            slam(out, 0, 256, age - ShadowRules.I, -.33 * (1 - .36 * aside), up, size, seen);
            slam(out, 256, 768, age - ShadowRules.am(s), .10 * (1 - .36 * aside), up, size, seen);
            if (lesson && age > ShadowRules.range(s)) { // the, all, range: each comes in while it is said
                double q = age - ShadowRules.range(s), come = .31 * ease(q / 11) + .255 * ease((q - 14) / 15) + .435 * ease((q - 32) / 17);
                int w = (int) Math.round(1024 * come);
                double high = .125, aspect = 1024 / 128.0;
                if (w > 8) out.add(new Word(0, 256, w, 128, -high * aspect / 2 + high * aspect * come / 2, .10, high, cut));
            }
        }
        if (age >= whisper) {
            double q = age - whisper, come = .28 + .72 * clamp(q / 12), burn = clamp((age - wait) / 5), high = (s == Strike.QUIET ? .13 : .19) * (1 + .5 * burn), aspect = 1024 / 192.0, y = .02;
            int w = (int) Math.round(1024 * come);
            if (burn < 1) out.add(new Word(0, 384, w, 192, -high * aspect / 2 + high * aspect * come / 2, y, high, ease(q / 3) * .95 * (1 - burn)));
            for (int i = 0; i < 3; i++) { // it hangs in the air
                double e = clamp((q - 14 - i * 5) / 24);
                if (e > 0 && e < 1 && burn <= 0) out.add(new Word(0, 384, 1024, 192, 0, y, high * (1 + .55 * e), .30 * (1 - e)));
            }
        }
        return out;
    }

    /** I AM stands over everything, then the name, which is in the other picture, and then the last word as quietly as ever. */
    private static List<Word> world(double age, double wait) {
        List<Word> out = new ArrayList<>();
        if (wait < ShadowRules.lead(Strike.WORLD) + 2) return out;
        double cut = 1 - clamp(age - ShadowRules.WORLD_HUSH), aside = ease((age - ShadowRules.WORLD_NAME + 4) / 7), size = .30 * (1 - .42 * aside), up = -.05 - .20 * aside;
        if (cut > 0) {
            slam(out, 0, 256, age - ShadowRules.WORLD_I, -.33 * (1 - .42 * aside), up, size, cut);
            slam(out, 256, 768, age - ShadowRules.WORLD_AM, .10 * (1 - .42 * aside), up, size, cut);
        }
        double q = age - ShadowRules.WORLD_WHISPER;
        if (q >= 0) {
            double come = .28 + .72 * clamp(q / 12), burn = clamp((age - ShadowRules.WORLD_DROP) / 8), high = .19 * (1 + .35 * burn), aspect = 1024 / 192.0;
            int w = (int) Math.round(1024 * come);
            if (burn < 1) out.add(new Word(0, 384, w, 192, -high * aspect / 2 + high * aspect * come / 2, .24, high, ease(q / 3) * .95 * (1 - burn)));
        }
        return out;
    }

    /** The speech of the world buster, from the picture textures/gui/shadow/speech.png: three lines, each coming while it is said, and THE ALMIGHTY. */
    public static final int SPEECH_WIDE = 1024, SPEECH_HIGH = 512;
    public static List<Word> speech(Strike s, double age, double wait) {
        List<Word> out = new ArrayList<>();
        if (s == Strike.GALAXY) return said(s, age, wait);
        if (s != Strike.WORLD || wait < ShadowRules.lead(s) + 2) return out;
        for (int i = 0; i < ShadowRules.WORLD_LINES.length; i++) {
            double q = age - ShadowRules.WORLD_LINES[i];
            if (q < 0 || q >= ShadowRules.WORLD_LINE) continue;
            double come = .06 + .94 * clamp(q / (i == 0 ? 21 : 16)), high = .125, aspect = SPEECH_WIDE / 96.0;
            int w = (int) Math.round(SPEECH_WIDE * come);
            out.add(new Word(0, i * 96, w, 96, -high * aspect / 2 + high * aspect * come / 2, .33, high, ease(q / 4) * (1 - ease((q - ShadowRules.WORLD_LINE + 6) / 6))));
        }
        double q = age - ShadowRules.WORLD_NAME, cut = 1 - clamp(age - ShadowRules.WORLD_HUSH);
        if (q >= 0 && cut > 0) {
            double grow = 1 + .9 * Math.exp(-q / 1.3), shake = .012 * Math.exp(-q / 5);
            out.add(new Word(0, 288, SPEECH_WIDE, 224, shake * Math.sin(q * 5.3), .10 + shake * Math.cos(q * 6.1), .27 * grow, clamp(.4 + q) * cut));
            if (q < 14) out.add(new Word(0, 288, SPEECH_WIDE, 224, 0, .10, .27 * (1 + .035 * q), .45 * (1 - q / 14) * cut)); // and it rings
        }
        return out;
    }

    /** I and AM, drawn out as long as he draws them out: they slam in and then grow slowly wider. */
    private static List<Word> galaxy(double age, double wait) {
        List<Word> out = new ArrayList<>();
        if (wait < ShadowRules.lead(Strike.GALAXY) + 2) return out;
        double cut = 1 - clamp(age - ShadowRules.GALAXY_HUSH), aside = ease((age - ShadowRules.GALAXY_NAME + 5) / 9), pull = .10 * clamp((age - ShadowRules.GALAXY_I) / 46), size = (.30 + pull) * (1 - .46 * aside), up = -.05 - .19 * aside;
        if (cut > 0) {
            slam(out, 0, 256, age - ShadowRules.GALAXY_I, (-.33 - 1.2 * pull) * (1 - .46 * aside), up, size, cut);
            slam(out, 256, 768, age - ShadowRules.GALAXY_AM, (.10 + .9 * pull) * (1 - .46 * aside), up, size, cut);
        }
        return out;
    }

    /**
     * What he says before the galaxy lights up, from the picture textures/gui/shadow/galaxy.png: four lines, each coming while it is said; THE ALMIGHTY, which simply
     * is there; and ATOMIC, yelled, over the whole screen, in the moment his lines run out.
     */
    public static final int GALAXY_HIGH = 1024;
    private static List<Word> said(Strike s, double age, double wait) {
        List<Word> out = new ArrayList<>();
        if (s != Strike.GALAXY || wait < ShadowRules.lead(s) + 2) return out;
        for (int i = 0; i < ShadowRules.GALAXY_LINES.length; i++) {
            double q = age - ShadowRules.GALAXY_LINES[i], lasts = ShadowRules.GALAXY_LASTS[i];
            if (q < 0 || q >= lasts) continue;
            double come = .06 + .94 * clamp(q / (lasts * .72)), high = .125, aspect = SPEECH_WIDE / 96.0;
            int w = (int) Math.round(SPEECH_WIDE * come);
            out.add(new Word(0, i * 96, w, 96, -high * aspect / 2 + high * aspect * come / 2, .33, high, ease(q / 4) * (1 - ease((q - lasts + 7) / 7))));
        }
        double q = age - ShadowRules.GALAXY_NAME, cut = 1 - clamp(age - ShadowRules.GALAXY_HUSH);
        if (q >= 0 && cut > 0) out.add(new Word(0, 384, SPEECH_WIDE, 192, 0, .12, .25, ease(q / 7) * cut));
        double y = age - ShadowRules.GALAXY_BURST, gone = clamp((y - 24) / 12);
        if (y >= 0 && gone < 1) {
            double grow = 1 + 1.6 * Math.exp(-y / 1.4) + .012 * y + .5 * gone, shake = .030 * Math.exp(-y / 9);
            for (int i = 2; i >= 1; i--) if (y > i * 2) out.add(new Word(0, 576, SPEECH_WIDE, 384, 0, 0, .58 * grow * (1 + .035 * i * Math.min(y, 14)), .22 * (1 - gone) * (1 - clamp(y / 22)))); // it echoes
            out.add(new Word(0, 576, SPEECH_WIDE, 384, shake * Math.sin(y * 5.3), shake * Math.cos(y * 6.7), .58 * grow, clamp(.5 + y) * (1 - gone)));
        }
        return out;
    }

    private static void slam(List<Word> out, int u, int w, double t, double x, double y, double size, double alpha) {
        if (t < 0) return;
        double grow = 1 + .55 * Math.exp(-t / 1.1), shake = .016 * Math.exp(-t / 5) + .0016;
        out.add(new Word(u, 0, w, 256, x + shake * Math.sin(t * 5.1 + u), y + shake * Math.cos(t * 6.7 + u), size * grow, alpha * clamp(.4 + t)));
    }

    /** The black bars above and below, as part of the screen height. life: how long the whole effect goes on. */
    public static double bars(Strike s, double age, double wait, double life) {
        if (s == null || !ShadowRules.speaks(s) || wait < ShadowRules.lead(s) + 2) return 0;
        double out = s == Strike.WORLD ? wait + AlmightyCamera.BACK - 14 : s == Strike.GALAXY ? wait + GalaxyCamera.BACK - 14 : s.land() ? life - 24 : wait + 18;
        return .095 * ease(age / 9) * (1 - ease((age - out) / 14));
    }
}
