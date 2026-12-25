package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import java.util.List;
import java.util.Locale;

/** The True Dragon elements that have an egg and a baby. */
public final class DragonElements {
    public static final List<String> ALL = List.of("storm", "frost", "scorch", "elemental", "chaos", "elemental_wind", "elemental_earth", "elemental_sky", "elemental_water");

    private DragonElements() {}

    public static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return ALL.contains(s) ? s : "storm";
    }

    /** "elemental_wind" reads as "Wind", "storm" as "Storm". */
    public static String title(String id) {
        if (id == null || id.isEmpty()) return "Storm";
        String s = id.startsWith("elemental_") ? id.substring(10) : id;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
