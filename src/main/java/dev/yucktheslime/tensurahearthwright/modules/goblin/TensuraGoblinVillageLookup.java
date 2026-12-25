package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Loaded, valid structure starts only. Does not run /locate or generate/load chunks. */
final class TensuraGoblinVillageLookup {
    // Tensura 2.0.1.5 villages extend up to 30 blocks from the jigsaw origin.
    // Include three extra chunks so starts outside the query disk can still overlap it.
    private static final int START_MARGIN_CHUNKS = 3;
    private static final int MAX_QUERY_RADIUS = 256;

    private TensuraGoblinVillageLookup() {}

    record Village(ResourceLocation id, StructureStart start) {
        String key() {
            var chunk = start.getChunkPos();
            return GoblinVillageLookupRules.villageKey(id.getNamespace(), id.getPath(), chunk.x, chunk.z);
        }
        BoundingBox bounds() { return start.getBoundingBox(); }
        BlockPos center() { return bounds().getCenter(); }
        long distanceSquared(BlockPos p) {
            BoundingBox b = bounds();
            return GoblinVillageLookupRules.distanceSquared(p.getX(), p.getZ(), b.minX(), b.minZ(), b.maxX(), b.maxZ());
        }
        boolean contains(BlockPos p) { return bounds().isInside(p); }
        boolean containsColumn(BlockPos p) { return distanceSquared(p) == 0L; }
        AABB area() {
            BoundingBox b = bounds();
            return new AABB(b.minX(), b.minY() - 2, b.minZ(), b.maxX() + 1, b.maxY() + 3, b.maxZ() + 1);
        }
        boolean allChunksLoaded(ServerLevel level) {
            BoundingBox b = bounds();
            for (int x = (b.minX() >> 4); x <= (b.maxX() >> 4); x++) {
                for (int z = (b.minZ() >> 4); z <= (b.maxZ() >> 4); z++) {
                    if (level.getChunkSource().getChunkNow(x, z) == null) return false;
                }
            }
            return true;
        }
    }

    static List<Village> nearby(ServerLevel level, BlockPos origin, int requestedRadius) {
        int radius = Math.clamp(requestedRadius, 0, MAX_QUERY_RADIUS);
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Village> result = new ArrayList<>();
        for (int x = ((origin.getX() - radius) >> 4) - START_MARGIN_CHUNKS;
             x <= ((origin.getX() + radius) >> 4) + START_MARGIN_CHUNKS; x++) {
            for (int z = ((origin.getZ() - radius) >> 4) - START_MARGIN_CHUNKS;
                 z <= ((origin.getZ() + radius) >> 4) + START_MARGIN_CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entry : chunk.getAllStarts().entrySet()) {
                    StructureStart start = entry.getValue();
                    ResourceLocation id = registry.getKey(entry.getKey());
                    if (start == null || !start.isValid() || id == null
                            || !GoblinVillageLookupRules.isGoblinVillage(id.getNamespace(), id.getPath())) continue;
                    // Each start is processed only in the chunk which owns it.
                    if (start.getChunkPos().x != x || start.getChunkPos().z != z) continue;
                    Village village = new Village(id, start);
                    if (village.distanceSquared(origin) <= (long) radius * radius) result.add(village);
                }
            }
        }
        result.sort(Comparator.comparingLong((Village v) -> v.distanceSquared(origin)).thenComparing(Village::key));
        return result;
    }

    static Village containing(ServerLevel level, BlockPos p) {
        for (Village v : nearby(level, p, 0)) {
            if (v.contains(p)) return v;
        }
        return null;
    }

    /** Reserve safe, spaced slots inside the generated village's bounds, not random terrain nearby. */
    static List<BlockPos> safeSlots(ServerLevel level, Village village, int count) {
        if (!village.allChunksLoaded(level)) return List.of();
        BoundingBox b = village.bounds();
        // Restrict searches to the actual jigsaw village pieces, not padded terrain-adaptation bounds.
        BlockPos center = village.center();
        List<BlockPos> result = new ArrayList<>();
        int maxRing = Math.min(48, Math.max(b.maxX() - b.minX(), b.maxZ() - b.minZ()));
        // Prefer floor space within a piece. Second pass accepts walkable surfaces on piece edges (jigsaw paths).
        for (int pass = 0; pass < 2 && result.size() < count; pass++) {
          final boolean allowPieceFloor = pass != 0;
          for (int ring = 0; ring <= maxRing && result.size() < count; ring++) {
            for (int dx = -ring; dx <= ring && result.size() < count; dx++) {
                for (int dz = -ring; dz <= ring && result.size() < count; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = center.getX() + dx, z = center.getZ() + dz;
                    if (x < b.minX() || x > b.maxX() || z < b.minZ() || z > b.maxZ()) continue;
                    if (result.stream().anyMatch(p -> Math.abs(p.getX() - x) <= 1 && Math.abs(p.getZ() - z) <= 1)) continue;
                    int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    // Start at walkable surface, but reject rooftops outside piece bounds; search safe interior floors.
                    int maxY = Math.min(b.maxY(), surface);
                    int minY = Math.max(b.minY(), Math.max(level.getMinBuildHeight() + 1, maxY - 12));
                    for (int y = maxY; y >= minY; y--) {
                        BlockPos p = new BlockPos(x, y, z);
                        boolean inPiece = village.start().getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(p)
                                || (allowPieceFloor && piece.getBoundingBox().isInside(p.below())));
                        if (!inPiece || !level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
                        if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                        if (!level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(p).expandTowards(0, 1, 0)).isEmpty()) continue;
                        result.add(p);
                        break;
                    }
                }
            }
        }
          }
        return result.size() == count ? List.copyOf(result) : List.of();
    }
}
