package dev.yucktheslime.tensurahearthwright.modules.goblin;

/** Pure worldgen key and bounds rules for native Tensura villages. */
public final class GoblinVillageLookupRules {
    private static final String PREFIX = "villages/goblin_village/";
    private GoblinVillageLookupRules() {}

    public static boolean isGoblinVillage(String namespace, String path) {
        return "tensura".equals(namespace) && path != null
                && path.startsWith(PREFIX) && path.length() > PREFIX.length();
    }

    /** Minimum horizontal distance to an inclusive structure bounding rectangle. */
    public static long distanceSquared(int x, int z, int minX, int minZ, int maxX, int maxZ) {
        long dx = Math.max(0L, Math.max((long) minX - x, (long) x - maxX));
        long dz = Math.max(0L, Math.max((long) minZ - z, (long) z - maxZ));
        return dx * dx + dz * dz;
    }

    public static String villageKey(String namespace, String path, int startChunkX, int startChunkZ) {
        return namespace + ":" + path + "@" + startChunkX + "," + startChunkZ;
    }
}
