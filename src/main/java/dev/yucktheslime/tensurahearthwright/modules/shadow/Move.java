package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;

import java.util.List;

/**
 * Everything a shadow slime can do. step: which step of the slow path wakes it. Full Release has all of them at once, except the two All-Range ones,
 * which belong to the slow path alone. cost: part of the magicules one can hold. rest: seconds.
 */
public enum Move {
    ATOMIC("atomic", ShadowRules.QUIET, Strike.ATOMIC),
    ALL_RANGE("all_range", ShadowRules.WHOLE, Strike.BOX),
    ALL_RANGE_RELEASE("all_range_release", ShadowRules.WHOLE, Strike.BIOME),
    RECOVERY("recovery", ShadowRules.ATOMIC, Strike.RECOVERY),

    ARMS("arms", ShadowRules.BLADE, 0, 0),
    FORM("form", 0, 0, 2),
    WHIRL("whirl", ShadowRules.BLADE, 0.03, 8),
    /** Every shot is paid by itself. */
    BULLETS("bullets", ShadowRules.BLADE, 0.004, 0),
    CHAINS("chains", ShadowRules.SUIT, 0.05, 20),
    THREADS("threads", ShadowRules.QUIET, 0.08, 30),
    WINGS("wings", ShadowRules.ATOMIC, 0, 1),
    DRAGONS("dragons", ShadowRules.WHOLE, 0.15, 45),

    SLOW("slow", 0, 0.10, 40),
    VANISH("vanish", 0, 0.04, 30),
    SENSE("sense", ShadowRules.BLADE, 0.01, 10),
    AFTERIMAGE("afterimage", ShadowRules.SUIT, 0.05, 25),

    /** The world buster. Full Release has it at once, but it only answers whoever has a spirit of every element; the slow path has earned it at its end. */
    WORLD_BUSTER("world_buster", ShadowRules.WHOLE, Strike.WORLD),
    /** The main attraction, through the whole galaxy: for the slow path alone. New moves go behind this one, so that no saved mode changes its meaning. */
    ALMIGHTY("almighty", ShadowRules.WHOLE, Strike.GALAXY);

    /** The three skills these are sorted into. */
    public static final List<Move> LIGHT = List.of(ATOMIC, ALL_RANGE, ALL_RANGE_RELEASE, RECOVERY, WORLD_BUSTER, ALMIGHTY), SLIME = List.of(ARMS, FORM, WHIRL, BULLETS, CHAINS, THREADS, WINGS, DRAGONS), MIND = List.of(SLOW, AFTERIMAGE, VANISH, SENSE);

    public final String id;
    public final int step, rest;
    public final double cost;
    public final Strike strike;

    Move(String id, int step, double cost, int rest) {
        this.id = id;
        this.step = step;
        this.cost = cost;
        this.rest = rest;
        this.strike = null;
    }

    Move(String id, int step, Strike strike) {
        this.id = id;
        this.step = step;
        this.strike = strike;
        this.cost = strike.cost;
        this.rest = strike.rest;
    }

    public boolean open(ShadowState s) {
        return s.path() == ShadowState.Path.FULL ? this != ALL_RANGE && this != ALL_RANGE_RELEASE && this != ALMIGHTY : s.path() == ShadowState.Path.SLOW && s.growth() >= step;
    }

    /** The slow path's third step has only the small Atomic. */
    public Strike strike(ShadowState s) { return this == ATOMIC && s.path() == ShadowState.Path.SLOW && s.growth() < ShadowRules.ATOMIC ? Strike.QUIET : strike; }
}
