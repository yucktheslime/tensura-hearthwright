package dev.yucktheslime.tensurahearthwright.modules.goblin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure, deterministic rules for v0.6.2 Tensura Goblin Society.
 * Zero Minecraft client or optional-mod static imports; fully unit-testable.
 */
public final class GoblinSocietyRules {
    // Forest Goblin Camp canonical composition
    public static final int CAMP_KING_COUNT = 1;
    public static final int CAMP_LEADER_COUNT = 1;
    public static final int CAMP_COMMON_COUNT = 2;
    public static final int CAMP_HOBGOBLIN_COUNT = 2;
    public static final int CAMP_CAPTIVE_COUNT = 3;
    public static final int CAMP_STRAW_CRADLE_COUNT = 1;

    // Wandering Village Raid canonical composition: 9-goblin warband (3 squads of Leader + Common + Hobgoblin)
    public static final int RAID_SQUAD_COUNT = 3;
    public static final int RAID_COMMON_COUNT = 3;
    public static final int RAID_HOBGOBLIN_COUNT = 3;
    public static final int RAID_LEADER_COUNT = 3;
    public static final int RAID_TOTAL_COUNT = RAID_COMMON_COUNT + RAID_HOBGOBLIN_COUNT + RAID_LEADER_COUNT;

    // Default kidnapping escape timer: 3 minutes = 3600 ticks
    public static final int DEFAULT_ESCAPE_TIMER_TICKS = 3600;
    public static final double DEFAULT_KING_RALLY_HP_THRESHOLD = 0.50;
    public static final int DEFAULT_KING_RALLY_DURATION_TICKS = 200;
    public static final int DEFAULT_KING_RALLY_COOLDOWN_TICKS = 300;
    public static final int DEFAULT_HOBGOBLIN_SHIELD_COOLDOWN_TICKS = 60;
    public static final int DEFAULT_HOBGOBLIN_BLOCK_ANIM_TICKS = 12;

    // Crowned Goblin King stat buffs
    public static final double CROWNED_KING_HEALTH_BONUS = 40.0;
    public static final double CROWNED_KING_ATTACK_BONUS = 4.0;
    public static final double CROWNED_KING_ARMOR_BONUS = 4.0;

    private GoblinSocietyRules() {}

    public record RaidSquadPlan(int squadIndex, GoblinRole leader, GoblinRole common, GoblinRole hobgoblin) {}

    public record CampPlan(
        int kingCount,
        int leaderCount,
        int commonCount,
        int hobgoblinCount,
        int captiveCount,
        int strawCradleCount
    ) {
        public int totalGoblins() {
            return kingCount + leaderCount + commonCount + hobgoblinCount;
        }
    }

    public enum ShieldBlockOutcome {
        BLOCKED,
        DISABLED,
        ON_COOLDOWN,
        BYPASSES_SHIELD,
        NOT_FRONTAL,
        NOT_BLOCKABLE_TYPE,
        ZERO_DAMAGE
    }

    public enum EscapeTickOutcome {
        IN_PROGRESS,
        FREED_EARLY,
        ESCAPED_TIMEOUT
    }

    public enum RescueOrderOutcome {
        RESCUED,
        INVALID_POSTER,
        ALREADY_RESCUED
    }

    public static CampPlan createCampPlan() {
        return new CampPlan(
            CAMP_KING_COUNT,
            CAMP_LEADER_COUNT,
            CAMP_COMMON_COUNT,
            CAMP_HOBGOBLIN_COUNT,
            CAMP_CAPTIVE_COUNT,
            CAMP_STRAW_CRADLE_COUNT
        );
    }

    public static List<RaidSquadPlan> createRaidWarbandPlan() {
        List<RaidSquadPlan> squads = new ArrayList<>(RAID_SQUAD_COUNT);
        for (int i = 0; i < RAID_SQUAD_COUNT; i++) {
            squads.add(new RaidSquadPlan(i, GoblinRole.LEADER, GoblinRole.COMMON, GoblinRole.HOBGOBLIN));
        }
        return List.copyOf(squads);
    }

    /**
     * Evaluates whether a Hobgoblin's shield blocks an incoming attack.
     * Eligible attacks: frontal melee or projectile attacks that do not bypass shields when off cooldown.
     */
    public static ShieldBlockOutcome evaluateHobgoblinShieldBlock(
        boolean shieldEnabled,
        int shieldCooldownTicks,
        boolean isFrontal,
        boolean isMeleeOrProjectile,
        boolean bypassesShield,
        float incomingDamage
    ) {
        if (!shieldEnabled) return ShieldBlockOutcome.DISABLED;
        if (incomingDamage <= 0.0f) return ShieldBlockOutcome.ZERO_DAMAGE;
        if (shieldCooldownTicks > 0) return ShieldBlockOutcome.ON_COOLDOWN;
        if (bypassesShield) return ShieldBlockOutcome.BYPASSES_SHIELD;
        if (!isMeleeOrProjectile) return ShieldBlockOutcome.NOT_BLOCKABLE_TYPE;
        if (!isFrontal) return ShieldBlockOutcome.NOT_FRONTAL;
        return ShieldBlockOutcome.BLOCKED;
    }

