package dev.sim;

import com.google.gson.*;
import dev.otectus.mcaquests.state.*;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.*;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;

/**
 * Plays every way through every story: the real story code and the real quest files, in the pretend world of world.txt. The hero walks, shoots,
 * talks, bluffs, has no money, dies and comes back, lets a friend meddle or forgets about it; in every second round the server restarts at random.
 * Arguments: resources folder, rounds, and a file for the shortest play-through of every ending, to read like a player would see it.
 */
public final class Sim {
    static Random dice = new Random(1);
    public static final RandomSource DICE = new RandomSource() { public int nextInt(int n) { return dice.nextInt(n); } public double nextDouble() { return dice.nextDouble(); } public float nextFloat() { return dice.nextFloat(); } };
    public static double power;
    public static int warnings;
    static MinecraftServer server; static ServerLevel level; static ServerPlayer hero, buddy; static Villager giver;
    static StoryTalkPayload win; static int menus;
    static List<String> log = new ArrayList<>(); static List<String> hooks = new ArrayList<>();
    static List<String> plan; static int at; static boolean restarts; static int restarted;

    static final class Need extends RuntimeException { final List<String> options; Need(List<String> o) { super(null, null, false, false); options = o; } }
    static String decide(List<String> options) {
        if (plan == null) { String any = options.get(dice.nextInt(options.size())); log("=> " + any); return any; }
        if (at == plan.size()) throw new Need(options);
        String s = plan.get(at++);
        check(options.contains(s), "the plan wants " + s + ", possible is " + options);
        log("=> " + s);
        return s;
    }
    static void check(boolean ok, String what) { if (!ok) throw new IllegalStateException(what); }
    public static void log(String s) {
        if (s.contains("%") || s.contains("{") || s.contains("tensura_hearthwright.") || s.contains("STOCK PHRASE")) throw new IllegalStateException("raw text: " + s);
        log.add(s);
    }
    public static void heard(ServerPlayer p, Component c) { for (Component part : c.getSiblings()) { if (part instanceof MutableComponent m && m.click != null) hooks.add(p.nick + " " + m.click.value); heard(p, part); } }
    public static void window(ServerPlayer p, StoryTalkPayload t) {
        check(p == hero, "a window for somebody else");
        if (t.story().isEmpty()) { win = null; log("   (window closed)"); return; }
        win = t;
        log("   [" + t.name().getString() + "] " + t.line().getString());
        for (var a : t.answers()) log("       - " + a.label().getString() + "   (" + a.hint().getString() + ")");
        if (t.answers().isEmpty()) log("       - Leave");
    }

    static void world(boolean night, long seed) {
        dice = new Random(seed);
        server = new MinecraftServer(); level = server.world;
        level.day = night ? 14000 : 1000;
        giver = person("Elena", 2, 3); person("Marta", -9, 4); person("Joss", 6, -12);
        hero = new ServerPlayer(); hero.moveTo(12, 64, 10, 0, 0); hero.health = 1e9f; hero.level = level;
        buddy = new ServerPlayer(); buddy.nick = "Buddy"; buddy.moveTo(-25, 64, -25, 0, 0); buddy.health = 1e9f; buddy.level = level;
        server.list.all.add(hero); server.list.all.add(buddy);
        if (night) giver.sleeping = true;
        win = null; menus = 0; log.clear(); hooks.clear(); power = 5000; restarted = 0;
        McaBridge.hearts.clear(); McaBridge.village = 0; GoblinSocietySavedData.it = new GoblinSocietySavedData();
        Quests.reset();
    }
    static Villager person(String name, double x, double z) { Villager v = new Villager(name); v.home = new Village(); v.moveTo(x, 64, z, 0, 0); level.addFreshEntity(v); return v; }

