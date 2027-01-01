package com.github.wal_bos.veldanava;

/** Stands in for the add-on: written from the two calls StarKing.java makes, no code of theirs. */
public final class Encounter {
    public static int visits;
    public static void adminStartFight(net.minecraft.server.level.ServerPlayer p) { visits++; com.github.wal_bos.veldanava.boss.FightData.down = false; }
}
