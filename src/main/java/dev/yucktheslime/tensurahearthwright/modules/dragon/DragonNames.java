package dev.yucktheslime.tensurahearthwright.modules.dragon;

import java.util.List;

/** Every True Dragon has a name of its own, which it keeps in both forms. All made up for this mod. */
public final class DragonNames {
    private DragonNames() {}

    static List<String> of(String species) {
        return switch (species == null ? "" : species) {
            case "storm" -> List.of("Varkesh", "Tormund", "Ozrelle", "Kaithunder", "Raijora", "Volsteir");
            case "frost" -> List.of("Isaveth", "Nivarra", "Hrimdal", "Skeldris", "Aurelisk", "Frysta");
            case "scorch" -> List.of("Pyrrhavan", "Cindrael", "Ashkaroth", "Emberis", "Solvhar", "Ignaleth");
            case "elemental" -> List.of("Quadriel", "Omnivar", "Prismaera", "Tessaroth", "Elemyra");
            case "elemental_wind" -> List.of("Zephyrael", "Galevir", "Sylpharon", "Windara", "Aerothis");
            case "elemental_earth" -> List.of("Terragon", "Bouldrek", "Gravenor", "Loamira", "Orrustan");
            case "elemental_sky" -> List.of("Caelothar", "Azurion", "Nimbryss", "Skyrenna", "Empyrel");
            case "elemental_water" -> List.of("Maelorin", "Tidessa", "Abyssarn", "Undariel", "Pelagos");
            case "chaos" -> List.of("Nyxaroth", "Voidreth", "Entrophys", "Malacryon", "Umbrazel");
            default -> List.of("Drakmere", "Wyrdane", "Scalvorn");
        };
    }

    public static String pick(String species, int roll) {
        List<String> names = of(species);
        return names.get(Math.floorMod(roll, names.size()));
    }
}
