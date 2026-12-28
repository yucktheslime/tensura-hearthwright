package dev.yucktheslime.tensurahearthwright.data;

import java.util.Locale;

/**
 * Canonical Tensura (*That Time I Got Reincarnated as a Slime*) lore height bands for all 68 races
 * and 28 subtypes, relative to a 1.00x standard adult Human.
 *
 * Pure data/math (no Minecraft or MCA classes) so it is safe on dedicated servers and unit-testable.
 * The live application (modules.appearance.RaceHeightLockHandler) converts a target relative height
 * into a Minecraft Attributes.SCALE value that cancels MCA's random SIZE gene, gender height factor
 * and trait factors, while MCA's own age-state scaling (baby/toddler/child/teen) stays untouched.
 */
public final class RaceHeightLock {
    private RaceHeightLock() {}

    /** Raw MCA vertical scale factor of a median (SIZE gene 0.5) adult, averaged over MCA's male (0.9) and female (0.85) height factors. */
    public static final float HUMAN_BASELINE_RAW = 0.875f;

    /** Maximum deterministic individual variance inside a band (fraction of the band centre). */
    public static final float VARIANCE = 0.025f;

    public record Band(String group, float min, float max) {
        public float center() { return (min + max) * 0.5f; }
    }

    // Matched to the sizes in Tensura: Reincarnated, where a person is 2 blocks. Orcs are 3 there; here about 2.4, big but not giant.
    public static final Band GOBLIN = new Band("goblin", 0.72f, 0.765f);
    public static final Band DWARF = new Band("dwarf", 0.61f, 0.65f);
    public static final Band SLIME = new Band("slime_humanoid", 0.91f, 0.95f);
    public static final Band SLIME_BLOB = new Band("slime_blob", 0.55f, 0.62f);
    public static final Band HARPY = new Band("harpy", 0.95f, 1.01f);
    public static final Band HUMANOID = new Band("humanoid", 0.96f, 1.04f);
    public static final Band HOBGOBLIN = new Band("hobgoblin", 1.00f, 1.06f);
    public static final Band TALL = new Band("tall_commanding", 0.98f, 1.05f);
    public static final Band LIZARDMAN = new Band("lizardman", 0.98f, 1.04f);
    public static final Band OGRE = new Band("ogre", 1.00f, 1.05f);
    public static final Band ORC = new Band("orc", 1.16f, 1.26f);
    public static final Band GIANT = new Band("giant", 1.35f, 1.50f);

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Band for a race id + subtype (+ humanoid form flag; slime blob form uses the compact band).
     * Subtype wins when present (so a goblin-subtype villager is short even if the race id is odd),
     * otherwise race keywords decide, mirroring RaceColorLock.paletteFor ordering.
     */
    public static Band bandFor(String raceId, String subtypeId, boolean humanoidForm) {
        String race = norm(raceId);
        String sub = norm(subtypeId);
        if(AscensionAppearance.ids().contains(race)){float h=AscensionAppearance.height(race);return new Band("ascension",h*.97f,h*1.03f);}
        if(CultivationAppearance.ids().contains(race)){float h=CultivationAppearance.height(race);return new Band("cultivation",h*.97f,h*1.03f);}
        if (sub.startsWith("slime:")) {
            if (sub.equals("slime:blob") || !humanoidForm) return SLIME_BLOB;
            return SLIME;
        }
        if (sub.startsWith("beastfolk:")) return TALL;
        if (sub.startsWith("orc:")) return ORC;
        if (sub.equals("goblin:classic")) return GOBLIN;
        if (sub.startsWith("goblin:")) return HOBGOBLIN;
        if (sub.startsWith("ogre:")) return isBaseOgre(race) ? OGRE : TALL;
        if (sub.startsWith("lizardman:")) return LIZARDMAN;
        if (sub.startsWith("dragonewt:")) return TALL;
        if (sub.startsWith("harpy:")) return HARPY;
        if (sub.startsWith("giant:")) return GIANT;
        if (sub.startsWith("dwarf:")) return DWARF;
        if (sub.startsWith("merfolk:") || sub.startsWith("elf:") || sub.startsWith("human:")
                || sub.startsWith("vampire:")) return HUMANOID;
        if (sub.startsWith("undead:") || sub.startsWith("daemon:")) return TALL;
        return bandForRace(race, humanoidForm);
    }

