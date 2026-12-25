import com.google.gson.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Reads the real story files the way the game will, and makes sure a broken one is refused. Argument: the resources folder. */
public final class StoryScriptTest {
    static int checks;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }

    static void refused(JsonObject good, String why, Consumer<JsonObject> spoil) {
        JsonObject bad = good.deepCopy();
        spoil.accept(bad);
        try {
            StoryScript.parse(bad);
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("accepted a story that " + why);
    }

    static JsonObject step(JsonObject story, String name) { return story.getAsJsonObject("steps").getAsJsonObject(name); }

    public static void main(String[] args) throws Exception {
        Path stories = Path.of(args[0], "data/tensura_hearthwright/hearthwright_stories");
        JsonObject words = JsonParser.parseString(Files.readString(Path.of(args[0], "assets/tensura_hearthwright/lang/en_us.json"))).getAsJsonObject();
        Map<String, StoryScript> all = new TreeMap<>();
        Map<String, JsonObject> raw = new TreeMap<>();
        try (var files = Files.list(stories)) {
            for (Path p : files.sorted().toList()) {
                JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                StoryScript s = StoryScript.parse(o);
                check(p.getFileName().toString().equals(s.id() + ".json"), p + " has another id");
                all.put(s.id(), s);
                raw.put(s.id(), o);
            }
        }
        check(all.keySet().containsAll(Set.of("border_ransom", "gilded_scale", "goblin_names", "midnight_wake")), "stories: " + all.keySet());
        for (StoryScript s : all.values()) {
            check(s.quest().equals("tensura_hearthwright:" + s.id()), s.id() + " belongs to quest " + s.quest());
            check(s.steps().containsKey(s.start()), s.id() + " starts nowhere");
            check(s.leader().names().size() >= 8, s.id() + " has too few leader names");
            for (String line : List.of("hook", "offer", "accept", "decline", "failed", "hostile", "busy", "poor")) check(words.has(s.line(line)), s.id() + " has no " + line + " line");
            for (Step step : s.steps().values()) {
                // MCA: Conversations would talk over the villager with a stock phrase, so every step needs its own line.
                boolean lost = step.ending() && step.close() == null; // a lost story has only the "failed" line
                check(lost || words.has(step.giver()), s.id() + ": the villager is silent at " + step.id());
                check(words.has(step.close()) == (step.ending() && !lost), s.id() + ": closing words at " + step.id());
                if (step.line() != null) check(words.has(step.line()), "no text for " + step.line());
                for (Choice c : step.choices()) check(words.has(c.label()) && words.has(c.hint()), "no text for choice " + c.id());
                check(!step.ending() || step.choices().isEmpty(), s.id() + " asks something after the end");
            }
            check(s.steps().values().stream().filter(Step::ending).count() >= 3, s.id() + " has fewer than three endings");
        }

        StoryScript ransom = all.get("border_ransom");
        check(ransom.captive() != null && ransom.captive().names().contains("Elowen"), "the ransom has no prisoner");
        check(ransom.leader().kind() == Kind.HOBGOBLIN && ransom.leader().health() == 80, "the chief is " + ransom.leader());
        check(ransom.others().size() == 1 && ransom.others().get(0).count() == 3, "raiders: " + ransom.others());
        Choice pay = ransom.steps().get("parley").choice("pay");
        check(pay.price().equals(new Cost("minecraft:emerald", 12)) && !pay.free(), "the ransom costs " + pay.price());
        check(ransom.steps().get("parley").choice("duel").free(), "the duel should cost nothing");
        check(ransom.steps().get("parley").choice("nothing") == null, "found a choice that isn't there");
        check(ransom.steps().get("duel").party() == Party.DUEL && ransom.steps().get("fight").party() == Party.FIGHT, "duel or fight mixed up");
        check(ransom.steps().get("track").party() == Party.WAIT && ransom.steps().get("track").goal() == Fact.FOUND, "track: " + ransom.steps().get("track"));
        check(ransom.steps().get("bargain").giver().equals(ransom.steps().get("track").giver()), "a step without its own line keeps the one before it");
        check(ransom.steps().get("cage_broken").party() == Party.LEAVE, "after a fight whoever is left runs away");
        check(ransom.steps().get("sold_out").captive() == Fate.LOST && ransom.steps().get("sold_out").giverHearts() == -40, "sold_out: " + ransom.steps().get("sold_out"));
        check(ransom.steps().get("sold_out").spoils().equals(List.of(new Cost("tensura:silver_coin", 12))), "the cut is " + ransom.steps().get("sold_out").spoils());
        check(ransom.when().likelierAfter().get("abduction") == 20.0, "an abduction should make the ransom likely");
        check(all.get("goblin_names").steps().get("charter_sworn").party() == Party.ALLY && all.get("goblin_names").steps().get("charter_sworn").truceDays() == 30, "charter");
        check(all.get("goblin_names").steps().get("threat").choice("crush").needs() == Needs.STRONGER, "anybody could scare the chief");
        check(all.get("midnight_wake").when().time() == Time.NIGHT && all.get("midnight_wake").when().newMoon() == 2.5, "the wake is at night");
        check("true_name".equals(all.get("goblin_names").leader().named()) && all.get("goblin_names").steps().get("true_name").party() == Party.ALLY, "a chief with a true name stays with his pack");
        check("chief_named".equals(ransom.leader().named()) && ransom.steps().get("chief_named").captive() == Fate.FREE, "a raider with a true name lets the prisoner go");
        check(all.get("gilded_scale").leader().named() == null && all.get("midnight_wake").leader().named() == null, "Tensura can't name these two");
        check(all.get("gilded_scale").captive() == null && all.get("gilded_scale").price() == null, "the trader holds nobody");

        JsonObject good = raw.get("border_ransom");
        refused(good, "has an unknown field", o -> o.addProperty("dragon", true));
        refused(good, "comes from a newer version", o -> o.addProperty("schema", 2));
        refused(good, "has no id", o -> o.remove("id"));
        refused(good, "has a wild id", o -> o.addProperty("id", "Border Ransom"));
        refused(good, "starts at a missing step", o -> o.addProperty("start", "nowhere"));
        refused(good, "has a camp nearer than its nearest", o -> o.getAsJsonObject("site").addProperty("far", 10));
        refused(good, "puts the camp in the middle of the village", o -> o.getAsJsonObject("site").addProperty("near", 4));
        refused(good, "has a leader nobody knows", o -> o.getAsJsonObject("party").getAsJsonObject("leader").addProperty("kind", "wizard"));
        refused(good, "has a leader without a name", o -> o.getAsJsonObject("party").getAsJsonObject("leader").add("names", new JsonArray()));
        refused(good, "brings an army", o -> o.getAsJsonObject("party").getAsJsonArray("others").get(0).getAsJsonObject().addProperty("count", 200));
        refused(good, "lacks the villager's thanks", o -> step(o, "paid_free").remove("close"));
        refused(good, "lacks the line for a fight", o -> o.getAsJsonObject("lines").remove("hostile"));
        refused(good, "has a choice twice", o -> { JsonArray c = step(o, "parley").getAsJsonArray("choices"); c.add(c.get(0).deepCopy()); });
        refused(good, "asks without a word from the leader", o -> step(o, "parley").remove("line"));
        refused(good, "asks something after the end", o -> step(o, "paid_free").add("choices", step(o, "parley").get("choices").deepCopy()));
        refused(good, "has a price of nothing", o -> step(o, "parley").getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("price").addProperty("count", 0));
        refused(good, "frees a prisoner who isn't there", o -> o.remove("captive"));
        refused(good, "waits for something nobody checks", o -> step(o, "track").addProperty("goal", "rain"));
        refused(good, "is no object at all", o -> o.add("steps", new JsonArray()));
        JsonObject pack = raw.get("goblin_names");
        refused(pack, "names the chief into nothing", o -> o.getAsJsonObject("party").getAsJsonObject("leader").addProperty("named", "nowhere"));
        refused(pack, "goes on talking after the naming", o -> o.getAsJsonObject("party").getAsJsonObject("leader").addProperty("named", "parley"));
        refused(pack, "names somebody Tensura can't name", o -> o.getAsJsonObject("party").getAsJsonObject("leader").addProperty("kind", "herald"));
        System.out.println("Story file checks passed: " + checks);
    }
}
