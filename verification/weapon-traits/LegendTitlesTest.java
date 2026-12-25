import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendTitles;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponAlignment;
import java.util.*;

/** Plain Java, no Minecraft. */
public class LegendTitlesTest {
    static int n, bad;
    static void ok(boolean b, String what) { n++; if (!b) { bad++; System.out.println("FAIL " + what); } }

    public static void main(String[] args) {
        Random r = new Random(11);
        List<String> powers = new ArrayList<>(LegacyWeaponRules.MAJOR_IDS); powers.add("");
        for (String p : powers) for (WeaponAlignment a : WeaponAlignment.values()) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < 400; i++) {
                UUID id = new UUID(r.nextLong(), r.nextLong());
                String t = LegendTitles.of(id, "minecraft:sheep", "", "Sheep", "", p, a, false);
                ok(t.contains("Sheep"), "victim is named: " + t);
                ok(t.equals(LegendTitles.of(id, "minecraft:sheep", "", "Sheep", "", p, a, false)), "stays the same");
                ok(Character.isUpperCase(t.charAt(0)) && t.contains(", ") && t.length() < 80, "reads well: " + t);
                String d = LegendTitles.of(id, "", "", "", "", p, a, true);
                ok(d.endsWith("Awakened by Decree") && Character.isUpperCase(d.charAt(0)), "decree: " + d);
                seen.add(t);
            }
            ok(seen.size() >= 70, "at least 70 different titles turn up, got " + seen.size() + " for " + p);
        }
        Set<String> dragons = new HashSet<>();
        for (String k : "storm frost scorch elemental elemental_wind elemental_earth elemental_sky elemental_water chaos".split(" "))
            dragons.add(LegendTitles.of(new UUID(1, 2), "tensura_hearthwright:true_dragon", k, "True Dragon", "Varkesh", "genocide", WeaponAlignment.NEUTRAL, false));
        ok(dragons.size() == 9, "each dragon its own");
        UUID u = new UUID(5, 9);
        System.out.println(LegendTitles.of(u, "minecraft:wither", "", "Wither", "", "genocide", WeaponAlignment.NEUTRAL, false));
        System.out.println(LegendTitles.of(u, "tensura_hearthwright:true_dragon", "storm", "Storm True Dragon", "Varkesh", "true_edge", WeaponAlignment.VALOR, false));
        System.out.println(LegendTitles.of(u, "minecraft:zombie", "", "Zombie", "", "life_reaver", WeaponAlignment.VALOR, false));
        System.out.println(LegendTitles.of(u, "minecraft:player", "", "Player", "Marcus", "abyssal_feast", WeaponAlignment.MALICE, false));
        System.out.println(LegendTitles.of(u, "tensura:orc_disaster", "", "Orc Disaster", "", "sovereign_vitality", WeaponAlignment.VALOR, false));
        System.out.println(LegendTitles.of(u, "minecraft:pillager", "", "Pillager", "", "", WeaponAlignment.VALOR, false));
        System.out.println(n + " checks, " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