    /** Band from a race id alone (used for parent lineage ids of hybrids). */
    public static Band bandForRace(String raceId, boolean humanoidForm) {
        String race = norm(raceId);
        if (race.isEmpty()) return HUMANOID;
        if (race.contains("slime")) return humanoidForm ? SLIME : SLIME_BLOB;
        if (race.contains("beast")) return TALL;
        if (race.contains("harpy") || race.contains("bird")) return HARPY;
        if (race.contains("ogre") || race.contains("kijin") || race.contains("oni") || race.contains("divine_fighter"))
            return isBaseOgre(race) ? OGRE : TALL;
        if (race.contains("hobgoblin")) return HOBGOBLIN;
        if (race.contains("goblin")) return GOBLIN;
        if (race.contains("giant")) return GIANT;
        if (race.contains("orc") || race.contains("boar")) return ORC;
        if (race.contains("lizardman")) return LIZARDMAN;
        if (race.contains("dragonewt") || race.contains("dragon")) return TALL;
        if (race.contains("dwarf")) return DWARF;
        if (race.contains("wight") || race.contains("skeleton")) return TALL;
        if (race.contains("daemon") || race.contains("devil") || race.contains("demon")) return TALL;
        return HUMANOID; // humans, saints, heroes, elves, merfolk, vampires, ghouls
    }

    private static boolean isBaseOgre(String race) {
        return race.endsWith(":ogre") || race.equals("ogre");
    }

