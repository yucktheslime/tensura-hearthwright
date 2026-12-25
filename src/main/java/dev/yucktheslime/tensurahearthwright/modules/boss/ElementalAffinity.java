package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.Locale;

/**
 * The 8 elemental affinities matching the v0.4.0 Tensura-inspired elemental magic circles.
 */
public enum ElementalAffinity {
    STORM("storm", "Storm", 0x38D9FF),
    FROST("frost", "Frost", 0x7CEBFF),
    SCORCH("scorch", "Scorch", 0xFF6B2B),
    WIND("wind", "Wind", 0x7FFFD4),
    SKY("sky", "Sky", 0xB8E0FF),
    EARTH("earth", "Earth", 0xC89B54),
    ELEMENTAL("elemental", "Elemental", 0xA88BFF),
    CHAOS("chaos", "Chaos", 0xD938FF);

    private final String id;
    private final String displayName;
    private final int rgbColor;

    ElementalAffinity(String id, String displayName, int rgbColor) {
        this.id = id;
        this.displayName = displayName;
        this.rgbColor = rgbColor;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int rgbColor() { return rgbColor; }

    public static ElementalAffinity fromId(String raw) {
        if (raw == null || raw.isBlank()) return ELEMENTAL;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (ElementalAffinity a : values()) {
            if (a.id.equals(norm) || a.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return a;
            }
        }
        return switch (norm) {
            case "cave_drake", "elemental_earth" -> EARTH;
            case "gale_wyvern", "elemental_wind" -> WIND;
            case "elemental_sky" -> SKY;
            case "marsh_drake", "base" -> ELEMENTAL;
            case "hatchling_storm", "egg_storm" -> STORM;
            case "hatchling_frost", "egg_frost" -> FROST;
            case "hatchling_scorch", "egg_scorch" -> SCORCH;
            case "hatchling_chaos", "egg_chaos" -> CHAOS;
            default -> ELEMENTAL;
        };
    }
}
