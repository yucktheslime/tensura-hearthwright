package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules.Link;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules.Scope;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules.State;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What every player and the whole world has done so far, and which stories that opens or closes. The rules are in StoryWebRules, the web itself in tools/stories/web.json. */
public final class StoryWeb {
    /** Who may take a story that is being offered. TEST: anybody, an operator began it. HISTORY: whoever has not played it, a real event began it. */
    enum Gate { TEST, HISTORY, WEB }
    /** So long the whole world pays for a world story that ended badly. */
    private static final long TROUBLE = 3L * StoryRules.DAY;
    private static volatile StoryWebRules rules = StoryWebRules.empty();

    private StoryWeb() {}

    public static StoryWebRules rules() { return rules; }

    /** Reads the web with every datapack reload. */
    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() { super(new Gson(), "hearthwright_web"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            JsonElement web = files.get(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "web"));
            if (web == null) return;
            try {
                rules = StoryWebRules.parse(web);
                TensuraHearthwrightMod.LOGGER.info("[Stories] the web links {} stories", rules.links().size());
            } catch (RuntimeException ex) {
                TensuraHearthwrightMod.LOGGER.warn("[Stories] the web could not be read, the old one stays: {}", ex.toString());
            }
        }
    }

    // ---- what has happened ----

    private static final class History {
        final Map<String, String> ended = new HashMap<>();
        final Map<String, Integer> deeds = new HashMap<>();
        final Set<String> told = new java.util.HashSet<>();
        String race = "";

        CompoundTag save() {
            CompoundTag t = new CompoundTag(), e = new CompoundTag(), d = new CompoundTag(), o = new CompoundTag();
            ended.forEach(e::putString);
            deeds.forEach(d::putInt);
            told.forEach(k -> o.putBoolean(k, true));
            t.put("ended", e);
            t.put("deeds", d);
            t.put("told", o);
            t.putString("race", race);
            return t;
        }

        static History load(CompoundTag t) {
            History h = new History();
            CompoundTag e = t.getCompound("ended"), d = t.getCompound("deeds");
            for (String k : e.getAllKeys()) h.ended.put(k, e.getString(k));
            for (String k : d.getAllKeys()) h.deeds.put(k, d.getInt(k));
            h.told.addAll(t.getCompound("told").getAllKeys());
            h.race = t.getString("race");
            return h;
        }
    }

    static final class Book extends SavedData {
        private final Map<String, History> players = new HashMap<>();
        private History world = new History();
        private long trouble;

        static Book get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Book::new, Book::load, null), "tensura_hearthwright_story_web");
        }

        private History of(UUID player) { return players.computeIfAbsent(player.toString(), k -> new History()); }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            players.forEach((k, h) -> all.put(k, h.save()));
            tag.putInt("schema", 1);
            tag.put("players", all);
            tag.put("world", world.save());
            tag.putLong("trouble", trouble);
            return tag;
        }

        static Book load(CompoundTag tag, HolderLookup.Provider registries) {
            Book b = new Book();
            CompoundTag all = tag.getCompound("players");
            for (String k : all.getAllKeys()) b.players.put(k, History.load(all.getCompound(k)));
            b.world = History.load(tag.getCompound("world"));
            b.trouble = tag.getLong("trouble");
            return b;
        }
    }

    private static Book book(ServerPlayer p) { return Book.get(p.serverLevel().getServer()); }

    static StoryWebRules.Facts facts(ServerPlayer p) {
        Book book = book(p);
        History mine = book.of(p.getUUID());
        return new StoryWebRules.Facts() {
            @Override public String ended(String story) {
                String how = rules.of(story).scope() == Scope.WORLD ? null : mine.ended.get(story);
                return how != null ? how : book.world.ended.get(story);
            }
            @Override public double magicules() { return TensuraBridge.getMaxMagicules(p).orElse(0); }
            @Override public String race() { return TensuraBridge.getRaceId(p).map(ResourceLocation::toString).orElse(null); }
            @Override public int deeds(String what) { return mine.deeds.getOrDefault(what, 0); }
            @Override public boolean loaded(String mod) { return StarKing.loaded(mod); }
            @Override public boolean world(String what) { return book.world.deeds.containsKey(what); }
        };
    }

    // ---- for the rest of the mod ----

    /** Something this player has done. Everything the web can ask about is in tools/stories/WEB.md. */
    public static void deed(ServerPlayer p, String what) {
        Book book = book(p);
        book.of(p.getUUID()).deeds.merge(what, 1, Integer::sum);
        book.setDirty();
    }

    /** Something the whole world shares from now on. True when it is new. */
    public static boolean worldDeed(MinecraftServer server, String what) {
        Book book = Book.get(server);
        if (book.world.deeds.putIfAbsent(what, 1) != null) return false;
        book.setDirty();
        return true;
    }

    public static boolean worldDid(MinecraftServer server, String what) { return Book.get(server).world.deeds.containsKey(what); }

    /** The stories this player, or the world, has brought to an end and not lost. */
    public static java.util.List<String> over(ServerPlayer p) {
        StoryWebRules.Facts facts = facts(p);
        return rules.links().keySet().stream().filter(s -> facts.ended(s) != null && !facts.ended(s).equals(StoryWebRules.FAILED)).toList();
    }

    public static boolean did(ServerPlayer p, String what) { return book(p).of(p.getUUID()).deeds.getOrDefault(what, 0) > 0; }

    /** The story whose relic this player could find in the next chest, or null. */
    public static String relicFor(ServerPlayer p) {
        StoryWebRules.Facts facts = facts(p);
        for (String story : rules.links().keySet()) if (StoryCatalog.get(story) != null && rules.wantsRelic(story, facts)) return story;
        return null;
    }

    /** A world story ended badly not long ago: goblins raid twice as often. */
    public static double raids(ServerLevel level) { return Book.get(level.getServer()).trouble > level.getServer().overworld().getGameTime() ? 2 : 1; }

    /** One hint per Minecraft day, so chat stays quiet. */
    private static final long OMEN_REST = 24000;
    private static final Map<UUID, Long> LAST_OMEN = new java.util.concurrent.ConcurrentHashMap<>();

    /** Every few seconds: has this player become something else, and has that or anything else opened a story? One word at a time. */
    public static void watch(ServerPlayer p) {
        Book book = book(p);
        History mine = book.of(p.getUUID());
        StoryWebRules.Facts facts = facts(p);
        String race = facts.race();
        if (race != null && !race.equals(mine.race)) {
            if (!mine.race.isEmpty()) deed(p, "evolved");
            mine.race = race;
            book.setDirty();
        }
        long now = p.serverLevel().getServer().overworld().getGameTime();
        Long before = LAST_OMEN.get(p.getUUID());
        if (before != null && now >= before && now - before < OMEN_REST) return; // several can open at once; they are told one by one
        for (var e : rules.links().entrySet()) {
            if (e.getValue().omen() == null || mine.told.contains(e.getKey()) || StoryCatalog.get(e.getKey()) == null || rules.state(e.getKey(), facts) != State.OPEN) continue;
            mine.told.add(e.getKey());
            book.setDirty();
            LAST_OMEN.put(p.getUUID(), now);
            p.sendSystemMessage(Component.translatable(e.getValue().omen()).withStyle(ChatFormatting.DARK_AQUA).append(" ").append(StoryText.ours("omen.how").withStyle(ChatFormatting.GRAY)));
            return;
        }
    }

    // ---- for the stories ----

    static State state(ServerPlayer p, String story) { return rules.state(story, facts(p)); }

    /** Something this player did has opened it, and it is still waiting. Those come soon. */
    static boolean ripe(ServerPlayer p, String story) { return !rules.of(story).everyday() && state(p, story) == State.OPEN; }

    /** It came because of what somebody did. The quiet days after everyday stories don't start again then, or those would never get a turn. */
    static boolean calledUp(StoryRecord r) { return r.gate != Gate.TEST && !rules.of(r.story).everyday(); }

    static boolean mayTake(ServerPlayer p, Gate gate, String story) {
        State now = state(p, story);
        return switch (gate) {
            case TEST -> true;
            case HISTORY -> now == State.OPEN || now == State.LOCKED;
            case WEB -> now == State.OPEN;
        };
    }

    /** What the quest file asks before it is offered to somebody. */
    static boolean offers(ServerPlayer p, Entity villager, String story) {
        StoryRecord r = p == null || villager == null ? null : StorySavedData.get(p.serverLevel()).offeredBy(villager);
        return p != null && mayTake(p, r == null || !r.story.equals(story) ? Gate.WEB : r.gate, story);
    }

    /** In front of the villager's call, so everybody knows which kind it is. */
    static MutableComponent label(String story) {
        boolean world = rules.of(story).scope() == Scope.WORLD;
        return StoryText.ours(world ? "world" : "side").withStyle(world ? ChatFormatting.RED : ChatFormatting.AQUA);
    }

    static void began(ServerLevel level, StoryRecord r, StoryScript s) {
        Link link = rules.of(s.id());
        if (r.gate != Gate.TEST && link.scope() == Scope.WORLD && link.news() != null) tellAll(level.getServer(), label(s.id()).append(" ").append(Component.translatable(link.news())));
    }

    static void taken(ServerLevel level, StoryRecord r, StoryScript s) {
        if (r.gate != Gate.TEST && rules.of(s.id()).scope() == Scope.WORLD) tellAll(level.getServer(), label(s.id()).append(" ").append(StoryText.ours("world.taken", r.playerName, Component.translatable(s.title()))));
    }

    /** The end of a story somebody had taken. how: the ending, or what else became of it. */
    static void ended(ServerLevel level, StoryRecord r, StoryScript s, String how) {
        if (s == null || r.player == null || r.gate == Gate.TEST) return;
        StoryScript.Step last = s.steps().get(how);
        boolean lost = how.equals("broken_off") || last != null && last.ending() && last.close() == null;
        if (!lost && last == null) return; // stopped by an operator, or the add-on is gone: nobody's fault
        Book book = Book.get(level.getServer());
        Link link = rules.of(s.id());
        boolean world = link.scope() == Scope.WORLD;
        (world ? book.world : book.of(r.player)).ended.put(s.id(), lost ? StoryWebRules.FAILED : how);
        book.setDirty();
        Component title = Component.translatable(s.title());
        if (world) {
            boolean dark = lost || link.dark().contains(how);
            if (dark) book.trouble = level.getGameTime() + TROUBLE;
            tellAll(level.getServer(), label(s.id()).append(" ").append(StoryText.ours(lost ? "world.lost" : dark ? "world.dark" : "world.won", r.playerName, title)));
        } else if (lost) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(r.player);
            if (p != null) p.sendSystemMessage(StoryText.ours("lost_for_good", title).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void tellAll(MinecraftServer server, Component line) { for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(line); }

    static void forget(ServerPlayer p) {
        Book book = book(p);
        book.players.remove(p.getUUID().toString());
        book.world = new History();
        book.trouble = 0;
        book.setDirty();
    }
}
