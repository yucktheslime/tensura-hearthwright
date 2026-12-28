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

    private static void slam(List<Word> out, int u, int w, double t, double x, double y, double size, double alpha) {
        if (t < 0) return;
        double grow = 1 + .55 * Math.exp(-t / 1.1), shake = .016 * Math.exp(-t / 5) + .0016;
        out.add(new Word(u, 0, w, 256, x + shake * Math.sin(t * 5.1 + u), y + shake * Math.cos(t * 6.7 + u), size * grow, alpha * clamp(.4 + t)));
    }

    /** The black bars above and below, as part of the screen height. life: how long the whole effect goes on. */
    public static double bars(Strike s, double age, double wait, double life) {
        if (s == null || !ShadowRules.speaks(s) || wait < ShadowRules.lead(s) + 2) return 0;
        double out = s == Strike.BIOME ? life - 24 : wait + 18;
        return .095 * ease(age / 9) * (1 - ease((age - out) / 14));
    }
}
