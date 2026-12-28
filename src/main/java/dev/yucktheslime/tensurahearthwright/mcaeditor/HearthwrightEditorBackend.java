package dev.yucktheslime.tensurahearthwright.mcaeditor;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import dev.yucktheslime.tensurahearthwright.data.ReptileEyePlacement;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.item.RacialMcaVillagerSpawnItem;
import dev.yucktheslime.tensurahearthwright.modules.appearance.RaceColorLockHandler;
import dev.yucktheslime.tensurahearthwright.modules.appearance.RaceHeightLockHandler;
import dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncModularAppearancePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Connects the race page to Hearthwright v0.6.6's catalog, attachments, race locks and sync payloads. */
final class HearthwrightEditorBackend implements TensuraEditorBackend {
    /** Offered besides the races of the villager eggs. The catalog has more evolved forms; a villager that has one keeps it. */
    private static final List<String> BASE_RACES = List.of(
            "tensura:beastfolk", "tensura:dwarf", "tensura:elf", "tensura:ogre", "tensura:kijin",
            "tensura:lizardman", "tensura:lesser_daemon", "tensura:greater_daemon", "tensura:arch_daemon");

    /** The model slots plus the subtype pseudo-slot. */
    private record Catalog(String currentRace, String secondary, boolean humanoid, String gender) implements RaceCatalog {
        @Override
        public List<String> raceIds() {
            Set<String> races = new LinkedHashSet<>(BASE_RACES);
            races.retainAll(ModularTraitCatalog.raceIds());
            // The egg items know the exact race ids they stamp, Majin's included.
            for (Item item : BuiltInRegistries.ITEM) {
                if (item instanceof RacialMcaVillagerSpawnItem egg) {
                    races.add(egg.getRaceId());
                }
            }
            if(dev.yucktheslime.tensurahearthwright.data.CultivationAppearance.ids().contains(currentRace)||dev.yucktheslime.tensurahearthwright.data.AscensionAppearance.ids().contains(currentRace)||dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.ids().contains(currentRace))races.add(currentRace);
            return List.copyOf(races);
        }

        @Override
        public List<SlotSpec> slots(String raceId, String subtype) {
            boolean same = raceId.equals(currentRace);
            String second = same ? secondary : "";
            boolean form = !same || humanoid;
            String primary = ModularTraitCatalog.primary(raceId, subtype, form);

            List<SlotSpec> slots = new ArrayList<>();
            List<String> subtypes = subtypes(raceId);
            if (subtypes.size() > 1) {
                slots.add(new SlotSpec(SlotSpec.SUBTYPE, subtypes, ModularTraitCatalog.primary(raceId, "", true), false));
            }
            // The models drawn while nothing is stored. adult = true lists beards; adultMaleOnly decides who may use them.
            List<String> drawn = ModularTraitCatalog.resolve(raceId, primary, second, form, true, Map.of(), false, "");
            ModularTraitCatalog.options(raceId, primary, second, form, true).forEach((slot, options) -> {
                // Human-faced female Dragonewts keep their native MCA eyes; the custom reptile pair
                // is only meaningful for fully scaled lizardfolk and male Dragonewts.
                if(slot.equals(ReptileEyePlacement.SLOT)&&!primary.startsWith("lizardman:")&&!"MALE".equals(gender))return;
                String shown = slot.equals(ReptileEyePlacement.SLOT)?ReptileEyePlacement.SIDE.id():drawn.stream().filter(model -> ModularTraitCatalog.slot(model).equals(slot)).findFirst().orElse("none");
                slots.add(new SlotSpec(slot, options, shown, slot.equals(SlotSpec.BEARD)));
            });
            return List.copyOf(slots);
        }
    }

    @Override
    public boolean manages(LivingEntity villager) {
        return McaModularAppearanceBridge.isVillagerLike(villager);
    }

    @Override
    public boolean allowsBeard(LivingEntity villager) {
        return McaModularAppearanceBridge.allowsBeard(villager);
    }

    @Override
    public RaceCatalog catalog(LivingEntity villager) {
        AppearanceGenetics now = HearthwrightLineage.current(villager);
        String gender=McaModularAppearanceBridge.genderName(villager);
        return now == null ? new Catalog("", "", true,gender) : new Catalog(now.raceId(), now.secondarySubtypeId(), now.humanoidForm(),gender);
    }

    @Override
    public RaceSelection read(LivingEntity villager) {
        AppearanceGenetics now = HearthwrightLineage.current(villager);
        if (now == null) {
            return RaceSelection.NONE;
        }
        Map<String, String> parts = new HashMap<>(looks(villager, now).appearance().selected());
        if (subtypes(now.raceId()).size() > 1) {
            parts.put(SlotSpec.SUBTYPE, now.subtypeId());
        }
        return new RaceSelection(now.raceId(), parts);
    }

    @Override
    public void preview(LivingEntity previewVillager, LivingEntity source, RaceSelection selection) {
        write(previewVillager, source, selection);
    }

    @Override
    public void apply(LivingEntity villager, RaceSelection selection) {
        write(villager, villager, selection);
        if (selection.isNone()) {
            // The height handler only reconciles dwarfism for villagers that still have a race.
            ModularAppearanceData looks = villager.getData(ModAttachments.MODULAR_APPEARANCE.get());
            boolean owned = McaModularAppearanceBridge.reconcileDwarfism(villager, "", looks.raceOwnedDwarfism());
            villager.setData(ModAttachments.MODULAR_APPEARANCE.get(), looks.withRaceOwnedDwarfism(owned));
        }
        RaceColorLockHandler.refreshOne(villager);
        RaceHeightLockHandler.apply(villager);
        SyncDescendantTensuraPayload.broadcast(villager);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(villager,
                new SyncModularAppearancePayload(villager.getId(), villager.getData(ModAttachments.MODULAR_APPEARANCE.get())));
    }

