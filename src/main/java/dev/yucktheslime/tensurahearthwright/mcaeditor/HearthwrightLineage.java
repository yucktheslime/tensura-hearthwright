package dev.yucktheslime.tensurahearthwright.mcaeditor;

import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.world.entity.LivingEntity;

/** Reads a villager's race from DescendantTensuraData and works out the data for another one. Writes nothing itself. */
final class HearthwrightLineage {
    /** Enough to meet every subtype of a race: a beastman has the most, nine, and each seed picks one at random. */
    private static final int SUBTYPE_SEARCH = 256;

    private HearthwrightLineage() {
    }

    /** The villager's race and looks, or null for a plain MCA villager. "Seeded" is also what the race locks go by. */
    static AppearanceGenetics current(LivingEntity villager) {
        DescendantTensuraData data = stored(villager);
        if (!data.seeded()) {
            return null;
        }
        if (!AppearanceGenetics.DEFAULT.equals(data.appearance())) {
            return data.appearance();
        }
        // Old saves hold only the parents' races. RaceVisualState.resolveForDescendant draws them this way too.
        String parentRace = data.motherRaceId().isBlank() ? data.fatherRaceId() : data.motherRaceId();
        return parentRace.isBlank() ? data.appearance() : AppearanceGenetics.defaultForRace(parentRace, seed(villager));
    }

    /**
     * The villager's data with this race and subtype. Magicules, skills, adoption and lineage tier stay. A new race also
     * replaces both parent race ids, as RacialMcaVillagerSpawnItem does, because the height lock blends the parents'.
     */
    static DescendantTensuraData withRace(LivingEntity villager, String race, String subtype) {
        DescendantTensuraData old = stored(villager);
        AppearanceGenetics now = current(villager);
        if (now == null || !now.raceId().equals(race)) {
            return copy(old, true, race, race, defaults(villager, race, subtype));
        }
        return copy(old, true, old.motherRaceId(), old.fatherRaceId(),
                now.subtypeId().equals(subtype) ? now : withSubtype(villager, now, subtype));
    }

    /** The same data without a race. Not seeded, so the colour and height locks let go. */
    static DescendantTensuraData withoutRace(LivingEntity villager) {
        return copy(stored(villager), false, "", "", AppearanceGenetics.DEFAULT);
    }

    /** The seed RacialMcaVillagerSpawnItem uses, so client preview and server agree on random looks. */
    static long seed(LivingEntity villager) {
        return villager.getUUID().getMostSignificantBits() ^ villager.getUUID().getLeastSignificantBits();
    }

    private static DescendantTensuraData stored(LivingEntity villager) {
        return villager.hasData(ModAttachments.DESCENDANT_TENSURA.get())
                ? villager.getData(ModAttachments.DESCENDANT_TENSURA.get()) : DescendantTensuraData.EMPTY;
    }

    /** Another horn count keeps an ogre's clan colours; another animal gets that animal's colours. */
    private static AppearanceGenetics withSubtype(LivingEntity villager, AppearanceGenetics now, String subtype) {
        AppearanceGenetics kept = recolour(now, subtype, now);
        return RaceColorLock.isLocked(kept) ? kept : recolour(now, subtype, defaults(villager, now.raceId(), subtype));
    }

    private static AppearanceGenetics recolour(AppearanceGenetics base, String subtype, AppearanceGenetics colours) {
        return new AppearanceGenetics(base.raceId(), subtype, base.secondarySubtypeId(), base.humanoidForm(),
                colours.skinColorRgb(), colours.hairColorRgb(), colours.eyeColorRgb(), colours.accentColorRgb(),
                base.hairStyleId(), base.heightScale());
    }

    /** defaultForRace picks the subtype from the seed and takes no wish, so try seeds until it picks the wanted one. */
    private static AppearanceGenetics defaults(LivingEntity villager, String race, String subtype) {
        long seed = seed(villager);
        AppearanceGenetics first = AppearanceGenetics.defaultForRace(race, seed);
        AppearanceGenetics look = first;
        for (int i = 1; i < SUBTYPE_SEARCH && !look.subtypeId().equals(subtype); i++) {
            look = AppearanceGenetics.defaultForRace(race, seed + i);
        }
        return look.subtypeId().equals(subtype) ? look : RaceColorLock.lock(recolour(first, subtype, first));
    }

    private static DescendantTensuraData copy(DescendantTensuraData old, boolean seeded, String mother, String father, AppearanceGenetics look) {
        return new DescendantTensuraData(seeded, old.adopted(), mother, father, old.seededEp(), old.seededMagicules(),
                old.inheritedSkillIds(), old.reputationApplied(), old.lineageTier(), look, old.schemaVersion(), old.comingOfAgePlayed());
    }
}

