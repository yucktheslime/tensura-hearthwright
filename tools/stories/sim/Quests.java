package dev.sim;

import com.google.gson.*;
import com.mojang.serialization.MapCodec;
import dev.otectus.mcaquests.api.QuestDialogueHooks;
import dev.otectus.mcaquests.api.narrative.OpportunityView;
import dev.otectus.mcaquests.narrative.graph.QuestGraphEngine.ChoiceResult;
import dev.otectus.mcaquests.quest.QuestDefinition;
import dev.otectus.mcaquests.quest.condition.*;
import dev.otectus.mcaquests.quest.objective.ObjectiveProgress;
import dev.otectus.mcaquests.state.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import java.util.*;

/** The rules of MCA: Quests 2.0.6 as read from its source, over our real quest files. Nothing of its code. */
public final class Quests {
    public static final Map<ResourceLocation, QuestDefinition> quests = new HashMap<>();
    static final Map<String, JsonObject> events = new HashMap<>(), templates = new HashMap<>();
    static final Map<String, MapCodec<Object>> words = new HashMap<>();
    record Event(UUID id, String type, UUID npc, long until) {}
    static final Map<UUID, Event> open = new LinkedHashMap<>();
    static final Map<UUID, OpportunityView> offers = new LinkedHashMap<>();
    static final List<String> closed = new ArrayList<>();
    static ResourceLocation shown; static UUID shownBy;
    static String failed; static boolean full;

    static void reset() { open.clear(); offers.clear(); closed.clear(); shown = null; failed = null; full = false; }

    @SuppressWarnings("unchecked") public static Object word(ResourceLocation id, MapCodec<?> c) { words.put(id.toString(), (MapCodec<Object>) c); return "type " + id; }
    public static Object read(JsonObject o) {
        Object made = words.get(o.get("type").getAsString()).read(o);
        JsonObject back = new JsonObject(); back.add("type", o.get("type"));
        words.get(o.get("type").getAsString()).write(made, back);
        if (!back.equals(o)) throw new IllegalStateException("written differently: " + back + " / " + o);  // the add-on fingerprints quests this way
        if (!made.equals(words.get(o.get("type").getAsString()).read(o)) || made.hashCode() == 0 || made.toString().isEmpty()) throw new IllegalStateException("not equal to itself");
        return made;
    }

    public static Optional<UUID> open(ResourceLocation type, String category, String provenance, String scope, OptionalInt village, long ticks, UUID npc) {
        JsonObject e = events.get(type.toString());
        if (e == null || !e.get("category").getAsString().equals(category) || !provenance.equals("external_simulation") || !scope.equals("settlement") || village.isEmpty()) throw new IllegalStateException("bad event " + type);
        if (full) return Optional.empty();
        UUID id = UUID.randomUUID();
        open.put(id, new Event(id, type.toString(), npc, Sim.level.time + ticks));
        return Optional.of(id);
    }
    static long closedAt; public static boolean close(UUID id, String how) { closed.add(how); closedAt = Sim.level.time; offers.values().removeIf(o -> o.circumstanceId().equals(id)); return open.remove(id) != null; }
    public static List<OpportunityView> offers() { return List.copyOf(offers.values()); }

    /** Every 200 ticks: an offer for every open event that a template waits for. */
    static void direct() {
        for (Event e : open.values()) for (JsonObject t : templates.values()) {
            if (offers.values().stream().anyMatch(o -> o.circumstanceId().equals(e.id))) continue;
            for (JsonElement w : t.getAsJsonArray("trigger_circumstances")) if (w.getAsString().equals(e.type)) {
                UUID id = UUID.randomUUID();
                offers.put(id, new OpportunityView(id, e.id, ResourceLocation.parse(t.getAsJsonArray("opportunities").get(0).getAsJsonObject().get("quest").getAsString())));
            }
        }
    }

    static OpportunityView offerOf(Entity v, ResourceLocation quest) {
        for (OpportunityView o : offers.values()) if (o.questDefinitionId().equals(quest) && open.get(o.circumstanceId()).npc.equals(v.getUUID())) return o;
        return null;
    }
    public static boolean menu(ServerPlayer p, Entity v, Set<ResourceLocation> ids) {
        if (p.distanceToSqr(v) > 64) return false;
        shown = null;
        for (ResourceLocation id : ids) if (offerOf(v, id) != null && ((QuestCondition) read(quests.get(id).json.getAsJsonObject("conditions"))).test(new QuestContext(p, v))) { shown = id; shownBy = v.getUUID(); say(p, v, id, "offer"); }
        if (shown == null) throw new IllegalStateException("an empty quest window was shown");
        return true;
    }

