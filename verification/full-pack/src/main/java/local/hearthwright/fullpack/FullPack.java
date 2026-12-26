package local.hearthwright.fullpack;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs scenes in the whole pack and says how long a step takes in each, which creatures cost the most, and whose code was running. */
@Mod("hearthwright_full_pack")
@GameTestHolder("hearthwright_full_pack")
@PrefixGameTestTemplate(false)
public final class FullPack {
    private static final StringBuilder REPORT = new StringBuilder();
    private static final Map<EntityType<?>, long[]> COST = new HashMap<>();
    private static final ArrayDeque<Long> STARTS = new ArrayDeque<>();
    private static ServerLevel level;
    private static BlockPos base;
    private static ServerPlayer hero;
    private static Iterator<Scene> scenes;
    private static Scene scene;
    private static int age;
    private static long tickStart;
    private static final List<Long> TICKS = new ArrayList<>();
    private static volatile boolean done;
    private static Watch watch;

    private record Scene(String name, int settle, int measure, Runnable start, boolean samples) {}

    /** A test server has no list of known players; a real one always does, and Open Parties and Claims reads it at the start. */
    private static void knownPlayers(net.minecraft.server.MinecraftServer server) {
        if (server.getProfileCache() != null) return;
        try {
            for (var f : net.minecraft.server.MinecraftServer.class.getDeclaredFields()) if (f.getType() == net.minecraft.server.Services.class) {
                f.setAccessible(true);
                var old = (net.minecraft.server.Services) f.get(server);
                f.set(server, new net.minecraft.server.Services(old.sessionService(), old.servicesKeySet(), old.profileRepository(),
                        new net.minecraft.server.players.GameProfileCache(old.profileRepository(), new java.io.File("known_players.json")) {
                            @Override public Optional<GameProfile> get(String name) { return Optional.of(new GameProfile(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(name), name)); }
                        }));
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    public FullPack() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, (net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) -> knownPlayers(e.getServer()));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, (ServerTickEvent.Pre e) -> tickStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, (ServerTickEvent.Post e) -> step());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, (EntityTickEvent.Pre e) -> STARTS.push(System.nanoTime()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, (EntityTickEvent.Post e) -> {
            if (STARTS.isEmpty()) return;
            long[] c = COST.computeIfAbsent(e.getEntity().getType(), t -> new long[2]);
            c[0] += System.nanoTime() - STARTS.pop();
            c[1]++;
        });
    }

    private static void say(String line) {
        REPORT.append(line).append('\n');
        System.out.println("[FullPack] " + line);
        try { Files.writeString(Path.of("fullpack.txt"), REPORT.toString()); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    @GameTest(template = "floor", timeoutTicks = 2_000_000)
    public static void stopwatch(GameTestHelper h) {
        level = h.getLevel();
        base = h.absolutePos(new BlockPos(0, 2, 0));
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        say(ModList.get().size() + " mods running; ours: " + ModList.get().isLoaded("tensura_hearthwright"));
        List<Scene> all = new ArrayList<>();
        all.add(new Scene("warm up", 600, 1, () -> {}, false));
        all.add(new Scene("empty land, nobody there", 100, 600, () -> {}, true));
        all.add(new Scene("one player standing there", 100, 600, () -> player(h), true));
        all.add(new Scene("40 MCA villagers", 200, 600, () -> { many("mca:male_villager", 20); many("mca:female_villager", 20); }, true));
        all.add(new Scene("60 zombies", 200, 600, () -> many("minecraft:zombie", 60), true));
        all.add(new Scene("one of each of our own creatures", 200, 600, () -> kinds(t -> id(t).getNamespace().equals("tensura_hearthwright"), 200), true));
        all.add(new Scene("the real one-per-world bosses", 40, 1, FullPack::bosses, false));
        all.add(new Scene("the way to the real Star-King", 20, 1, FullPack::starKing, false));
        all.add(new Scene("standing before the real Star-King", 300, 200, () -> {}, true));
        all.add(new Scene("the real Star-King falls", 20, 1, FullPack::starKingFalls, false));
        all.add(new Scene("400 sword hits", 20, 1, FullPack::hits, false));
        if (System.getenv("PACK_SHORT") == null) for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) if (t.getCategory() != MobCategory.MISC || id(t).getNamespace().equals("mca")) all.add(new Scene("type " + id(t), 30, 60, () -> many(id(t).toString(), 3), false));
        all.add(new Scene("80 different monsters of the pack", 200, 600, () -> kinds(t -> t.getCategory() == MobCategory.MONSTER && !id(t).getNamespace().equals("minecraft"), 80), true));
        scenes = all.iterator();
        h.succeedWhen(() -> h.assertTrue(done, "still measuring"));
    }

    private static ResourceLocation id(EntityType<?> t) { return BuiltInRegistries.ENTITY_TYPE.getKey(t); }

    private static void player(GameTestHelper h) {
        try {
            hero = h.makeMockServerPlayerInLevel();
            hero.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        } catch (Throwable e) { say("   no player could join the test: " + e); }
    }

    private static void many(String type, int count) {
        ResourceLocation key = ResourceLocation.parse(type);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(key)) { say("   not in this pack: " + type); return; }
        for (int i = 0; i < count; i++) spawn(BuiltInRegistries.ENTITY_TYPE.get(key), i);
    }

