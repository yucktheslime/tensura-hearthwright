package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.network.StoryBoardPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The world quests and side quests in the Quests tab of MCA Conversations: a player asks a villager for one instead of waiting until somebody calls.
 * The villager tells it in our talk window, and "I'll do it" takes it. The same rules hold as for a story that comes by itself.
 */
public final class StoryBoard {
    /** OPEN: can be told now. LATER: only at another time of day. BUSY: something else is going on in this village. TAKEN: the player has it. LOCKED, DONE, LOST: as in the web. */
    public enum State { OPEN, LATER, BUSY, TAKEN, LOCKED, DONE, LOST }
    private static final String PREFIX = "board:";
    /** So long a story waits for "yes" or "no" before it is offered to everybody. */
    private static final long PATIENCE = 1200;

    private StoryBoard() {}

    /** The villager this is about, when the player stands in front of them. */
    private static Mob facing(ServerPlayer p, UUID villager) {
        return p.isAlive() && !p.isSpectator() && p.serverLevel().getEntity(villager) instanceof Mob m && m.isAlive() && McaBridge.isMcaVillagerAdult(m) && m.distanceToSqr(p) <= 100 ? m : null;
    }

    /** From the client, so everything is checked again. */
    public static void asked(ServerPlayer p, UUID villager, String story) {
        Mob giver = facing(p, villager);
        if (giver == null) return;
        try {
            if (story.isEmpty()) PacketDistributor.sendToPlayer(p, new StoryBoardPayload(villager, rows(p, giver)));
            else tell(p, giver, story);
        } catch (IllegalStateException ex) { // what goes wrong inside MCA: Quests must not reach the game through a click
            TensuraHearthwrightMod.LOGGER.error("[Stories] {} could not be told", story, ex);
        }
    }

    static List<StoryBoardPayload.Row> rows(ServerPlayer p, Mob giver) {
        List<StoryBoardPayload.Row> out = new ArrayList<>();
        if (!QuestsLink.ready()) return out;
        for (StoryScript s : StoryCatalog.all()) out.add(new StoryBoardPayload.Row(s.id(), s.title(), s.title().replaceAll("\\.title$", ".notice"),
            StoryWeb.rules().of(s.id()).scope() == StoryWebRules.Scope.WORLD, state(p, giver, s).ordinal()));
        return out;
    }

    static State state(ServerPlayer p, Mob giver, StoryScript s) {
        ServerLevel level = p.serverLevel();
        StorySavedData data = StorySavedData.get(level);
        if (data.of(p.getUUID(), s.id()) != null || QuestsLink.held(p, s.quest()) != null) return State.TAKEN;
        switch (StoryWeb.state(p, s.id())) {
            case LOCKED -> { return State.LOCKED; }
            case DONE -> { return State.DONE; }
            case CLOSED, FAILED -> { return State.LOST; }
            default -> {}
        }
        if (!StoryStage.known(s)) return State.LOCKED;
        StoryRecord asking = data.offeredBy(giver);
        if (asking != null && asking.story.equals(s.id())) return State.OPEN;
        McaHome home = McaHome.of(giver);
        if (asking != null || home == null || data.busy(home.id()) || level != level.getServer().overworld()) return State.BUSY;
        return StoryRules.mayStart(s.when().time(), level.getDayTime()) ? State.OPEN : State.LATER;
    }

    /** Begins the story with this villager, or takes up the one they are already asking about, and lets them tell it. */
    static boolean tell(ServerPlayer p, Mob giver, String story) {
        StoryScript s = StoryCatalog.get(story);
        ServerLevel level = p.serverLevel();
        StorySavedData data = StorySavedData.get(level);
        if (s == null || state(p, giver, s) != State.OPEN) return no(p, "board.closed");
        if (McaBridge.getHearts(giver, p) < -20) return no(p, "board.dislike", giver.getName());
        StoryRecord r = data.offeredBy(giver);
        if (r == null) {
            String why = StoryDirector.begin(level, data, s, giver);
            r = data.offeredBy(giver);
            if (why != null || r == null) {
                TensuraHearthwrightMod.LOGGER.info("[Stories] {} could not begin when asked: {}", story, why);
                return no(p, "board.no_place");
            }
        }
        r.told.add(p.getUUID());
        r.asking = p.getUUID();
        r.patience = level.getGameTime() + PATIENCE;
        data.setDirty();
        giver.getNavigation().stop();
        say(p, r, s, giver, "offer", List.of(answer("take"), answer("not_now")));
        return true;
    }

    private static boolean no(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(StoryText.ours(key, args).withStyle(ChatFormatting.GRAY), false);
        return false;
    }

    private static StoryTalkPayload.Answer answer(String id) { return new StoryTalkPayload.Answer(id, StoryText.ours("board." + id), StoryText.ours("board." + id + ".hint")); }

    private static void say(ServerPlayer p, StoryRecord r, StoryScript s, Mob giver, String line, List<StoryTalkPayload.Answer> answers) {
        PacketDistributor.sendToPlayer(p, new StoryTalkPayload(PREFIX + r.id, line, giver.getId(), Component.literal(r.giverName),
            StoryText.of(s.line(line), s, r, p.getGameProfile().getName()), answers));
    }

    /** True when the answer was about one of these. */
    public static boolean answer(ServerPlayer p, String story, String choice) {
        if (!story.startsWith(PREFIX)) return false;
        ServerLevel level = p.serverLevel();
        StorySavedData data = StorySavedData.get(level);
        StoryRecord r;
        try { r = data.find(UUID.fromString(story.substring(PREFIX.length()))); }
        catch (IllegalArgumentException x) { return true; }
        StoryScript s = r == null ? null : StoryCatalog.get(r.story);
        if (s == null || r.phase != StoryRules.Phase.OFFERED || !p.getUUID().equals(r.asking) || r.wanted) return true;
        Mob giver = facing(p, r.giver);
        if (choice.equals("take") && giver != null) {
            r.wanted = true;
            r.patience = level.getGameTime() + PATIENCE;
            say(p, r, s, giver, "accept", List.of());
            return true;
        }
        if (giver != null && choice.equals("not_now")) say(p, r, s, giver, "decline", List.of());
        r.told.clear(); // nobody else has heard of it, so it may come again at once
        StoryDirector.end(level, data, r, s, "not_now");
        return true;
    }

    /** While somebody is being asked, nobody else is called. Takes the quest as soon as MCA: Quests knows it. True: the usual calling has to wait. */
    static boolean tick(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s) {
        if (r.asking == null) return false;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(r.asking);
        if (p == null || level.getGameTime() > r.patience) {
            r.asking = null;
            r.wanted = false;
            return false;
        }
        if (r.wanted && r.offered) {
            r.wanted = false;
            r.asking = null;
            if (QuestsLink.accept(p, r.circumstance, s.quest())) p.sendSystemMessage(StoryText.ours("board.taken", Component.translatable(s.title())).withStyle(ChatFormatting.GREEN));
            else {
                no(p, "board.refused");
                r.told.clear();
                StoryDirector.end(level, data, r, s, "not_taken");
            }
        }
        return true;
    }
}
