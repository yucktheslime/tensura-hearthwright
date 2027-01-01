package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Raiders break windows and wooden doors that stand between them and whoever they are after, inside a village. Iron doors and every other block
 * are safe. It needs the mobGriefing rule, and land-claim mods can refuse it.
 */
final class GoblinRaidBreaking {
    private record Work(int breaker, BlockPos pos, BlockState state, long start, long seen) {}

    private static final Map<UUID, Work> WORK = new HashMap<>();

    private GoblinRaidBreaking() {}

    private static boolean isWindow(BlockState s) { return s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES); }

    private static boolean isShutDoor(BlockState s) {
        return s.is(BlockTags.WOODEN_DOORS) && s.getBlock() instanceof DoorBlock && !s.getValue(DoorBlock.OPEN);
    }

    /** Called every 10 ticks for each raider near a player. */
    static void tick(ServerLevel level, Mob raider, LivingEntity prey) {
        long now = level.getGameTime();
        Work work = WORK.get(raider.getUUID());
        if (work != null && work.seen() == now) return; // two players close by must not make it twice as fast
        boolean wants = prey != null && prey.isAlive() && raider.distanceToSqr(prey) < 24 * 24 && !raider.hasLineOfSight(prey);
        if (!wants || work != null && (level.getBlockState(work.pos()) != work.state() || work.pos().distToCenterSqr(raider.getEyePosition()) > 12)) {
            stop(level, raider.getUUID());
            work = null;
        }
        if (!wants) return;
        if (work == null) {
            BlockPos pos = inTheWay(level, raider, prey);
            if (pos == null || !allowed(level, raider, pos)) return;
            work = new Work(raider.getId(), pos, level.getBlockState(pos), now, now);
        }
        int stage = GoblinSocietyRules063.crackStage(now - work.start(), isWindow(work.state()));
        raider.getLookControl().setLookAt(Vec3.atCenterOf(work.pos()));
        if (stage > 9) {
            stop(level, raider.getUUID());
            if (allowed(level, raider, work.pos())) level.destroyBlock(work.pos(), false, raider); // plays the breaking sound
            return;
        }
        WORK.put(raider.getUUID(), new Work(work.breaker(), work.pos(), work.state(), work.start(), now));
        level.destroyBlockProgress(raider.getId(), work.pos(), stage);
        SoundType sound = work.state().getSoundType(level, work.pos(), raider);
        level.playSound(null, work.pos(), sound.getHitSound(), SoundSource.HOSTILE, 1f, sound.getPitch() * 0.7f);
        raider.swing(InteractionHand.MAIN_HAND);
    }

    /** The closest window or shut wooden door within reach, on the side of the one he is after. */
    private static BlockPos inTheWay(ServerLevel level, Mob raider, LivingEntity prey) {
        Vec3 from = raider.position(), to = prey.position().subtract(from).multiply(1, 0, 1).normalize();
        BlockPos base = raider.blockPosition(), best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, 0, -2), base.offset(2, 2, 2))) {
            BlockState state = level.getBlockState(p);
            if (!isWindow(state) && !isShutDoor(state)) continue;
            Vec3 way = Vec3.atCenterOf(p).subtract(from).multiply(1, 0, 1);
            if (way.normalize().dot(to) < 0.3) continue;
            double d = way.lengthSqr() + (isWindow(state) ? 1 : 0); // a door first
            if (d < bestDistance) { bestDistance = d; best = p.immutable(); }
        }
        return best;
    }

    /** Only in a village that isn't the goblins' own. The hooks ask the mobGriefing rule and any protection mod. */
    private static boolean allowed(ServerLevel level, Mob raider, BlockPos pos) {
        return level.isVillage(pos) && !NativeTensuraGoblinSociety.isInTensuraGoblinVillage(level, pos)
            && EventHooks.canEntityGrief(level, raider) && EventHooks.onEntityDestroyBlock(raider, pos, level.getBlockState(pos));
    }

    private static void stop(ServerLevel level, UUID raider) {
        Work old = WORK.remove(raider);
        if (old != null) level.destroyBlockProgress(old.breaker(), old.pos(), -1);
    }

    /** Clears the cracks of raiders that died or left. */
    static void cleanUp(ServerLevel level) {
        long now = level.getGameTime();
        for (Iterator<Work> it = WORK.values().iterator(); it.hasNext();) {
            Work w = it.next();
            if (Math.abs(now - w.seen()) <= 20) continue;
            it.remove();
            level.destroyBlockProgress(w.breaker(), w.pos(), -1);
        }
    }
}
