package dev.yucktheslime.tensurahearthwright.mcaeditor;

import java.util.Map;
import java.util.TreeMap;

/**
 * What the race page edits: a race id plus one chosen part id per slot. An empty race means a plain MCA villager.
 * An absent slot means the race's default look, not "none". Pure Java, immutable.
 */
public record RaceSelection(String race, Map<String, String> parts) {
    public static final RaceSelection NONE = new RaceSelection("", Map.of());

    public RaceSelection {
        race = race == null ? "" : race;
        Map<String, String> kept = new TreeMap<>();
        if (parts != null) {
            parts.forEach((slot, part) -> {
                if (slot != null && part != null && !part.isEmpty()) {
                    kept.put(slot, part);
                }
            });
        }
        parts = Map.copyOf(kept);
    }

    public boolean isNone() {
        return race.isEmpty();
    }

    /** The part in this slot, or an empty string. */
    public String part(String slot) {
        return parts.getOrDefault(slot, "");
    }

    /** An empty part clears the slot. */
    public RaceSelection withPart(String slot, String part) {
        Map<String, String> next = new TreeMap<>(parts);
        next.put(slot, part == null ? "" : part);
        return new RaceSelection(race, next);
    }
}

