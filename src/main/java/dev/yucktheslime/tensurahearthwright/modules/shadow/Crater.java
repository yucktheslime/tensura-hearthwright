package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ShadowDestruction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * What an Atomic leaves of the land. Column by column from the middle outwards, together with the edge of the blast, but never longer per tick than the
 * settings allow, so even a crater the size of a biome does not stop the server. Land that is not loaded is left alone. What may be destroyed is a
 * setting: nothing, only wild land (not a village, nothing built and not the ground under it, and nothing within nine blocks of a chest, bed, furnace
 * or sign), or everything that a pickaxe can break.
 */
final class Crater {
    /** How far from a chest or bed somebody's home is left alone. */
    private static final int HOME = 9;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final ServerPlayer by;
    private final ServerLevel level;
    private final BlockPos mid;
    private final int radius, depth, side;
    private final boolean everything, big;
    /** Columns by distance: the square of it in the upper half, the place in the lower. */
    private final long[] order;
    private final BitSet homes, burnt;
    private final Map<Long, Boolean> villages = new HashMap<>();
    private final Map<BlockState, Boolean> wild = new IdentityHashMap<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final int wait, spread;
    private LevelChunk chunk;
    private int next, age;
    /** For the tests and the log. */
    int gone;
    long longest;

    /** wait and spread: when the edge starts, and how many ticks it takes to the end. */
    Crater(ServerPlayer by, Vec3 at, double radius, double depth, int wait, int spread) {
        this.by = by;
        this.level = by.serverLevel();
        this.mid = BlockPos.containing(at.x, at.y + 0.01, at.z);
        this.radius = (int) Math.round(radius);
        this.depth = Math.max(2, (int) Math.round(radius * depth));
        this.side = (int) Math.ceil(this.radius * 1.22);
        this.everything = SuperPatchConfig.SHADOW_DESTRUCTION.get() == ShadowDestruction.EVERYTHING;
        this.big = this.radius > 24;
        this.wait = wait;
        this.spread = spread;
        int w = side * 2 + 1, n = 0;
        long[] all = new long[w * w];
        for (int x = -side; x <= side; x++) for (int z = -side; z <= side; z++) {
            long far = (long) x * x + (long) z * z;
            if (far <= (long) side * side) all[n++] = far << 32 | (long) (x + side) * w + z + side;
        }
        order = Arrays.copyOf(all, n);
        Arrays.sort(order);
        homes = everything ? new BitSet() : homes(w);
        burnt = burnt(w);
    }

    private BitSet homes(int w) {
        BitSet out = new BitSet(w * w);
        for (int cx = mid.getX() - side - HOME >> 4; cx <= mid.getX() + side + HOME >> 4; cx++) for (int cz = mid.getZ() - side - HOME >> 4; cz <= mid.getZ() + side + HOME >> 4; cz++) {
            if (!level.hasChunk(cx, cz)) continue;
            for (BlockPos p : level.getChunk(cx, cz).getBlockEntities().keySet()) {
                if (p.getY() < mid.getY() - depth - 2 || p.getY() > mid.getY() + radius || level.getBlockState(p).is(Blocks.BEE_NEST)) continue;
                for (int x = -HOME; x <= HOME; x++) for (int z = -HOME; z <= HOME; z++) {
                    int i = p.getX() + x - mid.getX() + side, j = p.getZ() + z - mid.getZ() + side;
                    if (x * x + z * z <= HOME * HOME && i >= 0 && j >= 0 && i < w && j < w) out.set(i * w + j);
                }
            }
        }
        return out;
    }

    /** The lines of light stay burnt into the bottom. */
    private BitSet burnt(int w) {
        BitSet out = new BitSet(w * w);
        Circuit c = new Circuit(0, 0, 0, radius, big ? 26 : 12, by.getRandom().nextLong(), (x, y, z) -> 0);
        for (Circuit.Line l : c.lines) {
            float[] p = l.p();
            for (int i = 0; i + 5 < p.length; i += 3) for (int k = 0; k <= 4; k++) {
                int x = Math.round(p[i] + (p[i + 3] - p[i]) * k / 4) + side, z = Math.round(p[i + 2] + (p[i + 5] - p[i + 2]) * k / 4) + side;
                if (x >= 0 && z >= 0 && x < w && z < w) out.set(x * w + z);
            }
        }
        return out;
    }