    private static void kinds(java.util.function.Predicate<EntityType<?>> which, int limit) {
        int n = 0;
        for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) if (n < limit && which.test(t) && spawn(t, n) instanceof LivingEntity) n++;
        say("   " + n + " kinds");
    }

    private static Entity spawn(EntityType<?> t, int i) {
        try {
            Entity e = t.create(level);
            if (!(e instanceof LivingEntity)) return null;
            BlockPos at = base.offset(3 + (i % 9) * 4, 0, -16 + (i / 9) * 4);
            e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            if (e instanceof Mob m) { m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.COMMAND, null); m.setPersistenceRequired(); }
            return level.addFreshEntity(e) ? e : null;
        } catch (Throwable x) { say("   could not place " + id(t) + ": " + x); return null; }
    }

    /** One of these comes into the world this way. Null = it was not let in. */
    private static Entity arrives(String type, MobSpawnType how, int i) {
        ResourceLocation key = ResourceLocation.parse(type);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(key)) { say("   not in this pack: " + type); return null; }
        try {
            BlockPos at = base.offset(6 * i, 0, 6);
            Mob m = (Mob) BuiltInRegistries.ENTITY_TYPE.get(key).create(level);
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            m.setNoAi(true);
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), how, null);
            return level.addFreshEntity(m) ? m : null;
        } catch (Throwable x) { say("   could not place " + type + ": " + x); return null; }
    }

    private static void bosses() {
        String leon = "foxboss_leon_cromwell:leon_cromwell", milim = "foxboss:milim";
        check("Leon does not come in the wild", arrives(leon, MobSpawnType.NATURAL, 0) == null);
        Entity one = arrives(leon, MobSpawnType.SPAWNER, 1);
        check("Leon comes from his spawner", one != null);
        check("no second Leon from a spawner", arrives(leon, MobSpawnType.SPAWNER, 2) == null);
        if (one != null) one.discard();
        check("no new Leon after he is gone", arrives(leon, MobSpawnType.SPAWNER, 0) == null);
        Entity two = arrives(milim, MobSpawnType.NATURAL, 1);
        check("Milim comes once in the wild", two != null);
        check("no second Milim", arrives(milim, MobSpawnType.NATURAL, 2) == null);
        if (two != null) two.discard();
        check("no new Milim after she is gone", arrives(milim, MobSpawnType.NATURAL, 0) == null);
        check("an egg still brings Leon", arrives(leon, MobSpawnType.SPAWN_EGG, 1) != null);
    }

    private static void check(String what, boolean ok) { say("BOSS " + (ok ? "ok: " : "WRONG: ") + what); }

    private static Object star(String method, Class<?> type, Object with) throws ReflectiveOperationException {
        var m = Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StarKing").getDeclaredMethod(method, type);
        m.setAccessible(true);
        return m.invoke(null, with);
    }

    private static Object fightData() throws ReflectiveOperationException {
        return Class.forName("com.github.wal_bos.veldanava.boss.FightData").getMethod("get", net.minecraft.server.MinecraftServer.class).invoke(null, level.getServer());
    }

    private static void slay() throws ReflectiveOperationException {
        Object data = fightData();
        var m = data.getClass().getDeclaredMethod("markSlain");
        m.setAccessible(true);
        m.invoke(data);
    }

    /** What the herald does, with the real add-on. He was beaten once before, as in Esau's world. */
    private static void starKing() {
        try {
            check("the story sees his mod", Boolean.TRUE.equals(star("loaded", String.class, "tensura_veldanava")));
            check("he is not fallen in a new world", Boolean.FALSE.equals(star("fallen", net.minecraft.server.MinecraftServer.class, level.getServer())));
            slay();
            check("the story sees that he has fallen", Boolean.TRUE.equals(star("fallen", net.minecraft.server.MinecraftServer.class, level.getServer())));
            check("the way opens", Boolean.TRUE.equals(star("go", ServerPlayer.class, hero)));
            check("he is awake again", Boolean.FALSE.equals(star("fallen", net.minecraft.server.MinecraftServer.class, level.getServer())));
            say("   the player is in " + hero.level().dimension().location() + " at " + hero.blockPosition());
            check("the player has left the ordinary world", hero.level() != level);
        } catch (Throwable x) { check("the way to him: " + (x.getCause() == null ? x : x.getCause()), false); }
    }

    private static void starKingFalls() {
        try {
            Object fight = fightData().getClass().getMethod("active").invoke(fightData());
            check("a real fight was going on", fight != null);
            int there = 0;
            for (Entity e : hero.serverLevel().getAllEntities()) if (id(e.getType()).getNamespace().equals("tensura_veldanava")) { there++; say("   there: " + id(e.getType())); }
            check("he is really there", there > 0);
            slay();
            check("the story notices his fall", Boolean.TRUE.equals(star("fallen", net.minecraft.server.MinecraftServer.class, level.getServer())));
        } catch (Throwable x) { check("his fall: " + (x.getCause() == null ? x : x.getCause()), false); }
        hero.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, Set.of(), 0, 0);
    }

    private static void hits() {
        ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Fighter"));
        p.moveTo(base.getX(), base.getY(), base.getZ());
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        Watch w = new Watch(Thread.currentThread()); w.start();
        List<Long> times = new ArrayList<>();
        try {
            for (int i = 0; i < 400; i++) {
                Entity e = spawn(EntityType.ZOMBIE, i % 81);
                if (e == null) continue;
                long t = System.nanoTime();
                p.attack(e);
                times.add(System.nanoTime() - t);
                e.discard();
            }
        } catch (Throwable x) { say("   hits stopped: " + x); }
        w.stop = true;
        Collections.sort(times);
        if (!times.isEmpty()) say(String.format("one sword hit: middle %.3f ms, slowest one in twenty %.3f ms, worst %.1f ms", times.get(times.size() / 2) / 1e6, times.get(times.size() * 19 / 20) / 1e6, times.getLast() / 1e6));
        w.report();
    }

    private static void step() {
        if (scenes == null || done) return;
        STARTS.clear();
        if (scene != null) {
            age++;
            if (age == scene.settle) {
                COST.clear(); TICKS.clear();
                if (scene.samples) { watch = new Watch(Thread.currentThread()); watch.start(); }
            } else if (age > scene.settle) TICKS.add(System.nanoTime() - tickStart);
            strays();
            boolean late = System.nanoTime() - sceneStart > 100_000_000_000L;
            if (late) say("   cut short after 100 seconds, " + age + " steps: " + scene.name);
            if (age < scene.settle + scene.measure && !(late && TICKS.size() > 1) && !(late && age > 2 && TICKS.isEmpty() && (TICKS.add(System.nanoTime() - tickStart)))) return;
            finish();
            int chunks = level.getChunkSource().getLoadedChunksCount();
            if (chunks > chunksBefore + 400) say("   LAND LOADED: " + chunksBefore + " to " + chunks + " chunks during " + scene.name);
        }
        if (!scenes.hasNext()) { closing(); done = true; return; }
        List<Entity> old = new ArrayList<>();
        level.getAllEntities().forEach(e -> { if (!(e instanceof Player)) old.add(e); });
        old.forEach(Entity::discard);
        scene = scenes.next(); age = 0; sceneStart = System.nanoTime(); chunksBefore = level.getChunkSource().getLoadedChunksCount();
        scene.start.run();
    }

    private static long sceneStart;
    private static int chunksBefore;
    private static final Map<String, Integer> STRAYS = new TreeMap<>();

    /** Whatever ends up far from the test makes the server load land nobody looks at. It is named and taken away. */
    private static void strays() {
        List<Entity> far = new ArrayList<>();
        level.getAllEntities().forEach(e -> { if (!(e instanceof Player) && e.position().distanceToSqr(base.getCenter()) > 250 * 250) far.add(e); });
        for (Entity e : far) {
            String who = id(e.getType()) + (e instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() != null ? " shot by " + id(p.getOwner().getType()) : "");
            if (STRAYS.merge(who, 1, Integer::sum) == 1) say(String.format("   FAR AWAY: %s at %.0f %.0f %.0f, speed %.1f, step %d of %s", who, e.getX() - base.getX(), e.getY() - base.getY(), e.getZ() - base.getZ(), e.getDeltaMovement().length(), age, scene.name));
            e.discard();
        }
    }

    private static final TreeMap<Double, String> TYPES = new TreeMap<>(Comparator.reverseOrder());

    private static void finish() {
        if (scene.name.startsWith("type ")) {
            for (var e : COST.entrySet()) if (id(e.getKey()).toString().equals(scene.name.substring(5)) && e.getValue()[1] > 0) TYPES.put(e.getValue()[0] / 1e6 / e.getValue()[1], id(e.getKey()).toString());
            return;
        }
        if (scene.measure < 2) return;
        Collections.sort(TICKS);
        say(String.format("SCENE %s: a step takes %.2f ms on average, middle %.2f, slow one in twenty %.2f, worst %.0f (50 is the limit)", scene.name,
                TICKS.stream().mapToLong(x -> x).average().orElse(0) / 1e6, TICKS.get(TICKS.size() / 2) / 1e6, TICKS.get(TICKS.size() * 19 / 20) / 1e6, TICKS.getLast() / 1e6));
        StringBuilder b = new StringBuilder("   creatures: ");
        COST.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue()[0], x.getValue()[0])).limit(8).forEach(e -> b.append(String.format("%s %.2f ms/step; ", id(e.getKey()), e.getValue()[0] / 1e6 / Math.max(1, TICKS.size()))));
        say(b.toString());
        if (watch != null) { watch.stop = true; watch.report(); watch = null; }
    }

    private static void closing() {
        StringBuilder b = new StringBuilder("SLOWEST CREATURES, ms for one creature in one step (" + TYPES.size() + " kinds measured):\n");
        TYPES.entrySet().stream().limit(45).forEach(e -> b.append(String.format("   %.3f %s%n", e.getKey(), e.getValue())));
        say(b.toString());
        say("FAR AWAY in all: " + STRAYS);
        say("FINISHED");
    }

    /** Looks at what the server is doing a few hundred times a second and notes whose code it is. */
    private static final class Watch extends Thread {
        private static final Pattern MIXIN = Pattern.compile("^[a-zA-Z]+\\$[a-z0-9]{6}\\$([a-z0-9_]+)\\$");
        private static final Set<String> BASE = Set.of("minecraft", "neoforge", "hearthwright_full_pack");
        private final Thread server;
        private final Map<String, Integer> near = new HashMap<>(), any = new HashMap<>(), spots = new HashMap<>();
        private int total;
        private volatile boolean stop;

        Watch(Thread server) { this.server = server; setDaemon(true); }

        private static String owner(StackTraceElement f) {
            Matcher m = MIXIN.matcher(f.getMethodName());
            if (m.find()) return m.group(1);
            String mod = f.getModuleName();
            return mod != null && !BASE.contains(mod) && ModList.get().isLoaded(mod) ? mod : null;
        }

        @Override public void run() {
            while (!stop) {
                StackTraceElement[] s = server.getStackTrace();
                total++;
                Set<String> seen = new HashSet<>();
                String first = null;
                for (StackTraceElement f : s) {
                    String o = owner(f);
                    if (o == null) continue;
                    if (first == null) { first = o; spots.merge(o + " " + f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName() + ":" + f.getLineNumber(), 1, Integer::sum); }
                    seen.add(o);
                }
                near.merge(first == null ? "(the game itself)" : first, 1, Integer::sum);
                seen.forEach(o -> any.merge(o, 1, Integer::sum));
                try { Thread.sleep(2); } catch (InterruptedException e) { return; }
            }
        }

        private String top(Map<String, Integer> m, int n) {
            StringBuilder b = new StringBuilder();
            new HashMap<>(m).entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(n).forEach(e -> b.append(String.format("%s %.1f%%; ", e.getKey(), 100.0 * e.getValue() / Math.max(1, total))));
            return b.toString();
        }

        void report() {
            try { join(1000); } catch (InterruptedException ignored) { }
            say("   whose code was running (" + total + " looks): " + top(near, 12));
            say("   anywhere below it: " + top(any, 12));
            say("   exact places: " + top(spots, 8));
        }
    }
}
