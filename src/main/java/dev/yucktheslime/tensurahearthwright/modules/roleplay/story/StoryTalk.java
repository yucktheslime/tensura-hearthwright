package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Choice;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Cost;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Needs;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Party;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Step;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Talking with the leader: the window, the answers and what they cost. The server decides everything, the window only shows it. */
final class StoryTalk {
    private static final double REACH = 10;
    private record Pick(UUID player, String story, String choice) {}
    /** The answer being given at this moment. It has been checked and can be paid for. */
    private static Pick picking;
    private static final Map<MinecraftServer, ClickWindow> clicks = new WeakHashMap<>();
    private static final class ClickWindow {
        long tick = Long.MIN_VALUE;
        final Set<UUID> players = new HashSet<>();
    }

    private static boolean duplicateClick(ServerPlayer p) {
        MinecraftServer server = p.serverLevel().getServer();
        long tick = server.overworld().getGameTime();
        synchronized (clicks) {
            ClickWindow window = clicks.computeIfAbsent(server, ignored -> new ClickWindow());
            if (window.tick != tick) {
                window.tick = tick;
                window.players.clear();
            }
            return !window.players.add(p.getUUID());
        }
    }

    private StoryTalk() {}

    /** For story_talk in the quest file: answers that cost or need something only through our window, the others also from the quest log, face to face. */
    static boolean mayAnswer(ServerPlayer p, String story, String choice) {
        if (p == null) return false;
        if (picking != null && picking.equals(new Pick(p.getUUID(), story, choice))) return true;
        StoryRecord r = StorySavedData.get(p.serverLevel()).of(p.getUUID(), story);
        StoryScript s = StoryCatalog.get(story);
        Step step = r == null || s == null ? null : s.steps().get(r.step);
        return step != null && step.choice(choice) != null && step.choice(choice).free() && facing(p, r) != null;
    }

    /** The leader, when he stands in front of this player and is still talking. */
    private static Mob facing(ServerPlayer p, StoryRecord r) {
        Mob leader = r.party == Party.WAIT && p.isAlive() ? StoryStage.mob(p.serverLevel(), r.leader) : null;
        return leader != null && leader.distanceToSqr(p) <= REACH * REACH ? leader : null;
    }

    // ---- clicks ----

    /** Somebody right-clicked somebody from the camp. One click can arrive as two events. */
    static void click(ServerPlayer p, StoryRecord r, Entity who) {
        if (duplicateClick(p)) return;
        StoryScript s = StoryCatalog.get(r.story);
        if (s == null) return;
        String me = p.getGameProfile().getName();
        if (who.getUUID().equals(r.captive)) {
            p.sendSystemMessage(StoryText.said(r.captiveName, StoryText.of(s.captive().held(), s, r, me)));
        } else if (r.party == Party.WAIT && !p.getUUID().equals(r.player)) {
            p.sendSystemMessage(StoryText.said(r.leaderName, StoryText.of(s.line("busy"), s, r, r.playerName)));
        } else if (facing(p, r) != null) {
            Step step = s.steps().get(r.step);
            if (step != null && !step.choices().isEmpty()) show(p, r, s, step, step.line());
            else StoryDirector.again(p, r);
        }
    }

    // ---- the window ----

    private static void show(ServerPlayer p, StoryRecord r, StoryScript s, Step step, String line) {
        Mob leader = StoryStage.mob(p.serverLevel(), r.leader);
        if (leader == null) return;
        List<StoryTalkPayload.Answer> answers = new ArrayList<>();
        for (Choice c : step.choices()) answers.add(new StoryTalkPayload.Answer(c.id(), Component.translatable(c.label()), Component.translatable(c.hint())));
        r.talking = true;
        if (!r.hinted && s.leader().named() != null) p.sendSystemMessage(StoryText.ours("nameable", r.leaderName, Component.keybind("tensura.keybinding.name")).withStyle(ChatFormatting.DARK_AQUA));
        r.hinted = true;
        PacketDistributor.sendToPlayer(p, new StoryTalkPayload(r.story, step.id(), leader.getId(), Component.literal(r.leaderName), StoryText.of(line, s, r, r.playerName), answers));
    }

