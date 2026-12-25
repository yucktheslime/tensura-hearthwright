package dev.yucktheslime.tensurahearthwright.body;

/**
 * Original Hearthwright adult profile (rc5 functional-anatomy Minecraft voxel geometry).
 * Common-data code; zero Minecraft/client types.
 * Geometry in model pixels, Y down, +Z back. Persist settings independently from TOI.
 *
 * Functional-anatomy design principles:
 * - Natural, movable human proportions across the entire 1..500 range (1 = slim athletic,
 *   100 = natural everyday feminine, 250 = noticeably curvy/full, 500 = maximum natural curvy/full).
 * - Two distinct, rounded, clothed left/right voxel bust forms (BustLobe) with smooth multi-ring
 *   vertical C-curve, natural center separation, and zero pointy tips.
 * - Smooth S-curve waist -> hip -> thigh -> knee -> calf flow with walking clearance and zero saucer ledge.
 * - Regular boxy Minecraft arms (~3.15 x 3.75 px) with relaxed, natural hang (3.5..11.5 deg max).
 */
public record HearthwrightBodyProfile(
        float build,
        float curves,
        float waist,
        float hips,
        float upperVolume,
        float upperAngle,
        float chestSize,
        float extendedUpperVolume,
        float hipDepth,
        float thighFullness,
        float upperFrontWidth,
        float legFullness) {

    public static final float MAX_MULT = 5.0f;

    public enum Mode {
        OG_MCA("og_mca"),
        TRADE_OF_IMMERSION("toi"),
        HEARTHWRIGHT("hearthwright");

        public final String id;

        Mode(String id) {
            this.id = id;
        }

        public static Mode parse(String id, boolean toiPresent) {
            if (id != null) {
                for (Mode m : values()) {
                    if (m.id.equals(id)) {
                        return m == TRADE_OF_IMMERSION && !toiPresent ? OG_MCA : m;
                    }
                }
            }
            return toiPresent ? TRADE_OF_IMMERSION : OG_MCA;
        }
    }

    /** Retained solely for legacy profile migration; never shown in the editor. */
    public enum Preset {
        FLAT(0f, 0f, 1.0f, 0f, 0f, 1.0f),
        SLIM(.4f, .4f, .8f, .4f, .4f, 1.0f),
        LEAN(.7f, .7f, .8f, .7f, .7f, 1.0f),
        AVERAGE(1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f),
        CURVY(1.5f, 2.0f, .6f, 2.0f, 2.0f, 1.2f),
        THICK(2.5f, 2.5f, 1.5f, 2.5f, 2.5f, 1.2f);

        public final HearthwrightBodyProfile profile;

        Preset(float b, float c, float w, float h, float v, float a) {
            profile = new HearthwrightBodyProfile(b, c, w, h, v, a);
        }
    }

    public static final HearthwrightBodyProfile DEFAULT =
            new HearthwrightBodyProfile(1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, 1f, 1f, 1f, 1f);

    public static HearthwrightBodyProfile interpolate(float slider) {
        Preset[] p = Preset.values();
        float pos = Math.max(0f, Math.min(1f, Float.isFinite(slider) ? slider : .5f)) * (p.length - 1);
        int i = Math.min((int) pos, p.length - 2);
        float t = pos - i;
        HearthwrightBodyProfile a = p[i].profile, b = p[i + 1].profile;
        return new HearthwrightBodyProfile(
                lerp(a.build, b.build, t), lerp(a.curves, b.curves, t),
                lerp(a.waist, b.waist, t), lerp(a.hips, b.hips, t),
                lerp(a.upperVolume, b.upperVolume, t), lerp(a.upperAngle, b.upperAngle, t),
                lerp(a.chestSize, b.chestSize, t), lerp(a.extendedUpperVolume, b.extendedUpperVolume, t),
                lerp(a.hipDepth, b.hipDepth, t), lerp(a.thighFullness, b.thighFullness, t),
                lerp(a.upperFrontWidth, b.upperFrontWidth, t), lerp(a.legFullness, b.legFullness, t));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public HearthwrightBodyProfile(float build, float curves, float waist, float hips,
                                   float upperVolume, float upperAngle, float chestSize,
                                   float extendedUpperVolume, float hipDepth, float thighFullness,
                                   float upperFrontWidth) {
        this(build, curves, waist, hips, upperVolume, upperAngle, chestSize,
                extendedUpperVolume, hipDepth, thighFullness, upperFrontWidth, thighFullness);
    }

    public HearthwrightBodyProfile(float build, float curves, float waist, float hips,
                                   float upperVolume, float upperAngle, float chestSize,
                                   float extendedUpperVolume, float hipDepth, float thighFullness) {
        this(build, curves, waist, hips, upperVolume, upperAngle, chestSize,
                extendedUpperVolume, hipDepth, thighFullness, 1f);
    }

    public HearthwrightBodyProfile(float build, float curves, float waist, float hips,
                                   float upperVolume, float upperAngle, float chestSize,
                                   float extendedUpperVolume) {
        this(build, curves, waist, hips, upperVolume, upperAngle, chestSize,
                extendedUpperVolume, 1f, 1f);
    }

    public HearthwrightBodyProfile(float build, float curves, float waist, float hips,
                                   float upperVolume, float upperAngle) {
        this(build, curves, waist, hips, upperVolume, upperAngle, 1f, 0f);
    }

    public HearthwrightBodyProfile(float build, float curves, float waist, float hips) {
        this(build, curves, waist, hips, 1f, 1f);
    }

    public HearthwrightBodyProfile {
        build = mult(build, 1f);
        curves = mult(curves, 1f);
        waist = mult(waist, 1f);
        hips = mult(hips, 1f);
        upperVolume = mult(upperVolume, 1f);
        upperAngle = mult(upperAngle, 1f);
        chestSize = mult(chestSize, 1f);
        extendedUpperVolume = mult(extendedUpperVolume, 0f);
        hipDepth = mult(hipDepth, 1f);
        thighFullness = mult(thighFullness, 1f);
        upperFrontWidth = mult(upperFrontWidth, 1f);
        legFullness = mult(legFullness, 1f);
    }

    private static float mult(float x, float fallback) {
        return Float.isFinite(x) ? Math.max(0f, Math.min(MAX_MULT, x)) : fallback;
    }

    /** Smoothly normalized 0..1 curve over the 0..5 multiplier so 100->250->500 stays responsive and humanly natural. */
    private static float curve(float m) {
        // 0 -> 0.0, 1.0 (100) -> 0.34, 2.5 (250) -> 0.66, 5.0 (500) -> 1.00
        if (m <= 0f) return 0f;
        float u = Math.min(1f, m / 5.0f);
        return (float) Math.pow(u, 0.67);
    }

    public record Ring(float y, float halfWidth, float frontDepth, float rearDepth, float frontWidth) {
        public Ring(float y, float halfWidth, float frontDepth, float rearDepth) {
            this(y, halfWidth, frontDepth, rearDepth, halfWidth);
        }
    }

    /**
     * One vertical cross-section of a rounded clothed left/right bust form.
     * y: vertical coordinate down from shoulder (model px)
     * halfWidth: horizontal half-width of one lobe at this y (model px)
     * depth: forward projection beyond the torso front wall at this y (model px)
     */
    public record BustSlice(float y, float halfWidth, float depth) {}

    /**
     * Mirrored pair of distinct, rounded clothed voxel bust forms mounted cleanly on the upper torso.
     * centerX: horizontal distance of each lobe center from spine (x = 0)
     * baseFrontZ: torso front surface depth (positive distance forward from spine)
     * slices: 5 vertical rings from collar merge (depth 0) through rounded front face to underbust tuck (depth 0)
     */
    public record BustPair(float centerX, float baseFrontZ, BustSlice[] slices) {
        public float maxDepth() {
            float m = 0f;
            if (slices != null) for (var s : slices) if (s.depth() > m) m = s.depth();
            return m;
        }
        public float totalFrontZ() {
            return baseFrontZ + maxDepth();
        }
    }

    public record Geometry(Ring[] torso, Ring[] leg, Ring[] arm, BustPair bust,
                           float legX, float armX, float armTiltDegrees) {}

    public Geometry geometry() {
        float b = curve(build);
        float c = curve(curves);
        float w = curve(waist);
        float h = curve(hips);
        float uv = curve(upperVolume);
        float ua = curve(upperAngle);
        float cs = curve(chestSize);
        float ext = curve(extendedUpperVolume);
        float hd = curve(hipDepth);
        float tf = curve(thighFullness);
        float ufw = curve(upperFrontWidth);
        float lf = curve(legFullness);

        // 1. Natural Ribcage & Torso Base (clean, smooth — NO single-ring chest spike!)
        float shoulder = 3.55f + .45f * b + .28f * (cs - .34f);
        float rib = 3.35f + .45f * b + .12f * c + .55f * (cs - .34f);
        float z = 1.82f + .26f * b + .34f * (cs - .34f);

        // Smooth natural waist (never pinched into an unnatural stick)
        float mid = Math.max(2.35f, 2.85f + .45f * b - .38f * c + .65f * (w - .34f));
        float lumbar = Math.max(1.45f, 1.65f + .24f * b + .28f * (w - .34f));

        // 2. Smooth S-curve Pelvis & Hips (curvy & feminine, ZERO saucer ledge!)
        // At 1 (0x): ~3.85 | At 100 (1x): ~4.40 | At 250 (2.5x): ~5.10 | At 500 (5x): ~5.85 px/side
        float hip = 3.80f + .55f * b + .50f * c + 1.15f * h;
        // Rear seat: 1 (0x): ~2.05 | 100 (1x): ~2.75 | 250 (2.5x): ~3.55 | 500 (5x): ~4.45 px
        float rear = 2.00f + .35f * b + .45f * c + 1.65f * hd;
        float frontHip = 1.78f + .26f * b + .28f * hd;

        // Smooth intermediate pelvis curve so waist flows gently into hips (no tabletop step!)
        float upperHipW = mid * .46f + hip * .54f;
        float upperHipR = lumbar * .44f + rear * .56f;
        float upperHipF = lumbar * .48f + frontHip * .52f;

        // 3. Two Distinct, Rounded, Clothed Bust Forms (Left & Right)
        // Depth beyond torso front: 1 (0x) = 0.0 | 100 (1x) ~ 1.45 | 250 (2.5x) ~ 2.45 | 500 (5x) ~ 3.65 px (+0.55 ext)
        float bustDepth = (uv > 0.005f || ext > 0.005f)
                ? (3.65f * uv + .55f * ext)
                : 0f;
        // Subtle natural gravity drape as volume increases (modulated by UPPER_ANGLE)
        float gravityDrop = .65f * uv + .15f * ext - .35f * (ua - .34f);
        float lobeHalfW = Math.min(rib * .56f, 1.45f + .48f * uv + .36f * (ufw - .34f) + .12f * b);
        lobeHalfW = Math.max(1.15f, lobeHalfW);
        // Distinct left/right center placement with clean clothed sternum separation
        float lobeCenterX = Math.max(lobeHalfW * .94f, Math.min(rib - lobeHalfW * .78f, 1.68f + .28f * uv + .24f * (ufw - .34f)));

        float yCollar = 1.55f;
        float yUpper  = Math.max(2.30f, 2.55f + gravityDrop * .45f);
        float yFront  = Math.max(yUpper + 1.05f, 3.75f + gravityDrop * .85f);
        float yLower  = Math.max(yFront + .85f, 4.65f + gravityDrop * 1.05f);
        float yUnder  = Math.min(6.45f, yLower + .65f);

        // Multi-ring rounded C-curve profile (broad rounded front face across yUpper..yFront..yLower — ZERO pointy beak!)
        BustSlice[] bustSlices = {
                new BustSlice(yCollar, lobeHalfW * .82f, 0.00f),
                new BustSlice(yUpper,  lobeHalfW * .96f, bustDepth * .78f),
                new BustSlice(yFront,  lobeHalfW * 1.00f, bustDepth * 1.00f),
                new BustSlice(yLower,  lobeHalfW * .92f, bustDepth * .74f),
                new BustSlice(yUnder,  lobeHalfW * .74f, 0.00f)
        };
        BustPair bust = new BustPair(lobeCenterX, z, bustSlices);

        // Smooth torso rings (subtle upper chest contour behind the dual bust forms)
        float chestFront = z + .10f * uv;
        Ring[] torso = {
                new Ring(0f, shoulder * .94f, z, z),
                new Ring(1.40f, shoulder, z + .04f, z + .03f),
                new Ring(3.10f, rib, chestFront, z + .05f),
                new Ring(4.75f, rib * .96f, chestFront, z + .02f),
                new Ring(5.95f, (rib + mid) * .50f, (chestFront + lumbar) * .50f, (z + lumbar) * .50f),
                new Ring(7.15f, mid, lumbar + .04f, lumbar),
                new Ring(8.55f, upperHipW, upperHipF, upperHipR),
                new Ring(10.05f, hip, frontHip, rear),
                new Ring(12.0f, hip * .94f, frontHip * .98f, rear * .93f)
        };

        // 4. Cohesive Hip-to-Thigh-to-Knee-to-Calf Join (smooth taper, walking clearance, ZERO mushroom overhang)
        float legHalf = torso[torso.length - 1].halfWidth() * .5f;
        float calf = 1.38f + .22f * b + .10f * c + .48f * lf;
        float calfF = 1.50f + .16f * b + .42f * lf;
        float calfR = 1.58f + .16f * b + .46f * lf;

        // Upper thigh aligns smoothly with the pelvis socket (capped at 1.05 * legHalf width for clean stride!)
        float thighW1 = Math.min(legHalf * 1.05f, legHalf * .92f + .38f * tf);
        float thighF1 = frontHip * .92f + .55f * tf;
        float thighR1 = rear * .88f + .75f * tf;

        float kneeW = Math.max(calf * .96f, thighW1 * .34f + calf * .66f);
        float kneeF = calfF * .66f + thighF1 * .34f;
        float kneeR = calfR * .66f + thighR1 * .34f;

        float thighW2 = thighW1 * .62f + kneeW * .38f;
        float thighF2 = thighF1 * .58f + kneeF * .42f;
        float thighR2 = thighR1 * .58f + kneeR * .42f;

        float ankle = calf * .88f;

        Ring[] leg = {
                new Ring(0f, legHalf, torso[torso.length - 1].frontDepth(), torso[torso.length - 1].rearDepth()),
                new Ring(2.35f, thighW1, thighF1, thighR1),
                new Ring(4.70f, thighW2, thighF2, thighR2),
                new Ring(6.70f, kneeW, kneeF, kneeR),
                new Ring(8.60f, calf, calfF, calfR),
                new Ring(10.35f, ankle, 1.36f + .10f * b + .18f * lf, 1.44f + .10f * b + .18f * lf),
                new Ring(11.15f, ankle, 1.72f + .10f * b + .18f * lf, 1.44f + .10f * b + .18f * lf),
                new Ring(12.00f, ankle, 1.88f + .10f * b + .18f * lf, 1.44f + .10f * b + .18f * lf)
        };

        // 5. Regular Blocky Minecraft Arms (~3.15 x 3.75 px) with relaxed, natural, movable hang
        float armHalf = 1.54f + .14f * b;
        float armDepth = 1.84f + .12f * b;
        Ring[] arm = {
                new Ring(0f, armHalf * .96f, armDepth * .96f, armDepth * .96f),
                new Ring(1.40f, armHalf, armDepth, armDepth),
                new Ring(4.50f, armHalf * .99f, armDepth * .98f, armDepth * .98f),
                new Ring(6.00f, armHalf * .97f, armDepth * .97f, armDepth * .97f),
                new Ring(8.50f, armHalf * .97f, armDepth * .97f, armDepth * .97f),
                new Ring(10.60f, armHalf * .95f, armDepth * .95f, armDepth * .95f),
                new Ring(12.00f, armHalf * .96f, armDepth * .95f, armDepth * .95f)
        };

        // Flush shoulder attachment + relaxed natural arm tilt (3.5 deg .. 11.5 deg max — NEVER a T-pose!)
        float armX = shoulder + armHalf - .10f;
        float clearance = Math.max(0f, (hip + armHalf - armX + .18f) / 10.5f);
        float tilt = Math.max(3.5f + 2.0f * b + 1.5f * c, Math.min(12.0f, (float) Math.toDegrees(Math.asin(Math.min(.21f, clearance)))));
        return new Geometry(torso, leg, arm, bust, legHalf, armX, tilt);
    }
}
