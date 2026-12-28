package dev.yucktheslime.tensurahearthwright.mcaeditor;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;

/** Gives a villager another race the way the editor page does: same villager, name, family, job and memories. */
public final class VillagerRaceChange {
    private VillagerRaceChange() {}

    public static void apply(LivingEntity villager, String race) {
        new HearthwrightEditorBackend().apply(villager, new RaceSelection(race, Map.of()));
    }

    public static void evolveAppearance(LivingEntity villager,String race) {
        var old=HearthwrightLineage.current(villager);
        var data=villager.getData(dev.yucktheslime.tensurahearthwright.registry.ModAttachments.MODULAR_APPEARANCE.get());
        var choices=new java.util.LinkedHashMap<String,String>();
        String subtype=dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog.primary(race,old==null?"":old.subtypeId(),true);
        choices.put(SlotSpec.SUBTYPE,subtype);
        var permitted=dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog.options(race,subtype,"",true,true);
        data.appearance().selected().forEach((slot,id)->{if(permitted.getOrDefault(slot,java.util.List.of()).contains(id))choices.put(slot,id);});
        new HearthwrightEditorBackend().applyEvolution(villager,new RaceSelection(race,choices));
    }

    public static String subtype(LivingEntity villager) {
        var now=HearthwrightLineage.current(villager);
        return now==null?"":now.subtypeId();
    }

    /** The race it has now, or an empty text for a plain MCA villager. */
    public static String current(LivingEntity villager) {
        var now = HearthwrightLineage.current(villager);
        return now == null ? "" : now.raceId();
    }
}
