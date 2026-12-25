package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.Locale;

/**
 * Explicit lifecycle state of a registered Named Weapon Legend.
 * Only legends in {@link #LOST} state may ever be resurfaced onto an NPC or Nemesis,
 * preventing relic cloning/duplication.
 */
public enum LegendState {
    HELD("held"),
    LOST("lost"),
    NEMESIS("nemesis");

    private final String serializedName;

    LegendState(String serializedName) {
        this.serializedName = serializedName;
    }

    public String getSerializedName() {
        return serializedName;
    }

    public static LegendState fromString(String raw) {
        if (raw == null || raw.isBlank()) return HELD;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (LegendState s : values()) {
            if (s.serializedName.equals(norm) || s.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return s;
            }
        }
        return HELD;
    }
}
