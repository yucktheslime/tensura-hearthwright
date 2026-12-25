package dev.yucktheslime.tensurahearthwright.mcaeditor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Every rule about which selections are legal. Pure Java: the server validates with it, the page only uses it for hints. */
public final class RaceSelectionRules {
    public enum Problem {
        UNKNOWN_RACE, PARTS_WITHOUT_RACE, SLOT_NOT_ALLOWED, PART_NOT_ALLOWED, ADULT_MALE_ONLY;

        public String langKey() {
            return "gui.tensura_hearthwright.race_editor.problem." + name().toLowerCase(Locale.ROOT);
        }
    }

    private RaceSelectionRules() {
    }

    /**
     * Strict check. Empty means the selection may be saved. Never repairs what a client sent.
     *
     * @param currentRace the race the villager has now. Keeping it is allowed even if the page does not offer it, so
     *                    the parts of an evolved race can be edited.
     */
    public static Optional<Problem> validate(RaceSelection selection, RaceCatalog catalog, String currentRace, boolean allowsBeard) {
        if (selection.isNone()) {
            return selection.parts().isEmpty() ? Optional.empty() : Optional.of(Problem.PARTS_WITHOUT_RACE);
        }
        if (!catalog.raceIds().contains(selection.race()) && !selection.race().equals(currentRace)) {
            return Optional.of(Problem.UNKNOWN_RACE);
        }
        List<SlotSpec> slots = catalog.slots(selection);
        for (Map.Entry<String, String> chosen : selection.parts().entrySet()) {
            SlotSpec slot = find(slots, chosen.getKey());
            if (slot == null) {
                return Optional.of(Problem.SLOT_NOT_ALLOWED);
            }
            if (!slot.options().contains(chosen.getValue())) {
                return Optional.of(Problem.PART_NOT_ALLOWED);
            }
            if (slot.adultMaleOnly() && !allowsBeard) {
                return Optional.of(Problem.ADULT_MALE_ONLY);
            }
        }
        return Optional.empty();
    }

    /** Client side: drops parts that do not fit the race, the subtype or the villager. */
    public static RaceSelection normalize(RaceSelection selection, RaceCatalog catalog, boolean allowsBeard) {
        Map<String, String> parts = new TreeMap<>();
        for (SlotSpec slot : catalog.slots(selection)) {
            String chosen = selection.part(slot.id());
            if (slot.options().contains(chosen) && (allowsBeard || !slot.adultMaleOnly())) {
                parts.put(slot.id(), chosen);
            }
        }
        return new RaceSelection(selection.race(), parts);
    }

    /** What the slot shows: the stored part, or the race's default. */
    public static String shownPart(SlotSpec slot, RaceSelection selection) {
        String stored = selection.part(slot.id());
        return slot.options().contains(stored) ? stored : slot.defaultPart();
    }

    /** The next or previous choice of a slot, wrapping round. */
    public static String cyclePart(SlotSpec slot, RaceSelection selection, int step) {
        return cycle(slot.options(), shownPart(slot, selection), step);
    }

    /** The next or previous offered race, with the empty "plain MCA villager" entry first. */
    public static String cycleRace(RaceCatalog catalog, String current, int step) {
        List<String> choices = new ArrayList<>();
        choices.add("");
        choices.addAll(catalog.raceIds());
        return cycle(choices, current, step);
    }

    private static String cycle(List<String> choices, String current, int step) {
        int index = choices.indexOf(current);
        if (index < 0) { // a race the page does not offer: start from an end
            return step > 0 ? choices.getFirst() : choices.getLast();
        }
        return choices.get(Math.floorMod(index + step, choices.size()));
    }

    private static SlotSpec find(List<SlotSpec> slots, String id) {
        for (SlotSpec slot : slots) {
            if (slot.id().equals(id)) {
                return slot;
            }
        }
        return null;
    }
}

