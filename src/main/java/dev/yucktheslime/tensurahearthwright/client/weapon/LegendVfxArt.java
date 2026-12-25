package dev.yucktheslime.tensurahearthwright.client.weapon;

/**
 * Pictures that belong to Tensura: Reincarnated and are drawn straight from the installed mod, never copied into ours.
 * Each entry only says which of its files to use and which part of the picture. If Tensura is missing, changed or a resource
 * pack removed the file, {@link LegendVfxMesh#have} is false and our own drawings are used instead.
 */
final class LegendVfxArt {
    private LegendVfxArt() {}

    /** Files under assets/tensura/textures/entity/. The first {@link #CIRCLES} are its magic circles, all with the same layout. */
    static final String[] FILES = {
        "misc/magic_circle/barrier", "misc/magic_circle/dark", "misc/magic_circle/earth", "misc/magic_circle/enhancement", "misc/magic_circle/explosion",
        "misc/magic_circle/flame", "misc/magic_circle/gravity", "misc/magic_circle/ice", "misc/magic_circle/illusion", "misc/magic_circle/light",
        "misc/magic_circle/lightning", "misc/magic_circle/mental", "misc/magic_circle/misc", "misc/magic_circle/necromancy", "misc/magic_circle/recovery",
        "misc/magic_circle/space", "misc/magic_circle/water", "misc/magic_circle/wind",
        "projectiles/slash/absolute_severance", "misc/predator_mist", "misc/gluttony_mist", "misc/shadow_bind", "misc/black_lightning",
        "field/haki/haki_demon_lord", "misc/death_tornado", "projectiles/slash/dimension_cut", "misc/disintegration"
    };
    static final int CIRCLES = 18;

    /** A part of one file. turned: the long side of the picture runs down instead of across. */
    record Part(int file, float u0, float v0, float u1, float v1, boolean turned) {}

    private static final float C = 134f / 512f;
    static Part outer(int circle) { return new Part(circle, C, 0, 2 * C, C, false); }
    static Part inner(int circle) { return new Part(circle, C, C, 2 * C, 2 * C, false); }
    static Part middle(int circle) { return new Part(circle, C, 2 * C, 2 * C, 3 * C, false); }

    static final Part SEVERANCE = part("projectiles/slash/absolute_severance", 128, 0, 0, 52, 52, false);
    static final Part SEVERANCE_HEAD = part("projectiles/slash/absolute_severance", 128, 0, 52, 19, 75, false);
    static final Part PREDATOR_SWIRL = part("misc/predator_mist", 512, 347, 430, 431, 512, false);
    static final Part PREDATOR_STRAND = part("misc/predator_mist", 512, 410, 0, 431, 318, true);
    static final Part GLUTTONY_SWIRL = part("misc/gluttony_mist", 512, 347, 430, 431, 512, false);
    static final Part GLUTTONY_STRAND = part("misc/gluttony_mist", 512, 410, 0, 431, 318, true);
    static final Part SHADOW_POOL = part("misc/shadow_bind", 64, 12, 0, 44, 32, false);
    static final Part BLACK_BOLT = part("misc/black_lightning", 256, 0, 0, 48, 225, true);
    static final Part HAKI = part("field/haki/haki_demon_lord", 1024, 555, 8, 669, 141, false);
    static final Part GREY_SWIRL = part("misc/death_tornado", 2048, 1631, 1196, 1991, 1571, false);
    static final Part DIMENSION_CUT = part("projectiles/slash/dimension_cut", 64, 29, 0, 64, 50, false);
    static final Part LIGHT_WHEEL = new Part(find("misc/disintegration"), 378f / 548f, 1f / 441f, 440f / 548f, 63f / 441f, false);

    private static Part part(String file, float size, float x0, float y0, float x1, float y1, boolean turned) {
        return new Part(find(file), x0 / size, y0 / size, x1 / size, y1 / size, turned);
    }
    static int find(String file) {
        for (int i = 0; i < FILES.length; i++) if (FILES[i].equals(file)) return i;
        throw new IllegalArgumentException(file);
    }

    /** Which of Tensura's circles belongs to which power, by its element. */
    static int circle(String power) {
        String name = switch (power) {
            case "genocide", "crimson_pact", "abyssal_feast", "life_reaver", "blood_tempo", "demon_lords_ambition", "predators_gluttony", "shadow_step" -> "dark";
            case "death_sentence", "plague_bearer" -> "necromancy";
            case "final_judgment", "second_dawn", "true_edge" -> "light";
            case "death_ward", "eternal_oath", "sovereign_vitality" -> "recovery";
            case "inferno_eruption", "ashen_wake" -> "flame";
            case "world_eaters_echo", "law_of_collapse" -> "explosion";
            case "glacial_prison", "winters_grasp" -> "ice";
            case "storm_vortex", "skyfall" -> "wind";
            case "thunder_chain", "stormcaller" -> "lightning";
            case "void_rift", "starfall", "absolute_severance" -> "space";
            case "gravity_well" -> "gravity";
            case "seismic_pulse" -> "earth";
            case "tidal_cage" -> "water";
            case "bulwark", "adaptive_aegis", "mirror_reflection", "aegis_shatter" -> "barrier";
            case "mirage" -> "illusion";
            case "rulers_command", "all_seeing" -> "mental";
            case "sovereign_rally", "warlords_banner" -> "enhancement";
            default -> "misc";
        };
        return find("misc/magic_circle/" + name);
    }
}
