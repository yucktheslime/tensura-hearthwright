package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Where a raid goes: raiders walk to the people's village, and a leader who caught someone walks her to the goblins' village, where she can be freed. */
final class GoblinRaidMarch {
    private static final String GOAL = "hw_raid_goal", HOME = "hw_raid_home", HOLD = "hw_goblin_hold";
    private static final int START_DISTANCE = 44;

    private GoblinRaidMarch() {}

    /** A villager in a real village near this player, or null when there is nothing to raid. */
    static BlockPos villageNear(ServerLevel level, BlockPos around) {
        List<AbstractVillager> people = level.getEntitiesOfClass(AbstractVillager.class, new AABB(around).inflate(112, 48, 112),
            v -> v.isAlive() && !GoblinKidnappingService.isRestrainedCaptive(v) && level.isVillage(v.blockPosition()));
        people.sort(Comparator.comparingDouble(v -> v.distanceToSqr(Vec3.atCenterOf(around))));
        for (AbstractVillager v : people) if (!NativeTensuraGoblinSociety.isInTensuraGoblinVillage(level, v.blockPosition())) return v.blockPosition();
        return null;
    }

    /** Outside the village, on the side of the goblins' own village when there is one. Null when that ground isn't loaded. */
    static BlockPos startFor(ServerLevel level, BlockPos village, BlockPos goblinHome) {
        double angle = goblinHome == null ? level.random.nextDouble() * Math.PI * 2 : Math.atan2(goblinHome.getZ() - village.getZ(), goblinHome.getX() - village.getX());
        for (int i = 0; i < 8; i++, angle += Math.PI / 4) {
            BlockPos at = village.offset((int) Math.round(Math.cos(angle) * START_DISTANCE), 0, (int) Math.round(Math.sin(angle) * START_DISTANCE));
            if (!level.isLoaded(at)) continue;
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (level.getFluidState(ground.below()).isEmpty()) return ground;
        }
        return null;
    }

    static void send(List<Mob> raiders, BlockPos village, BlockPos goblinHome) {
        for (Mob m : raiders) {
            m.getPersistentData().putLong(GOAL, village.asLong());
            if (goblinHome != null) m.getPersistentData().putLong(HOME, goblinHome.asLong());
        }
    }

    /** Every 10 ticks for a raider with nobody to fight. The path is taken in short stretches, because mobs can't plan far ahead. */
    static void march(ServerLevel level, Mob raider) {
        CompoundTag pd = raider.getPersistentData();
        if (!pd.contains(GOAL) || raider.getTarget() != null) return;
        if (walk(level, raider, BlockPos.of(pd.getLong(GOAL)), 1.0, 8)) pd.remove(GOAL);
    }

    /** True while the leader is on the way to a goblin village with his captive. */
    static boolean goHome(ServerLevel level, Mob leader, LivingEntity captive) {
        CompoundTag pd = leader.getPersistentData();
        if (!pd.contains(HOME)) return false;
        BlockPos home = BlockPos.of(pd.getLong(HOME));
        if (!walk(level, leader, home, 1.2, 12)) return true;
        captive.teleportTo(leader.getX(), leader.getY(), leader.getZ()); // he stands on safe ground
        GoblinKidnappingService.restrainCaptive(captive, null, true);
        captive.getPersistentData().putLong(HOLD, leader.blockPosition().asLong());
        if (captive instanceof Mob mob) mob.setPersistenceRequired();
        for (String tag : new String[] {GOAL, HOME, TensuraGoblinAccess.TAG_RAID, TensuraGoblinAccess.TAG_ROLE}) pd.remove(tag); // he lives here now
        NativeTensuraGoblinSociety.clearAbduction(leader);
        return true;
    }

    /** Captives brought to the goblin village stay near the spot where they were left, until somebody frees them. */
    static void hold(ServerLevel level, AABB near) {
        for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, near, v -> v.getPersistentData().contains(HOLD))) {
            if (!GoblinKidnappingService.isRestrainedCaptive(v)) { v.getPersistentData().remove(HOLD); continue; }
            v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3, false, false));
            BlockPos spot = BlockPos.of(v.getPersistentData().getLong(HOLD));
            if (v.blockPosition().distSqr(spot) > 25) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(spot, 0.6f, 1));
        }
    }

    /** One stretch of the way. True when it has arrived. */
    private static boolean walk(ServerLevel level, Mob mob, BlockPos goal, double speed, int close) {
        double dx = goal.getX() + 0.5 - mob.getX(), dz = goal.getZ() + 0.5 - mob.getZ(), far = Math.sqrt(dx * dx + dz * dz);
        if (far <= close) return true;
        if (!mob.getNavigation().isDone()) return false;
        double step = Math.min(14, far), turn = mob.tickCount % 40 < 20 ? 0 : (level.random.nextDouble() - 0.5) * 1.6; // sometimes aside, to get round a wall
        double x = mob.getX() + (dx * Math.cos(turn) - dz * Math.sin(turn)) / far * step, z = mob.getZ() + (dz * Math.cos(turn) + dx * Math.sin(turn)) / far * step;
        BlockPos at = BlockPos.containing(x, mob.getY(), z);
        if (level.isLoaded(at)) mob.getNavigation().moveTo(x, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at).getY(), z, speed);
        return false;
    }
}
