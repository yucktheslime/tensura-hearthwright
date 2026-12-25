package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.function.Predicate;

/** Water spells for the Water True Dragon, from whichever add-on is installed. Only names them by ID, so the mod still runs without it. */
public final class WaterSpells {
    /** First installed one wins. */
    static final List<List<String>> ADDONS = List.of(
        List.of("somakespells:water_spear", "somakespells:water_ball", "somakespells:hydro_slash"),
        List.of("hazennstuff:water_bolt", "hazennstuff:hydrobullet", "hazennstuff:razorblade_typhoon"));

    private WaterSpells() {}

    /** The spell the dragon was going to cast, or a water one when it is the Water dragon. */
    public static String orWater(LivingEntity caster, String spell) {
        if (!(caster instanceof TrueDragonEntity dragon) || !"elemental_water".equals(dragon.getSpecies())) return spell;
        List<String> known = known(ModList.get()::isLoaded);
        return known.isEmpty() ? spell : known.get(caster.getRandom().nextInt(known.size()));
    }

    static List<String> known(Predicate<String> installed) {
        for (List<String> spells : ADDONS) if (installed.test(spells.get(0).substring(0, spells.get(0).indexOf(':')))) return spells;
        return List.of();
    }
}
