package dev.yucktheslime.tensurahearthwright.data;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Strict per-race canonical That Time I Got Reincarnated as a Slime color palettes (TH color lock).
 *
 * Every Tensura race/subtype maps to a small discrete palette of allowed skin, hair, eye and
 * accent (horn/scale/feather/fur-tip) colors. Any stored AppearanceGenetics color that is not a
 * member of the allowed palette is snapped to the nearest allowed canonical color, so random MCA
 * genetics, editor edits, legacy saves or parent blends can never push a race outside its lore
 * colors. Hybrids (secondary subtype set) may use the union of both lineages' palettes.
 *
 * Pure data: no Minecraft, MCA or client classes, safe on dedicated servers.
 */
public final class RaceColorLock {
    private RaceColorLock() {}

    /** Discrete allowed colors for one lineage. */
    public record Palette(String key, int[] skin, int[] hair, int[] eye, int[] accent) {}

    // ---- Orcs: porcine boar-humanoid (Geld / High Orcs). Never green. ----
    static final int[] ORC_SKIN = {0xD9A794, 0xCDA08E, 0xC4927B, 0xA98F80}; // pinkish-tan, dusty rose-beige, terracotta-tan, muted boar grey-brown
    static final Palette ORC = new Palette("orc", ORC_SKIN,
            new int[]{0x33241D, 0x262120, 0x4A3124, 0x5A3F32},          // dark brown, black, auburn boar hair
            new int[]{0xC87A28, 0x8A5A2B, 0xD9A441, 0xD62828},          // warm amber, brown, gold (+ red for Lord/Disaster)
            new int[]{0xEFE2CA, 0xE6D6B8});                             // ivory tusks

    // ---- Goblins / Hobgoblins: canonical green (Rigurd, Gobta, Haruna) ----
    static final Palette GOBLIN = new Palette("goblin",
            new int[]{0x7A9B5E, 0x8BA870, 0x9BB482, 0x6F9156},
            new int[]{0x2C3028, 0x1F211C, 0x3E3428, 0x4C5A38},
            new int[]{0xD9A441, 0xE0C040, 0x8A5A2B},
            new int[]{0x5E7A44, 0x6F9156});

    // ---- Ogres / Kijin / Oni: 5 clans (Benimaru, Souei, Shuna, Shion, Hakurou) ----
    static final int[] OGRE_CLAN_HAIR = {0xC92A3E, 0x23396B, 0xF2A2B8, 0x6A3FA0, 0xE6E8EE};
    static final Palette OGRE_BASE = new Palette("ogre_base",
            new int[]{0xD97B6C, 0x8BA3C7, 0xF2C6CE, 0xB89CC7, 0xF2DFD3},   // bolder ogre-tinted skin per clan
            OGRE_CLAN_HAIR,
            new int[]{0xE63946, 0x4A90D9, 0xD95B82, 0x9B5DE5, 0x8C9AA8},
            new int[]{0x26222B, 0xE8E2D5, 0xF5EFE6, 0x2A2334, 0xF4ECDC, 0xF5E6CA});
    static final Palette KIJIN = new Palette("kijin_oni",
            new int[]{0xF3DAD0, 0xEFE2DC, 0xF8E8E4, 0xF0DFEA, 0xF2DFD3},   // refined fair humanoid skin
            OGRE_CLAN_HAIR,
            new int[]{0xE63946, 0x4A90D9, 0xD95B82, 0x9B5DE5, 0x8C9AA8},
            new int[]{0x26222B, 0xE8E2D5, 0xF5EFE6, 0x2A2334, 0xF4ECDC, 0xF5E6CA});