    /** False when it is finished. */
    boolean tick() {
        if (age++ < wait) return true;
        long begun = System.nanoTime(), end = begun + SuperPatchConfig.SHADOW_BUDGET.get() * 1_000_000L;
        double front = side * ShadowRules.front((age - wait) / (double) spread);
        long most = (long) (front * front) << 32 | 0xFFFFFFFFL;
        while (next < order.length && order[next] <= most) {
            column((int) (order[next] & 0xFFFFFFFFL), Math.sqrt(order[next] >>> 32));
            if ((++next & 7) == 0 && System.nanoTime() > end) break;
        }
        longest = Math.max(longest, System.nanoTime() - begun);
        return next < order.length;
    }

    /** Whether this place is left alone, whatever stands there. */
    boolean spares(int x, int z) {
        int i = x - mid.getX() + side, j = z - mid.getZ() + side, w = side * 2 + 1;
        if (i < 0 || j < 0 || i >= w || j >= w || homes.get(i * w + j) || !level.mayInteract(by, new BlockPos(x, mid.getY(), z))) return true;
        return !everything && villages.computeIfAbsent((long) (x >> 4) << 32 | z >> 4 & 0xFFFFFFFFL, k -> village(x, z));
    }

    /** Where villagers live, or anywhere between the houses of a village that was never visited. */
    private boolean village(int x, int z) {
        if (level.isCloseToVillage(new BlockPos(x, mid.getY(), z), 2)) return true;
        if (!level.hasChunk(x >> 4, z >> 4)) return false;
        Registry<Structure> all = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure s : level.getChunk(x >> 4, z >> 4).getAllReferences().keySet()) if (all.wrapAsHolder(s).is(StructureTags.VILLAGE)) return true;
        return false;
    }

    private void column(int index, double far) {
        int w = side * 2 + 1, x = mid.getX() + index / w - side, z = mid.getZ() + index % w - side;
        if (chunk == null || chunk.getPos().x != x >> 4 || chunk.getPos().z != z >> 4) {
            if (!level.hasChunk(x >> 4, z >> 4)) return;
            chunk = level.getChunk(x >> 4, z >> 4);
        }
        if (spares(x, z)) return;
        double d = far / radius;
        int ground = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), top = Math.min(ground, mid.getY() + (int) (radius * Math.sqrt(Math.max(0.04, 1 - d * d))) + 1);
        if (!EventHooks.onEntityDestroyBlock(by, pos.set(x, ground - 1, z).immutable(), chunk.getBlockState(pos))) return; // others may protect their land here
        if (d > 1) {
            if (far < radius + 1.5) pour(x, z, top);
            edge(x, z, top, (1.22 - d) / 0.22);
            return;
        }
        double rough = 0.06 * Math.sin(x * 0.31 + z * 0.17) + 0.05 * Math.sin(z * 0.43 - x * 0.11);
        int bottom = Math.max(level.getMinBuildHeight() + 1, mid.getY() - 1 - (int) Math.round(depth * (1 - d * d) * (1 + rough)));
        boolean tree = false;
        for (int y = top; y >= bottom; y--) {
            BlockState s = chunk.getBlockState(pos.set(x, y, z));
            if (s.isAir()) continue;
            if (!breaks(s, tree)) {
                if (!everything) return; // somebody built this: it keeps the ground it stands on
                continue;
            }
            tree = s.is(BlockTags.LEAVES) || tree && s.is(BlockTags.LOGS);
            if (y == bottom && s.isCollisionShapeFullBlock(level, pos)) scar(s, index);
            else put(s, AIR);
        }
    }

    /** What water is left standing at the rim runs in, little by little. */
    private void pour(int x, int z, int top) {
        for (int y = top; y >= mid.getY() - depth && y > level.getMinBuildHeight(); y--) {
            var wet = chunk.getFluidState(pos.set(x, y, z));
            if (wet.isSource()) level.scheduleTick(pos.immutable(), wet.getType(), 20 + level.random.nextInt(240));
            else if (!chunk.getBlockState(pos).isAir()) return;
        }
    }

    /** Around the crater trees lose their leaves and the grass is burnt. */
    private void edge(int x, int z, int top, double near) {
        for (int y = top; y > top - 24 && y > level.getMinBuildHeight(); y--) {
            BlockState s = chunk.getBlockState(pos.set(x, y, z));
            if (s.isAir() || s.is(BlockTags.LOGS)) continue;
            if (level.random.nextDouble() > near || !breaks(s, false)) { if (s.is(BlockTags.LEAVES)) continue; return; }
            if (s.is(BlockTags.LEAVES) || s.canBeReplaced() && s.getFluidState().isEmpty()) { put(s, AIR); continue; }
            if (s.is(BlockTags.DIRT)) put(s, (level.random.nextInt(4) == 0 ? Blocks.BLACKSTONE : Blocks.COARSE_DIRT).defaultBlockState());
            return;
        }
    }

    private void scar(BlockState old, int index) {
        int dice = level.random.nextInt(100);
        Block to = burnt.get(index) ? Blocks.CRYING_OBSIDIAN : dice < 46 ? Blocks.BLACKSTONE : dice < 62 ? Blocks.BASALT : dice < 74 ? Blocks.OBSIDIAN : dice < 78 ? Blocks.MAGMA_BLOCK : null;
        if (to != null) put(old, to.defaultBlockState());
    }

    private void put(BlockState old, BlockState now) {
        if (old.hasBlockEntity()) chunk.removeBlockEntity(pos); // nothing falls out of it, or a town would drown in items
        chunk.setBlockState(pos, now, false);
        level.onBlockStateChange(pos, old, now);
        level.getChunkSource().blockChanged(pos);
        gone++;
    }

    private boolean breaks(BlockState s, boolean tree) {
        if (everything) return wild.computeIfAbsent(s, q -> !q.is(BlockTags.WITHER_IMMUNE) && (q.liquid() || q.getDestroySpeed(level, pos) >= 0));
        return s.is(BlockTags.LOGS) ? tree || leaves() : wild.computeIfAbsent(s, Crater::natural);
    }

    /** A log with leaves around it that grew there is a tree, any other one is a wall. */
    private boolean leaves() {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        boolean found = false;
        for (int i = 0; i < 25 && !found; i++) {
            int nx = x + i % 5 - 2, nz = z + i / 5 - 2;
            if (!level.hasChunk(nx >> 4, nz >> 4)) continue;
            LevelChunk c = level.getChunk(nx >> 4, nz >> 4);
            for (int up = -1; up <= 5 && !found; up++) {
                BlockState s = c.getBlockState(pos.set(nx, y + up, nz));
                found = s.is(BlockTags.LEAVES) && natural(s);
            }
        }
        pos.set(x, y, z);
        return found;
    }

    /** What the world made by itself. */
    static boolean natural(BlockState s) {
        if (s.is(Blocks.BEE_NEST)) return true;
        if (s.hasBlockEntity() || s.is(BlockTags.WITHER_IMMUNE)) return false;
        if (s.is(BlockTags.LEAVES)) return s.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).map(p -> !p).orElse(true);
        return s.liquid() || s.canBeReplaced() || s.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || s.is(BlockTags.NETHER_CARVER_REPLACEABLES) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
            || s.is(Tags.Blocks.STONES) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
            || s.is(BlockTags.CAVE_VINES) || s.is(BlockTags.CORALS) || s.is(Tags.Blocks.ORES) || s.is(Tags.Blocks.GRAVELS) || s.is(Tags.Blocks.END_STONES)
            || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
            || s.is(Blocks.LILY_PAD) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
            || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.AMETHYST_BLOCK)
            || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.BASALT) || s.is(Blocks.COARSE_DIRT);
    }
}
