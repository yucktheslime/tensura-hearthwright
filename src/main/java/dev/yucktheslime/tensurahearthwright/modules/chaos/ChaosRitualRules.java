package dev.yucktheslime.tensurahearthwright.modules.chaos;

import java.util.Locale;
import java.util.Set;

/**
 * Pure rules for the Chaos Dragon Egg, no Minecraft classes. Once three bosses have fallen anywhere in the world, every Ender Dragon Egg
 * that stands on the ground, or is put there later, becomes a Chaos Dragon Egg.
 */
public final class ChaosRitualRules {
    public static final int BOSSES_REQUIRED = 3;

    /** Bosses whose boss bar is not a field on the entity itself, so it can't be found by looking at the entity. */
    public static final Set<String> KNOWN_BOSS_BARS = Set.of(
        "minecraft:ender_dragon", "minecraft:wither", "tensura:charybdis", "tensura:hinata_sakaguchi");

    private ChaosRitualRules() {}

    /** A boss is anything with a boss bar. */
    public static boolean isBoss(String typeId, boolean isPlayer, boolean hasBossBar) {
        return !isPlayer && typeId != null && (hasBossBar || KNOWN_BOSS_BARS.contains(typeId.toLowerCase(Locale.ROOT)));
    }

    public static int addBoss(int before) { return Math.min(BOSSES_REQUIRED, Math.max(0, before) + 1); }

    public static boolean isReady(int bosses) { return bosses >= BOSSES_REQUIRED; }
}
