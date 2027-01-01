package dev.yucktheslime.tensurahearthwright.modules.boss.mercy;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk;
import dev.yucktheslime.tensurahearthwright.modules.family.BossFamily;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Talking with somebody who yielded, in the window that looks like MCA Conversations, with two of its tabs: Conversation for small talk and
 * Relationships for what becomes of him. Only whoever beat him, or whom he follows, sees that he can be asked to join or to leave.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class YieldTalk {
    private static final String PREFIX = "yield:";
    private static final double REACH = 8;

    private YieldTalk() {}

    private static boolean ready(ServerPlayer p, Entity e) {
        return e != null && e.isAlive() && BossYield.yielded(e) && !p.isSpectator() && e.level() == p.level() && p.distanceToSqr(e) <= REACH * REACH;
    }

    /** An empty hand talks; sneaking leaves the click to his own mod. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty()) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || !BossYield.yielded(event.getTarget())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        open(p, (Mob) event.getTarget());
    }

    public static void open(ServerPlayer p, Mob e) {
        if (!ready(p, e)) return;
        e.getNavigation().stop();
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
        say(p, e, p.getUUID().equals(BossYield.owner(e)) ? "friend" : decides(p, e) ? "hello" : "stranger", "talk");
    }

    /** Whoever he follows decides; before that, whoever beat him. */
    private static boolean decides(ServerPlayer p, Entity e) {
        return p.getUUID().equals(BossYield.owner(e) != null ? BossYield.owner(e) : BossYield.winner(e));
    }

    private static void say(ServerPlayer p, Mob e, String node, String tab) {
        say(p, e, node, tab, BossYield.text(BossYield.who(e) + "." + node, p.getGameProfile().getName()));
    }

    private static void say(ServerPlayer p, Mob e, String node, String tab, Component line) {
        List<Answer> answers = new ArrayList<>();
        answers.add(new Answer("tab:talk", BossYield.text("tab.talk"), BossYield.text("tab.talk.hint")));
        if (decides(p, e)) answers.add(new Answer("tab:bond", BossYield.text("tab.bond"), BossYield.text("tab.bond.hint")));
        if (tab.equals("bond") && node.equals("sure")) {
            answers.add(answer("go"));
            answers.add(answer("stay"));
        } else if (tab.equals("bond")) {
            if (BossYield.owner(e) == null) answers.add(answer("join"));
            else answers.add(answer(BossYield.waits(e) ? "follow" : "wait"));
            BossFamily.add(answers,p,e);
            answers.add(answer("leave"));
            answers.add(answer("bye"));
        } else {
            SmallTalk.add(answers, BossYield.who(e), e);
            if (!node.equals("praise")) answers.add(answer("praise"));
            if (!node.equals("why")) answers.add(answer("why"));
            if (!node.equals("home")) answers.add(answer("home"));
            answers.add(answer("bye"));
        }
        PacketDistributor.sendToPlayer(p, new StoryTalkPayload(PREFIX + e.getId(), tab + "/" + node, e.getId(), e.getDisplayName(),
            line, answers));
    }

    private static Answer answer(String id) { return new Answer(id, BossYield.text("answer." + id), BossYield.text("answer." + id + ".hint")); }

    /** True when the answer was meant for one of them. Everything is checked again; the client only sends a wish. */
    public static boolean answer(ServerPlayer p, String story, String choice) {
        if (!story.startsWith(PREFIX)) return false;
        Entity who;
        try { who = p.level().getEntity(Integer.parseInt(story.substring(PREFIX.length()))); }
        catch (NumberFormatException x) { return true; }
        if (choice.isEmpty()) return true; // the window was closed
        if (choice.equals("bye") || !ready(p, who)) { close(p); return true; }
        Mob e = (Mob) who;
        boolean mine = decides(p, e);
        Component family=BossFamily.answer(p,e,choice);
        if(family!=null){say(p,e,"family","bond",family);return true;}
        switch (choice) {
            case "tab:talk" -> say(p, e, "talk", "talk");
            case "praise", "why", "home" -> say(p, e, choice, "talk");
            case "tab:bond" -> say(p, e, mine ? "next" : "stranger", mine ? "bond" : "talk");
            case "join" -> { if (mine && BossYield.owner(e) == null) say(p, e, BossYield.join(p, e) ? "joined" : "full", "bond"); else close(p); }
            case "wait", "follow" -> {
                if (!mine || BossYield.owner(e) == null) { close(p); return true; }
                BossYield.hold(e, choice.equals("wait"));
                say(p, e, choice.equals("wait") ? "waiting" : "following", "bond");
            }
            case "leave" -> { if (mine) say(p, e, "sure", "bond"); else close(p); }
            case "stay" -> say(p, e, mine ? "next" : "stranger", mine ? "bond" : "talk");
            case "go" -> {
                close(p);
                if (!mine) return true;
                BossYield.speak(p, e, "farewell");
                BossYield.leave(p, e);
            }
            default -> {
                Component line = SmallTalk.reply(BossYield.who(e), e, choice, p.getGameProfile().getName());
                if (line == null) close(p); else say(p, e, choice, "talk", line);
            }
        }
        return true;
    }

    private static void close(ServerPlayer p) { PacketDistributor.sendToPlayer(p, StoryTalkPayload.CLOSE); }
}
