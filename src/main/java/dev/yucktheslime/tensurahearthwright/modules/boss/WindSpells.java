package dev.yucktheslime.tensurahearthwright.modules.boss;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Wind school spells for the wind dragons, from the add-on Wind's Spellbooks. Only names it by ID, so the mod still runs without it. */
public final class WindSpells {
    public static final String MOD = "wind_spellbooks";
    static final String FALLBACK = "irons_spellbooks:magic_arrow";
    static final double CLOSE = 7;

    private WindSpells() {}

    /** Which spell to cast now. {@code mixed} is for the Elemental dragon: wind half the time, its old spell the rest. */
    public static String choose(LivingEntity caster, LivingEntity target, boolean mixed) {
        if (!ModList.get().isLoaded(MOD) || (mixed && caster.getRandom().nextBoolean())) return FALLBACK;
        return pick(caster.distanceTo(target), caster.getRandom().nextFloat());
    }

    /** Up close it mostly blows you away; further off it mixes tornadoes and wind blades. */
    static String pick(double distance, float roll) {
        if (distance < CLOSE) return id(roll < 0.65f ? "almighty_push" : "wind_blade");
        return id(roll < 0.5f ? "tornado" : "wind_blade");
    }

    private static String id(String spell) { return MOD + ":" + spell; }
}
