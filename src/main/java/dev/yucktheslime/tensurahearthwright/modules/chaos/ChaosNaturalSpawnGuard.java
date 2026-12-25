package dev.yucktheslime.tensurahearthwright.modules.chaos;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * v0.6.1 runtime guard: cancels any world-driven (natural, chunk generation, spawner, trial spawner,
 * structure, patrol, reinforcement, event, mob-summoned, breeding...) spawn of a chaos True Dragon,
 * chaos Hollow Dragon Egg or chaos hatchling. Command / spawn-egg / ritual spawns are untouched.
 * Hearthwright registers no biome spawn modifiers, spawn placements or roost/nest generators for its
 * dragons, so this guard is the defensive backstop for any future or third-party natural spawn path.
 */
public final class ChaosNaturalSpawnGuard {
    private ChaosNaturalSpawnGuard() {}

    /** Species/element of a Hearthwright dragon entity, or null if not one of ours. */
    public static String dragonSpeciesOf(Mob mob) {
        if (mob instanceof TrueDragonEntity td) return td.getSpecies();
        if (mob instanceof HollowDragonEggEntity egg) return egg.getElementId();
        if (mob instanceof DragonHatchlingEntity h) return h.getElementId();
        return null;
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        String species = dragonSpeciesOf(mob);
        if (species == null) return;
        String reason = event.getSpawnType() == null ? null : event.getSpawnType().name();
        if (ChaosSpawnRules.blocksNaturalChaos(species, reason)) {
            event.setSpawnCancelled(true);
            TensuraHearthwrightMod.LOGGER.info(
                "[Tensura Hearthwright] Blocked natural chaos {} spawn ({}) at {}, {}, {}",
                mob.getType().toShortString(), reason, (int) event.getX(), (int) event.getY(), (int) event.getZ());
        }
    }
}
