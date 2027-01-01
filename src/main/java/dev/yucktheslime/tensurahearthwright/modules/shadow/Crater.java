package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ShadowDestruction;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What an Atomic leaves of the land: a bowl, with the earth it pushed aside as a wall around it. Column by column from the middle outwards, together
 * with the edge of the light, but never longer per tick than the settings allow. A block at a time, with everything Minecraft does for each of them,
 * a crater the size of a biome would stop every computer in the game; so the columns are written straight into their chunks, light and height are
 * worked out once per column, and a chunk is sent anew when it is done, behind the light where nobody sees it.
 *
 * What may be destroyed is a setting: nothing, only wild land (not a village, nothing built and not the ground under it, and nothing within nine
 * blocks of a chest, bed, furnace or sign), or everything a pickaxe can break. Even then a chest with something in it only falls to the bottom, with
 * all it holds. Land that is not loaded is left alone.
 */
final class Crater {
    /** How far from a chest or bed somebody's home is left alone. */
    private static final int HOME = 9;
    /** How far the thrown up earth reaches, as part of the radius. */
    static final double RIM = 1.2;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Heightmap.Types[] HEIGHTS = {Heightmap.Types.WORLD_SURFACE, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Heightmap.Types.OCEAN_FLOOR};

    private static final class Work { int left; boolean changed; }
    /** Something that holds things, on its way down. */
    private record Falling(BlockState state, CompoundTag what) {}

    private final ServerPlayer by;
    private final ServerLevel level;
    private final BlockPos mid;
    private final Strike strike;
    private final int radius, depth, side, wait, spread;
    private final boolean everything;
    /** Columns by distance: the square of it in the upper half, the place in the lower. */
    private final long[] order;
    private final BitSet homes, burnt;
    private final Map<Long, Work> chunks = new HashMap<>();
    private final Map<Long, Boolean> villages = new HashMap<>();
    private final Map<BlockState, Boolean> wild = new IdentityHashMap<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int next, age, after;
    /** For the tests and the log. */
    int gone, moved;
    long longest, all;

    /** wait: ticks until the light opens. */
    Crater(ServerPlayer by, Vec3 at, double radius, double depth, ShadowDestruction how, Strike strike, int wait) {
        this.by = by;
        this.level = by.serverLevel();
        this.mid = BlockPos.containing(at.x, at.y + 0.01, at.z);
        this.strike = strike;
        this.radius = (int) Math.round(radius);
        this.depth = Math.max(2, (int) Math.round(radius * depth));
        this.side = (int) Math.ceil(this.radius * RIM);
        this.everything = how == ShadowDestruction.EVERYTHING;
        this.wait = wait;
        this.spread = ShadowRules.spread(strike);
        int w = side * 2 + 1, n = 0;
        long[] every = new long[w * w];
        for (int x = -side; x <= side; x++) for (int z = -side; z <= side; z++) {
            long far = (long) x * x + (long) z * z;
            if (far > (long) side * side) continue;
            every[n++] = far << 32 | (long) (x + side) * w + z + side;
            chunks.computeIfAbsent(key(mid.getX() + x >> 4, mid.getZ() + z >> 4), k -> new Work()).left++;
        }
        order = Arrays.copyOf(every, n);
        Arrays.sort(order);
        homes = everything ? new BitSet() : homes(w);
        burnt = burnt(w);
    }

    private static long key(int cx, int cz) { return (long) cx << 32 | cz & 0xFFFFFFFFL; }

