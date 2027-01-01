package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Step;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Keeps the written lines of our quests. With MCA: Conversations installed every quest line is replaced by a stock phrase in the villager's
 * character, unless somebody else answers first. This answers first, for our own quests only, and puts the names of this story into the line.
 */
final class StoryVoice {
    private StoryVoice() {}

    static void register() throws ReflectiveOperationException {
        Class<?> face = QuestsLink.type("api.QuestDialogueResolver");
        Method questId = QuestsLink.call("quest.QuestDefinition", "id");
        Object voice = Proxy.newProxyInstance(face.getClassLoader(), new Class<?>[] {face}, (proxy, method, args) -> switch (method.getName()) {
            case "resolve" -> say((ServerPlayer) args[0], (Entity) args[1], QuestsLink.run(questId, args[2]).toString(), (String) args[3], (Component) args[4]);
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> "Hearthwright stories";
        });
        QuestsLink.call("api.QuestDialogueHooks", "addResolver", String.class, face).invoke(null, TensuraHearthwrightMod.MOD_ID + ":stories", voice);
    }

    /** Null lets the next one speak. */
    private static Component say(ServerPlayer player, Entity villager, String quest, String state, Component written) {
        if (!quest.startsWith(TensuraHearthwrightMod.MOD_ID + ":")) return null;
        StoryScript s = StoryCatalog.ofQuest(quest);
        if (s == null) return written; // one of our quests without a camp, like the watch patrol
        StorySavedData data = StorySavedData.get(player.serverLevel());
        StoryRecord r = data.of(player.getUUID(), s.id());
        if (r == null && villager != null) r = data.offeredBy(villager);
        if (r == null || !r.story.equals(s.id())) return written;
        String key = line(s, s.steps().get(r.step), state);
        return key == null ? written : StoryText.of(key, s, r, player.getGameProfile().getName());
    }

    private static String line(StoryScript s, Step now, String state) {
        if (state.startsWith("close.")) return s.steps().containsKey(state.substring(6)) ? s.steps().get(state.substring(6)).close() : null;
        return switch (state) {
            case "offer", "accept", "decline", "failed" -> s.line(state);
            case "in_progress", "ready" -> now == null ? s.steps().get(s.start()).giver() : now.giver();
            case "complete" -> now == null ? null : now.close();
            default -> null;
        };
    }
}
