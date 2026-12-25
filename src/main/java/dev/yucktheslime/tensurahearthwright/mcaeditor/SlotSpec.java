package dev.yucktheslime.tensurahearthwright.mcaeditor;

import java.util.List;

/**
 * One choosable slot of a race. "none" is an ordinary option where the catalog allows it.
 *
 * @param id            the catalog's slot id ("ears", "tail", "horns", "wings", "beard") or {@link #SUBTYPE}
 * @param options       ids allowed here, in display order
 * @param defaultPart   what the villager shows while nothing is stored for this slot
 * @param adultMaleOnly true for beards: only adult male MCA villagers may have it
 */
public record SlotSpec(String id, List<String> options, String defaultPart, boolean adultMaleOnly) {
    /** Not a model slot: the race's subtype, such as the beastman's animal. */
    public static final String SUBTYPE = "subtype";
    public static final String BEARD = "beard";

    public SlotSpec {
        options = List.copyOf(options);
        adultMaleOnly = adultMaleOnly || BEARD.equals(id);
    }
}