    // ---- Lizardmen / Dragonewts ----
    static final Palette LIZARDMAN = new Palette("lizardman",
            new int[]{0x5C8F72, 0x4A7C86, 0x7D7E52, 0x526F8C},             // emerald, deep teal-blue, bronze-olive, slate-blue
            new int[]{0x2C4C3B, 0x355F6B, 0x5F603B, 0x3B536E},
            new int[]{0xF2B705, 0xD9A441},
            new int[]{0x3E7A5B, 0x355F6B, 0x5F603B, 0x3B536E});
    static final Palette DRAGONEWT = new Palette("dragonewt",
            new int[]{0xEBD4C0, 0xF0DCCB, 0xE2C9B4},
            new int[]{0x2B4C7E, 0x8F2430, 0x2D6A4F, 0x2A2630},             // azure, crimson, emerald, obsidian
            new int[]{0xF2B705, 0xD9A441, 0x4A90D9},
            new int[]{0x3B7A9E, 0xB8323F, 0x40916C, 0x4A4458});

    // ---- Slimes (Rimuru) ----
    static final Palette SLIME = new Palette("slime",
            new int[]{0xF6E6DC, 0xF3E1D6},
            new int[]{0x8FD3FF, 0xA9DEFF, 0xC7D6E8},                       // silver-blue / sky-blue (+ metal silver)
            new int[]{0xF2C94C, 0xE5B84B},                                 // golden-amber
            new int[]{0x69B8F7, 0x9FB4CC, 0x8FD3FF});
    /** Slime villagers keep their own MCA hair color, and their slime body copies it. */
    public static boolean keepsMcaHair(AppearanceGenetics app) {
        return app != null && (norm(app.subtypeId()).startsWith("slime:") || norm(app.raceId()).contains("slime"));
    }

    /** The slime colors of Tensura: Reincarnated: regular, black, blue, brown, cyan, gray, green, light gray, lime, magenta, metal, golden metal, orange, pink, purple, red, white, yellow. */
    private static final int[] TENSURA_SLIMES = {0x8FB4D8, 0x3A3638, 0x5C74C8, 0x8A5A3E, 0x4FB8A0, 0x7C7874, 0x5AB446, 0xB4AEA6, 0x9CC842, 0xC86AB4, 0xA8B0B6, 0xE0BE5A, 0xE89A48, 0xE89AA4, 0x9060A4, 0xD45A48, 0xECE6DE, 0xE6C04C};

    /** How many slime colors there are, and one of them by its number. */
    public static int tensuraSlimes() { return TENSURA_SLIMES.length; }
    public static int tensuraSlime(int number) { return TENSURA_SLIMES[Math.floorMod(number, TENSURA_SLIMES.length)]; }

    /** One of them, always the same for the same villager. */
    public static int tensuraSlime(java.util.UUID id) {
        return TENSURA_SLIMES[Math.floorMod(id.getLeastSignificantBits() ^ id.getMostSignificantBits(), TENSURA_SLIMES.length)];
    }

    static int[] slimeHair() { return SLIME.hair().clone(); }

    /** True if this color is one of the fixed slime hair colors that v0.6.6 and older wrote as an MCA dye. */
    public static boolean isOldSlimeHair(java.util.function.IntUnaryOperator toDye, int dye) {
        for (int c : slimeHair()) if ((toDye.applyAsInt(c) & 0xFFFFFF) == (dye & 0xFFFFFF)) return true;
        return false;
    }

    /** Translucent slime-blue body color for slime:blob mode. */
    public static final int SLIME_BLOB_RGB = 0x5FB8F5;

