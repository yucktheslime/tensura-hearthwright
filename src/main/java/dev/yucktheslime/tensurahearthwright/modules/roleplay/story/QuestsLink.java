package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.mojang.serialization.MapCodec;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * Everything we ask of MCA: Quests (2.0.6), by reflection, because the add-on is optional and no class of it may be linked.
 * If one of these calls is missing in another version, the stories stay off and say so once in the log. Nothing else is touched.
 * tools/stories/check_calls.py compares every call in this package with the add-on's source.
 */
public final class QuestsLink {
    private static final String BASE = "dev.otectus.mcaquests.";
    private static Calls calls;
    private static boolean missing;

    private QuestsLink() {}

    static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(BASE + name, true, QuestsLink.class.getClassLoader()); }
    static Method call(String type, String name, Class<?>... args) throws ReflectiveOperationException { return type(type).getMethod(name, args); }

    private static final class Calls {
        final Class<?> data = type("state.PlayerQuestData"), active = type("state.ActiveQuest"), definition = type("quest.QuestDefinition");
        final Method open = call("api.narrative.NarrativeApi", "openCircumstance", MinecraftServer.class, ResourceLocation.class, String.class, String.class, String.class,
            ResourceLocation.class, OptionalInt.class, int.class, int.class, long.class, String.class, String.class, UUID.class);
        final Method opened = call("api.narrative.CircumstanceView", "id");
        final Method resolve = call("api.narrative.NarrativeApi", "resolveCircumstance", MinecraftServer.class, UUID.class, String.class, UUID.class);
        final Method offers = call("api.narrative.NarrativeApi", "availableOpportunities", MinecraftServer.class);
        final Method offerOf = call("api.narrative.OpportunityView", "circumstanceId");
        final Method offerQuest = call("api.narrative.OpportunityView", "questDefinitionId");
        final Method menu = call("api.McaQuestsApi", "openCommissionMenu", ServerPlayer.class, Entity.class, Set.class);
        final Method playerData = call("state.QuestCapabilities", "get", Player.class);
        final Method quests = call("state.PlayerQuestData", "active");
        final Method questId = call("state.ActiveQuest", "questId");
        final Method villager = call("state.ActiveQuest", "villagerUuid");
        final Method graph = call("state.ActiveQuest", "graphState");
        final Method resolved = call("state.ActiveQuest", "resolve", definition);
        final Method step = call("narrative.graph.ActiveGraphState", "currentNodeId");
        final Method definitionOf = call("quest.situation.QuestDefinitions", "resolve", ResourceLocation.class);
        final Method choose = call("narrative.graph.QuestGraphEngine", "selectChoice", ServerPlayer.class, data, active, definition, String.class, String.class);
        final Method accepted = call("narrative.graph.QuestGraphEngine$ChoiceResult", "accepted");
        final Method reason = call("narrative.graph.QuestGraphEngine$ChoiceResult", "reason");
        final Method syncLog = call("quest.QuestManager", "syncLog", ServerPlayer.class);
        final Method syncAffairs = call("narrative.WorldAffairsSync", "markDirty", ServerPlayer.class);

        Calls() throws ReflectiveOperationException {}
    }

    static boolean installed() { return ModList.get().isLoaded("mcaquests"); }

    /** Installed, with every call we need, and our own quest words known to it. */
    public static boolean ready() { return calls() != null && StoryQuestTypes.registered(); }

    private static Calls calls() {
        if (calls == null && !missing) {
            missing = true;
            if (installed()) try {
                calls = new Calls();
                missing = false;
            } catch (ReflectiveOperationException | LinkageError ex) {
                TensuraHearthwrightMod.LOGGER.warn("[Stories] off: this version of MCA: Quests is different from 2.0.6 ({})", ex.toString());
            }
        }
        return calls;
    }

    @SuppressWarnings("unchecked")
    static <T> T run(Method m, Object on, Object... args) {
        try {
            return (T) m.invoke(on, args);
        } catch (InvocationTargetException ex) {
            throw new IllegalStateException("MCA: Quests, " + m.getName() + ": " + ex.getCause(), ex.getCause());
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException("MCA: Quests, " + m.getName(), ex);
        }
    }

    /** Tells the add-on what is going on in the village. It then lets this villager offer the quest, within ten seconds. Null when it doesn't take it. */
    public static UUID open(ServerLevel level, String circumstance, String category, int village, UUID giver, long ticks, String key) {
        Calls c = calls();
        if (c == null) return null;
        Optional<?> made = run(c.open, null, level.getServer(), ResourceLocation.parse(circumstance), category, "external_simulation", "settlement", level.dimension().location(),
            OptionalInt.of(village), 50, 60, ticks, TensuraHearthwrightMod.MOD_ID, TensuraHearthwrightMod.MOD_ID + ":" + key, giver);
        return made.isEmpty() ? null : run(c.opened, made.get());
    }

    static void close(MinecraftServer server, UUID circumstance, String outcome, UUID player) {
        Calls c = calls();
        if (c != null && circumstance != null) run(c.resolve, null, server, circumstance, outcome, player);
    }

    /** The villager can offer it now. */
    static boolean offered(MinecraftServer server, UUID circumstance, String quest) {
        Calls c = calls();
        if (c == null) return false;
        for (Object o : (List<?>) run(c.offers, null, server)) {
            if (circumstance.equals(run(c.offerOf, o)) && quest.equals(run(c.offerQuest, o).toString())) return true;
        }
        return false;
    }

    /** Opens the quest window of this villager with only this quest in it. */
    static boolean showOffer(ServerPlayer player, Entity villager, String quest) {
        Calls c = calls();
        return c != null && Boolean.TRUE.equals(run(c.menu, null, player, villager, Set.of(ResourceLocation.parse(quest))));
    }

    /** Takes the quest for this player, the way the notice board does. */
    static boolean accept(ServerPlayer player, UUID circumstance, String quest) {
        Calls c = calls();
        if (c == null) return false;
        for (Object o : (List<?>) run(c.offers, null, player.serverLevel().getServer())) {
            if (!circumstance.equals(run(c.offerOf, o)) || !quest.equals(run(c.offerQuest, o).toString())) continue;
            try {
                Method take = call("quest.QuestManager", "acceptOpportunity", ServerPlayer.class, UUID.class);
                return Boolean.TRUE.equals(run(take, null, player, run(call("api.narrative.OpportunityView", "opportunityId"), o)));
            } catch (ReflectiveOperationException ex) { return false; }
        }
        return false;
    }

    /** A quest somebody has taken: the step it is at and who gave it. */
    record Held(String step, UUID giver, Object data, Object quest) {}

    static Held held(ServerPlayer player, String quest) {
        Calls c = calls();
        Optional<?> data = c == null ? Optional.empty() : run(c.playerData, null, player);
        if (data.isEmpty()) return null;
        for (Object q : (List<?>) run(c.quests, data.get())) {
            if (!quest.equals(run(c.questId, q).toString())) continue;
            Object graph = run(c.graph, q);
            return new Held(graph == null ? null : run(c.step, graph), run(c.villager, q), data.get(), q);
        }
        return null;
    }

    /** Null when the answer counted, otherwise the add-on's reason. */
    static String choose(ServerPlayer player, String quest, String step, String choice) {
        Calls c = calls();
        Held held = held(player, quest);
        if (held == null) return "not_active";
        Optional<?> definition = run(c.definitionOf, null, ResourceLocation.parse(quest));
        if (definition.isEmpty()) return "no_definition";
        Object result = run(c.choose, null, player, held.data, held.quest, run(c.resolved, held.quest, definition.get()), step, choice);
        if (!Boolean.TRUE.equals(run(c.accepted, result))) return run(c.reason, result);
        run(c.syncLog, null, player);
        run(c.syncAffairs, null, player);
        return null;
    }

    // ---- what StoryQuestTypes and StoryVoice hand to the add-on, once, before the first datapack is read ----
    static Object registerGoal(ResourceLocation id, MapCodec<?> codec) throws ReflectiveOperationException {
        return call("api.McaQuestsApi", "registerObjective", ResourceLocation.class, MapCodec.class).invoke(null, id, codec);
    }

    static Object registerCondition(ResourceLocation id, MapCodec<?> codec) throws ReflectiveOperationException {
        return call("api.McaQuestsApi", "registerCondition", ResourceLocation.class, MapCodec.class).invoke(null, id, codec);
    }

    /** A marker for the quest tracker. Null if this version has none; it is only a help. */
    static Object marker(BlockPos at, ServerLevel level, Component label, int close) {
        try {
            Class<?> kind = type("quest.guidance.GuidanceKind");
            Object place = null;
            for (Object k : kind.getEnumConstants()) if (((Enum<?>) k).name().equals("LOCATION")) place = k;
            return call("quest.guidance.GuidanceTarget", "ofPos", BlockPos.class, ServerLevel.class, kind, Component.class, int.class, boolean.class)
                .invoke(null, at, level, place, label, close, true);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }
}
