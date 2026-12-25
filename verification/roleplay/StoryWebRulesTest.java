import com.google.gson.JsonParser;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules.State;
import java.nio.file.*;
import java.util.*;

/** The web as Esau asked for it: do this and a quest opens, don't and it stays shut, fail it and it never comes back. */
public final class StoryWebRulesTest {
    static final class Player implements StoryWebRules.Facts {
        final Map<String, String> ended = new HashMap<>(); final Map<String, Integer> deeds = new HashMap<>(); double magicules = 500; String race = "tensura:human";
        public String ended(String s) { return ended.get(s); }
        public double magicules() { return magicules; }
        public String race() { return race; }
        public int deeds(String d) { return deeds.getOrDefault(d, 0); }
    }
    static int checks;
    static void is(StoryWebRules w, Player p, String story, State wanted) {
        State now = w.state(story, p);
        if (now != wanted) throw new AssertionError(story + " is " + now + ", should be " + wanted);
        checks++;
    }
    static void yes(boolean ok, String what) { if (!ok) throw new AssertionError(what); checks++; }

    public static void main(String[] a) throws Exception {
        StoryWebRules w = StoryWebRules.parse(JsonParser.parseString(Files.readString(Path.of(a[0], "data/tensura_hearthwright/hearthwright_web/web.json"))));
        Player p = new Player();
        is(w, p, "goblin_names", State.OPEN); is(w, p, "ironclad_toll_bridge", State.LOCKED); is(w, p, "rival_warlord_challenge", State.LOCKED);
        yes(w.wantsRelic("calamity_relic_caravan", p), "the caravan seal never turns up");
        p.ended.put("relic_commission", "quiet_cut"); is(w, p, "calamity_relic_caravan", State.OPEN); yes(!w.wantsRelic("calamity_relic_caravan", p), "a seal nobody needs");
        p.ended.put("goblin_names", "truce_sealed");
        is(w, p, "goblin_names", State.DONE); is(w, p, "ironclad_toll_bridge", State.OPEN); is(w, p, "rival_warlord_challenge", State.LOCKED);
        p.ended.put("goblin_names", "camp_broken");
        is(w, p, "ironclad_toll_bridge", State.CLOSED); is(w, p, "rival_warlord_challenge", State.OPEN);
        p.ended.put("goblin_names", StoryWebRules.FAILED);
        is(w, p, "goblin_names", State.FAILED); is(w, p, "ironclad_toll_bridge", State.LOCKED); is(w, p, "rival_warlord_challenge", State.LOCKED);
        p.deeds.put("named", 1); is(w, p, "rival_warlord_challenge", State.OPEN);
        // evolving, magicules, finds, kills, deaths
        is(w, p, "wanderer_without_a_price", State.LOCKED); p.deeds.put("evolved", 1); is(w, p, "wanderer_without_a_price", State.OPEN);
        is(w, p, "church_inquisition", State.LOCKED); p.deeds.put("evolved", 3); is(w, p, "church_inquisition", State.OPEN);
        yes(!w.wantsRelic("ancient_foundry_abyssal", p), "the compass turns up too early");
        p.magicules = 8000; yes(w.wantsRelic("ancient_foundry_abyssal", p), "the compass never turns up"); is(w, p, "ancient_foundry_abyssal", State.LOCKED);
        p.deeds.put("relic:ancient_foundry_abyssal", 1); is(w, p, "ancient_foundry_abyssal", State.OPEN); yes(!w.wantsRelic("ancient_foundry_abyssal", p), "a second compass");
        p.magicules = 14999; is(w, p, "daemon_gate_contract", State.LOCKED); p.magicules = 15000; is(w, p, "daemon_gate_contract", State.OPEN);
        is(w, p, "outer_boss_breach", State.LOCKED); p.deeds.put("killed:cataclysm:ignis", 1); is(w, p, "outer_boss_breach", State.OPEN);
        is(w, p, "returned_widow_legend", State.LOCKED); p.deeds.put("died", 3); is(w, p, "returned_widow_legend", State.OPEN);
        yes(w.watched("killed:").contains("minecraft:warden") && !w.watched("killed:").contains("minecraft:cow"), "watched kills");
        for (String bad : List.of("{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"side\",\"opens\":[{\"luck\":1}]}}}", "{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"mine\"}}}", "{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"side\",\"typo\":1}}}")) {
            boolean thrown = false;
            try { StoryWebRules.parse(JsonParser.parseString(bad)); } catch (IllegalArgumentException e) { thrown = true; }
            yes(thrown, "accepted: " + bad);
        }
        is(StoryWebRules.empty(), new Player(), "anything", State.OPEN);
        System.out.println("Story web checks passed: " + checks);
    }
}
