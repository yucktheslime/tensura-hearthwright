package dev.yucktheslime.tensurahearthwright.modules.weapons;

/**
 * One visual moment of a legendary power, sent from the server to nearby players. Purely for show.
 * @param phase {@link #HIT} the power went off, {@link #SECOND} its other half (an execution, a kill, a marked hit), {@link #HELD} the quiet look while it is held
 * @param follow entity the effect stays with, or -1
 * @param fx feet of the holder, @param tx feet of the target (the holder again when there is none)
 * @param points centres of everything else it touched: x,y,z triples, at most {@link #MAX_POINTS}
 */
public record LegendVfxCue(String power, int phase, int follow, double fx, double fy, double fz, float holderHeight,
                           double tx, double ty, double tz, float height, float width, float radius, float yaw, int seed, double[] points) {
    public static final int HIT = 0, SECOND = 1, HELD = 2, MAX_POINTS = 24;

    /** How long it is on screen, in ticks. */
    public static int life(String power, int phase) {
        if (phase == HELD) return 56;
        return switch (power) {
            case "genocide", "world_eaters_echo", "second_dawn" -> 50;
            case "death_sentence" -> phase == SECOND ? 26 : 44;
            case "glacial_prison", "tidal_cage", "storm_vortex" -> 46;
            case "void_rift", "gravity_well", "abyssal_feast", "eternal_oath", "death_ward", "starfall", "bulwark", "mirage" -> 36;
            case "inferno_eruption", "seismic_pulse", "final_judgment", "ashen_wake", "rulers_command", "life_reaver", "predators_gluttony", "blood_tempo" -> 32;
            case "winters_grasp", "plague_bearer" -> phase == SECOND ? 34 : 22;
            case "true_edge", "adaptive_aegis", "crimson_pact" -> 16;
            case "echo_strike", "absolute_severance", "spirit_bane", "aegis_shatter", "mirror_reflection" -> 20;
            default -> 26;
        };
    }
    public int life() { return life(power, phase); }
}
