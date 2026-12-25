package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import java.util.*;
import java.util.regex.Pattern;

/** Immutable, bounded authoring contract. No executable strings or arbitrary rewards. */
public record DialogueTree(String id, String start, String progress, String ready,
                           Objective objective, Map<String, Node> nodes) {
    public static final int MAX_NODES = 64;
    public enum Phase { OFFERED, ACTIVE, READY, COMPLETED, DECLINED, FAILED }
    public enum Action { NONE, ACCEPT, DECLINE, COMPLETE, FAIL, LEAVE }
    public record Objective(String entity, int count) {
        public Objective {
            if (entity == null || !entity.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || count < 1 || count > 1000) throw new IllegalArgumentException("bad kill objective");
        }
    }
    public record Choice(String id, String label, String next, Action action, Set<Phase> phases) {
        public Choice {
            id = identifier(id);
            label = line(label, 42);
            if (label.contains("|")) throw new IllegalArgumentException("reserved separator");
            if (next != null) next = identifier(next);
            action = Objects.requireNonNull(action);
            phases = Set.copyOf(phases);
            if (phases.isEmpty()) throw new IllegalArgumentException("choice needs phases");
            if (action != Action.LEAVE && next == null) throw new IllegalArgumentException("next required");
            if (action == Action.ACCEPT && !phases.equals(Set.of(Phase.OFFERED))
                    || action == Action.DECLINE && !phases.equals(Set.of(Phase.OFFERED))
                    || action == Action.COMPLETE && !phases.equals(Set.of(Phase.READY))
                    || action == Action.FAIL && !phases.equals(Set.of(Phase.ACTIVE)))
                throw new IllegalArgumentException("action/phase mismatch: " + id);
        }
    }
    public record Node(String id, String line, List<Choice> choices) {
        public Node {
            id = identifier(id); line = DialogueTree.line(line, 240); choices = List.copyOf(choices);
            if (choices.isEmpty() || choices.size() > 5) throw new IllegalArgumentException("1..5 choices");
            if (choices.stream().map(Choice::id).distinct().count() != choices.size())
                throw new IllegalArgumentException("duplicate choice IDs");
        }
    }
    public DialogueTree {
        id = identifier(id); start = identifier(start); progress = identifier(progress); ready = identifier(ready);
        Objects.requireNonNull(objective);
        nodes = Map.copyOf(nodes);
        if (nodes.size() > MAX_NODES || !nodes.containsKey(start) || !nodes.containsKey(progress)
                || !nodes.containsKey(ready)) throw new IllegalArgumentException("bad root/progress/ready");
        for (var entry : nodes.entrySet()) {
            if (!entry.getKey().equals(entry.getValue().id())) throw new IllegalArgumentException("node ID mismatch");
            for (Choice c : entry.getValue().choices())
                if (c.next() != null && !nodes.containsKey(c.next())) throw new IllegalArgumentException("missing node " + c.next());
        }
        // Reject dead ends and require each entry phase to have an available button.
        if (nodes.get(start).choices().stream().noneMatch(c -> c.phases().contains(Phase.OFFERED))
                || nodes.get(progress).choices().stream().noneMatch(c -> c.phases().contains(Phase.ACTIVE))
                || nodes.get(ready).choices().stream().noneMatch(c -> c.phases().contains(Phase.READY)))
            throw new IllegalArgumentException("entry has no phase-valid choices");
    }
    public static String identifier(String value) {
        if (value == null || !Pattern.matches("[a-z0-9_]{1,64}", value))
            throw new IllegalArgumentException("invalid ID");
        return value;
    }
    private static String line(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max ||
                value.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("invalid dialogue text");
        return value;
    }
    public Node entry(Phase phase, String terminalNode) {
        return nodes.get(switch (phase) {
            case OFFERED -> start; case ACTIVE -> progress; case READY -> ready;
            case COMPLETED, DECLINED, FAILED -> terminalNode != null && nodes.containsKey(terminalNode) ? terminalNode : start;
        });
    }
}