    // ---- Beastfolk clans (Eurazania) ----
    static final Palette BEAST_WOLF = new Palette("beastfolk:wolf", new int[]{0xEED4BE, 0xE6CBB4},
            new int[]{0x5B6472, 0xC9D1DC, 0x2A2A2E, 0xE5E3E0}, new int[]{0xF2C14E, 0xD9A441, 0x8C9AA8}, new int[]{0xC9D1DC, 0xE5E3E0});
    static final Palette BEAST_LION = new Palette("beastfolk:lion", new int[]{0xE9C79E, 0xE2BC90},
            new int[]{0xD99B2B, 0xC98E33, 0xB68E59, 0x8C5214}, new int[]{0xE08A1E, 0xD9A441}, new int[]{0x8C5214, 0xC98E33});
    static final Palette BEAST_TIGER = new Palette("beastfolk:tiger", new int[]{0xF0CFAF, 0xE8C4A2},
            new int[]{0xE07A22, 0xF0E6D8, 0xC8651A}, new int[]{0xF2B705, 0xD9A441}, new int[]{0x231F20, 0xF0E6D8});
    static final Palette BEAST_PANTHER = new Palette("beastfolk:panther", new int[]{0xDFC2AC, 0xD4B59E},
            new int[]{0x1F2028, 0x2C2625, 0x3A3A40}, new int[]{0x4EE2B8, 0xF2C14E}, new int[]{0x3B2D52, 0x2C2625});
    static final Palette BEAST_CAT = new Palette("beastfolk:cat", new int[]{0xE9C7AD,0xF5DDD0,0xCFA98B},
            new int[]{0xA46B3A,0xE5E3E0,0x2A2A2E,0xC98E33,0x5B6472},new int[]{0x87B46A,0xD9A441,0x4A90D9},new int[]{0xE2C8A8,0xC98E33,0xE5E3E0});
    static final Palette BEAST_FOX = new Palette("beastfolk:fox", new int[]{0xF5DDD0, 0xF0D4C4},
            new int[]{0xD95D24, 0xFFF4E6, 0xD9A441, 0xE5E3E0}, new int[]{0xF4B942, 0xD9A441}, new int[]{0xFFF4E6, 0xD9A441});
    static final Palette BEAST_SNAKE = new Palette("beastfolk:snake", new int[]{0xE6DEC8, 0xDDD4BC},
            new int[]{0x2E5E4E, 0x4FA872, 0x1F2028}, new int[]{0xD4AF37, 0x4FA872}, new int[]{0x4FA872, 0x2E5E4E});
    static final Palette BEAST_BEAR = new Palette("beastfolk:bear", new int[]{0xD9B69A, 0xCFA98B},
            new int[]{0x5C3A21, 0x8C6245, 0xE5E3E0, 0x3B2414}, new int[]{0x7A4A24, 0x5C3A21}, new int[]{0x3B2414, 0x5C3A21});
    static final Palette BEAST_RABBIT = new Palette("beastfolk:rabbit", new int[]{0xF7E3D7, 0xF2DCCC},
            new int[]{0xECE8E1, 0xF1E2C8, 0xC9A77E}, new int[]{0xE05A7A, 0xC0394F, 0x8A5A2B}, new int[]{0xF4B8C5, 0xECE8E1});
    static final Palette BEAST_BIRD = new Palette("beastfolk:bird", new int[]{0xF0D8C4, 0xE8CDB6},
            new int[]{0xF2E8DC, 0x3A6EA5, 0x8CC0DE, 0xA8324A}, new int[]{0xF2C94C, 0xD9A441}, new int[]{0x8CC0DE, 0xF2E8DC});

    // ---- Elves ----
    static final Palette ELF = new Palette("elf",
            new int[]{0xF7E4D4, 0xF9EBDD, 0xF3DDCB},                       // fair / ivory
            new int[]{0xE8D48B, 0xDCE6D8, 0xE6E8EE, 0xC9D8B0},             // blonde, silver, pale emerald
            new int[]{0x4CAF7D, 0xD9A441, 0x4A90D9},                       // emerald, gold, blue
            new int[]{0xD9E8C5, 0xE6E8EE});
    static final Palette DARK_ELF = new Palette("dark_elf",
            new int[]{0xA67B5B, 0x8E6448, 0x9A7052},                       // warm bronze / dusky tan
            new int[]{0xE8EAF0, 0xC9CDD6, 0xB8BCC6},                       // silver-white / ash
            new int[]{0xE0A84B, 0x8C5EAA, 0xD9A441},                       // amber, violet, gold
            new int[]{0xD9E8C5, 0xC9CDD6});

    // ---- Dwarves ----
    static final Palette DWARF = new Palette("dwarf",
            new int[]{0xE8C3A4, 0xF0D0B4, 0xDDB391},
            new int[]{0x8C4A27, 0x5A3A22, 0x3A3634, 0x7B7F86, 0xC9CDD6},   // chestnut, auburn, charcoal, iron-grey, silver
            new int[]{0x6B8E9B, 0x6B8E4E, 0x8A5A2B},
            new int[]{0xC99A5B, 0x7B7F86});

