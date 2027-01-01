package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The road to Veldanava, the boss of the add-on "tensura_veldanava". His own mod does everything: it brings the player to him, wakes him when he has
 * fallen before, remembers the way home and knows when he is beaten. Asked by reflection, so nothing breaks without it.
 */
final class StarKing {
    static final String MOD = "tensura_veldanava";
    private static final String HOME = "com.github.wal_bos.veldanava.";
    private static Boolean there;

    private StarKing() {}

    static boolean loaded(String mod) {
        if (!MOD.equals(mod)) return false;
        if (there == null) {
            try {
                Class.forName(HOME + "Encounter", false, StarKing.class.getClassLoader()).getMethod("adminStartFight", ServerPlayer.class);
                Class.forName(HOME + "boss.FightData", false, StarKing.class.getClassLoader()).getMethod("slain");
                there = true;
            } catch (ReflectiveOperationException | LinkageError e) { there = false; }
        }
        return there;
    }

    /** False when his mod is not there or would not have it. A fight that is already going on is joined. */
    static boolean go(ServerPlayer p) {
        if (!loaded(MOD) || !p.isAlive()) return false;
        try {
            Class.forName(HOME + "Encounter").getMethod("adminStartFight", ServerPlayer.class).invoke(null, p);
            return !fallen(p.serverLevel().getServer()); // still down: he was never woken, and nobody may win by that
        } catch (ReflectiveOperationException | LinkageError e) {
            TensuraHearthwrightMod.LOGGER.warn("[Stories] The way to Veldanava did not open", e);
            return false;
        }
    }

    static boolean fallen(MinecraftServer server) {
        if (!loaded(MOD)) return false;
        try {
            Class<?> data = Class.forName(HOME + "boss.FightData");
            return (Boolean) data.getMethod("slain").invoke(data.getMethod("get", MinecraftServer.class).invoke(null, server));
        } catch (ReflectiveOperationException | LinkageError e) { return false; }
    }
}
