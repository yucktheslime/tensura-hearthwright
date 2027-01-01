package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietySavedData;
import dev.yucktheslime.tensurahearthwright.modules.goblin.MissingPersonData;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.BossAftermathQuests;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.EncounterEvidenceData;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.NativeEncounterRouting;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.NativeStoryRoutes;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.WorldEventRouting;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink.Held;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.Phase;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Fact;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Party;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Step;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Comparator;
import java.util.UUID;

/**
 * Lets stories begin in MCA villages, follows each one through its quest, and lets the village feel the ending.
 * Once a second it asks MCA: Quests where the quest is; that is the only truth about it, so nothing is lost by a restart or a missed event.
 */
public final class StoryDirector {
    /** What the rest of the mod tells us about, for {@code likelier_after} in the story files. */
    public static final String GOBLIN_RAID = "goblin_raid", ABDUCTION = "abduction", DEATH = "death";
    private static final int CALL = 28;
    /** So many times likelier when something the player did has opened a story. */
    private static final int RIPE = 12;
    private static int ticks;
    /** A story was due but there was no room for it, in the village or at MCA: Quests: try again every minute instead of waiting for the dice. */
    private static boolean owed;

    private StoryDirector() {}

    private static <T> T setting(ModConfigSpec.ConfigValue<T> value, T otherwise) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return otherwise;
        }
    }

    // ---- for the rest of the mod ----

    public static void happened(ServerLevel level, String what) { StorySavedData.get(level).happened(what, level.getGameTime()); }

    /** Somebody talked the goblins out of raiding here. */
    public static boolean truceAt(ServerLevel level, BlockPos at) { return StorySavedData.get(level).truceAt(at, level.getGameTime()); }

    /** Somebody wants to give one of them a true name through Tensura. True when that must not happen; nothing has been paid yet then. */
    public static boolean refusesName(LivingEntity who, Player by) {
        StoryRecord r = by == null ? null : StoryStage.of(who);
        StoryScript s = r == null ? null : StoryCatalog.get(r.story);
        if (s == null || StoryRules.takesName(StoryStage.role(r, who), by.getUUID().equals(r.player), s.leader().named() != null, over(s, r))) return false;
        by.displayClientMessage(StoryText.ours("no_name", who.getName()), true);
        return true;
    }

    /** Charms and orbs of domination: whoever belongs to a camp would be gone with it. */
    public static boolean refusesMaster(LivingEntity who) { return StoryStage.of(who) != null; }

    /** The hero has given the chief a true name, and paid for it. That settles everything. */
    public static void named(LivingEntity who, ServerPlayer by, String name) {
        StoryRecord r = StoryStage.of(who);
        if (r == null || !who.getUUID().equals(r.leader) || !by.getUUID().equals(r.player)) return;
        r.named = true;
        r.leaderName = name;
        StoryTalk.end(by, r);
        StoryStage.kneel(by.serverLevel(), r);
        StorySavedData.get(by.serverLevel()).setDirty();
    }

    /** What a quest file asks with story_goal and story_is. */
    static boolean is(ServerPlayer player, String story, Fact fact) {
        StoryRecord r = player == null ? null : StorySavedData.get(player.serverLevel()).of(player.getUUID(), story);
        StoryScript s = StoryCatalog.get(story);
        if (r == null || s == null) return false;
        return switch (fact) {
            case FOUND -> r.found;
            case HOSTILE -> r.hostile;
            case LEADER_DOWN -> r.leaderDown;
            case CAPTIVE_DEAD -> r.captiveDead;
            case NAMED -> r.named;
            case STAR_KING_DOWN -> r.starKingDown;
            case DAWN -> StoryRules.dawn(s.when().time(), player.serverLevel().getServer().overworld().getDayTime());
        };
    }

    // ---- the clock ----

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ticks++;
        if (ticks % 4 == 0) for (StoryRecord r : StorySavedData.get(level).live()) StoryStage.turnHeads(level, r);
        if (ticks % 20 == 0) {
            StorySavedData data = StorySavedData.get(level);
            for (StoryRecord r : List.copyOf(data.live())) second(level, data, r);
            if (ticks % 400 == 0) {
                data.pruneExpired(level.getGameTime());
                StoryStage.sweep(level, data);
            }
            if (ticks % 1200 == 0) maybeStart(level, data);
        }
    }

    private static void second(ServerLevel level, StorySavedData data, StoryRecord r) {
        StoryScript s = StoryCatalog.get(r.story);
        try {
            if (s == null || !QuestsLink.ready()) {
                end(level, data, r, s, "gone"); // the story or the add-on has been removed
                return;
            }
            ServerPlayer holder = r.phase == Phase.OFFERED ? taker(level, data, r, s) : level.getServer().getPlayerList().getPlayer(r.player);
            if (r.phase == Phase.OFFERED || holder != null || level.getGameTime() > r.late) follow(level, data, r, s, holder);
            if (!data.live().contains(r)) return;
            if (r.phase == Phase.RUNNING) journey(level, data, r, s, holder);
            if (r.phase == Phase.OFFERED) call(level, data, r, s);
            else if (!StoryStage.tick(level, data, r, s, holder)) {
                TensuraHearthwrightMod.LOGGER.warn("[Stories] {}: the camp at {} could not be put up", r.story, r.camp);
                end(level, data, r, s, "broken_off");
            }
        } catch (RuntimeException | LinkageError ex) { // one broken story must not stop the server
            TensuraHearthwrightMod.LOGGER.error("[Stories] {} in {} ended after an error", r.story, r.villageName, ex);
            data.remove(r);
        }
    }

    /** The player who has taken this story from this villager. */
    private static ServerPlayer taker(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            Held held = data.of(p.getUUID(), r.story) == null ? QuestsLink.held(p, s.quest()) : null;
            if (held != null && r.giver.equals(held.giver())) return p;
        }
        return null;
    }

    /** Looks where the quest is and catches up. Also called right after an answer, so nobody waits for the next second. */
    static void follow(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, ServerPlayer p) {
        Held held = p == null ? null : QuestsLink.held(p, s.quest());
        boolean late = level.getGameTime() > r.late || r.phase == Phase.OFFERED && StoryRules.dawn(s.when().time(), level.getDayTime());
        switch (StoryRules.next(r.phase, held != null, held == null ? null : held.step(), r.step, over(s, r), late)) {
            case BIND -> {
                r.phase = Phase.RUNNING;
                r.player = p.getUUID();
                r.playerName = p.getGameProfile().getName();
                r.late = level.getGameTime() + (s.daysToFinish() + 1L) * StoryRules.DAY;
                data.setDirty();
                enter(level, data, r, s, held.step(), p);
                StoryWeb.taken(level, r, s);
            }
            case ENTER -> enter(level, data, r, s, held.step(), p);
            case FINISH -> end(level, data, r, s, r.step);
            case BREAK_OFF -> end(level, data, r, s, "broken_off");
            case EXPIRE -> end(level, data, r, s, "ignored");
            case WAIT -> {}
        }
    }

    private static boolean over(StoryScript s, StoryRecord r) {
        Step step = s.steps().get(r.step);
        return step != null && step.ending();
    }

    private static void enter(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, String name, ServerPlayer p) {
        r.step = name == null ? s.start() : name;
        data.setDirty();
        Step step = s.steps().get(r.step);
        if (step == null) {
            TensuraHearthwrightMod.LOGGER.warn("[Stories] {}: the quest is at '{}', which the story file doesn't know", r.story, name);
            return;
        }
        StoryTalk.follow(level, r, s, step, p); // first the leader has his say, then things happen
        StoryStage.turn(level, data, r, s, step, p);
        if (step.ending()) aftermath(level, data, r, step, p);
        if (step.journey() != null && p != null) r.leavesAt = level.getGameTime() + 80; // time to hear the last words
    }

    /** The road to the Star-King: opens it when it is time, and notices when he has fallen. */
    private static void journey(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, ServerPlayer p) {
        Step step = s.steps().get(r.step);
        if (step == null || step.journey() == null || r.hostile) return;
        if (r.sent && !r.starKingDown && StarKing.fallen(level.getServer())) {
            r.starKingDown = true;
            r.leavesAt = 0;
            data.setDirty();
        } else if (r.leavesAt > 0 && level.getGameTime() >= r.leavesAt && p != null && p.isAlive()) {
            r.leavesAt = 0;
            if (StarKing.go(p)) r.sent = true;
            else p.sendSystemMessage(StoryText.ours("no_way").withStyle(ChatFormatting.GRAY));
            data.setDirty();
        }
    }

    /** A click on the herald while the way is open. The first one asks, the second one goes. True when it was meant for that. */
    static boolean again(ServerPlayer p, StoryRecord r) {
        StoryScript s = StoryCatalog.get(r.story);
        Step step = s == null ? null : s.steps().get(r.step);
        if (step == null || step.journey() == null || r.hostile || r.starKingDown || !p.getUUID().equals(r.player)) return false;
        long now = p.serverLevel().getServer().overworld().getGameTime();
        if (r.leavesAt > 0) return true;
        if (now <= r.againUntil) {
            r.againUntil = 0;
            r.leavesAt = now + 40;
        } else {
            r.againUntil = now + 200;
            p.sendSystemMessage(StoryText.ours("again").withStyle(ChatFormatting.GOLD));
        }
        return true;
    }

    /** The village's standing, hearts and pay are in the quest file. Here is what MCA: Quests can't do: anger, and peace with the goblins. */
    private static void aftermath(ServerLevel level, StorySavedData data, StoryRecord r, Step step, ServerPlayer p) {
        r.grudge = !feel(level, r, step, p);
        if (step.truceDays() > 0) {
            data.truce(r.center, level.getGameTime() + (long) step.truceDays() * StoryRules.DAY);
            p.sendSystemMessage(StoryText.ours("truce", r.villageName, step.truceDays()).withStyle(ChatFormatting.GREEN));
        }
    }

    /** False when the villager is out of reach; then it comes when the quest is handed in. */
    private static boolean feel(ServerLevel level, StoryRecord r, Step step, ServerPlayer p) {
        if (step.giverHearts() == 0 && step.villageHearts() == 0) return true;
        Entity giver = level.getEntity(r.giver);
        if (giver == null) return false;
        McaBridge.modHearts(giver, p, step.giverHearts());
        McaBridge.pushVillageHearts(giver, p, step.villageHearts());
        return true;
    }

    /** The first blow has fallen, or a threat was a bluff: no more words, whatever the quest log still shows for a second. */
    static void provoke(ServerLevel level, StoryRecord r, ServerPlayer p) {
        StoryScript s = StoryCatalog.get(r.story);
        if (s == null) return;
        r.hostile = true;
        if (r.party == Party.WAIT) r.party = Party.FIGHT;
        StoryTalk.end(p, r);
        StoryStage.wake(level, r, s, p);
        StorySavedData.get(level).setDirty();
    }

    /** The hero has died. Nobody follows them to their bed in the village. */
    static void fallen(ServerPlayer p) {
        for (StoryRecord r : StorySavedData.get(p.serverLevel()).live()) {
            if (p.getUUID().equals(r.player) && (r.party == Party.FIGHT || r.party == Party.DUEL)) StoryStage.rest(p.serverLevel().getServer().overworld(), r);
        }
    }

    static void end(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, String how) {
        long now = level.getGameTime();
        StoryStage.clear(level, data, r);
        if (r.phase == Phase.RUNNING || !r.told.isEmpty()) { // what nobody ever heard of may come again at once
            int days = s == null ? 1 : StoryRules.restDays(r.party, s.when().restDays());
            data.rest(r.village, r.story, now + (long) days * StoryRules.DAY, StoryWeb.calledUp(r) ? 0 : now + (long) (setting(SuperPatchConfig.STORY_REST_DAYS, 2.0) * StoryRules.DAY));
            data.breathe(r.village, now + StoryRules.DAY / 2);
        }
        data.remove(r);
        if (r.phase == Phase.RUNNING) StoryWeb.ended(level, r, s, how);
        ServerPlayer p = r.player == null ? null : level.getServer().getPlayerList().getPlayer(r.player);
        if (p != null) {
            StoryTalk.end(p, r);
            if (r.grudge && s != null && s.steps().containsKey(r.step)) feel(level, r, s.steps().get(r.step), p);
            if (s != null && QuestsLink.held(p, s.quest()) != null) p.sendSystemMessage(StoryText.ours("cold").withStyle(ChatFormatting.GRAY)); // ended by us, not by the quest
        }
        QuestsLink.close(level.getServer(), r.circumstance, how, r.player);
        TensuraHearthwrightMod.LOGGER.info("[Stories] {} in {}: {}", r.story, r.villageName, how);
    }

    /** An MCA villager has died. */
    static void mourn(ServerLevel level, Entity villager) {
        happened(level, DEATH);
        StorySavedData data = StorySavedData.get(level);
        StoryRecord asking = data.offeredBy(villager);
        if (asking != null) end(level.getServer().overworld(), data, asking, StoryCatalog.get(asking.story), "giver_died");
    }

    // ---- how a story begins ----

    public enum NativeOffer { NOT_ROUTED, WAIT, STARTED }
    /**
     * Consumes real, recent player-attributed native death evidence, never a fabricated boss.
     * The resulting story is the separate authored village rumor/camp, not the fallen native entity,
     * and has its own MCA-owned objectives. A single shared victim reservation excludes the generic patrol.
     * Production calls come from the bounded aftermath ticker; test fixtures may use official FakePlayer.
     */
    public static NativeOffer offerNativeEncounter(ServerLevel level, EncounterEvidenceData ledger,
            EncounterEvidenceData.ObservedDeath death, ServerPlayer witness, long now, boolean tryOpening) {
        if(level!=level.getServer().overworld()||level.getDifficulty()==Difficulty.PEACEFUL
            ||!setting(SuperPatchConfig.STORIES_ENABLED,false)||!QuestsLink.ready()
            ||ledger.claimed(death.entity())||death.position()==null||!ledger.recent().contains(death)
            ||!NativeStoryRoutes.recent(death.tick(),now)||!death.player().equals(witness.getUUID())
            ||witness.serverLevel()!=level||!witness.isAlive()||witness.isSpectator())return NativeOffer.NOT_ROUTED;
        var binding=NativeStoryRoutes.binding(death.entityType()).orElse(null);
        if(binding==null)return NativeOffer.NOT_ROUTED;
        // A local witness stays close to the incident; only explicit planar rumor families
        // can use the same player's recent return from another supported dimension.
        boolean local=death.dimension().equals(level.dimension().location().toString());
        var incident=BlockPos.of(death.position());
        if(local?witness.distanceToSqr(Vec3.atCenterOf(incident))>192.0*192.0:!binding.permitsReturnFrom(death.dimension()))
            return NativeOffer.NOT_ROUTED;
        StoryScript s=StoryCatalog.get(binding.story());
        if(s==null||!StoryStage.known(s)||!BossAftermathQuests.definitionLoaded(s.quest()))return NativeOffer.NOT_ROUTED;
        var candidate=NativeEncounterRouting.storyCandidate(death.entityType(),new WorldEventRouting.Evidence(
            Set.of(binding.family()),Set.of(binding.family()),0,0,false)).orElse(null);
        if(candidate==null)return NativeOffer.NOT_ROUTED;
        if(candidate.family().scope()!=WorldEventRouting.Scope.SETTLEMENT&&!ledger.cooledForStory(death,candidate.family(),-1,now))return NativeOffer.NOT_ROUTED;
        // Let a mapped story wait for its own time/window instead of losing every kill to the
        // faster generic-patrol ticker. In the final minute of evidence life, an unavailable
        // story can fall back to the existing local generic patrol.
        if(!StoryWeb.mayTake(witness,StoryWeb.Gate.HISTORY,s.id()))return NativeOffer.NOT_ROUTED;
        NativeOffer pending=now-death.tick()>=NativeStoryRoutes.FALLBACK_AGE?NativeOffer.NOT_ROUTED:NativeOffer.WAIT;
        StorySavedData data=StorySavedData.get(level);
        if(!tryOpening||!StoryRules.mayStart(s.when().time(),level.getDayTime())
            ||data.live().size()>=setting(SuperPatchConfig.STORY_MAX_AT_ONCE,2)
            ||data.of(witness.getUUID(),s.id())!=null||QuestsLink.held(witness,s.quest())!=null||!safeWitness(level,witness))
            return pending;
        var residents=new ArrayList<>(level.getEntitiesOfClass(Mob.class,witness.getBoundingBox().inflate(40),
            mob->mob.isAlive()&&McaBridge.isMcaVillagerAdult(mob)&&!StoryStage.tagged(mob)
                &&!GoblinKidnappingService.isRestrainedCaptive(mob)&&mob.getTarget()==null&&!recentlyHurt(mob)
                &&BossAftermathQuests.residentWelcomes(mob,witness)));
        residents.sort(Comparator.comparingDouble(mob->mob.distanceToSqr(witness)));
        int checked=0;
        for(Mob giver:residents){
            if(++checked>8)break;
            McaHome home=McaHome.of(giver);
            if(home==null||!giver.blockPosition().closerThan(home.center(),64)
                ||local&&!home.center().closerThan(incident,192)
                ||data.busy(home.id())||data.resting(home.id(),s.id(),now)||!ledger.cooledForStory(death,candidate.family(),home.id(),now))continue;
            var match=NativeEncounterRouting.storyCandidate(death.entityType(),new WorldEventRouting.Evidence(
                Set.of(binding.family()),Set.of(binding.family()),data.live().size(),0,false)).orElse(null);
            if(match==null||!ledger.reserveStory(death,home.id(),now,2,match.family()))continue;
            try{
                String failure=start(level,data,s,giver,death.entity(),StoryWeb.Gate.HISTORY);
                if(failure!=null){ledger.rejected(death.entity());return pending;}
                var opened=data.live().stream().filter(r->r.village==home.id()&&r.story.equals(s.id())&&r.giver.equals(giver.getUUID())).findFirst();
                opened.ifPresent(r->ledger.published(death.entity(),r.circumstance));
                TensuraHearthwrightMod.LOGGER.info("[Stories] native family {} ({}) from real {} defeat; no native entity replaced",match.family().number(),s.id(),death.entityType());
                return NativeOffer.STARTED;
            }catch(RuntimeException|LinkageError ex){
                // Unknown native outcome: retain the reservation, and do not offer a second quest.
                TensuraHearthwrightMod.LOGGER.warn("[Stories] native encounter outcome uncertain for {}: {}",death.entity(),ex.toString());
                return NativeOffer.WAIT;
            }
        }
        return pending;
    }

    private static boolean recentlyHurt(LivingEntity e){
        return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;
    }
    private static boolean safeWitness(ServerLevel level,ServerPlayer p){
        return !recentlyHurt(p)&&level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(32),
            mob->mob.isAlive()&&p.equals(mob.getTarget())).isEmpty();
    }


    private static void maybeStart(ServerLevel level, StorySavedData data) {
        if (!setting(SuperPatchConfig.STORIES_ENABLED, true) || !QuestsLink.ready() || data.live().size() >= setting(SuperPatchConfig.STORY_MAX_AT_ONCE, 2)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !safeWitness(level,p)) continue;
            boolean ripe = StoryCatalog.all().stream().anyMatch(s -> StoryWeb.ripe(p, s.id()));
            if (!owed && level.random.nextDouble() >= setting(SuperPatchConfig.STORY_CHANCE_PER_MINUTE, 0.04) * (ripe ? RIPE : 1)) continue;
            Mob giver = giverNear(level, data, p, 40);
            McaHome home = giver == null ? null : McaHome.of(giver);
            if (home == null) continue;
            long now = level.getGameTime();
            List<StoryScript> all = new ArrayList<>(StoryCatalog.all());
            List<Double> weights = new ArrayList<>();
            for (StoryScript s : all) {
                boolean fits = StoryRules.mayStart(s.when().time(), level.getDayTime()) && StoryStage.known(s) && data.of(p.getUUID(), s.id()) == null && StoryWeb.state(p, s.id()) == StoryWebRules.State.OPEN;
                boolean soon = fits && StoryWeb.ripe(p, s.id()); // the quiet days of a village are for what nobody has called up
                fits = fits && !(soon ? data.restingOnly(home.id(), s.id(), now) : data.resting(home.id(), s.id(), now));
                weights.add(fits ? StoryRules.weight(s.when(), data.happened(), now, level.getMoonPhase()) * (soon ? RIPE : 1) : 0);
            }
            int picked = StoryRules.pick(weights, level.random.nextDouble());
            if (picked < 0) continue;
            owed = start(level, data, all.get(picked), giver, null, StoryWeb.Gate.WEB) != null;
            if (!owed) return; // one at a time
        }
    }

    /** A grown-up of a village where nothing is going on, or null. */
    static Mob giverNear(ServerLevel level, StorySavedData data, ServerPlayer p, double range) {
        List<Mob> people = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range), m -> m.isAlive() && McaBridge.isMcaVillagerAdult(m)
            && !GoblinKidnappingService.isRestrainedCaptive(m) && !StoryStage.tagged(m) && m.getTarget()==null && !recentlyHurt(m));
        while (!people.isEmpty()) {
            Mob m = people.remove(level.random.nextInt(people.size()));
            McaHome home = McaHome.of(m);
            if (home != null && !data.busy(home.id())) return m;
        }
        return null;
    }

    /** Null when the story has begun, otherwise why not. */
    static String start(ServerLevel level, StorySavedData data, StoryScript s, Mob giver) {
        return start(level,data,s,giver,null,StoryWeb.Gate.TEST);
    }
    /** Somebody asked this villager for it; the web has already said yes. */
    static String begin(ServerLevel level, StorySavedData data, StoryScript s, Mob giver) { return start(level, data, s, giver, null, StoryWeb.Gate.WEB); }
    private static String start(ServerLevel level, StorySavedData data, StoryScript s, Mob giver, UUID nativeVictim, StoryWeb.Gate gate) {
        McaHome home = McaHome.of(giver);
        if (!QuestsLink.ready()) return "MCA: Quests 2.0.6 is not there, see the server log";
        if (home == null) return "this villager has no home village";
        if (data.busy(home.id())) return "something is already going on in " + home.name();
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "nothing dangerous can happen on peaceful";
        if (!StoryStage.known(s)) return "this story needs Tensura";
        BlockPos camp = StoryStage.site(level, home, s.site());
        if (camp == null) return "there is no open ground around " + home.name();
        RandomSource dice = level.random;
        MissingPersonData missing = s.captive() == null ? null : GoblinSocietySavedData.get(level).missingNear(home.center(), 256);
        StoryRecord r = new StoryRecord(UUID.randomUUID(), s.id(), home.id(), home.name(), home.center(), camp,
            StoryRules.direction(camp.getX() - giver.getX(), camp.getZ() - giver.getZ()), giver.getUUID(), giver.getName().getString(), one(s.leader().names(), dice),
            missing != null ? missing.name() : s.captive() == null ? "" : one(s.captive().names(), dice), missing == null ? "" : missing.villagerUuid());
        r.step = s.start();
        r.gate = gate;
        r.late = level.getGameTime() + StoryRules.DAY;
        r.circumstance = QuestsLink.open(level, s.circumstance(), s.category(), r.village, r.giver, (s.daysToFinish() + 3L) * StoryRules.DAY, nativeVictim==null?"story/"+r.id:"story/native/"+nativeVictim);
        if (r.circumstance == null) return "MCA: Quests did not take it; emergent stories may be off, or too much is going on already";
        data.add(r);
        TensuraHearthwrightMod.LOGGER.info("[Stories] {} begins in {}: {} asks, the camp is at {}", s.id(), r.villageName, r.giverName, camp);
        return null;
    }

    private static String one(List<String> names, RandomSource dice) { return names.get(dice.nextInt(names.size())); }

    /** The villager runs up to the next player who hasn't heard it yet and says what it is about. Nobody asks a player they can't stand. */
    private static void call(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s) {
        if (!r.offered) {
            r.offered = QuestsLink.offered(level.getServer(), r.circumstance, s.quest());
            if (!r.offered && ++r.calling > 180) { // the village's list of offers is full
                owed = true;
                end(level, data, r, s, "not_offered");
            }
            if (!r.offered) return;
            r.calling = 0;
            if (!r.announced) StoryWeb.began(level, r, s);
            r.announced = true;
        }
        if (!data.live().contains(r) || StoryBoard.tick(level, data, r, s)) return;
        Mob giver = StoryStage.mob(level, r.giver);
        if (giver == null || giver.getTarget()!=null || recentlyHurt(giver)) return;
        ServerPlayer next = null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || r.told.contains(p.getUUID()) || p.distanceToSqr(giver) > CALL * CALL) continue;
            if (McaBridge.getHearts(giver, p) < -20 || data.of(p.getUUID(), r.story) != null || !StoryWeb.mayTake(p, r.gate, r.story) || !safeWitness(level,p)) continue;
            if (next == null || p.distanceToSqr(giver) < next.distanceToSqr(giver)) next = p;
        }
        if (next == null) return;
        if (giver.isSleeping()) giver.stopSleeping();
        giver.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(next, true));
        giver.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new EntityTracker(next, false), 0.8f, 2));
        if (giver.distanceToSqr(next) > 36 && ++r.calling < 12) return; // still on the way; after a while it is called across the street
        r.calling = 0;
        r.told.add(next.getUUID());
        data.setDirty();
        Component listen = StoryText.ours("listen").withStyle(st -> st.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/hearthwright_story listen " + r.id))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, StoryText.ours("listen.hint", r.giverName))));
        next.sendSystemMessage(StoryWeb.label(r.story).append(" ").append(StoryText.said(r.giverName, StoryText.of(s.line("hook"), s, r, next.getGameProfile().getName())).append(" ").append(listen)));
    }

    /** Opens the villager's quest window with only this story in it. */
    static boolean listen(ServerPlayer p, StoryRecord r) {
        StoryScript s = StoryCatalog.get(r.story);
        Mob giver = StoryStage.mob(p.serverLevel(), r.giver);
        if (s == null || giver == null || r.phase != Phase.OFFERED || !r.offered) {
            p.displayClientMessage(StoryText.ours("too_late"), true);
            return false;
        }
        if (p.distanceToSqr(giver) > 64 || !safeWitness(p.serverLevel(),p) || giver.getTarget()!=null || recentlyHurt(giver) || !QuestsLink.showOffer(p, giver, s.quest())) {
            p.displayClientMessage(StoryText.ours("too_far", r.giverName), true);
            return false;
        }
        r.listened.add(p.getUUID());
        r.told.add(p.getUUID());
        StorySavedData.get(p.serverLevel()).setDirty();
        return true;
    }
}