    static void end(ServerPlayer p, StoryRecord r) {
        if (r.talking) PacketDistributor.sendToPlayer(p, StoryTalkPayload.CLOSE);
        r.talking = false;
    }

    /** After every step of the quest: the leader's next words, in the window if it is open, otherwise called out. */
    static void follow(ServerLevel level, StoryRecord r, StoryScript s, Step step, ServerPlayer p) {
        boolean window = r.talking && step.line() != null && step.party() != Party.FIGHT && step.party() != Party.DUEL;
        if (window) {
            show(p, r, s, step, step.line());
            r.talking = !step.ending();
            return;
        }
        end(p, r);
        if (step.line() == null || step.party() == Party.DUEL) return; // a duel is announced when it starts
        StoryStage.shout(level, s, r, step.line());
        if (p.level() != level) p.sendSystemMessage(StoryText.said(r.leaderName, StoryText.of(step.line(), s, r, r.playerName))); // he is with the Star-King, and hears it there
        if (!step.choices().isEmpty()) p.sendSystemMessage(StoryText.ours("answer", r.leaderName).withStyle(ChatFormatting.GRAY));
    }

    /** From the window. An empty choice means it was closed. */
    static void answer(ServerPlayer p, String story, String at, String choice) {
        ServerLevel level = p.serverLevel();
        StorySavedData data = StorySavedData.get(level);
        StoryRecord r = data.of(p.getUUID(), story);
        StoryScript s = StoryCatalog.get(story);
        if (r == null || s == null) return;
        if (choice.isEmpty()) {
            r.talking = false;
            return;
        }
        Step step = s.steps().get(r.step);
        Choice c = step == null || !r.step.equals(at) ? null : step.choice(choice);
        if (c == null || facing(p, r) == null) {
            end(p, r);
            p.displayClientMessage(StoryText.ours("not_now"), true);
        } else if (!meets(p, r, c.needs())) {
            StoryDirector.provoke(level, r, p); // the bluff is called
        } else if (!has(p, c.price())) {
            show(p, r, s, step, s.line("poor"));
        } else {
            String no;
            picking = new Pick(p.getUUID(), story, choice);
            try {
                no = QuestsLink.choose(p, s.quest(), at, choice);
            } finally {
                picking = null;
            }
            if (no != null) {
                TensuraHearthwrightMod.LOGGER.info("[Stories] {}: MCA: Quests refused '{}' at '{}' ({})", story, choice, at, no);
                end(p, r);
                p.displayClientMessage(StoryText.ours("not_now"), true);
                return;
            }
            pay(p, c.price());
            StoryDirector.follow(level, data, r, s, p);
        }
    }

    // ---- what an answer needs ----

    private static boolean meets(ServerPlayer p, StoryRecord r, Needs needs) {
        if (needs == Needs.NOTHING) return true;
        Entity giver = p.serverLevel().getEntity(r.giver);
        if (needs == Needs.STRONGER_OR_KNOWN && giver != null && (McaBridge.getHearts(giver, p) >= 40 || McaBridge.getHomeVillageReputation(giver, p).orElse(0) >= 120)) return true;
        Mob leader = StoryStage.mob(p.serverLevel(), r.leader);
        return leader != null && StoryRules.stronger(TensuraBridge.getEp(p), TensuraBridge.getEp(leader), p.getMaxHealth() + p.getArmorValue(), leader.getMaxHealth());
    }

    private static boolean has(ServerPlayer p, Cost price) {
        if (price == null || p.hasInfiniteMaterials()) return true;
        ItemStack wanted = StoryStage.stack(price.item(), 1);
        return !wanted.isEmpty() && p.getInventory().countItem(wanted.getItem()) >= price.count();
    }

    private static void pay(ServerPlayer p, Cost price) {
        if (price == null || p.hasInfiniteMaterials()) return;
        ItemStack wanted = StoryStage.stack(price.item(), 1);
        ContainerHelper.clearOrCountMatchingItems(p.getInventory(), stack -> stack.is(wanted.getItem()), price.count(), false);
    }
}