    private BitSet homes(int w) {
        BitSet out = new BitSet(w * w);
        for (int cx = mid.getX() - side - HOME >> 4; cx <= mid.getX() + side + HOME >> 4; cx++) for (int cz = mid.getZ() - side - HOME >> 4; cz <= mid.getZ() + side + HOME >> 4; cz++) {
            LevelChunk loaded=level.getChunkSource().getChunkNow(cx,cz);
            if (loaded==null) continue;
            for (BlockPos p : loaded.getBlockEntities().keySet()) {
                if (p.getY() < mid.getY() - depth - 2 || p.getY() > mid.getY() + radius + 32 || loaded.getBlockState(p).is(Blocks.BEE_NEST)) continue;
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
        Circuit c = new Circuit(0, 0, 0, radius, radius > 24 ? 26 : 12, by.getRandom().nextLong(), (x, y, z) -> 0);
        for (Circuit.Line l : c.lines) {
            float[] p = l.p();
            for (int i = 0; i + 5 < p.length; i += 3) for (int k = 0; k <= 6; k++) {
                int x = Math.round(p[i] + (p[i + 3] - p[i]) * k / 6) + side, z = Math.round(p[i + 2] + (p[i + 5] - p[i + 2]) * k / 6) + side;
                if (x >= 0 && z >= 0 && x < w && z < w) out.set(x * w + z);
            }
        }
        return out;
    }

    /** False when it is finished. */
    boolean tick() {
        if (!activeLevel()) return false;
        if (age++ < wait) return !by.isRemoved() && by.level() == level; // whoever is gone by then lets nothing go
        if (next >= order.length) {
            if (after % 5 == 0) lift();
            return ++after < 40;
        }
        long begun = System.nanoTime(), end = begun + SuperPatchConfig.SHADOW_BUDGET.get() * 1_000_000L;
        double part = (age - wait) / (double) spread, front = radius * ShadowRules.front(strike, part);
        if (part >= 1) front = side + 1; // the wall comes last
        long most = (long) (front * front) << 32 | 0xFFFFFFFFL;
        while (next < order.length && order[next] <= most) {
            column((int) (order[next] & 0xFFFFFFFFL), Math.sqrt(order[next] >>> 32));
            if ((++next & 3) == 0 && System.nanoTime() > end) break;
        }
        if (part >= 1) lift();
        long took = System.nanoTime() - begun;
        longest = Math.max(longest, took);
        all += took;
        return true;
    }

    /** Nobody stays under the earth that was thrown up. */
    private void lift() {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mid).inflate(side + 1, radius * 0.35 + 24, side + 1), e -> e.isAlive() && !e.isSpectator())) {
            double far = Math.hypot(e.getX() - mid.getX() - 0.5, e.getZ() - mid.getZ() - 0.5);
            if (far > radius - 3 && far < side + 2 && e.isInWall()) {
                LevelChunk loaded=level.getChunkSource().getChunkNow(e.getBlockX()>>4,e.getBlockZ()>>4);
                if (loaded!=null) e.teleportTo(e.getX(),loaded.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,e.getBlockX()&15,e.getBlockZ()&15)+1,e.getZ());
            }
        }
    }

    /** Whether this place is left alone, whatever stands there. */
    private boolean spares(LevelChunk chunk, int index, int x, int z) {
        if (homes.get(index) || !level.mayInteract(by, pos.set(x, mid.getY(), z))) return true;
        return !everything && villages.computeIfAbsent(key(x >> 4, z >> 4), k -> village(chunk, x, z));
    }

    /** Where villagers live, or anywhere between the houses of a village that was never visited. */
    private boolean village(LevelChunk chunk, int x, int z) {
        if (level.isCloseToVillage(new BlockPos(x, mid.getY(), z), 2)) return true;
        Registry<Structure> all = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure s : chunk.getAllReferences().keySet()) if (all.wrapAsHolder(s).is(StructureTags.VILLAGE)) return true;
        return false;
    }

    private void column(int index, double far) {
        int w = side * 2 + 1, x = mid.getX() + index / w - side, z = mid.getZ() + index % w - side;
        long at = key(x >> 4, z >> 4);
        Work work=chunks.get(at);
        // Chunk availability may change between columns (especially during async chunk unload).
        // Never cache a mutable loaded chunk across columns or force generation/loading for a crater.
        LevelChunk c=level.getChunkSource().getChunkNow(x>>4,z>>4);
        if (c != null && !spares(c,index,x,z)) {
            int top = c.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
            double d = far / radius;
            boolean changed = top >= level.getMinBuildHeight() && EventHooks.onEntityDestroyBlock(by, pos.set(x, top, z).immutable(), c.getBlockState(pos)) // others may protect their land here
                && level.getChunkSource().getChunkNow(x>>4,z>>4)==c // protection hooks may change chunk availability
                && (d <= 1 ? dig(c, index, x, z, top, d) : pile(c, x, z, top, (RIM - d) / (RIM - 1), far < radius + 1.5));
            if (changed) {
                work.changed = true;
                settle(c, x, z, top);
            }
        }
        // Earlier columns may have changed this chunk even if its final column is now unloaded.
        // Dirty writes are already saved by the chunk lifecycle; an absent chunk has no viewers to refresh.
        if (--work.left == 0 && work.changed && c!=null) send(c);
    }

    private boolean dig(LevelChunk c, int index, int x, int z, int top, double d) {
        double rough = 0.06 * Math.sin(x * 0.31 + z * 0.17) + 0.05 * Math.sin(z * 0.43 - x * 0.11);
        int bottom = Math.max(level.getMinBuildHeight() + 1, mid.getY() - 1 - (int) Math.round(depth * (1 - d * d) * (1 + rough)));
        boolean tree = false, changed = false, whole = true;
        List<Falling> down = null;
        for (int y = top; y >= bottom; y--) {
            BlockState s = c.getBlockState(pos.set(x, y, z));
            if (s.isAir()) continue;
            if (!breaks(s, tree)) {
                if (everything) continue;
                whole = false;
                break; // somebody built this: it keeps the ground it stands on
            }
            tree = s.is(BlockTags.LEAVES) || tree && s.is(BlockTags.LOGS);
            if (everything && s.hasBlockEntity()) {
                Falling f = precious(c, s);
                if (f != null) (down == null ? down = new ArrayList<>() : down).add(f);
            }
            BlockState now = y == bottom && s.isCollisionShapeFullBlock(level, pos) ? scar(s, index) : AIR;
            if (now != s) { put(c, x, y, z, s, now); changed = true; }
        }
        if (whole && down != null) for (int i = down.size() - 1, y = bottom + 1; i >= 0; i--, y++) { // the lowest one lies at the bottom again
            Falling f = down.get(i);
            put(c, x, y, z, c.getBlockState(pos.set(x, y, z)), f.state);
            BlockEntity be = BlockEntity.loadStatic(pos.immutable(), f.state, f.what, level.registryAccess());
            if (be != null) c.addAndRegisterBlockEntity(be);
            moved++;
        }
        return changed;
    }

    /** What holds something that somebody put there. */
    private Falling precious(LevelChunk c, BlockState s) {
        BlockEntity be = c.getBlockEntity(pos);
        if (be == null || be instanceof RandomizableContainer r && r.getLootTable() != null) return null;
        boolean full = be instanceof Container box && !box.isEmpty();
        if (!full) {
            var items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.immutable(), s, be, null);
            for (int i = 0; items != null && i < items.getSlots() && !full; i++) full = !items.getStackInSlot(i).isEmpty();
        }
        if (!full) return null;
        return new Falling(s.hasProperty(ChestBlock.TYPE) ? s.setValue(ChestBlock.TYPE, ChestType.SINGLE) : s, be.saveWithFullMetadata(level.registryAccess()));
    }

    /** The earth that had to go somewhere. near: 1 right at the edge, 0 where it runs out. */
    private boolean pile(LevelChunk c, int x, int z, int top, double near, boolean edge) {
        boolean changed = false;
        int y = top;
        for (; y > top - 28 && y > level.getMinBuildHeight(); y--) { // trees, grass and snow go first
            BlockState s = c.getBlockState(pos.set(x, y, z));
            if (s.isAir()) continue;
            boolean soft = s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.canBeReplaced() && s.getFluidState().isEmpty();
            if (!soft) break;
            if (!breaks(s, false)) return changed;
            put(c, x, y, z, s, AIR);
            changed = true;
        }
        BlockState ground = c.getBlockState(pos.set(x, y, z));
        if (!ground.getFluidState().isEmpty()) {
            if (edge) pour(c, x, z, y);
            return changed;
        }
        if (!natural(ground) || !ground.isCollisionShapeFullBlock(level, pos)) return changed;
        int high = (int) Math.round(depth * 0.30 * near * near * (0.5 + level.random.nextDouble() * 0.7 + 0.25 * Math.sin(x * 0.4) * Math.cos(z * 0.37)));
        high=Math.max(0,Math.min(high,level.getMaxBuildHeight()-1-y));
        for (int i = 1; i <= high; i++) {
            int dice = level.random.nextInt(10);
            put(c, x, y + i, z, c.getBlockState(pos.set(x, y + i, z)), dice < 5 ? Blocks.COARSE_DIRT.defaultBlockState() : dice < 7 ? Blocks.BLACKSTONE.defaultBlockState() : dice < 8 ? Blocks.TUFF.defaultBlockState() : ground.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : ground);
        }
        if (high == 0 && ground.is(BlockTags.DIRT) && level.random.nextDouble() < near + 0.3) { put(c, x, y, z, ground, Blocks.COARSE_DIRT.defaultBlockState()); changed = true; }
        else if (high > 0 && ground.is(Blocks.GRASS_BLOCK)) put(c, x, y, z, ground, Blocks.DIRT.defaultBlockState());
        return changed || high > 0;
    }

    /** What water is left standing at the rim runs in, little by little. */
    private void pour(LevelChunk c, int x, int z, int top) {
        for (int y = top; y >= mid.getY() - depth && y > level.getMinBuildHeight(); y--) {
            var wet = c.getFluidState(pos.set(x, y, z));
            if (!wet.is(FluidTags.WATER)) return;
            if (wet.isSource()) level.scheduleTick(pos.immutable(), wet.getType(), 20 + level.random.nextInt(240));
        }
    }

    private BlockState scar(BlockState old, int index) {
        int dice = level.random.nextInt(100);
        Block to = burnt.get(index) ? Blocks.CRYING_OBSIDIAN : dice < 50 ? Blocks.BLACKSTONE : dice < 66 ? Blocks.BASALT : dice < 80 ? Blocks.OBSIDIAN : null;
        return to == null ? old : to.defaultBlockState();
    }

    /** Direct section-palette substitution: never call destroyBlock, explode, spawn loot,
     * or send individual block-breaking events. Containers are preserved by the falling-state path. */
    private void put(LevelChunk c, int x, int y, int z, BlockState old, BlockState now) {
        if(y<level.getMinBuildHeight()||y>=level.getMaxBuildHeight())return;
        pos.set(x, y, z);
        if (old.hasBlockEntity()) c.removeBlockEntity(pos.immutable());
        LevelChunkSection s = c.getSection(c.getSectionIndex(y));
        boolean empty = s.hasOnlyAir();
        s.setBlockState(x & 15, y & 15, z & 15, now, false);
        ThreadedLevelLightEngine light = level.getChunkSource().getLightEngine();
        if (empty != s.hasOnlyAir()) light.updateSectionStatus(pos.immutable(), s.hasOnlyAir());
        if (!now.isAir() && old.isAir() || old.getLightEmission(level, pos) != now.getLightEmission(level, pos)) light.checkBlock(pos.immutable());
        if (PoiTypes.hasPoi(old)) level.onBlockStateChange(pos.immutable(), old, now);
        gone++;
    }

    /** Heights and the light of the sky, once for the whole column. top: how high it was. */
    private void settle(LevelChunk c, int x, int z, int top) {
        int lx = x & 15, lz = z & 15, high = level.getMinBuildHeight();
        for (Heightmap.Types t : HEIGHTS) {
            Heightmap h = c.getOrCreateHeightmapUnprimed(t);
            int first = h.getFirstAvailable(lx, lz);
            if (first > level.getMinBuildHeight()) h.update(lx, first - 1, lz, c.getBlockState(pos.set(x, first - 1, z)));
            for (int y = first; y < level.getMaxBuildHeight(); y++) { // it may have grown
                BlockState s = c.getBlockState(pos.set(x, y, z));
                if (s.isAir()) break;
                h.update(lx, y, lz, s);
            }
            high = Math.max(high, h.getFirstAvailable(lx, lz));
        }
        var sky = c.getSkyLightSources();
        int lowest = sky.getLowestSourceY(lx, lz);
        if (lowest > level.getMinBuildHeight() && lowest <= level.getMaxBuildHeight()) sky.update(c, lx, lowest - 1, lz);
        for (int y = Math.max(level.getMinBuildHeight() + 1, high - 12); y <= Math.min(high,level.getMaxBuildHeight()-1); y++) sky.update(c, lx, y, lz);
        level.getChunkSource().getLightEngine().checkBlock(new BlockPos(x, Math.min(level.getMaxBuildHeight() - 1, Math.max(top, high)), z)); // it looks down from here by itself
        c.setUnsaved(true);
    }

    /** A delayed light completion must not outlive the world or refresh a replaced chunk. */
    private boolean activeLevel() {
        return level.getServer().isRunning() && level.getServer().getLevel(level.dimension())==level;
    }

    private boolean currentChunk(LevelChunk c) {
        return c!=null && activeLevel() && level.getChunkSource().getChunkNow(c.getPos().x,c.getPos().z)==c;
    }

    /** The whole chunk at once, as soon as its light is worked out. */
    private void send(LevelChunk c) {
        if (!currentChunk(c)) return; // no work/load/send for a null or obsolete chunk
        var chunkPos=c.getPos();
        ThreadedLevelLightEngine light = level.getChunkSource().getLightEngine();
        light.waitForPendingTasks(chunkPos.x,chunkPos.z).thenRunAsync(() -> {
            if (!currentChunk(c)) return;
            var packet = new ClientboundLevelChunkWithLightPacket(c, light, null, null);
            for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(chunkPos,false))
                if (p.level()==level && !p.isRemoved()) p.connection.send(packet);
        }, level.getServer());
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
            LevelChunk c=level.getChunkSource().getChunkNow(nx>>4,nz>>4);
            if(c==null)continue;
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
        if (s.is(BlockTags.LEAVES)) return s.getOptionalValue(LeavesBlock.PERSISTENT).map(p -> !p).orElse(true);
        return s.liquid() || s.canBeReplaced() || s.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || s.is(BlockTags.NETHER_CARVER_REPLACEABLES) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
            || s.is(Tags.Blocks.STONES) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
            || s.is(BlockTags.CAVE_VINES) || s.is(BlockTags.CORALS) || s.is(Tags.Blocks.ORES) || s.is(Tags.Blocks.GRAVELS) || s.is(Tags.Blocks.END_STONES)
            || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
            || s.is(Blocks.LILY_PAD) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
            || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.AMETHYST_BLOCK)
            || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.BASALT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.OBSIDIAN) || s.is(Blocks.TUFF);
    }
}
