package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.UndeadAppearance;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Client-only rendering selection. No conversion, status effects, infection trait or saved-data mutation. */
public final class UndeadVisuals {
    private UndeadVisuals() {}

    static String raceId(LivingEntity entity) {
        if (entity == null || !ModCompat.isMcaLoaded() || !RaceVisualHooks.isVisualsEnabled())
            return null;
        RaceVisualState race;
        if (entity instanceof Player player) {
            if (!McaPlayerAppearanceGate.villagerMode(player)) return null;
            race = RaceVisualState.resolveForPlayer(player);
        } else {
            if (!"mca".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace())
                    || !McaModularAppearanceBridge.isVillagerLike(entity)
                    || !entity.hasData(ModAttachments.DESCENDANT_TENSURA.get()))
                return null;
            race = RaceVisualState.resolveForDescendant(entity, entity.getData(ModAttachments.DESCENDANT_TENSURA.get()));
        }
        return race == null || !race.humanoidForm() ? null : race.raceId();
    }

    public static UndeadAppearance.Kind kind(LivingEntity entity) {
        return UndeadAppearance.kind(raceId(entity));
    }

    public static boolean skeletal(LivingEntity entity) { return UndeadAppearance.skeletal(kind(entity)); }
    public static boolean zombie(LivingEntity entity) { return kind(entity) == UndeadAppearance.Kind.ZOMBIE; }

    /** Use the native anatomy/skin pipeline rather than a stitched human skin and soft-body swap. */
    public static boolean usesNativeAnatomy(LivingEntity entity) {
        return UndeadAppearance.nativeAnatomy(raceId(entity));
    }

    /** Render-only copy; native hair models/beards may remain in the user's saved selection for other forms. */
    public static ModularAppearance withoutFleshAccessories(ModularAppearance appearance) {
        var clean = appearance.withoutBeard();
        if (!clean.nativeHair()) return clean;
        return new ModularAppearance(clean.selected(), clean.furRgb(), clean.furTipRgb(), clean.beardRgb(),
            clean.hornRgb(), clean.featherRgb(), clean.scaleRgb(), false, clean.nativeHairId(), clean.statureGene());
    }
}