    void applyEvolution(LivingEntity villager,RaceSelection selection){
        var old=stored(villager);
        apply(villager,selection);
        var next=HearthwrightLineage.current(villager);
        if(next==null||!next.raceId().equals(selection.race()))return;
        var fresh=stored(villager);
        var before=old.appearance();
        var selected=new java.util.LinkedHashMap<>(fresh.appearance().selected());
        selected.putAll(selection.parts());
        var kept=new ModularAppearance(selected,before.furRgb(),before.furTipRgb(),before.beardRgb(),before.hornRgb(),
                before.featherRgb(),before.scaleRgb(),before.nativeHair(),before.nativeHairId(),before.statureGene());
        var locked=RaceColorLock.lockModular(kept,next);
        villager.setData(ModAttachments.MODULAR_APPEARANCE.get(),ModularAppearanceData.enforceBeardGender(villager, fresh.withAppearance(locked)));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(villager,new SyncModularAppearancePayload(villager.getId(),villager.getData(ModAttachments.MODULAR_APPEARANCE.get())));
    }

    /** Works out both attachments from {@code source} and stores them on {@code target}; the same entity when saving. */
    private void write(LivingEntity target, LivingEntity source, RaceSelection selection) {
        AppearanceGenetics now = HearthwrightLineage.current(source);
        DescendantTensuraData lineage;
        ModularAppearanceData looks;
        if (selection.isNone()) {
            lineage = HearthwrightLineage.withoutRace(source);
            // Seeded without parts: unseeded data would make the renderer invent random ones.
            looks = withParts(stored(source), Map.of(SlotSpec.BEARD, "none"));
        } else {
            boolean sameRace = now != null && now.raceId().equals(selection.race());
            lineage = HearthwrightLineage.withRace(source, selection.race(), subtype(source, selection));
            AppearanceGenetics next = lineage.appearance();
            ModularAppearanceData base = sameRace ? looks(source, now)
                    : seeded(source, next).withRaceOwnedDwarfism(stored(source).raceOwnedDwarfism());
            Map<String, String> parts = new HashMap<>(selection.parts());
            String oldBeard = base.appearance().selected().get(SlotSpec.BEARD);
            if (sameRace && oldBeard != null && !allowsBeard(target)) {
                parts.put(SlotSpec.BEARD, oldBeard); // a boy keeps his inherited beard for later; others lose it just below
            }
            looks = withParts(base, parts);
            looks = looks.withAppearance(RaceColorLock.lockModular(looks.appearance(), next));
        }
        target.setData(ModAttachments.DESCENDANT_TENSURA.get(), lineage);
        target.setData(ModAttachments.MODULAR_APPEARANCE.get(), ModularAppearanceData.enforceBeardGender(target, looks));
    }

    /** The chosen subtype, the one the villager has, or the only one this race can have. */
    private static String subtype(LivingEntity source, RaceSelection selection) {
        String race = selection.race();
        String chosen = selection.part(SlotSpec.SUBTYPE);
        if (!chosen.isEmpty()) {
            return chosen;
        }
        AppearanceGenetics now = HearthwrightLineage.current(source);
        if (now != null && now.raceId().equals(race)) {
            return now.subtypeId();
        }
        return subtypes(race).size() > 1 ? ModularTraitCatalog.primary(race, "", true)
                : AppearanceGenetics.defaultForRace(race, HearthwrightLineage.seed(source)).subtypeId();
    }

    /** Without the slime blob, which is a body form and not a look to pick. */
    private static List<String> subtypes(String race) {
        return ModularTraitCatalog.subtypes(race).stream().filter(subtype -> !subtype.equals("slime:blob")).toList();
    }

    private static ModularAppearanceData stored(LivingEntity villager) {
        return villager.hasData(ModAttachments.MODULAR_APPEARANCE.get())
                ? villager.getData(ModAttachments.MODULAR_APPEARANCE.get()) : ModularAppearanceData.EMPTY;
    }

    /** What is drawn now. Until something is stored, RaceTraitRenderLayer draws these same seeded defaults. */
    private static ModularAppearanceData looks(LivingEntity villager, AppearanceGenetics now) {
        ModularAppearanceData stored = stored(villager);
        return stored.seeded() ? stored : seeded(villager, now).withRaceOwnedDwarfism(stored.raceOwnedDwarfism());
    }

    private static ModularAppearanceData seeded(LivingEntity villager, AppearanceGenetics look) {
        return ModularAppearanceData.createSeeded(look.raceId(), look.subtypeId(), look.secondarySubtypeId(), look.humanoidForm(),
                HearthwrightLineage.seed(villager), look.hairColorRgb(), look.accentColorRgb());
    }

    /** Only the chosen parts change; colours, hair and stature stay as they are. */
    private static ModularAppearanceData withParts(ModularAppearanceData data, Map<String, String> parts) {
        ModularAppearance old = data.appearance();
        // ModularAppearance itself drops the "subtype" entry: it keeps only its EDITABLE_SLOTS.
        return data.withAppearance(new ModularAppearance(parts, old.furRgb(), old.furTipRgb(), old.beardRgb(), old.hornRgb(),
                old.featherRgb(), old.scaleRgb(), old.nativeHair(), old.nativeHairId(), old.statureGene()));
    }
}

