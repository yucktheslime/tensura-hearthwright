package dev.yucktheslime.tensurahearthwright.modules.weapons;

/**
 * One visual moment of a legendary power, sent from the server to nearby players. Purely for show.
 * @param phase {@link #HIT} the power went off, {@link #SECOND} its other half (an execution, a kill, a marked hit), {@link #HELD} the quiet look while it is held
 * @param holder entity number of the one who holds the weapon, so that their own view can be kept clear
 * @param follow entity the effect stays with, or -1
 * @param fx feet of the holder, @param tx feet of the target (the holder again when there is none)
 * @param points centres of everything else it touched: x,y,z triples, at most {@link #MAX_POINTS}
 */
public record LegendVfxCue(String power, int phase, int holder, int follow, double fx, double fy, double fz, float holderHeight,
                           double tx, double ty, double tz, float height, float width, float radius, float yaw, int seed, double[] points) {
    public static final int HIT = 0, SECOND = 1, HELD = 2, MAX_POINTS = 24;
    /** The Shadow Slime is no weapon power, but its effects travel the same way (client.shadow.GlowScenes draws them). New ones go to the end: the place is what is sent. */
    public static final java.util.List<String> SHADOW = java.util.List.of("shadow_cocoon", "shadow_rise", "shadow_hush", "shadow_latent", "shadow_arms",
        "shadow_charge", "shadow_atomic", "shadow_quiet", "shadow_cut", "shadow_box", "shadow_box_blast", "shadow_biome", "shadow_recovery",
        "shadow_whirl", "shadow_bullet", "shadow_chains", "shadow_threads", "shadow_dragons", "shadow_slow", "shadow_afterimage", "shadow_sense", "shadow_world", "shadow_galaxy");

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
            case "shadow_cocoon" -> 46;
            case "shadow_rise" -> 48;
            case "shadow_atomic" -> 78;
            case "shadow_box" -> 40;
            case "shadow_box_blast" -> 100;
            case "shadow_biome" -> 330;
            case "shadow_world" -> 236;
            case "shadow_galaxy" -> 200;
            case "shadow_recovery" -> 60;
            case "shadow_threads" -> 72;
            case "shadow_dragons" -> 42;
            case "shadow_whirl" -> 20;
            case "shadow_bullet" -> 7;
            case "shadow_afterimage" -> 22;
            case "shadow_hush", "shadow_latent", "shadow_sense" -> 34;
            case "shadow_cut" -> 14;
            case "echo_strike", "absolute_severance", "spirit_bane", "aegis_shatter", "mirror_reflection" -> 20;
            default -> 26;
        };
    }
    /** Chains and the slowed world say themselves how long they last, and the Atomics how long it takes until they open. */
    public int life() {
        return switch (power) {
            case "shadow_slow", "shadow_chains" -> Math.max(20, Math.round(radius));
            case "shadow_atomic", "shadow_quiet" -> life(power, phase) + Math.max(0, Math.round(height) - 13);
            // Recovery has its own 12-tick impact lead, and the full 124-tick speech timeline.
            case "shadow_recovery" -> life(power, phase) + Math.max(0, Math.round(height) - 12);
            case "shadow_box_blast" -> life(power, phase) + Math.max(0, Math.round(height) - 16);
            case "shadow_biome" -> life(power, phase) + Math.max(0, Math.round(height) - 26);
            case "shadow_world", "shadow_galaxy" -> life(power, phase) + Math.max(0, Math.round(height) - 30);
            default -> life(power, phase);
        };
    }

    /**
     * Some effects stay up: a cage, a vortex, a mark, a held look. When the same one is set off again on the same target, the one that is already
     * there goes back to this tick, the start of its middle part, instead of a second one growing through the first. 0: every hit shows its own.
     */
    public static int again(String power, int phase) {
        if (phase == HELD) return 9;
        if (phase == SECOND) return 0;
        return switch (power) {
            case "glacial_prison", "tidal_cage", "storm_vortex" -> 11;
            case "inferno_eruption" -> 10;
            case "death_sentence" -> 9;
            case "winters_grasp", "plague_bearer", "shadow_charge" -> 8;
            case "shadow_cocoon" -> 10;
            case "shadow_box" -> 20;
            default -> 0;
        };
    }
    /** Effects that hold on to the target move with it; the other ones that follow anyone follow the holder. */
    public static boolean onTarget(String power, int phase) {
        return phase == HIT && switch (power) { case "death_sentence", "glacial_prison", "tidal_cage", "winters_grasp", "plague_bearer" -> true; default -> false; };
    }
    /** The same moment with another seed, so that a refreshed effect keeps its shape. */
    public LegendVfxCue withSeed(int seed) { return new LegendVfxCue(power, phase, holder, follow, fx, fy, fz, holderHeight, tx, ty, tz, height, width, radius, yaw, seed, points); }
}
