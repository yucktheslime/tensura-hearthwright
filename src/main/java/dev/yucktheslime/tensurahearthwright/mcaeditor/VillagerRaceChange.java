package dev.yucktheslime.tensurahearthwright.mcaeditor;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;

/** Gives a villager another race the way the editor page does: same villager, name, family, job and memories. */
public final class VillagerRaceChange {
    private VillagerRaceChange() {}

    public static void apply(LivingEntity villager, String race) {
        new HearthwrightEditorBackend().apply(villager, new RaceSelection(race, Map.of()));
    }

    /** The race it has now, or an empty text for a plain MCA villager. */
    public static String current(LivingEntity villager) {
        var now = HearthwrightLineage.current(villager);
        return now == null ? "" : now.raceId();
    }
}
