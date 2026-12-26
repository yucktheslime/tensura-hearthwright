import com.google.gson.JsonParser;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules.State;
import java.nio.file.*;
import java.util.*;

/** The web as Esau asked for it: do this and a quest opens, don't and it stays shut, fail it and it never comes back. */
public final class StoryWebRulesTest {
    static final class Player implements StoryWebRules.Facts {
        final Map<String, String> ended = new HashMap<>(); final Map<String, Integer> deeds = new HashMap<>(); double magicules = 500; String race = "tensura:human"; final Set<String> mods = new HashSet<>();
        final Set<String> world = new HashSet<>();
        public boolean world(String what) { return world.contains(what); }
        public boolean loaded(String m) { return mods.contains(m); }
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
        is(w, p, "goblin_names", State.FAILED); is(w, p, "ironclad_toll_bridge", State.CLOSED); is(w, p, "rival_warlord_challenge", State.LOCKED);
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
        // Failed prerequisites close the exact sequels, but not independent fallback stories.
        for (String[] pair : new String[][] {
            {"goblin_names","ironclad_toll_bridge"}, {"ironclad_toll_bridge","charter_of_the_road"},
            {"border_ransom","captains_return"}, {"miner_beneath_the_ridge","deep_forge_patent"},
            {"apprentice_forbidden_grimoire","forbidden_press"}, {"forbidden_press","stars_on_stolen_paper"},
            {"church_inquisition","covenant_of_the_four_lamps"}
        }) {
            Player lost = new Player(), independent = new Player();
            lost.ended.put(pair[0], StoryWebRules.FAILED);
            is(w, lost, pair[1], State.CLOSED);
            is(w, independent, pair[1], State.LOCKED);
        }
        for (String[] pair : new String[][] {
            {"cataclysm:the_leviathan","megalodon_charybdis"}, {"mowziesmobs:umvuthi","sun_cult_frost_giant"},
            {"mowziesmobs:frostmaw","sun_cult_frost_giant"}
        }) {
            Player boss = new Player();
            boss.deeds.put("killed:" + pair[0], 1);
            is(w, boss, pair[1], State.OPEN);
            is(w, boss, "outer_boss_breach", State.LOCKED);
            yes(w.watched("killed:").contains(pair[0]), "unwatched boss: " + pair[0]);
        }
        for (String id : List.of("orc_lord","orc_disaster")) {
            Player killer = new Player();
            killer.deeds.put("killed:tensura:" + id, 1);
            is(w, killer, "orc_lord_famine_march", State.OPEN);
        }
        Player migrant = new Player();
        migrant.magicules = 25000;
        is(w, migrant, "orc_lord_famine_march", State.LOCKED);
        migrant.ended.put("marshland_migration", StoryWebRules.FAILED);
        is(w, migrant, "orc_lord_famine_march", State.LOCKED);
        migrant.ended.put("marshland_migration", "fed");
        migrant.magicules = 24999;
        is(w, migrant, "orc_lord_famine_march", State.LOCKED);
        migrant.magicules = 25000;
        is(w, migrant, "orc_lord_famine_march", State.OPEN);
        Player council = new Player();
        council.ended.put("captains_return", StoryWebRules.FAILED);
        council.ended.put("church_inquisition", "bribe_taken");
        council.magicules = 25000;
        is(w, council, "conclave_broken_seal", State.LOCKED);
        council.ended.put("orc_lord_famine_march", "force");
        is(w, council, "conclave_broken_seal", State.LOCKED);
        council.ended.put("orc_lord_famine_march", "agreed");
        council.magicules = 19999;
        is(w, council, "conclave_broken_seal", State.LOCKED);
        council.magicules = 20000;
        is(w, council, "conclave_broken_seal", State.OPEN);
        yes(w.links().size() == 37 && w.links().values().stream().filter(l -> l.scope() == StoryWebRules.Scope.WORLD).count() == 8, "story classification changed");
        for (String bad : List.of("{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"side\",\"opens\":[{\"luck\":1}]}}}", "{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"mine\"}}}", "{\"schema\":1,\"stories\":{\"x\":{\"scope\":\"side\",\"typo\":1}}}")) {
            boolean thrown = false;
            try { StoryWebRules.parse(JsonParser.parseString(bad)); } catch (IllegalArgumentException e) { thrown = true; }
            yes(thrown, "accepted: " + bad);
        }
        Player star = new Player();
        for (String kind : w.watched("dragon:")) star.world.add("dragon:" + kind);
        yes(star.world.size() == 8, "kinds of True Dragons: " + star.world);
        star.deeds.put("demon_lord", 1);
        is(w, star, "star_king_returns", State.LOCKED); // without his mod it never opens
        star.mods.add("tensura_veldanava");
        is(w, star, "star_king_returns", State.OPEN);
        star.deeds.clear(); is(w, star, "star_king_returns", State.LOCKED);
        star.deeds.put("hero", 1); is(w, star, "star_king_returns", State.OPEN);
        star.deeds.clear(); star.world.add("hero"); is(w, star, "star_king_returns", State.LOCKED); // one of the two is not enough for somebody who is neither
        star.world.add("demon_lord"); is(w, star, "star_king_returns", State.OPEN);
        star.world.remove("dragon:chaos"); is(w, star, "star_king_returns", State.LOCKED);
        is(StoryWebRules.empty(), new Player(), "anything", State.OPEN);
        System.out.println("Story web checks passed: " + checks);
    }
}
