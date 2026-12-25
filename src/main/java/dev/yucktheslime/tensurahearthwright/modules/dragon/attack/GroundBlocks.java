package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Earth attacks are made of the ground they come from: grass on grass, sand on sand, snow on snow. Only reads blocks. */
public final class GroundBlocks {
    private static final int DEPTH = 48;

    private GroundBlocks() {}

    /** The first solid block at or below this spot, or null over a deep drop. Skips air, water, plants and chests. */
    public static BlockState under(Level level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.add(0, 0.05, 0));
        for (int i = 0; i <= DEPTH; i++, pos = pos.below()) {
            BlockState s = level.getBlockState(pos);
            if (s.is(Blocks.SNOW)) return Blocks.SNOW_BLOCK.defaultBlockState(); // a thin layer still looks like snow
            if (s.blocksMotion() && s.getRenderShape() == RenderShape.MODEL) return s;
        }
        return null;
    }

    /** The block under the first spot, else under the second, else stone. */
    public static BlockState under(Level level, Vec3 first, Vec3 second) {
        BlockState s = under(level, first);
        if (s == null) s = under(level, second);
        return s == null ? Blocks.STONE.defaultBlockState() : s;
    }
}