    // ---- Daemons: 7 Primordial lineages ----
    static final Palette DAEMON = new Palette("daemon",
            new int[]{0xF0DFD8, 0xEDE3E6, 0xDCD6D8},                       // fair / porcelain / ashen
            new int[]{0x1B1821, 0xF2F2F7, 0xF2C94C, 0x7E4BB8, 0xB81D33, 0x4A8FE7, 0x2E8B57},
            new int[]{0xE5B84B, 0xC9184A, 0x3B82F6, 0xF2C94C, 0xE63946, 0x90E0EF, 0xF4A261},
            new int[]{0x9E1B32, 0xD8D4E0, 0xD99B2B, 0x5B2C8E, 0x7A1020, 0x2B5EA8, 0x1E6B42});

    // ---- Vampires / Ghouls ----
    static final Palette VAMPIRE = new Palette("vampire",
            new int[]{0xF4EEF2, 0xF1EAEF, 0xC9C5BF},                       // porcelain / alabaster (+ ghoul grey)
            new int[]{0xE6E6EE, 0x1D1A22},
            new int[]{0xC9184A, 0xE5B84B},
            new int[]{0x590D22, 0xC9184A});

    // ---- Harpies (Frey) ----
    static final Palette HARPY = new Palette("harpy",
            new int[]{0xF3DAC8, 0xE8C4A6},
            new int[]{0xA8324A, 0x7A3E78, 0xF2E8DC, 0xD9B45A, 0x4A7EC2},
            new int[]{0xE8B944, 0xF2C94C, 0xC0394F},
            new int[]{0xF2E8DC, 0xA8D5F2, 0xA8324A, 0xD9B45A});

    // ---- Wights / Skeletons (Adalmann) ----
    static final Palette WIGHT = new Palette("wight",
            new int[]{0xD8DCE2, 0xE6E2D6, 0xC3C7CE},                       // pale bone / ivory / spectral grey
            new int[]{0xB8C4D4, 0xE6E8EE, 0x9AA3AE},
            new int[]{0x48CAE4, 0x9B5DE5, 0x7209B7},                       // cyan / violet soul-fire
            new int[]{0x7209B7, 0x48CAE4});

    // ---- Giants (Dagruel) ----
    static final Palette GIANT = new Palette("giant",
            new int[]{0xD4A882, 0xC69A72, 0xBFA68C},
            new int[]{0x6B4423, 0x4A4A4A, 0x8C6239, 0x2E2622},
            new int[]{0xE09F3E, 0xD9A441},
            new int[]{0xB07D4F, 0x8C6239});

    // ---- Merfolk ----
    static final Palette MERFOLK = new Palette("merfolk",
            new int[]{0xDFECEC, 0xF1E8E4, 0xD3E6E2},
            new int[]{0x3FA7D6, 0x2EC4B6, 0xF28C8C, 0xD8E2EA},
            new int[]{0x2EC4B6, 0x2F6FBF},
            new int[]{0x72EFDD, 0x3FA7D6});

    // ---- Humans / Saints / Heroes / Majin ----
    static final Palette HUMAN = new Palette("human",
            new int[]{0xF6DCC8, 0xF2D3B8, 0xE8BE9C, 0xD2A27E, 0xB07E58, 0x8A5E40, 0x5E3F2C},
            new int[]{0x1E1A1A, 0x3B2F2F, 0x5A3F2E, 0x8C5A2B, 0xC9A45C, 0xE6D29A, 0xA33B2A, 0xB8B8B8, 0xE8E8E8},
            new int[]{0x4A7C59, 0x3F6FA8, 0x6B4A2E, 0x7A6A5A, 0x8A8F99, 0xC9A227},
            new int[]{0xC8A97E, 0x8A8F99});