    /**
     * Evaluates whether a Goblin King (or crowned player-allied Goblin King) triggers Royal Rally at <=50% HP.
     */
    public static boolean shouldTriggerRoyalRally(
        boolean rallyEnabled,
        double currentHp,
        double maxHp,
        double hpThreshold,
        int rallyCooldownTicks
    ) {
        if (!rallyEnabled || maxHp <= 0.0 || currentHp <= 0.0) return false;
        if (rallyCooldownTicks > 0) return false;
        double ratio = currentHp / maxHp;
        return ratio <= hpThreshold;
    }

    /**
     * Returns true if an entity should never be attacked or recruited into hostile raids:
     * player-allied goblins, tamed goblins, or named/tamed Tensura goblins when compat is enabled.
     */
    public static boolean isProtectedGoblin(
        String entityTypeId,
        boolean isPlayerAllied,
        boolean isTamed,
        boolean hasCustomName,
        boolean tensuraCompatEnabled
    ) {
        if (isPlayerAllied || isTamed) return true;
        if (tensuraCompatEnabled && entityTypeId != null) {
            String norm = entityTypeId.toLowerCase(Locale.ROOT);
            boolean isTensuraGoblin = norm.startsWith("tensura:") && norm.contains("goblin");
            if (isTensuraGoblin && hasCustomName) {
                return true;
            }
        }
        return false;
    }

    /**
     * Evaluates whether a Goblin Leader may kidnap a candidate villager.
     * Respects kidnappingEnabled, already-captive immunity, and protectPlayerFamily.
     */
    public static boolean canKidnapTarget(
        boolean kidnappingEnabled,
        boolean isVillager,
        boolean alreadyCaptive,
        boolean isPlayerSpouseOrChild,
        boolean protectPlayerFamily,
        boolean isGuard
    ) {
        if (!kidnappingEnabled) return false;
        if (!isVillager) return false;
        if (alreadyCaptive) return false;
        if (isGuard) return false;
        if (protectPlayerFamily && isPlayerSpouseOrChild) return false;
        return true;
    }

    /**
     * Advances a kidnapping escape timer by 1 tick.
     */
    public static EscapeTickOutcome tickEscapeTimer(int remainingTicks, boolean leaderAlive) {
        if (!leaderAlive) {
            return EscapeTickOutcome.FREED_EARLY;
        }
        if (remainingTicks <= 1) {
            return EscapeTickOutcome.ESCAPED_TIMEOUT;
        }
        return EscapeTickOutcome.IN_PROGRESS;
    }

    /**
     * Evaluates whether a Rescue Order can recover a captive from a Missing Person Poster.
     */
    public static RescueOrderOutcome evaluateRescueOrder(MissingPersonData data, boolean alreadyRescuedInWorld) {
        if (data == null || !data.isValid()) {
            return RescueOrderOutcome.INVALID_POSTER;
        }
        if (data.rescued() || alreadyRescuedInWorld) {
            return RescueOrderOutcome.ALREADY_RESCUED;
        }
        return RescueOrderOutcome.RESCUED;
    }

    /**
     * Evaluates whether the Goblin King's Scepter can crown a target goblin.
     */
    public static boolean canCrownGoblin(
        boolean scepterEnabled,
        boolean isGoblin,
        boolean isPlayerAllied,
        boolean ownerMatchesOrUnowned,
        boolean alreadyCrownedKing
    ) {
        if (!scepterEnabled || !isGoblin) return false;
        if (!isPlayerAllied || !ownerMatchesOrUnowned) return false;
        return !alreadyCrownedKing;
    }

    /**
     * Computes reputation standing bonus for rescuing a captive (early in-field rescue grants a +5 hero bonus).
     */
    public static int computeRescueReputationBonus(int baseBonus, boolean rescuedEarly) {
        int safeBase = Math.max(1, baseBonus);
        return rescuedEarly ? safeBase + 5 : safeBase;
    }

    /**
     * Returns true if a Goblin King should drop Royal Goblin Blood on death (wild kings drop it; player-allied crowned kings do not).
     */
    public static boolean shouldDropRoyalGoblinBlood(boolean isKing, boolean isPlayerAllied) {
        return isKing && !isPlayerAllied;
    }
}