    static void seconds(int n) {
        for (int i = 0; i < n * 20; i++) {
            level.time++; level.day++;
            StoryEvents.onTick(new ServerTickEvent.Post(server));
            if (level.time % 20 == 7) { Quests.second(hero); Quests.second(buddy); mobs(); }
            if (level.time % 200 == 0) Quests.direct();
            if (restarts && dice.nextInt(150) == 0) { level.getDataStorage().restart(); restarted++; win = null; for (Entity e : level.entities.values()) if (e instanceof Mob m && m.getTarget() != null) forget(m); }
        }
    }
    static void forget(Mob m) { try { var f = Mob.class.getDeclaredField("target"); f.setAccessible(true); f.set(m, null); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }

    /** What the game's own AI would do: walk, look for enemies, hit. */
    static void mobs() {
        for (Entity e : List.copyOf(level.entities.values())) {
            if (!(e instanceof Mob m) || !m.isAlive() || m.isNoAi()) continue;
            Object way = m.getBrain().m.get(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            if (m instanceof Villager v && way instanceof net.minecraft.world.entity.ai.memory.WalkTarget w && w.t instanceof net.minecraft.world.entity.ai.behavior.EntityTracker t && !v.sleeping) { go(m, t.e.getX(), t.e.getZ(), 3, 2); m.getBrain().m.remove(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET); }
            if (m instanceof net.minecraft.world.entity.monster.Enemy && m.getTarget() == null && hero.distanceToSqr(m) < 256) m.setTarget(hero);
            LivingEntity foe = m.getTarget();
            if (foe == null) continue;
            if (!foe.isAlive()) { m.setTarget(null); continue; }
            check(!SimAccess.tagged(m) || SimAccess.live(level) && Set.of("FIGHT", "DUEL").contains(SimAccess.party(level)), "somebody attacks although the camp is at " + (SimAccess.live(level) ? SimAccess.party(level) : "nothing"));
            go(m, foe.getX(), foe.getZ(), 5, 1);
            if (m.distanceToSqr(foe) < 6) foe.hurt(m, 5);
        }
    }
    static boolean go(Entity e, double x, double z, double by, double close) {
        double dx = x - e.getX(), dz = z - e.getZ(), far = Math.sqrt(dx * dx + dz * dz);
        if (far <= close) return true;
        double s = Math.min(by, far - close + 0.01);
        e.moveTo(e.getX() + dx / far * s, 64, e.getZ() + dz / far * s, 0, 0);
        return far - s <= close + 0.02;
    }
    static void walk(ServerPlayer p, double x, double z, double close) { for (int i = 0; i < 200; i++) { if (go(p, x, z, 7, close)) return; seconds(1); } throw new IllegalStateException("never arrived"); }
    static boolean click(ServerPlayer p, Entity e) {
        var one = new PlayerInteractEvent.EntityInteractSpecific(p, e); StoryEvents.onClickAt(one);
        if (e instanceof Villager && one.isCanceled()) return true;
        var two = new PlayerInteractEvent.EntityInteract(p, e); StoryEvents.onClick(two);
        return one.isCanceled() || two.isCanceled();
    }
    /** On the player's own side of the game: true when the right-click is only a word, false when it also uses what is in the hand. */
    static boolean handsFree(Entity e) { var one = new PlayerInteractEvent.EntityInteractSpecific(new Screenside(), e); StoryEvents.onClickAt(one); return one.isCanceled(); }

    /** The way Tensura does it: it asks everybody first, takes the magicules, writes the name down, and tells our bridge a tick later. */
    static void name(StoryScript s, Mob chief) {
        int before = log.size();
        check(StoryDirector.refusesName(chief, buddy), "a friend can take the chief for himself");
        for (Mob m : SimAccess.crew(level)) check(StoryDirector.refusesName(m, hero) && StoryDirector.refusesMaster(m), "one of the pack takes a name behind the chief's back");
        if (level.getEntity(SimAccess.captive(level)) instanceof Mob c) check(StoryDirector.refusesName(c, hero), "the prisoner can be named");
        while (log.size() > before) log.remove(before); // the refusals are not part of what a player would read here
        check(!StoryDirector.refusesName(chief, hero), "the chief won't take a name");
        chief.setHealth(chief.getMaxHealth());
        chief.setCustomName(Component.literal("Gobu"));
        StoryDirector.named(chief, hero, "Gobu");
        for (Mob m : SimAccess.crew(level)) check(m.isNoAi() && m.getTarget() == null, "somebody still fights");
        check(!chief.hurt(hero, 5), "he can be stabbed while he kneels");
    }

    static ActiveQuest quest() { var l = QuestCapabilities.get(hero).get().active(); return l.isEmpty() ? null : l.get(0); }

    /** One run. Returns where it ended. */
    static String play(String story, boolean missing, long seed) {
        StoryScript s = SimAccess.script(story);
        boolean night = s.when().time() == Time.NIGHT;
        world(night, seed);
        String lost = UUID.randomUUID().toString();
        if (missing) GoblinSocietySavedData.it.missing.put(lost, new MissingPersonData(lost, "Anneke"));
        String no = SimAccess.start(level, story, giver);
        check(no == null, "not started: " + no);
        BlockPos camp = SimAccess.camp(level);
        double out = Math.hypot(camp.getX(), camp.getZ());
        check(out >= s.site().near() - 1, "the camp is only " + out + " away");
        check(SimAccess.wind(level).equals(StoryRules.direction(camp.getX() - 2, camp.getZ() - 3)), "wrong direction");
        check(SimAccess.start(level, story, giver) != null, "started twice in one village");
        return tell(s, missing, lost, night, true);
    }

    /** From the moment a story has begun. fresh: the only one so far, so nothing may be left over from another. */
    static String tell(StoryScript s, boolean missing, String lost, boolean night, boolean fresh) {
        String story = s.id();
        BlockPos camp = SimAccess.camp(level);
        for (int i = 0; hooks.isEmpty(); i++) { check(i < 40, "nobody called"); seconds(1); }
        check(hooks.get(0).startsWith("Hero /hearthwright_story listen "), "called: " + hooks);
        check(giver.distanceToSqr(hero) <= 49, "called from " + Math.sqrt(giver.distanceToSqr(hero)) + " blocks");
        check(!giver.sleeping, "talks in her sleep");
        String first = decide(List.of("take", "ignore"));
        if (first.equals("ignore")) {
            seconds(night ? 520 : 1210);
            check(!SimAccess.live(level) && Quests.closed.equals(List.of("ignored")), "still going on: " + Quests.closed);
            check(SimAccess.rests(level, story), "no rest");
            return "ignored";
        }
        walk(hero, giver.getX(), giver.getZ(), 2);
        boolean told = click(hero, giver);
        for (int i = 0; restarts && !told && i < 3; i++) { seconds(1); told = click(hero, giver); }
        check(told && Quests.shown != null, "the first click shows no story");
        check(!click(hero, giver), "the villager can't be used for anything else any more");
        ActiveQuest a = Quests.take(hero, giver);
        seconds(2);
        check(SimAccess.live(level), "gone after taking it");

        boolean died = false, broke = false, far = false;
        int journeys = 0;
        com.github.wal_bos.veldanava.boss.FightData.down = true;
        String reach = null, fight = null;
        for (int round = 0; quest() != null; round++) {
            check(round < 400, "stuck at " + a.graph.node);
            Step step = s.steps().get(a.graph.node);
            if (step.ending()) break;
            Mob leader = SimAccess.leader(level);
            if (step.goal() == Fact.FOUND) {
                if (reach == null) {
                    List<String> ways = new ArrayList<>(List.of("walk", "shoot", "friend_shoots"));
                    if (night) ways.add("dawdle"); else ways.add("forget");
                    if (s.captive() != null) ways.add("cursed");
                    reach = decide(ways);
                }
                if (reach.equals("dawdle")) { level.day = level.day / 24000 * 24000 + 22990; seconds(20); check(quest() == null, "still running at sunrise"); break; }
                if (reach.equals("forget")) { seconds(s.daysToFinish() * 1200 + 5); check(quest() == null, "no time limit"); break; }
                if (leader == null) { go(hero, camp.getX(), camp.getZ(), 7, 12); seconds(1); continue; }
                check(level.entities.values().stream().filter(SimAccess::tagged).count() == 1 + s.others().stream().mapToInt(Group::count).sum() + (s.captive() == null ? 0 : 1), "people in the camp");
                check(!level.blocks.isEmpty(), "no fire");
                if (s.captive() != null) check(level.blocks.values().stream().filter(b -> b.is(net.minecraft.world.level.block.Blocks.IRON_BARS)).count() == 16, "the cage has " + level.blocks.size() + " blocks");
                if (reach.equals("cursed")) { // she dies from something that asks nobody
                    LivingEntity c = (LivingEntity) level.getEntity(SimAccess.captive(level));
                    var d = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(c, new net.minecraft.world.damagesource.DamageSource(null));
                    StoryEvents.onDeath(d); check(!d.isCanceled(), "she can't die"); c.discard(); seconds(3);
                    check(s.steps().get(a.graph.node).ending(), "nobody noticed her death: " + a.graph.node);
                    continue;
                }
                if (reach.equals("shoot")) { check(leader.hurt(hero, 3), "the first blow did nothing"); check(SimAccess.hostile(level) && SimAccess.party(level).equals("FIGHT"), "nobody minds"); seconds(3); continue; }
                if (reach.equals("friend_shoots")) { check(!leader.hurt(buddy, 3) && !SimAccess.hostile(level), "a friend can ruin the talk"); reach = "walk"; }
                go(hero, camp.getX(), camp.getZ(), 7, 9);
                seconds(1);
                continue;
            }
            check(leader != null || step.party() == Party.FIGHT || "gone".equals(fight), "the leader is gone at " + step.id());
            if (!step.choices().isEmpty() && SimAccess.party(level).equals("WAIT")) {
                walk(hero, leader.getX(), leader.getZ(), 3);
                if (!far) { // from too far away nothing counts
                    far = true;
                    double x = hero.getX(), z = hero.getZ();
                    hero.moveTo(x + 30, 64, z, 0, 0); StoryEvents.onAnswer(hero, story, step.id(), step.choices().get(0).id()); hero.moveTo(x, 64, z, 0, 0);
                    check(a.graph.node.equals(step.id()), "answered from 30 blocks away");
                    buddy.moveTo(x, 64, z, 0, 0); check(click(buddy, leader), "the leader opens his shop"); StoryEvents.onAnswer(buddy, story, step.id(), step.choices().get(0).id()); buddy.moveTo(-25, 64, -25, 0, 0);
                    check(a.graph.node.equals(step.id()), "somebody else answered");
                    if (s.captive() != null) check(click(hero, level.getEntity(SimAccess.captive(level))), "the prisoner can be used");
                }
                seconds(1);
                if (win == null || !win.step().equals(step.id())) { check(click(hero, leader), "a click on the leader does nothing"); }
                check(win != null && win.step().equals(step.id()) && win.answers().stream().map(StoryTalkPayload.Answer::id).toList().equals(step.choices().stream().map(Choice::id).toList()), "wrong window at " + step.id() + ": " + win);
                for (Mob m : SimAccess.crew(level)) check(handsFree(m), "a click also shoots");
                check(handsFree(leader), "a right-click on the leader also shoots the bow in the hand");
                List<String> options = new ArrayList<>();
                if (s.leader().named() != null) options.add("name"); else { int n = log.size(); check(StoryDirector.refusesName(leader, hero) && StoryDirector.refusesMaster(leader), "a name the story knows nothing about"); while (log.size() > n) log.remove(n); }
                for (Choice c : step.choices()) { options.add(c.id()); if (c.price() != null && !broke) options.add(c.id() + ":broke"); if (c.needs() != Needs.NOTHING) options.add(c.id() + ":weak"); }
                options.add("strike");
                String d = decide(options);
                if (d.equals("name")) { StoryEvents.onAnswer(hero, story, step.id(), ""); win = null; name(s, leader); seconds(3); check(a.graph.node.equals(s.leader().named()), "the quest didn't notice the name: " + a.graph.node); continue; }
                if (d.equals("strike")) { check(leader.hurt(hero, 3), "the blow did nothing"); check(win == null, "still talking"); seconds(3); check(!a.graph.node.equals(step.id()), "the quest didn't notice the blow"); continue; }
                String id = d.split(":")[0];
                Choice c = step.choice(id);
                if (c.price() != null && !d.endsWith(":broke")) hero.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(c.price().item())).get(), c.price().count()));
                power = d.endsWith(":weak") ? 1100 : 5000;
                StoryEvents.onAnswer(hero, story, step.id(), id);
                if (d.endsWith(":broke")) { broke = true; check(a.graph.node.equals(step.id()) && win != null, "taken without paying"); continue; }
                if (d.endsWith(":weak")) { check(SimAccess.hostile(level) && win == null, "the bluff worked"); seconds(3); check(s.steps().get(a.graph.node).party() == Party.FIGHT, "no fight after the bluff: " + a.graph.node); continue; }
                check(!a.graph.node.equals(step.id()), "the answer didn't count");
                if (c.price() != null) check(hero.getInventory().has.values().stream().mapToInt(i -> i).sum() == s.steps().get(a.graph.node).spoils().stream().mapToInt(Cost::count).sum(), "not paid: " + hero.getInventory().has);
                seconds(1);
                continue;
            }
            if (step.goal() == Fact.STAR_KING_DOWN) {
                int before = com.github.wal_bos.veldanava.Encounter.visits;
                String d = decide(journeys >= 2 ? List.of("beat_him", "strike") : List.of("beat_him", "fall", "strike"));
                if (d.equals("strike")) { check(leader.hurt(hero, 3), "the blow did nothing"); seconds(3); check(s.steps().get(a.graph.node).party() == Party.FIGHT, "the herald doesn't mind"); check(com.github.wal_bos.veldanava.Encounter.visits == before, "taken away in the middle of a fight"); continue; }
                if (journeys > 0) { // the first time the way opens by itself, after that the herald has to be asked twice
                    walk(hero, leader.getX(), leader.getZ(), 3);
                    seconds(1); click(hero, leader); seconds(3);
                    check(com.github.wal_bos.veldanava.Encounter.visits == before, "one click was enough");
                    click(hero, leader);
                }
                for (int i = 0; com.github.wal_bos.veldanava.Encounter.visits == before; i++) {
                    check(i < 400, "the way never opened"); // the server restarts every few seconds in half of the lives
                    seconds(1);
                    if (restarts && i % 8 == 7) { click(hero, leader); seconds(1); click(hero, leader); }
                }
                check(a.graph.node.equals(step.id()), "he counts as beaten because he was beaten long ago");
                journeys++;
                seconds(5);
                check(a.graph.node.equals(step.id()), "won without a fight");
                if (d.equals("fall")) continue;
                com.github.wal_bos.veldanava.boss.FightData.down = true;
                seconds(3);
                check(s.steps().get(a.graph.node).ending(), "nobody noticed that he fell: " + a.graph.node);
                continue;
            }
            // a fight
            if (leader != null) walk(hero, leader.getX(), leader.getZ(), 3);
            seconds(1);
            if (!s.steps().containsKey(a.graph.node) || s.steps().get(a.graph.node).ending()) break;
            step = s.steps().get(a.graph.node);
            if (fight == null || fight.equals("die")) {
                List<String> ways = new ArrayList<>(List.of("win", "gone"));
                if (!died) ways.add("die");
                if (s.captive() != null && step.party() == Party.FIGHT && level.getEntity(SimAccess.captive(level)) != null) ways.add("slow");
                if (night) ways.add("hold");
                if (s.leader().named() != null && level.getEntity(SimAccess.leaderId(level)) != null) ways.add("name");
                fight = decide(ways);
            }
            leader = SimAccess.leader(level);
            check(leader == null || !leader.isNoAi() || SimAccess.resting(level) || leader.getHealth() < leader.getMaxHealth(), "the leader only stands there");
            check(leader == null || SimAccess.resting(level) || !handsFree(leader), "no bow and no spell works against the leader");
            switch (fight) {
                case "name" -> { if (leader != null) { name(s, leader); seconds(3); check(a.graph.node.equals(s.leader().named()), "the quest didn't notice the name: " + a.graph.node); } else seconds(1); }
                case "win" -> {
                    if (step.party() == Party.DUEL) {
                        check(!leader.hurt(buddy, 9), "a friend can help in the duel");
                        for (Mob m : SimAccess.crew(level)) check(m.isNoAi() && !m.hurt(hero, 5), "the others join the duel");
                    }
                    if (leader != null) leader.hurt(hero, 30);
                    seconds(1);
                }
                case "die" -> {
                    died = true;
                    hero.health = 1; hero.hurt(leader != null ? leader : buddy, 5); check(SimAccess.resting(level), "they go on although the hero is dead"); hero.moveTo(0, 64, 0, 0, 0); hero.health = 1e9f; seconds(12);
                    check(SimAccess.resting(level), "still fighting nobody");
                    for (Mob m : SimAccess.crew(level)) check(m.isNoAi() && m.getHealth() == m.getMaxHealth(), "not back in place");
                    if (leader != null) { check(!leader.hurt(buddy, 5), "a friend wears them down meanwhile"); }
                    walk(hero, camp.getX(), camp.getZ(), 6); seconds(2);
                    for (int i = 0; restarts && i < 5 && SimAccess.resting(level); i++) seconds(1);
                    check(!SimAccess.live(level) || !SimAccess.resting(level), "they don't notice the hero is back");
                }
                case "slow" -> seconds(5);
                case "gone" -> { if (leader != null) { for (Mob m : SimAccess.crew(level)) m.discard(); leader.discard(); } seconds(5); }
                case "hold" -> { level.day = level.day / 24000 * 24000 + 23010; seconds(4); }
                default -> throw new IllegalStateException(fight);
            }
        }

