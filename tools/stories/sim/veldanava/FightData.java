package com.github.wal_bos.veldanava.boss;

public final class FightData {
    /** He has been beaten before the story begins: the way there has to wake him first. */
    public static boolean down = true;
    private static final FightData ONE = new FightData();
    public static FightData get(net.minecraft.server.MinecraftServer server) { return ONE; }
    public boolean slain() { return down; }
}
