package dev.yucktheslime.tensurahearthwright.mcaeditor;

import java.util.List;

/** The races and parts that exist. Must give the same answer on the client and the server. */
public interface RaceCatalog {
    /** Races a villager can be switched to, in display order, without the empty "plain MCA villager" entry. */
    List<String> raceIds();

    /** Slots for a race and subtype, in display order. An empty or unknown subtype means the race's default one. */
    List<SlotSpec> slots(String raceId, String subtype);

    default List<SlotSpec> slots(RaceSelection selection) {
        return selection.isNone() ? List.of() : slots(selection.race(), selection.part(SlotSpec.SUBTYPE));
    }
}

