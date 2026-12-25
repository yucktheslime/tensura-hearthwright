package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Puts the names into the lines. The order is the one in tools/stories/build.py (NAMES). */
final class StoryText {
    private StoryText() {}

    static MutableComponent of(String key, StoryScript s, StoryRecord r, String player) {
        return Component.translatable(key, player, r.leaderName, r.villageName, r.captiveName, s.price() == null ? "" : Component.translatable(s.price()),
            ours("wind." + r.wind), r.giverName);
    }

    /** Our own words around the stories. */
    static MutableComponent ours(String key, Object... args) { return Component.translatable("message." + TensuraHearthwrightMod.MOD_ID + ".story." + key, args); }

    /** Said the way MCA villagers talk in the chat. */
    static MutableComponent said(String speaker, Component line) {
        return Component.literal("<").append(Component.literal(speaker).withStyle(ChatFormatting.GOLD)).append("> ").append(line);
    }

    /** Heard by everybody within 40 blocks, and by the hero of the story from anywhere (they may have shot from far away). */
    static void callOut(ServerLevel level, StoryRecord r, Entity speaker, String name, Component line) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(speaker) <= 40 * 40 || p.getUUID().equals(r.player)) p.sendSystemMessage(said(name, line));
    }
}