    public static List<Palette> allPalettes() {
        return List.of(ORC, GOBLIN, OGRE_BASE, KIJIN, LIZARDMAN, DRAGONEWT, SLIME,
                BEAST_WOLF, BEAST_LION, BEAST_TIGER, BEAST_PANTHER, BEAST_CAT, BEAST_FOX, BEAST_SNAKE, BEAST_BEAR, BEAST_RABBIT, BEAST_BIRD,
                ELF, DARK_ELF, DWARF, DAEMON, VAMPIRE, HARPY, WIGHT, GIANT, MERFOLK, HUMAN);
    }

    private static String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }

    static final int DARK_ELF_HINT = 0x01000001;

    /** Palette for a race id + subtype. Elf dark/high variant decided by skin hint when given. */
    public static Palette paletteFor(String raceId, String subtypeId, int skinHint) {
        String race = norm(raceId);
        String sub = norm(subtypeId);
        if(CultivationAppearance.ids().contains(race))return CultivationAppearance.palette(race);
        if(AscensionAppearance.ids().contains(race))return AscensionAppearance.palette(race);
        if(AddonRaceAppearance.ids().contains(race))return AddonRaceAppearance.palette(race);
        if (race.contains("elf") && race.contains("dark")) return DARK_ELF;
        if (sub.startsWith("beastfolk:")) return beast(sub);
        if (sub.startsWith("orc:")) return ORC;
        if (sub.startsWith("goblin:")) return GOBLIN;
        if (sub.startsWith("ogre:")) return isBaseOgre(race) ? OGRE_BASE : KIJIN;
        if (sub.startsWith("lizardman:")) return LIZARDMAN;
        if (sub.startsWith("dragonewt:")) return DRAGONEWT;
        if (sub.startsWith("slime:")) return SLIME;
        if (sub.startsWith("harpy:")) return HARPY;
        if (sub.startsWith("giant:")) return GIANT;
        if (sub.startsWith("merfolk:")) return MERFOLK;
        if (sub.startsWith("elf:")) return skinHint == DARK_ELF_HINT ? DARK_ELF : ELF;
        if (sub.startsWith("dwarf:")) return DWARF;
        if (sub.startsWith("vampire:")) return VAMPIRE;
        if (sub.startsWith("undead:")) return WIGHT;
        if (sub.startsWith("daemon:")) return DAEMON;
        if (sub.startsWith("human:")) return HUMAN;
        // Fall back to race id keywords (same ordering as AppearanceGenetics.defaultForRace)
        if (race.contains("slime")) return SLIME;
        if (race.contains("beast")) return BEAST_WOLF;
        if (race.contains("harpy") || race.contains("bird")) return HARPY;
        if (race.contains("ogre") || race.contains("kijin") || race.contains("oni") || race.contains("divine_fighter"))
            return isBaseOgre(race) ? OGRE_BASE : KIJIN;
        if (race.contains("goblin")) return GOBLIN;
        if (race.contains("giant")) return GIANT;
        if (race.contains("orc") || race.contains("boar")) return ORC;
        if (race.contains("lizardman")) return LIZARDMAN;
        if (race.contains("dragonewt") || race.contains("dragon")) return DRAGONEWT;
        if (race.contains("merfolk") || race.contains("fish")) return MERFOLK;
        if (race.contains("elf") || race.contains("dryad")) return skinHint == DARK_ELF_HINT ? DARK_ELF : ELF;
        if (race.contains("dwarf")) return DWARF;
        if (race.contains("vampire") || race.contains("ghoul")) return VAMPIRE;
        if (race.contains("wight") || race.contains("skeleton")) return WIGHT;
        if (race.contains("daemon") || race.contains("devil") || race.contains("demon")) return DAEMON;
        return HUMAN;
    }

    private static boolean isElfLineage(String raceId, String subtypeId) {
        String race = norm(raceId), sub = norm(subtypeId);
        if (race.contains("elf") && race.contains("dark")) return false;
        if (sub.startsWith("elf:")) return true;
        return sub.isEmpty() && (race.contains("elf") || race.contains("dryad"));
    }

    private static boolean isBaseOgre(String race) {
        return race.endsWith(":ogre") || race.equals("ogre");
    }

    private static Palette beast(String sub) {
        return switch (sub) {
            case "beastfolk:lion" -> BEAST_LION;
            case "beastfolk:tiger" -> BEAST_TIGER;
            case "beastfolk:panther" -> BEAST_PANTHER;
            case "beastfolk:cat" -> BEAST_CAT;
            case "beastfolk:fox" -> BEAST_FOX;
            case "beastfolk:snake" -> BEAST_SNAKE;
            case "beastfolk:bear" -> BEAST_BEAR;
            case "beastfolk:rabbit" -> BEAST_RABBIT;
            case "beastfolk:bird" -> BEAST_BIRD;
            default -> BEAST_WOLF;
        };
    }

    /** Dark Elves share the elf subtype; recognise them by their bronze/dusky skin. */
    /**
     * Dark Elf vs High/Forest Elf: compare how far the stored skin/hair/eyes are from each elf
     * palette. Stable under locking because a locked elf sits exactly on its own palette.
     */
    static boolean isDarkElfAppearance(AppearanceGenetics app) {
        double dDark = nearestDist(DARK_ELF.skin(), app.skinColorRgb()) + nearestDist(DARK_ELF.hair(), app.hairColorRgb())
                + nearestDist(DARK_ELF.eye(), app.eyeColorRgb());
        double dHigh = nearestDist(ELF.skin(), app.skinColorRgb()) + nearestDist(ELF.hair(), app.hairColorRgb())
                + nearestDist(ELF.eye(), app.eyeColorRgb());
        if (Math.abs(dDark - dHigh) < 1e-6) return isDarkElfSkin(app.skinColorRgb());
        return dDark < dHigh;
    }

    private static double nearestDist(int[] palette, int rgb) {
        double best = Double.MAX_VALUE;
        for (int p : palette) best = Math.min(best, dist(p, rgb & 0xFFFFFF));
        return best;
    }

    static boolean isDarkElfSkin(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        double lum = 0.299 * r + 0.587 * g + 0.114 * b;
        return lum < 190 && r > b + 20;
    }

    public static boolean contains(int[] palette, int rgb) {
        int c = rgb & 0xFFFFFF;
        for (int p : palette) if ((p & 0xFFFFFF) == c) return true;
        return false;
    }

    /** Nearest palette entry in weighted RGB space (human perception weights). */
    public static int nearest(int[] palette, int rgb) {
        int c = rgb & 0xFFFFFF;
        if (contains(palette, c)) return c;
        int best = palette[0] & 0xFFFFFF;
        double bestD = Double.MAX_VALUE;
        for (int p : palette) {
            double d = dist(p, c);
            if (d < bestD) { bestD = d; best = p & 0xFFFFFF; }
        }
        return best;
    }

    private static double dist(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return 0.30 * dr * dr + 0.59 * dg * dg + 0.11 * db * db;
    }

    private static int[] union(int[] a, int[] b) {
        Set<Integer> s = new LinkedHashSet<>();
        for (int v : a) s.add(v & 0xFFFFFF);
        for (int v : b) s.add(v & 0xFFFFFF);
        int[] out = new int[s.size()];
        int i = 0;
        for (int v : s) out[i++] = v;
        return out;
    }

    /** Allowed palettes for an appearance: own lineage, plus the secondary lineage for hybrids. */
    public static List<Palette> allowed(AppearanceGenetics app) {
        List<Palette> out = new ArrayList<>(2);
        out.add(paletteFor(app.raceId(), app.subtypeId(), isDarkElfAppearance(app) ? DARK_ELF_HINT : app.skinColorRgb()));
        // Dark-elf variant is decided by the stored skin BEFORE snapping, so locking is stable:
        // a hybrid snapped onto the dark-elf palette keeps that palette on re-check.
        boolean darkHint = isDarkElfAppearance(app);
        boolean elfPrimary = isElfLineage(app.raceId(), app.subtypeId());
        String sec = app.secondarySubtypeId();
        boolean hybrid = sec != null && !sec.isBlank() && !sec.equals(app.subtypeId());
        if (elfPrimary && !hybrid && darkHint && !out.contains(DARK_ELF)) {
            out.clear();
            out.add(DARK_ELF);
        }
        if (elfPrimary && hybrid) {
            // Elf hybrids may carry either High/Forest or Dark Elf canonical colors.
            if (!out.contains(ELF)) out.add(ELF);
            if (!out.contains(DARK_ELF)) out.add(DARK_ELF);
        }
        if (hybrid) {
            Palette p = paletteFor("", sec, app.skinColorRgb());
            if (sec.startsWith("ogre:")) {
                // Secondary ogre lineage: allow both base-ogre and kijin tones of the 5 clans.
                if (!out.contains(OGRE_BASE)) out.add(OGRE_BASE);
                if (!out.contains(KIJIN)) out.add(KIJIN);
            } else if (sec.startsWith("elf:")) {
                if (!out.contains(ELF)) out.add(ELF);
                if (!out.contains(DARK_ELF)) out.add(DARK_ELF); // elf lineage covers High/Forest and Dark Elf palettes
            } else if (!out.contains(p)) {
                out.add(p);
            }
        }
        return out;
    }

    private static int[] allowedField(List<Palette> ps, int field) {
        int[] acc = new int[0];
        for (Palette p : ps) {
            int[] f = switch (field) { case 0 -> p.skin(); case 1 -> p.hair(); case 2 -> p.eye(); default -> p.accent(); };
            acc = union(acc, f);
        }
        return acc;
    }

    public static int[] allowedSkin(AppearanceGenetics app) { return allowedField(allowed(app), 0); }
    public static int[] allowedHair(AppearanceGenetics app) { return allowedField(allowed(app), 1); }
    public static int[] allowedEyes(AppearanceGenetics app) { return allowedField(allowed(app), 2); }
    public static int[] allowedAccent(AppearanceGenetics app) { return allowedField(allowed(app), 3); }

    /** True if skin, hair, eyes and accent are all canonical for this appearance's lineage(s). */
    public static boolean isLocked(AppearanceGenetics app) {
        if (app == null) return true;
        return contains(allowedSkin(app), app.skinColorRgb())
                && contains(allowedHair(app), app.hairColorRgb())
                && contains(allowedEyes(app), app.eyeColorRgb())
                && contains(allowedAccent(app), app.accentColorRgb());
    }

    /** Returns the appearance with every color snapped into its canonical palette (same instance if already locked). */
    public static AppearanceGenetics lock(AppearanceGenetics app) {
        if (app == null || isLocked(app)) return app;
        List<Palette> ps = allowed(app);
        return new AppearanceGenetics(
                app.raceId(), app.subtypeId(), app.secondarySubtypeId(), app.humanoidForm(),
                nearest(allowedField(ps, 0), app.skinColorRgb()),
                nearest(allowedField(ps, 1), app.hairColorRgb()),
                nearest(allowedField(ps, 2), app.eyeColorRgb()),
                nearest(allowedField(ps, 3), app.accentColorRgb()),
                app.hairStyleId(), app.heightScale());
    }

    /** Snaps modular trait colors (fur, tips, beard, horns, feathers, scales) into the lineage palette. */
    public static ModularAppearance lockModular(ModularAppearance m, AppearanceGenetics app) {
        if (m == null || app == null) return m;
        List<Palette> ps = allowed(app);
        int[] hair = allowedField(ps, 1);
        int[] accent = allowedField(ps, 3);
        int[] fur = union(hair, accent);
        int furRgb = nearest(fur, m.furRgb());
        int tip = nearest(fur, m.furTipRgb());
        int beard = nearest(hair, m.beardRgb());
        int horn = nearest(accent, m.hornRgb());
        int feather = nearest(fur, m.featherRgb());
        int scale = nearest(fur, m.scaleRgb());
        if (furRgb == m.furRgb() && tip == m.furTipRgb() && beard == m.beardRgb() && horn == m.hornRgb()
                && feather == m.featherRgb() && scale == m.scaleRgb()) return m;
        return new ModularAppearance(m.selected(), furRgb, tip, beard, horn, feather, scale,
                m.nativeHair(), m.nativeHairId(), m.statureGene());
    }
}
