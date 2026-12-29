package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import java.util.*;
import java.util.random.RandomGenerator;

/** Server-owned identity transaction. No client input, race assumptions or chunk-load restocking. */
public final class HerSummonContract {
    public enum Phase { UNBOUND, PREPARING_FIRST, MANIFESTED, DISMISSED, PREPARING_RETURN, LOCKED }
    public enum EarthItem { LASER_POINTER, LIGHTER, BANDAGE, PHARMACY_KIT }
    public record State(Phase phase, UUID owner, UUID actor, long generation, List<EarthItem> supplies) {
        public State {
            Objects.requireNonNull(phase); supplies = List.copyOf(supplies);
            if (generation < 0 || supplies.size() > 6) throw new IllegalArgumentException("invalid contract");
            if (phase == Phase.UNBOUND && (owner != null || actor != null || generation != 0 || !supplies.isEmpty())) throw new IllegalArgumentException("unbound state");
            if (phase != Phase.UNBOUND && phase != Phase.LOCKED && (owner == null || actor == null || owner.equals(actor))) throw new IllegalArgumentException("missing identity");
            if (phase == Phase.PREPARING_FIRST && (generation != 0 || !supplies.isEmpty())) throw new IllegalArgumentException("first cast");
            if (EnumSet.of(Phase.MANIFESTED,Phase.DISMISSED,Phase.PREPARING_RETURN).contains(phase) && generation == 0) throw new IllegalArgumentException("uncommitted");
        }
        public static State empty() { return new State(Phase.UNBOUND,null,null,0,List.of()); }
        public static State locked(UUID owner, UUID actor) { return new State(Phase.LOCKED,owner,actor,0,List.of()); }
        public boolean owns(UUID id) { return id != null && id.equals(owner) && phase != Phase.LOCKED; }
        public boolean matches(UUID caster,UUID entity) { return owns(caster) && entity != null && entity.equals(actor); }
        public boolean pending() { return phase == Phase.PREPARING_FIRST || phase == Phase.PREPARING_RETURN; }
    }
    public static State start(State s,UUID owner,UUID newActor,boolean eligible) {
        if (!eligible || owner == null || newActor == null || owner.equals(newActor)) return s;
        if (s.phase == Phase.UNBOUND) return new State(Phase.PREPARING_FIRST,owner,newActor,0,List.of());
        if (s.phase == Phase.DISMISSED && s.matches(owner,newActor)) return new State(Phase.PREPARING_RETURN,s.owner,s.actor,s.generation,s.supplies);
        return s;
    }
    public static State commit(State s,UUID owner,UUID actor,RandomGenerator random) {
        if (!s.pending() || !s.matches(owner,actor) || s.generation == Long.MAX_VALUE) return s;
        int count = 3 + random.nextInt(3);
        List<EarthItem> supply = new ArrayList<>(count);
        for (int i=0;i<count;i++) supply.add(EarthItem.values()[random.nextInt(EarthItem.values().length)]);
        return new State(Phase.MANIFESTED,s.owner,s.actor,s.generation+1,supply);
    }
    public static State abort(State s,UUID owner,UUID actor) {
        if (!s.pending() || !s.matches(owner,actor)) return s;
        return s.phase == Phase.PREPARING_FIRST ? State.empty() : new State(Phase.DISMISSED,s.owner,s.actor,s.generation,s.supplies);
    }
    public static State dismiss(State s,UUID owner,UUID actor) {
        return s.phase == Phase.MANIFESTED && s.matches(owner,actor) ? new State(Phase.DISMISSED,s.owner,s.actor,s.generation,s.supplies) : s;
    }
    /** Only a successfully resolved native action may consume the current first item. */
    public static State spend(State s,UUID actor,EarthItem item) {
        if (s.phase != Phase.MANIFESTED || !Objects.equals(s.actor,actor) || s.supplies.isEmpty() || s.supplies.getFirst()!=item) return s;
        return new State(s.phase,s.owner,s.actor,s.generation,s.supplies.subList(1,s.supplies.size()));
    }
    private HerSummonContract(){}
}
