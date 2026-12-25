package dev.yucktheslime.tensurahearthwright.modules.chaos;

import java.util.Locale;
import java.util.Set;

/**
 * Pure rules for the Chaos Dragon Egg ritual, no Minecraft classes.
 * Three strong bosses have to be slain near an Ender Dragon Egg. Their chaos goes into the egg.
 */
public final class ChaosRitualRules {
    public static final String KEY_BOSSES = "hearthwright_chaos_bosses";
    public static final int BOSSES_REQUIRED = 3;
    public static final double RADIUS = 64.0;
    /** Keeps small creatures with a boss bar from counting as strong bosses. */
    public static final double MIN_BOSS_HEALTH = 100.0;

    /** Bosses whose boss bar is not a field on the entity itself, so it can't be found by looking at the entity. */
    public static final Set<String> KNOWN_BOSS_BARS = Set.of(
        "minecraft:ender_dragon", "minecraft:wither", "tensura:charybdis", "tensura:hinata_sakaguchi");

    private ChaosRitualRules() {}

    public static boolean isStrongBoss(String typeId, boolean isPlayer, double maxHealth, boolean hasBossBar) {
        if (isPlayer || typeId == null) return false;
        return (hasBossBar || KNOWN_BOSS_BARS.contains(typeId.toLowerCase(Locale.ROOT))) && maxHealth >= MIN_BOSS_HEALTH;
    }

    public static int addBoss(int before) {
        return Math.min(BOSSES_REQUIRED, Math.max(0, before) + 1);
    }

    public static boolean isReady(int bosses) {
        return bosses >= BOSSES_REQUIRED;
    }

    public static String tooltipLine(int bosses) {
        return "Bosses slain near it: " + Math.max(0, Math.min(BOSSES_REQUIRED, bosses)) + " / " + BOSSES_REQUIRED;
    }
}