    static void say(ServerPlayer p, Entity v, ResourceLocation id, String state) {
        QuestDefinition q = quests.get(id);
        JsonObject line = q.json.getAsJsonObject("dialogue").getAsJsonObject(state);
        if (line == null) throw new IllegalStateException(id + " has no line for " + state);
        List<Object> args = new ArrayList<>();
        if (line.has("with")) for (JsonElement e : line.getAsJsonArray("with")) args.add(e.getAsString());
        Component written = Component.translatable(line.get("translate").getAsString(), args.toArray());
        written.getString();
        p.sendSystemMessage(Component.literal("<" + v.getName().getString() + "> ").append(QuestDialogueHooks.resolve(p, v, q, state, written)));
    }

    /** From the notice board, or from our own window. */
    public static boolean accept(ServerPlayer p, UUID opportunity) {
        OpportunityView o = offers.get(opportunity);
        if (o == null) return false;
        shown = o.questDefinitionId();
        take(p, Sim.level.getEntity(open.get(o.circumstanceId()).npc));
        return true;
    }

    static ActiveQuest take(ServerPlayer p, Entity v) {
        OpportunityView o = offerOf(v, shown);
        QuestDefinition q = quests.get(shown);
        ActiveQuest a = new ActiveQuest(shown, v.getUUID(), q.json.getAsJsonObject("narrative").getAsJsonObject("graph").get("entry").getAsString());
        a.start = Sim.level.time; a.circumstance = o.circumstanceId();
        q.goals.forEach(g -> a.progress.add(new ObjectiveProgress()));
        QuestCapabilities.get(p).get().active().add(a);
        offers.remove(o.opportunityId());
        say(p, v, shown, "accept");
        return a;
    }

    static String outcome(QuestDefinition q, String node) { JsonObject n = q.node(node); return n.has("terminal_outcome") ? n.get("terminal_outcome").getAsString() : "none"; }
    static boolean ready(QuestDefinition q, ActiveQuest a) { return Set.of("success", "negotiated", "partial_success").contains(outcome(q, a.graph.node)) && !q.node(a.graph.node).has("objective_indices"); }

    /** Every second: goals, turns of the story, the time limit. */
    static void second(ServerPlayer p) {
        for (ActiveQuest a : List.copyOf(QuestCapabilities.get(p).get().active())) {
            QuestDefinition q = quests.get(a.id);
            JsonObject n = q.node(a.graph.node);
            if (n.has("objective_indices")) for (JsonElement i : n.getAsJsonArray("objective_indices")) {
                var goal = q.goals.get(i.getAsInt()); var pr = a.progress.get(i.getAsInt());
                goal.poll(p, a, pr);
                if (goal.required() != 1 || goal.current(p, pr) != (goal.isSatisfied(p, pr) ? 1 : 0) || goal.isEventDriven()) throw new IllegalStateException("the goal contradicts itself");
                goal.describe(p, a, p.serverLevel()).getString();
                goal.guidance(p, a, pr, p.serverLevel()).ifPresent(g -> g.label().getString());
            }
            if (outcome(q, a.graph.node).equals("none") && n.has("transitions")) {
                List<JsonObject> turns = new ArrayList<>();
                n.getAsJsonArray("transitions").forEach(t -> turns.add(t.getAsJsonObject()));
                turns.sort(Comparator.comparingInt(t -> -t.get("priority").getAsInt()));
                for (JsonObject t : turns) if (((QuestCondition) read(t.getAsJsonObject("condition"))).test(new QuestContext(p))) { a.graph.node = t.get("target").getAsString(); break; }
            }
            long limit = q.json.getAsJsonObject("failure").get("deadline_ticks").getAsLong();
            if (outcome(q, a.graph.node).equals("failure") || !ready(q, a) && Sim.level.time >= a.start + limit) fail(p, a);
        }
    }

    static void fail(ServerPlayer p, ActiveQuest a) {
        failed = a.graph.node;
        say(p, Sim.giver, a.id, "failed");
        QuestCapabilities.get(p).get().active().remove(a);
    }

    public static ChoiceResult choose(ServerPlayer p, ActiveQuest a, QuestDefinition q, String node, String choice) {
        if (!a.graph.node.equals(node)) return new ChoiceResult(false, "node_mismatch", "");
        for (JsonElement e : q.node(node).getAsJsonArray("choices")) {
            JsonObject c = e.getAsJsonObject();
            if (!c.get("id").getAsString().equals(choice)) continue;
            if (!((QuestCondition) read(c.getAsJsonObject("condition"))).test(new QuestContext(p))) return new ChoiceResult(false, "condition_unmet", "");
            a.graph.node = c.get("next_node").getAsString();
            return new ChoiceResult(true, "", a.graph.node);
        }
        return new ChoiceResult(false, "unknown_choice", "");
    }

    static String handIn(ServerPlayer p, ActiveQuest a) {
        QuestDefinition q = quests.get(a.id);
        if (!ready(q, a)) throw new IllegalStateException("not ready at " + a.graph.node);
        say(p, Sim.giver, a.id, "ready");
        QuestCapabilities.get(p).get().active().remove(a);
        say(p, Sim.giver, a.id, q.node(a.graph.node).get("complete_dialogue_key").getAsString());
        return a.graph.node;
    }
}
