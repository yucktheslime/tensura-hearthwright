package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The web of quests: what opens a story, what closes it for good, and whom it belongs to. Nothing from Minecraft in here, so it can be tested alone.
 * SIDE: every player has their own history with it. WORLD: there is one for everybody; it happens once, and all feel how it ends.
 * The third kind, everyday work, is what MCA: Quests makes by itself; it is not in here.
 */
public final class StoryWebRules {
    public enum Scope { SIDE, WORLD }
    /** OPEN: a villager may ask. LOCKED: something has to happen first. CLOSED: another choice ruled it out. DONE and FAILED: it never comes back. */
    public enum State { OPEN, LOCKED, CLOSED, DONE, FAILED }
    public static final String FAILED = "!failed";

    /** What has to be true. Exactly one kind of question each; ANY: one of these is enough. */
    public record Need(String kind, Set<String> names, double number, List<Need> any) {}
    public record Relic(String item, String name, String lore) {}
    /** omen: what the player reads when it opens. news: what everybody reads when a world story begins. dark: endings the whole world pays for. */
    public record Link(Scope scope, List<Need> opens, List<Need> closedBy, String omen, String news, Set<String> dark, Relic relic) {
        public boolean everyday() { return opens.isEmpty(); }
    }

    /** What the rules may ask about a player. */
    public interface Facts {
        /** How this story ended, for the player or for the world. FAILED when it was lost, null when it has not been played. */
        String ended(String story);
        double magicules();
        String race();
        int deeds(String what);
        default boolean loaded(String mod) { return false; }
        /** Something anybody in this world has done, at any time. */
        default boolean world(String what) { return false; }
    }

    /** A story nobody wrote into the web: anybody can get it, again and again, until they fail it. */
    private static final Link FREE = new Link(Scope.SIDE, List.of(), List.of(), null, null, Set.of(), null);
    private final Map<String, Link> links;

    private StoryWebRules(Map<String, Link> links) { this.links = links; }
    public static StoryWebRules empty() { return new StoryWebRules(Map.of()); }
    public Link of(String story) { return links.getOrDefault(story, FREE); }
    public Map<String, Link> links() { return links; }

    public State state(String story, Facts facts) {
        String ended = facts.ended(story);
        if (FAILED.equals(ended)) return State.FAILED;
        if (ended != null && links.containsKey(story)) return State.DONE;
        Link link = of(story);
        for (Need n : link.closedBy) if (holds(n, facts)) return State.CLOSED;
        return link.opens.stream().allMatch(n -> holds(n, facts)) ? State.OPEN : State.LOCKED;
    }

    /** Still locked, and the find in a chest would open it. */
    public boolean wantsRelic(String story, Facts facts) {
        if (of(story).relic == null || state(story, facts) != State.LOCKED) return false;
        return state(story, new Facts() {
            @Override public String ended(String s) { return facts.ended(s); }
            @Override public double magicules() { return facts.magicules(); }
            @Override public String race() { return facts.race(); }
            @Override public int deeds(String what) { return what.equals("relic:" + story) ? 1 : facts.deeds(what); }
            @Override public boolean loaded(String mod) { return facts.loaded(mod); }
            @Override public boolean world(String what) { return facts.world(what); }
        }) == State.OPEN;
    }

    public static boolean holds(Need n, Facts facts) {
        return switch (n.kind) {
            case "any" -> n.any.stream().anyMatch(x -> holds(x, facts));
            case "world" -> n.names.stream().allMatch(facts::world);
            case "mod" -> n.names.stream().allMatch(facts::loaded);
            case "magicules" -> facts.magicules() >= n.number;
            case "race" -> facts.race() != null && n.names.contains(facts.race());
            case "deed" -> n.names.stream().mapToInt(facts::deeds).sum() >= n.number;
            default -> { // story:<id>
                String how = facts.ended(n.kind.substring(6));
                yield how != null && (n.names.isEmpty() ? !how.equals(FAILED) : n.names.contains(how));
            }
        };
    }

    /** Every deed with this beginning that some story asks for, so nothing else has to be watched. */
    public Set<String> watched(String beginning) {
        Set<String> out = new HashSet<>();
        for (Link l : links.values()) for (List<Need> all : List.of(l.opens, l.closedBy)) all.forEach(n -> collect(n, beginning, out));
        return out;
    }

    private static void collect(Need n, String beginning, Set<String> out) {
        if (n.kind.equals("deed") || n.kind.equals("world")) for (String s : n.names) if (s.startsWith(beginning)) out.add(s.substring(beginning.length()));
        n.any.forEach(x -> collect(x, beginning, out));
    }

    /** @throws IllegalArgumentException for anything unknown; the old web stays then. */
    public static StoryWebRules parse(JsonElement file) {
        JsonObject o = file.getAsJsonObject();
        need(o.get("schema").getAsInt() == 1, "schema");
        Map<String, Link> links = new LinkedHashMap<>();
        for (var e : o.getAsJsonObject("stories").entrySet()) {
            JsonObject l = e.getValue().getAsJsonObject();
            for (String key : l.keySet()) need(Set.of("scope", "opens", "closed_by", "omen", "news", "dark", "relic").contains(key), e.getKey() + ": unknown field " + key);
            String scope = text(l, "scope");
            need("side".equals(scope) || "world".equals(scope), e.getKey() + ": scope " + scope);
            Relic relic = null;
            if (l.has("relic")) {
                JsonObject r = l.getAsJsonObject("relic");
                relic = new Relic(text(r, "item"), text(r, "name"), text(r, "lore"));
            }
            links.put(e.getKey(), new Link("world".equals(scope) ? Scope.WORLD : Scope.SIDE, needs(l, "opens"), needs(l, "closed_by"), text(l, "omen"), text(l, "news"), names(l.get("dark")), relic));
        }
        return new StoryWebRules(Map.copyOf(links));
    }

    private static List<Need> needs(JsonObject o, String key) {
        List<Need> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement e : o.getAsJsonArray(key)) out.add(need(e.getAsJsonObject()));
        return List.copyOf(out);
    }

    private static Need need(JsonObject o) {
        if (o.has("any")) return only(o, new Need("any", Set.of(), 0, needs(o, "any")), "any");
        if (o.has("story")) return only(o, new Need("story:" + text(o, "story"), names(o.get("ended")), 0, List.of()), "story", "ended");
        if (o.has("magicules")) return only(o, new Need("magicules", Set.of(), o.get("magicules").getAsDouble(), List.of()), "magicules");
        if (o.has("world")) return only(o, new Need("world", names(o.get("world")), 0, List.of()), "world");
        if (o.has("mod")) return only(o, new Need("mod", Set.of(text(o, "mod")), 0, List.of()), "mod");
        if (o.has("race")) return only(o, new Need("race", names(o.get("race")), 0, List.of()), "race");
        if (o.has("deed")) return only(o, new Need("deed", names(o.get("deed")), o.has("times") ? o.get("times").getAsInt() : 1, List.of()), "deed", "times");
        throw new IllegalArgumentException("unknown condition " + o);
    }

    private static Need only(JsonObject o, Need n, String... known) {
        for (String key : o.keySet()) need(List.of(known).contains(key), "unknown field " + key + " in " + o);
        return n;
    }

    private static Set<String> names(JsonElement e) {
        Set<String> out = new HashSet<>();
        if (e != null) for (JsonElement x : e.getAsJsonArray()) out.add(x.getAsString().equals("failed") ? FAILED : x.getAsString());
        return Set.copyOf(out);
    }

    private static String text(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : null; }
    private static void need(boolean ok, String what) { if (!ok) throw new IllegalArgumentException(what); }
}
