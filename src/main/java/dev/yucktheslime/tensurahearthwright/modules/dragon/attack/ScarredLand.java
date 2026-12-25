package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Where wild True Dragons fight, the land shows it: burnt, frozen, torn up or bare. Only grass, dirt, sand, bare stone, plants, leaves and water
 * under the open sky change. Never near a village, never anything that looks built, never by a bonded dragon, and only with mobGriefing on.
 */
public final class ScarredLand {
    private ScarredLand() {}

    public static void at(ServerLevel level, TrueDragonEntity dragon, Vec3 where, int radius) {
        if (!SuperPatchConfig.DRAGON_FIGHTS_SCAR_LAND.get() || dragon.isPactBound() || dragon.isHumanoidForm() || !EventHooks.canEntityGrief(level, dragon)) return;
        BlockPos middle = BlockPos.containing(where);
        if (!level.hasChunksAt(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius)) || level.isCloseToVillage(middle, 3)) return;
        RandomSource dice = dragon.getRandom();
        String kind = dragon.getSpecies();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double far = Math.sqrt(dx * dx + dz * dz) / radius;
            if (far > 1 || dice.nextDouble() < far * 0.9) continue; // thins out towards the edge
            int x = middle.getX() + dx, z = middle.getZ() + dz;
            for (int y = middle.getY() + 1; y < middle.getY() + 9; y++) {
                BlockPos up = new BlockPos(x, y, z);
                BlockState leaves = level.getBlockState(up);
                if (leaves.is(BlockTags.LEAVES) && leaves.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).map(p -> !p).orElse(true)) level.removeBlock(up, false);
            }
            BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            if (Math.abs(ground.getY() - middle.getY()) > 6 || !level.canSeeSky(ground.above())) continue;
            BlockState old = level.getBlockState(ground), next = scar(kind, old, dice);
            // Stone only on a real mountain: a floor, a wall or a roof has something else under it.
            if (old.is(BlockTags.BASE_STONE_OVERWORLD) && !(level.getBlockState(ground.below()).is(BlockTags.BASE_STONE_OVERWORLD) && level.getBlockState(ground.below(2)).is(BlockTags.BASE_STONE_OVERWORLD) && level.getBlockState(ground.below(3)).is(BlockTags.BASE_STONE_OVERWORLD))) continue;
            BlockState plant = level.getBlockState(ground.above());
            boolean clear = plant.isAir();
            if (next != null && !clear && plant.canBeReplaced() && plant.getFluidState().isEmpty()) { level.removeBlock(ground.above(), false); clear = true; }
            if (next != null && next != old) level.setBlockAndUpdate(ground, next);
            if (clear && next != null) dress(level, kind, ground.above(), dice);
        }
    }

    /** What this ground turns into, or null when it must stay. */
    private static BlockState scar(String kind, BlockState old, RandomSource dice) {
        boolean water = old.is(Blocks.WATER), sand = old.is(BlockTags.SAND), soft = old.is(BlockTags.DIRT), stone = old.is(Blocks.STONE) || old.is(Blocks.DEEPSLATE);
        if (!water && !sand && !soft && !stone) return null;
        if (water) return kind.equals("frost") ? Blocks.FROSTED_ICE.defaultBlockState() : null;
        return switch (kind) {
            case "scorch" -> stone ? (dice.nextInt(4) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState() : sand && dice.nextInt(3) == 0 ? Blocks.GLASS.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case "frost" -> dice.nextInt(3) == 0 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
            case "storm" -> sand ? Blocks.GLASS.defaultBlockState() : stone ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case "chaos" -> (dice.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.END_STONE).defaultBlockState();
            case "elemental_earth", "elemental" -> (dice.nextInt(3) == 0 ? Blocks.TUFF : Blocks.COBBLESTONE).defaultBlockState();
            case "elemental_water" -> sand || stone ? old : Blocks.MUD.defaultBlockState();
            default -> soft ? Blocks.DIRT.defaultBlockState() : old; // wind and sky blow the green away
        };
    }

    private static void dress(ServerLevel level, String kind, BlockPos air, RandomSource dice) {
        if (kind.equals("scorch") && dice.nextInt(14) == 0) level.setBlockAndUpdate(air, BaseFireBlock.getState(level, air));
        else if (kind.equals("frost") && dice.nextInt(3) == 0 && Blocks.SNOW.defaultBlockState().canSurvive(level, air)) level.setBlockAndUpdate(air, Blocks.SNOW.defaultBlockState());
    }
}
