package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One story as the game stages it: who stands in the camp, what the leader says, what an answer costs and what an ending changes.
 * The goals, the branches and the rewards are in the quest file for MCA: Quests; both come from tools/stories. All texts are keys.
 */
public record StoryScript(String id, String quest, String circumstance, String category, String title, When when, Site site, Leader leader,
                          List<Group> others, Captive captive, String price, int daysToFinish, Map<String, String> lines, String start,
                          Map<String, Step> steps) {
    public enum Time { DAY, NIGHT, ANY }
    public enum Kind { GOBLIN, HOBGOBLIN, TRICKSTER, OUTLAW, HERALD, MOURNER }
    /** What the people in the camp do. WAIT: stand and talk. LEAVE is also what happens to whoever is left after a fight. */
    public enum Party { WAIT, FIGHT, DUEL, LEAVE, ALLY }
    /** What the quest can ask our side about. The same words are in the quest files. */
    public enum Fact { FOUND, HOSTILE, LEADER_DOWN, CAPTIVE_DEAD, DAWN, NAMED, STAR_KING_DOWN }
    public enum Needs { NOTHING, STRONGER, STRONGER_OR_KNOWN }
    public enum Fate { UNCHANGED, FREE, LOST }

    /** likelierAfter: what happened lately -> how many times likelier the story gets. */
    public record When(Time time, int weight, int restDays, Map<String, Double> likelierAfter, double newMoon) {}
    public record Site(int near, int far, String fire) {}
    /** named: the ending when the hero gives him a true name through Tensura. Null when he takes none. */
    public record Leader(Kind kind, String holds, int health, List<String> names, String named) {}
    public record Group(Kind kind, int count, String holds) {}
    public record Captive(List<String> names, String held, String freed) {}
    public record Cost(String item, int count) {}
    public record Choice(String id, String label, String hint, Needs needs, Cost price) {
        /** Can be picked without our side checking or taking anything. */
        public boolean free() { return needs == Needs.NOTHING && price == null; }
    }
    /** line: the leader's. giver: what the villager says when asked in the meantime. close: the villager's last words after an ending. */
    public record Step(String id, Fact goal, Party party, String line, String giver, String close, List<Choice> choices, boolean ending, Fate captive,
                       int truceDays, int giverHearts, int villageHearts, List<Cost> spoils, String journey) {
        public Choice choice(String wanted) {
            for (Choice c : choices) if (c.id.equals(wanted)) return c;
            return null;
        }
    }

    public String line(String name) { return lines.get(name); }

    /** @throws IllegalArgumentException when anything is missing, unknown or out of bounds; a story runs as written or not at all. */
    public static StoryScript parse(JsonElement file) {
        JsonObject o = object(file, "story", "schema", "id", "quest", "circumstance", "category", "title", "when", "site", "party", "captive",
            "price", "days_to_finish", "lines", "start", "steps");
        need(number(o, "schema", 1, 1, 0) == 1, "schema");
        String id = text(o, "id");
        need(id.matches("[a-z][a-z0-9_]{1,40}"), "id " + id);

        JsonObject w = object(o.get("when"), "when", "time", "weight", "rest_days", "likelier_after", "new_moon");
        Map<String, Double> likelier = new LinkedHashMap<>();
        if (w.has("likelier_after")) for (var e : object(w.get("likelier_after"), "likelier_after").entrySet()) likelier.put(e.getKey(), factor(e.getValue()));
        When when = new When(word(Time.class, w, "time", null), number(w, "weight", 1, 1000, null), number(w, "rest_days", 0, 400, null),
            Map.copyOf(likelier), w.has("new_moon") ? factor(w.get("new_moon")) : 1);

        JsonObject s = object(o.get("site"), "site", "near", "far", "fire");
        Site site = new Site(number(s, "near", 24, 128, null), number(s, "far", 24, 160, null), s.has("fire") ? text(s, "fire") : "minecraft:campfire");
        need(site.far >= site.near + 8, "site: far must be at least 8 more than near");

        JsonObject p = object(o.get("party"), "party", "leader", "others");
        JsonObject l = object(p.get("leader"), "leader", "kind", "holds", "health", "names", "named");
        Leader leader = new Leader(word(Kind.class, l, "kind", null), text(l, "holds"), number(l, "health", 1, 1000, null), names(l), maybe(l, "named"));
        need(leader.named == null || leader.kind == Kind.GOBLIN || leader.kind == Kind.HOBGOBLIN, "Tensura gives names to goblins only, not to a " + leader.kind);
        List<Group> others = new ArrayList<>();
        int people = 0;
        for (JsonElement e : array(p, "others")) {
            JsonObject g = object(e, "others", "kind", "count", "holds");
            others.add(new Group(word(Kind.class, g, "kind", null), number(g, "count", 1, 12, null), text(g, "holds")));
            people += others.get(others.size() - 1).count;
        }
        need(people <= 12, "more than 12 in the camp");

        Captive captive = null;
        if (o.has("captive")) {
            JsonObject c = object(o.get("captive"), "captive", "names", "held", "freed");
            captive = new Captive(names(c), text(c, "held"), text(c, "freed"));
        }
        Map<String, String> lines = new LinkedHashMap<>();
        JsonObject said = object(o.get("lines"), "lines", "hook", "offer", "accept", "decline", "failed", "hostile", "busy", "poor", "threat");
        for (String line : said.keySet()) lines.put(line, text(said, line));
        need(lines.keySet().containsAll(List.of("hook", "offer", "accept", "decline", "failed", "hostile", "busy", "poor")), "lines: " + lines.keySet());

        Map<String, Step> steps = new LinkedHashMap<>();
        for (var e : object(o.get("steps"), "steps").entrySet()) {
            Step step = step(e.getKey(), e.getValue());
            need(captive != null || step.captive == Fate.UNCHANGED && step.goal != Fact.CAPTIVE_DEAD, step.id + ": there is no captive");
            steps.put(step.id, step);
        }
        String start = text(o, "start");
        need(steps.containsKey(start), "start " + start);
        need(leader.named == null || steps.containsKey(leader.named) && steps.get(leader.named).ending, "leader: named is no ending");
        return new StoryScript(id, text(o, "quest"), text(o, "circumstance"), text(o, "category"), text(o, "title"), when, site, leader, List.copyOf(others),
            captive, maybe(o, "price"), number(o, "days_to_finish", 1, 30, null), Map.copyOf(lines), start, Map.copyOf(steps));
    }

    private static Step step(String id, JsonElement value) {
        JsonObject o = object(value, "step " + id, "goal", "party", "line", "giver", "close", "choices", "ending", "captive", "truce_days", "giver_hearts", "village_hearts", "spoils", "journey");
        boolean ending = o.has("ending");
        List<Choice> choices = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement e : o.has("choices") ? array(o, "choices") : new JsonArray()) {
            JsonObject c = object(e, "choice in " + id, "id", "label", "hint", "needs", "price");
            choices.add(new Choice(text(c, "id"), text(c, "label"), text(c, "hint"), word(Needs.class, c, "needs", Needs.NOTHING), c.has("price") ? cost(c.get("price")) : null));
            need(seen.add(text(c, "id")), id + " has the choice " + text(c, "id") + " twice");
        }
        need(choices.size() <= 6, id + " has more than six choices");
        need(choices.isEmpty() || o.has("line"), id + " asks without a word from the leader");
        need(choices.isEmpty() || !ending, id + " asks something after the end");
        need(!o.has("giver") || o.has("close") == ending, id + ": closing words belong to an ending");
        List<Cost> spoils = new ArrayList<>();
        for (JsonElement e : o.has("spoils") ? array(o, "spoils") : new JsonArray()) spoils.add(cost(e));
        return new Step(id, word(Fact.class, o, "goal", null, true), word(Party.class, o, "party", ending ? Party.LEAVE : Party.WAIT), maybe(o, "line"), maybe(o, "giver"),
            maybe(o, "close"), List.copyOf(choices), ending, word(Fate.class, o, "captive", Fate.UNCHANGED), number(o, "truce_days", 0, 400, 0),
            number(o, "giver_hearts", -100, 100, 0), number(o, "village_hearts", -100, 100, 0), List.copyOf(spoils), maybe(o, "journey"));
    }

    // ---- reading ----
    private static void need(boolean ok, String what) { if (!ok) throw new IllegalArgumentException(what); }

    /** known empty: any names are fine. */
    private static JsonObject object(JsonElement e, String where, String... known) {
        need(e != null && e.isJsonObject(), where + " is missing");
        JsonObject o = e.getAsJsonObject();
        if (known.length > 0) for (String key : o.keySet()) need(List.of(known).contains(key), where + ": unknown field " + key);
        return o;
    }

    private static JsonArray array(JsonObject o, String key) {
        need(o.has(key) && o.get(key).isJsonArray(), key + " is no list");
        return o.getAsJsonArray(key);
    }

    private static String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        need(e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && !e.getAsString().isBlank(), key + " is no text");
        return e.getAsString();
    }

    private static String maybe(JsonObject o, String key) { return o.has(key) ? text(o, key) : null; }

    private static List<String> names(JsonObject o) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array(o, "names")) out.add(e.getAsString());
        need(!out.isEmpty() && out.stream().noneMatch(String::isBlank), "no names");
        return List.copyOf(out);
    }

    /** otherwise null: the field has to be there. */
    private static int number(JsonObject o, String key, int least, int most, Integer otherwise) {
        if (!o.has(key) && otherwise != null) return otherwise;
        JsonElement e = o.get(key);
        need(e != null && e.isJsonPrimitive() && e.getAsString().matches("-?[0-9]{1,9}"), key + " is no whole number");
        int n = e.getAsInt();
        need(n >= least && n <= most, key + " is " + n + ", allowed is " + least + " to " + most);
        return n;
    }

    private static double factor(JsonElement e) {
        need(e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && e.getAsDouble() >= 0 && e.getAsDouble() <= 1000, "bad factor " + e);
        return e.getAsDouble();
    }

    private static Cost cost(JsonElement e) {
        JsonObject o = object(e, "cost", "item", "count");
        return new Cost(text(o, "item"), number(o, "count", 1, 64, null));
    }

    private static <E extends Enum<E>> E word(Class<E> type, JsonObject o, String key, E otherwise) { return word(type, o, key, otherwise, false); }

    private static <E extends Enum<E>> E word(Class<E> type, JsonObject o, String key, E otherwise, boolean mayBeMissing) {
        if (!o.has(key) && (otherwise != null || mayBeMissing)) return otherwise;
        String word = text(o, key);
        for (E e : type.getEnumConstants()) if (e.name().toLowerCase(Locale.ROOT).equals(word)) return e;
        throw new IllegalArgumentException(key + ": unknown word " + word);
    }
}