    /** Deterministic value in [-1, 1) from a seed and salt. */
    static float unit(long seed, long salt) {
        long h = seed ^ (salt * 0x9E3779B97F4A7C15L);
        h ^= (h >>> 30); h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27); h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 40) / (float) (1 << 24)) * 2.0f - 1.0f;
    }

    /** Target relative height (1.00 = standard adult Human) for one race/subtype, centre ± up to VARIANCE, clamped to the band. */
    public static float targetRelative(Band band, long seed) {
        float c = band.center();
        float v = c * (1.0f + VARIANCE * unit(seed, 0x4854L));
        return Math.max(band.min(), Math.min(band.max(), v));
    }

    public static float targetRelative(AppearanceGenetics app, long seed) {
        return targetRelative(bandFor(app.raceId(), app.subtypeId(), app.humanoidForm()), seed);
    }

    /**
     * Hybrid target: blend of both parent bands' targets, strictly inside the union of the two
     * parent bands [min(minA,minB), max(maxA,maxB)].
     */
    public static float hybridRelative(Band a, Band b, long seed) {
        float ta = targetRelative(a, seed);
        float tb = targetRelative(b, seed ^ 0x5DEECE66DL);
        float t = 0.5f + 0.15f * unit(seed, 0x4859L); // 0.35 .. 0.65 blend toward either parent
        float v = ta * (1.0f - t) + tb * t;
        float lo = Math.min(a.min(), b.min()), hi = Math.max(a.max(), b.max());
        return Math.max(lo, Math.min(hi, v));
    }

    /**
     * Resolves the canonical relative height for a descendant.
     * Hybrid when mother and father race ids differ, or when a distinct secondary subtype is stored.
     */
    public static float resolveRelative(AppearanceGenetics app, String motherRaceId, String fatherRaceId, long seed) {
        Band primary = bandFor(app.raceId(), app.subtypeId(), app.humanoidForm());
        String m = norm(motherRaceId), f = norm(fatherRaceId);
        String sec = norm(app.secondarySubtypeId());
        boolean parentHybrid = !m.isEmpty() && !f.isEmpty() && !m.equals(f);
        String prim = norm(app.subtypeId());
        // Different subtypes of the SAME lineage (e.g. ogre:single_horn + ogre:dual_horn, dragonewt winged/humanoid,
        // beastfolk clans) are not cross-race hybrids.
        boolean subtypeHybrid = !sec.isEmpty() && !sec.equals(prim) && !family(sec).equals(family(prim));
        if (!parentHybrid && !subtypeHybrid) return targetRelative(primary, seed);

        Band a, b;
        if (parentHybrid) {
            a = bandForRace(m, app.humanoidForm());
            b = bandForRace(f, app.humanoidForm());
            // The stored subtype decides which lineage the body shows; keep it as one parent bound.
            if (!overlaps(primary, a) && !overlaps(primary, b)) { a = primary; }
        } else {
            a = primary;
            b = bandFor("", sec, true);
            if (sec.startsWith("ogre:")) {
                // Secondary ogre lineage may be base Ogre or Kijin/Oni: bound by the union of both.
                b = new Band("ogre_lineage", Math.min(OGRE.min(), TALL.min()), Math.max(OGRE.max(), TALL.max()));
            }
        }
        if (a.group().equals(b.group())) return targetRelative(a, seed);
        return hybridRelative(a, b, seed);
    }

    private static String family(String subtype) {
        int i = subtype.indexOf(':');
        return i < 0 ? subtype : subtype.substring(0, i);
    }

    private static boolean overlaps(Band x, Band y) {
        return x.min() <= y.max() && y.min() <= x.max();
    }

    /**
     * Attributes.SCALE multiplier that makes an MCA villager render at {@code targetRelative} times the
     * standard adult Human height, cancelling MCA's random SIZE gene, gender factor and trait factors
     * (including DWARFISM 0.65, so Dwarves are never double-shrunk). MCA's age-state factor is divided
     * out so babies/toddlers/children/teens keep MCA's own growth curve on top of the race height.
     *
     * @param rawVertical      MCA getRawVerticalScaleFactor() (genetics * traits * age dims * gender)
     * @param ageHeightFactor  MCA current villager-dimension height (1.0 adult ... 0.4 baby)
     */
    /**
     * Gender-aware variant: {@code genderBaselineRaw} is the villager's own gender height factor
     * (MCA male 0.9, female 0.85), so the race height is relative to a median adult Human of the same
     * gender and MCA's natural male/female height difference is kept. Falls back to the averaged baseline.
     */
    public static float scaleAttribute(float targetRelative, float rawVertical, float ageHeightFactor, float genderBaselineRaw) {
        float base = (!Float.isFinite(genderBaselineRaw) || genderBaselineRaw <= 0.05f) ? HUMAN_BASELINE_RAW : genderBaselineRaw;
        if (!Float.isFinite(rawVertical) || rawVertical <= 0.01f) return 1.0f;
        float age = (!Float.isFinite(ageHeightFactor) || ageHeightFactor <= 0.05f) ? 1.0f : ageHeightFactor;
        float adultRaw = rawVertical / age;
        float s = targetRelative * base / adultRaw;
        return Math.max(0.0625f, Math.min(16.0f, s));
    }

    public static float scaleAttribute(float targetRelative, float rawVertical, float ageHeightFactor) {
        if (!Float.isFinite(rawVertical) || rawVertical <= 0.01f) return 1.0f;
        float age = (!Float.isFinite(ageHeightFactor) || ageHeightFactor <= 0.05f) ? 1.0f : ageHeightFactor;
        float adultRaw = rawVertical / age;
        float s = targetRelative * HUMAN_BASELINE_RAW / adultRaw;
        return Math.max(0.0625f, Math.min(16.0f, s));
    }

    /**
     * v0.2.0 optional doorway cap: returns {@code scale} unchanged when {@code maxTownsfolkScale} is
     * <= 0 (uncapped default) or not finite; otherwise min(scale, maxTownsfolkScale).
     */
    public static float capScale(float scale, double maxTownsfolkScale) {
        if (!Double.isFinite(maxTownsfolkScale) || maxTownsfolkScale <= 0.0) return scale;
        return (float) Math.min(scale, maxTownsfolkScale);
    }

    /**
     * Double-scale guard. Solves the ADD_MULTIPLIED_BASE amount for our own race_height_lock modifier so the
     * entity's FINAL Attributes.SCALE value equals {@code desiredScale}, accounting for the attribute base value
     * and every OTHER modifier (e.g. a Tensura/other-mod scale modifier), instead of assuming base 1.0 and no
     * other modifiers. Mirrors vanilla AttributeInstance#calculateValue:
     *   v = (base + add) ; v += v * sum(mulBase) ; for each mulTotal: v *= 1 + amount.
     * With base 1, no ADD_VALUE and no other modifiers this reduces to desiredScale - 1 (the rc5 behaviour).
     */
    public static double solveModifierAmount(double desiredScale, double baseValue, double sumAddValue,
                                             double sumOtherMulBase, double productOtherMulTotal) {
        double b = baseValue + sumAddValue;
        if (!Double.isFinite(b) || Math.abs(b) < 1.0e-6) return desiredScale - 1.0;
        double total = (!Double.isFinite(productOtherMulTotal) || Math.abs(productOtherMulTotal) < 1.0e-6) ? 1.0 : productOtherMulTotal;
        double amount = (desiredScale / total) / b - 1.0 - sumOtherMulBase;
        return Double.isFinite(amount) ? amount : desiredScale - 1.0;
    }

    /** Final rendered height relative to a standard adult Human, given MCA raw factor, age factor and applied SCALE. */
    public static float renderedRelative(float rawVertical, float ageHeightFactor, float scale) {
        float age = (!Float.isFinite(ageHeightFactor) || ageHeightFactor <= 0.05f) ? 1.0f : ageHeightFactor;
        return rawVertical / age * scale / HUMAN_BASELINE_RAW;
    }
}