        // ---- the way back ----
        String end = a.graph.node;
        Step last = s.steps().get(end);
        boolean failed = quest() == null;
        check(last.ending() || failed, "stopped at " + end);
        boolean dead = SimAccess.captiveDead(level);
        boolean ally = !failed && last.party() == Party.ALLY;
        seconds(failed ? 3 : 14);
        if (!failed) check(SimAccess.cleared(level), "the camp is still there after 14 seconds");
        check(level.blocks.values().stream().noneMatch(b -> b.is(net.minecraft.world.level.block.Blocks.IRON_BARS)), "the cage is still shut");
        for (Entity e : level.entities.values()) check(!handsFree(e), "nobody can use an item on " + e + " any more");
        win = null;
        if (!failed) {
            walk(hero, giver.getX(), giver.getZ(), 2);
            seconds(12);
            check(quest() == a, "lost on the way back");
            if (last.captive() == Fate.FREE) check(level.entities.values().stream().anyMatch(e -> e instanceof Villager v && (s.captive().names().contains(v.getName().getString()) || v.getUUID().toString().equals(lost))
                && v.blockPosition().closerThan(new BlockPos(0, 64, 0), 45)), "the villager says she is home, but she isn't");
            check(Quests.handIn(hero, a).equals(end), "another ending");
            seconds(2);
        }
        check(!SimAccess.live(level), "the story is not over");
        check(Quests.closed.equals(List.of(failed ? "broken_off" : end)), "closed as " + Quests.closed);
        check(SimAccess.rests(level, story), "the village has no rest");
        for (Entity e : level.entities.values()) check(!SimAccess.tagged(e), "somebody was left behind: " + e);
        check((!fresh || level.blocks.isEmpty() != ally) && SimAccess.embers(level) == 0, "the fire: " + level.blocks.size());
        check(level.entities.values().stream().filter(e -> e.getPersistentData().getBoolean(TensuraGoblinAccess.TAG_ALLIED)).count() == (ally ? 1 + s.others().stream().mapToInt(Group::count).sum() : 0) || !fresh, "allies");
        // Recruited, untagged allies must remain friendly to their actual owner after story completion.
        // Another player is not automatically protected by the owner's bond.
        if (ally && fresh) for (Entity e : level.entities.values()) {
            if (e instanceof Mob m && e.getPersistentData().getBoolean(TensuraGoblinAccess.TAG_ALLIED)) {
                m.setTarget(hero);
                check(m.getTarget() == null, "former story ally attacks its owner");
                m.setTarget(buddy);
                check(m.getTarget() == buddy, "owner bond wrongly blocks unrelated targets");
                m.setTarget(null);
            }
        }
        check(!fresh || SimAccess.truce(level) == (!failed && last.truceDays() > 0), "truce");
        if (!failed) {
            check(McaBridge.hearts.getOrDefault(giver.getUUID(), 0) == last.giverHearts() && McaBridge.village == last.villageHearts(), "hearts " + McaBridge.hearts + " " + McaBridge.village);
            for (Cost c : last.spoils()) check(hero.getInventory().has.entrySet().stream().anyMatch(e -> e.getKey().id.equals(c.item()) && e.getValue() >= c.count()), "no " + c);
        }
        if (s.captive() != null) {
            Entity her = missing ? level.getEntity(UUID.fromString(lost)) : level.entities.values().stream().filter(e -> e instanceof Villager v && s.captive().names().contains(v.getName().getString())).findFirst().orElse(null);
            boolean free = !failed && last.captive() == Fate.FREE;
            check((her != null) == free, "the prisoner is " + (her == null ? "gone" : "here") + " after " + end);
            if (free) check(her.isAlive() && !((Mob) her).isNoAi() && !GoblinKidnappingService.isRestrainedCaptive(her) && her.blockPosition().closerThan(new BlockPos(0, 64, 0), 45), "she is not home: " + her.blockPosition());
            if (missing) check(GoblinSocietySavedData.it.isAlreadyRescued(lost) == (free || dead), "the poster of a really missing person after " + end);
        }
        return failed ? "failed:" + end : end;
    }

    /** A village and a player for many days: stories begin by themselves, get played or ignored, and leave the village its rest. */
    static void life(int days, long seed) {
        world(false, seed); plan = null; restarts = seed % 2 == 0;
        SuperPatchConfig.STORY_CHANCE_PER_MINUTE.v = 0.3; SuperPatchConfig.STORY_REST_DAYS.v = 2.0; SuperPatchConfig.STORIES_ENABLED.v = true; SuperPatchConfig.STORY_MAX_AT_ONCE.v = 2;
        Map<String, Long> over = new HashMap<>(); Map<String, Integer> times = new TreeMap<>(), rest = new HashMap<>();
        long lastOver = -999999, end = level.time + days * 24000L;
        try {
            while (level.time < end) {
                hero.moveTo(12, 64, 10, 0, 0); win = null; SimAccess.forget(hero);
                Quests.closed.clear(); McaBridge.hearts.clear(); McaBridge.village = 0; hero.getInventory().has.clear(); hooks.clear(); log.clear();
                if (dice.nextInt(12) == 0) Quests.full = true;
                for (int i = 0; !SimAccess.live(level); i++) { check(i < 60 * 1200, "nothing ever happens"); seconds(1); if (Quests.full && dice.nextInt(200) == 0) Quests.full = false; }
                Quests.full = false;
                StoryScript s = SimAccess.current(level);
                long day = level.day % 24000;
                check(StoryRules.mayStart(s.when().time(), day - day % 1), s.id() + " began at " + day);
                check(level.time - lastOver >= 2 * 24000 - 40, "a new story after " + (level.time - lastOver) + " ticks");
                check(level.time - over.getOrDefault(s.id(), -9999999L) >= rest.getOrDefault(s.id(), 0) * 24000L - 40, s.id() + " again after " + (level.time - over.getOrDefault(s.id(), 0L)) / 24000.0 + " days");
                for (Entity e : level.entities.values()) if (e instanceof Villager v && v.getUUID().equals(SimAccess.giver(level))) giver = v;
                String how = tell(s, false, "", s.when().time() == Time.NIGHT, false);
                over.put(s.id(), Quests.closedAt); lastOver = Quests.closedAt;
                rest.put(s.id(), s.steps().containsKey(how) && s.steps().get(how).party() == Party.ALLY ? 100 : s.when().restDays());
                times.merge(s.id() + " " + how, 1, Integer::sum);
                for (Entity e : List.copyOf(level.entities.values())) if (e instanceof Goblin || e instanceof Villager v && s.captive() != null && s.captive().names().contains(v.getName().getString())) e.discard(); // moved away
                level.blocks.clear();
            }
        } catch (RuntimeException e) {
            System.out.println("FAILED in a long life, seed " + seed + ": " + e);
            for (String l : log.subList(Math.max(0, log.size() - 14), log.size())) System.out.println("    " + l);
            for (var t : e.getStackTrace()) System.out.println("      at " + t);
            System.exit(1);
        }
        System.out.println(days + " days: " + times.values().stream().mapToInt(i -> i).sum() + " stories, " + times);
    }

    /** The web: a player who grows, kills and finds things. Every story comes at most once, only when it is open, and never after it was lost or ruled out. */
    static final Map<String, Integer> webbed = new TreeMap<>();
    static void web(long seed) {
        world(false, seed); plan = null; restarts = seed % 2 == 0; hero.nick = "Hero";
        dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.magicules = 1000; dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.race = "tensura:human";
        SuperPatchConfig.STORY_CHANCE_PER_MINUTE.v = 0.3;
        Map<String, String> over = new TreeMap<>(); Set<String> worlds = new TreeSet<>();
        try {
            for (int quiet = 0; quiet < 6 * 60 * 60; ) {
                buddy.moveTo(900, 64, 900, 0, 0); hero.moveTo(12, 64, 10, 0, 0); win = null; Quests.closed.clear(); McaBridge.hearts.clear(); McaBridge.village = 0; hero.getInventory().has.clear(); hooks.clear();
                if (dice.nextInt(1500) == 0) { // something happens in the hero's life
                    quiet = 0;
                    dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.magicules += 1500;
                    if (dice.nextInt(4) == 0) dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.race = "tensura:form_" + dice.nextInt(1000);
                    List<String> deeds = new ArrayList<>(List.of("named", "died"));
                    StoryWeb.rules().watched("killed:").stream().sorted().forEach(k -> deeds.add("killed:" + k));
                    StoryWeb.rules().links().forEach((k, l) -> { if (l.relic() != null) deeds.add("relic:" + k); });
                    deeds.add("hero");
                    StoryWeb.deed(hero, deeds.get(dice.nextInt(deeds.size())));
                    List<String> kinds = StoryWeb.rules().watched("dragon:").stream().sorted().toList();
                    StoryWeb.worldDeed(server, "dragon:" + kinds.get(dice.nextInt(kinds.size())));
                }
                if (dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.magicules > 120000) break;
                StoryWeb.watch(hero);
                seconds(1); quiet++;
                if (!SimAccess.live(level)) continue;
                StoryScript s = SimAccess.current(level);
                check(!over.containsKey(s.id()), s.id() + " came back after " + over.get(s.id()));
                check(SimAccess.state(hero, s.id()).equals("OPEN"), s.id() + " began although it is " + SimAccess.state(hero, s.id()));
                for (Entity e : level.entities.values()) if (e instanceof Villager v && v.getUUID().equals(SimAccess.giver(level))) giver = v;
                boolean world = StoryWeb.rules().of(s.id()).scope() == StoryWebRules.Scope.WORLD;
                int said = log.size();
                String how = tell(s, false, "", s.when().time() == Time.NIGHT, false);
                quiet = 0;
                if (!how.equals("ignored")) {
                    boolean lost = how.startsWith("failed:");
                    over.put(s.id(), how); webbed.merge(s.id(), 1, Integer::sum); if (world) worlds.add(s.id());
                    check(SimAccess.state(hero, s.id()).equals(lost ? "FAILED" : "DONE"), s.id() + " ended with " + how + " and is " + SimAccess.state(hero, s.id()));
                    check(!world || SimAccess.state(buddy, s.id()).equals(lost ? "FAILED" : "DONE"), s.id() + " is a world story, but not over for a friend");
                    check(world || Set.of("OPEN", "LOCKED", "CLOSED").contains(SimAccess.state(buddy, s.id())), s.id() + " is over for a friend who never played it");
                    check(!world || log.subList(said, log.size()).stream().filter(l -> l.contains("[World quest]") && l.startsWith("   [Buddy]")).count() >= 3, "the friend heard nothing of " + s.id());
                }
                for (Entity e : List.copyOf(level.entities.values())) if (e instanceof Goblin || e instanceof Villager v && s.captive() != null && s.captive().names().contains(v.getName().getString())) e.discard();
                level.blocks.clear();
            }
        } catch (RuntimeException e) {
            System.out.println("FAILED in the web, seed " + seed + ": " + e);
            for (String l : log.subList(Math.max(0, log.size() - 14), log.size())) System.out.println("    " + l);
            for (var t : e.getStackTrace()) System.out.println("      at " + t);
            System.exit(1);
        }
        System.out.println("web, life " + seed + ": " + over.size() + " stories, " + worlds.size() + " of the world");
    }

    /** The Quests tab: the hero asks for a story, thinks better of it, asks again and takes it, and nobody else is bothered meanwhile. */
    static void asks(String story) {
        StoryScript s = SimAccess.script(story);
        world(s.when().time() == Time.NIGHT, 7); plan = null; restarts = false;
        hero.moveTo(giver.getX() + 2, 64, giver.getZ(), 0, 0); buddy.moveTo(giver.getX() + 3, 64, giver.getZ() + 1, 0, 0);
        dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.magicules = 1000;
        StoryBoard.asked(hero, giver.getUUID(), "");
        StoryBoard.asked(hero, giver.getUUID(), story);
        check(win != null && win.answers().size() == 2 && win.story().startsWith("board:"), "the villager says nothing about " + story);
        seconds(15);
        check(hooks.isEmpty(), "somebody is called although the hero is still thinking: " + hooks);
        check(StoryBoard.answer(hero, win.story(), "not_now") && !SimAccess.live(level), "it goes on after a no");
        check(!SimAccess.rests(level, story), "the village rests although nobody has heard of it");
        StoryBoard.asked(hero, giver.getUUID(), story);
        String window = win.story();
        check(StoryBoard.answer(buddy, window, "take") && quest() == null, "a friend can answer for the hero");
        check(StoryBoard.answer(hero, window, "take"), "the yes went elsewhere");
        seconds(15);
        check(quest() != null && SimAccess.live(level), "the quest was not taken");
        check(hooks.isEmpty(), "the friend was called for a story that is taken: " + hooks);
        StoryBoard.asked(buddy, giver.getUUID(), story);
        check(level.entities.size() > 0 && SimAccess.live(level), "a second one began in the same village");
    }

    static int runs; static final Map<String, Integer> reached = new TreeMap<>();
    static final Map<String, List<String>> best = new TreeMap<>();
    static void explore(String story, List<String> so, boolean missing, long seed) {
        plan = so; at = 0;
        String end;
        try {
            end = play(story, missing, seed);
        } catch (Need n) {
            for (String o : n.options) { List<String> more = new ArrayList<>(so); more.add(o); explore(story, more, missing, seed + 1); }
            return;
        } catch (RuntimeException | LinkageError e) {
            System.out.println("FAILED " + story + " " + so + (missing ? " (really missing)" : "") + (restarts ? " (restarts, seed " + seed + ")" : "") + ": " + e);
            for (String l : log.subList(Math.max(0, log.size() - 14), log.size())) System.out.println("    " + l);
            for (var t : e.getStackTrace()) if (t.getClassName().contains("story") || t.getClassName().contains("Sim")) { System.out.println("      at " + t); }
            if (e.getCause() != null) { System.out.println("  because " + e.getCause()); for (var t : e.getCause().getStackTrace()) System.out.println("      at " + t); }
            System.exit(1);
            return;
        }
        runs++;
        reached.merge(story + " " + end, 1, Integer::sum);
        if (!restarts) best.merge(story + " " + end, List.copyOf(log), (x, y) -> x.size() <= y.size() ? x : y);
    }

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        JsonParser.parseString(Files.readString(res.resolve("assets/tensura_hearthwright/lang/en_us.json"))).getAsJsonObject().entrySet().forEach(e -> MutableComponent.words.put(e.getKey(), e.getValue().getAsString()));
        StoryQuestTypes.register();
        check(QuestsLink.ready(), "the link to the quest add-on is broken");
        Map<ResourceLocation, JsonElement> stories = new HashMap<>();
        Path data = res.resolve("data/tensura_hearthwright");
        for (String kind : List.of("hearthwright_stories", "mcaquests/circumstances", "mcaquests/story_archetypes", "mcaquests/quests")) try (var files = Files.list(data.resolve(kind))) {
            for (Path p : files.toList()) {
                JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                String name = p.getFileName().toString().replace(".json", "");
                switch (kind) {
                    case "hearthwright_stories" -> stories.put(ResourceLocation.parse("tensura_hearthwright:" + name), o);
                    case "mcaquests/circumstances" -> Quests.events.put(o.get("id").getAsString(), o);
                    case "mcaquests/story_archetypes" -> Quests.templates.put(o.get("id").getAsString(), o);
                    default -> { var q = new dev.otectus.mcaquests.quest.QuestDefinition(o); Quests.quests.put(q.id(), q); }
                }
            }
        }
        SimAccess.load(stories);
        int rounds = args.length > 1 ? Integer.parseInt(args[1]) : 3;
        for (int round = 0; round < rounds; round++) for (boolean again : new boolean[] {false, true}) {
            restarts = again;
            for (StoryScript s : StoryCatalog.all()) for (boolean missing : s.captive() == null ? new boolean[] {false} : new boolean[] {false, true}) explore(s.id(), List.of(), missing, 1000L * round + 7);
        }
        for (int i = 1; i <= 6; i++) life(400, i);
        SimAccess.web(JsonParser.parseString(Files.readString(data.resolve("hearthwright_web/web.json"))));
        check(StoryWeb.rules().links().size() == stories.size(), "the web does not know every story");
        for (String id : List.of("goblin_names", "border_ransom", "midnight_wake", "two_houses_one_letter")) asks(id);
        System.out.println("asked for in the Quests tab: ok");
        for (int i = 1; i <= 12; i++) web(i);
        Set<String> never = new TreeSet<>(StoryWeb.rules().links().keySet()); never.removeAll(webbed.keySet());
        System.out.println("not met in these 12 lives (chance; build.py proves that every story can open): " + never);
        check(webbed.size() >= 24, "the web leads almost nowhere: " + webbed.keySet());
        Set<String> all = new TreeSet<>();
        for (StoryScript s : StoryCatalog.all()) for (Step t : s.steps().values()) if (t.ending() && t.close() != null) all.add(s.id() + " " + t.id());
        all.removeAll(reached.keySet());
        check(all.isEmpty(), "never reached: " + all);
        System.out.println(runs + " runs, all as they should be. How often each ending came:");
        reached.forEach((k, v) -> System.out.println("   " + k + ": " + v));
        System.out.println("warnings in the log: " + warnings);
        if (args.length > 2) {
            StringBuilder b = new StringBuilder();
            best.forEach((k, v) -> b.append("===== ").append(k).append(" =====\n").append(String.join("\n", v)).append("\n\n"));
            Files.writeString(Path.of(args[2]), b);
        }
    }
}
