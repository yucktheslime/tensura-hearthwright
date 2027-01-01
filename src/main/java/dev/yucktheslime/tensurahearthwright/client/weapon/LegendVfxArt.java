package dev.yucktheslime.tensurahearthwright.client.weapon;

/**
 * Pictures and effect models that belong to Tensura: Reincarnated and are used straight from the installed mod, never copied into ours.
 * This file only says which of its files to use. If Tensura is missing, changed or a resource pack removed a file, our own drawings are used instead.
 */
final class LegendVfxArt {
    private LegendVfxArt() {}

    /** Files under assets/tensura/textures/entity/. The first {@link #CIRCLES} are its magic circles, all with the same layout. */
    static final String[] FILES = {
        "misc/magic_circle/barrier", "misc/magic_circle/dark", "misc/magic_circle/earth", "misc/magic_circle/enhancement", "misc/magic_circle/explosion",
        "misc/magic_circle/flame", "misc/magic_circle/gravity", "misc/magic_circle/ice", "misc/magic_circle/illusion", "misc/magic_circle/light",
        "misc/magic_circle/lightning", "misc/magic_circle/mental", "misc/magic_circle/misc", "misc/magic_circle/necromancy", "misc/magic_circle/recovery",
        "misc/magic_circle/space", "misc/magic_circle/water", "misc/magic_circle/wind",
        "projectiles/slash/absolute_severance", "misc/gluttony_mist", "misc/predator_mist", "misc/shadow_bind", "misc/black_lightning", "field/haki/haki_demon_lord", "field/haki/haki_mortal_fear",
        "misc/death_tornado", "misc/disintegration", "misc/flare_circle", "misc/hazy_blossom", "field/hell_flare/hell_flare", "field/hell_flare/hellfire", "misc/water_jail", "misc/shield/magic_shield",
        "misc/demon_marionette_lines", "spike/icicle_spike", "spike/dripstone_spike", "projectiles/magic_sphere/gravity_sphere", "projectiles/magic_sphere/thunder_sphere"
    };
    static final int CIRCLES = 18;
    static final int T_SEVERANCE = 18, T_GLUTTONY = 19, T_PREDATOR = 20, T_SHADOW = 21, T_BLACK_LIGHTNING = 22, T_HAKI_DEMON = 23, T_HAKI_FEAR = 24, T_TORNADO = 25, T_DISINTEGRATION = 26, T_FLARE = 27,
        T_BLOSSOM = 28, T_HELL_FLARE = 29, T_HELLFIRE = 30, T_WATER_JAIL = 31, T_SHIELD = 32, T_LINES = 33, T_ICICLE = 34, T_DRIPSTONE = 35, T_GRAVITY = 36, T_THUNDER = 37;

    /** Files under assets/tensura/geo/entity/misc/ and animations/entity/misc/. */
    static final String[] MODELS = {"absolute_severance", "gluttony_mist", "shadow_bind", "black_lightning", "haki", "death_tornado", "disintegration", "flare_circle", "hazy_blossom",
        "hell_flare", "jail_sphere", "magic_shield", "marionette_lines", "spike", "magic_sphere"};
    static final int M_SEVERANCE = 0, M_MIST = 1, M_SHADOW = 2, M_BLACK_LIGHTNING = 3, M_HAKI = 4, M_TORNADO = 5, M_DISINTEGRATION = 6, M_FLARE = 7, M_BLOSSOM = 8, M_HELL_FLARE = 9, M_JAIL = 10,
        M_SHIELD = 11, M_LINES = 12, M_SPIKE = 13, M_SPHERE = 14;

    /** A part of one picture. */
    record Part(int file, float u0, float v0, float u1, float v1) {}
    private static final float C = 134f / 512f;
    static Part outer(int circle) { return new Part(circle, C, 0, 2 * C, C); }
    static Part inner(int circle) { return new Part(circle, C, C, 2 * C, 2 * C); }
    static Part middle(int circle) { return new Part(circle, C, 2 * C, 2 * C, 3 * C); }
    static final Part GLUTTONY_SWIRL = part(T_GLUTTONY, 512, 347, 430, 431, 512), PREDATOR_SWIRL = part(T_PREDATOR, 512, 347, 430, 431, 512), SHADOW_POOL = part(T_SHADOW, 64, 12, 0, 44, 32);
    private static Part part(int file, float size, float x0, float y0, float x1, float y1) { return new Part(file, x0 / size, y0 / size, x1 / size, y1 / size); }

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
                        case "glacial_prison", "winters_grasp" -> "ice";
            case "storm_vortex", "skyfall" -> "wind";
            case "thunder_chain" -> "lightning";
            case "void_rift", "starfall", "absolute_severance", "law_of_collapse" -> "space";
            case "gravity_well", "stormcaller", "world_eaters_echo" -> "gravity";
            case "seismic_pulse" -> "earth";
            case "tidal_cage" -> "water";
            case "adaptive_aegis", "mirror_reflection", "aegis_shatter" -> "barrier";
            case "mirage" -> "illusion";
            case "all_seeing" -> "mental";
            case "sovereign_rally", "warlords_banner", "bulwark", "rulers_command" -> "enhancement";
            default -> "misc";
        };
        return find("misc/magic_circle/" + name);
    }
}
