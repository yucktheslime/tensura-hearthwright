package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import java.util.List;

/** Server-safe melee range checks; no model or animation changes. */
public final class DragonMeleeReach {
    private DragonMeleeReach() {}

    private static boolean giant(LivingEntity boss) {
        return boss instanceof TrueDragonEntity td && !td.isHumanoidForm();
    }

    private static boolean valid(LivingEntity boss, LivingEntity target) {
        return target != null && target != boss && target.isAlive() && !boss.isAlliedTo(target)
                && !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    public static boolean isPhysical(BossAction action) {
        return action != null && DragonMeleeReachPolicy.isPhysical(action.name());
    }

    public static boolean canHit(LivingEntity boss, LivingEntity target, BossAction action, double ordinaryReach) {
        if (!valid(boss, target)) return false;
        if (!giant(boss) || !isPhysical(action)) return boss.distanceTo(target) < ordinaryReach;
        TrueDragonEntity td = (TrueDragonEntity) boss;
        AABB box = target.getBoundingBox();
        double dx = (box.minX + box.maxX) * 0.5 - boss.getX();
        double dz = (box.minZ + box.maxZ) * 0.5 - boss.getZ();
        double yaw = Math.toRadians(td.yBodyRot);
        double forward = -Math.sin(yaw) * dx + Math.cos(yaw) * dz;
        double side = Math.cos(yaw) * dx + Math.sin(yaw) * dz;
        double radius = 0.5 * Math.max(box.maxX - box.minX, box.maxZ - box.minZ);
        return DragonMeleeReachPolicy.canHit(action.name(), td.getVisualScale(), forward, side, radius,
                box.minY - boss.getY(), box.maxY - boss.getY()) && boss.hasLineOfSight(target);
    }

    /** Called by the tactical brain only for physical attacks; other distances stay untouched. */
    public static double tacticalDistance(LivingEntity boss, LivingEntity target, BossAction action) {
        if (!giant(boss) || !isPhysical(action)) return boss.distanceTo(target);
        if (!canHit(boss, target, action, 6.5)) return Double.POSITIVE_INFINITY;
        AABB box = target.getBoundingBox();
        double horizontal = Math.hypot((box.minX + box.maxX)*0.5 - boss.getX(),
                                       (box.minZ + box.maxZ)*0.5 - boss.getZ());
        horizontal -= 0.5 * Math.max(box.maxX - box.minX, box.maxZ - box.minZ);
        return DragonMeleeReachPolicy.effectiveDistance(action.name(),
            ((TrueDragonEntity) boss).getVisualScale(), horizontal);
    }

    /** Broadphase bound for the finite physical AoE. Use vanilla behavior for non-dragon forms. */
    public static List<LivingEntity> nearbyGiantTargets(ServerLevel level, LivingEntity boss, BossAction action) {
        if (!giant(boss) || !isPhysical(action)) throw new IllegalArgumentException("Not giant physical melee");
        double scale = ((TrueDragonEntity) boss).getVisualScale();
        double reach = DragonMeleeReachPolicy.horizontalReach(action.name(), scale);
        double vertical = 9.0 * Math.min(3.5, Math.max(0.5, scale));
        AABB box = new AABB(boss.getX() - reach, boss.getY() - 1.5 * scale, boss.getZ() - reach,
                            boss.getX() + reach, boss.getY() + vertical, boss.getZ() + reach);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(boss, e, action, 0.0));
    }

    public static boolean usesGiantReach(LivingEntity boss, BossAction action) {
        return giant(boss) && isPhysical(action);
    }
}
