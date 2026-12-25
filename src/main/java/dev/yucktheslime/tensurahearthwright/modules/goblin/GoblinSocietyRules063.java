package dev.yucktheslime.tensurahearthwright.modules.goblin;

/**
 * v0.6.3 pure rules for the native Tensura goblin society:
 * rare lore-driven raid scheduling, male-only raid eligibility, and dynamic Goblin King strength ranking.
 * Pure Java (no Minecraft types).
 */
public final class GoblinSocietyRules063 {
    public static final int DEFAULT_RAID_SCHEDULER_INTERVAL_TICKS = 24000; // one check per in-game day
    public static final double DEFAULT_RAID_BASE_CHANCE = 0.02;
    public static final double DEFAULT_RAID_DISTURBANCE_CHANCE = 0.15;
    public static final int DEFAULT_RAID_MIN_COOLDOWN_TICKS = 72000; // 3 in-game days

    /** A man who breaks stays away for two minutes, and decides only once a day. */
    public static final int FLEE_TICKS = 2400, NERVE_TICKS = 24000;
    /** How long a raider needs for a window and for a wooden door. */
    public static final int WINDOW_TICKS = 30, DOOR_TICKS = 100;

    private GoblinSocietyRules063() {}

    /** Raiders fight the men and the guards. Children, captives and men who are already running are left alone. */
    public static boolean raidMayAttack(boolean adult, boolean femaleMcaVillager, boolean guard, boolean captive, boolean fleeing) {
        return adult && !captive && !fleeing && (!femaleMcaVillager || guard);
    }

    public static boolean badlyHurt(double health, double maxHealth) { return health > 0 && health <= maxHealth * 0.5; }

    /** Half of them run, the others fight on. */
    public static boolean breaksAndRuns(double roll) { return roll < 0.5; }

    /** About one husband in three who falls in a raid turns out to have lived. */
    public static boolean survivesAfterAll(double roll) { return roll < 0.35; }

    /** He stays away for 5 to 15 days. */
    public static int absenceDays(double roll) { return 5 + (int) Math.min(10, Math.max(0, roll) * 11); }

    /** False when the world's time was set back far below the timer. */
    public static boolean timerRunning(long now, long until, int length) { return now < until && until - now <= length; }

    /** 0 to 9 are the cracks, 10 means it breaks. */
    public static int crackStage(long ticks, boolean window) {
        return (int) Math.max(0, Math.min(10, ticks * 10 / (window ? WINDOW_TICKS : DOOR_TICKS)));
    }

    /** Custom Hearthwright camps spawn only when the society, legacy camp toggle, and v0.6.3 custom-camp toggle all allow it. */
    public static boolean customCampsAllowed(boolean societyEnabled, boolean forestCampsEnabled, boolean spawnCustomGoblinCamps) {
        return societyEnabled && forestCampsEnabled && spawnCustomGoblinCamps;
    }

    public static double raidChance(boolean raidsEnabled, boolean loreDisturbance, double baseChance, double disturbanceChance) {
        if (!raidsEnabled) return 0.0;
        double c = loreDisturbance ? disturbanceChance : baseChance;
        if (Double.isNaN(c)) return 0.0;
        return Math.max(0.0, Math.min(1.0, c));
    }

    public static boolean raidCooldownElapsed(long nowTick, long lastRaidTick, int minCooldownTicks) {
        if (lastRaidTick < 0L) return true;
        if (nowTick < lastRaidTick) return true; // time reset
        return nowTick - lastRaidTick >= Math.max(0, minCooldownTicks);
    }

    public static boolean shouldScheduleRaid(boolean raidsEnabled, boolean cooldownElapsed, double roll,
                                             boolean loreDisturbance, double baseChance, double disturbanceChance) {
        if (!raidsEnabled || !cooldownElapsed) return false;
        return roll < raidChance(true, loreDisturbance, baseChance, disturbanceChance);
    }

    /** Only male Tensura goblins/hobgoblins join raids; babies never raid. */
    public static boolean eligibleRaider(boolean tensuraGoblin, boolean male, boolean baby, boolean alliedOrTamed, boolean maleOnly) {
        if (!tensuraGoblin || baby || alliedOrTamed) return false;
        return !maleOnly || male;
    }

    public static boolean eligibleFemaleCaptive(boolean femaleMcaVillager, boolean adult) {
        return femaleMcaVillager && adult;
    }

    /**
     * Strength score for dynamic Goblin King designation.
     * EP dominates when readable; otherwise max HP; hobgoblin tier adds a bonus.
     */
    public static double kingStrength(boolean epReadable, double ep, double maxHealth, boolean hobgoblin) {
        double base;
        if (epReadable && !Double.isNaN(ep) && ep > 0.0) {
            base = ep;
        } else {
            base = (Double.isNaN(maxHealth) ? 0.0 : Math.max(0.0, maxHealth)) * 100.0;
        }
        return base + (hobgoblin ? 500.0 : 0.0);
    }

    /** Tie-break: higher strength wins; equal strength keeps the incumbent king. */
    public static boolean challengerBeatsKing(double challengerStrength, double kingStrength, boolean challengerIsKing) {
        if (challengerIsKing) return false;
        return challengerStrength > kingStrength + 1.0e-6;
    }
}
