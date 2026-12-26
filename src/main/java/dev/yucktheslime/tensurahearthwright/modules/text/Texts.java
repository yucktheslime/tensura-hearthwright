package dev.yucktheslime.tensurahearthwright.modules.text;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.api.TextBrain;
import dev.yucktheslime.tensurahearthwright.api.TextContact;
import dev.yucktheslime.tensurahearthwright.network.TextThreadPayload;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Text messages for MCA Social Expansion. That mod decides who can be written to, what can be said, how long it takes and what is answered; it only
 * drops the answer into the chat, where MCA: Conversations turns it into a bubble over a head that may be far away. This listens while an answer is
 * being given, keeps it with what was said, and shows both in one window. Nothing of that mod is changed, and without it nothing here happens.
 */
public final class Texts {
    /** What is being answered right now. Everything here runs on the server thread. */
    private static final class Now {
        final ServerPlayer player;
        final String action;
        final int device, tick;
        UUID contact;
        final List<Component> heard = new ArrayList<>();

        Now(ServerPlayer player, UUID contact, String action, int device) {
            this.player = player;
            this.contact = contact;
            this.action = action;
            this.device = device;
            this.tick = player.server.getTickCount();
        }
    }

    private static Now now;
    private static volatile TextBrain brain;

    private Texts() {}

    public static void setBrain(TextBrain who) { brain = who; }

    // ---- listening to the other mod ----

    /** Somebody answers a message, or (without an action) somebody may write first. */
    public static void begin(ServerPlayer player, UUID contact, String action, int device) { now = new Now(player, contact, action, device); }

    /** Now it is known who writes first. */
    public static void from(UUID contact) { if (now != null && now.contact == null) now.contact = contact; }

    public static void heard(ServerPlayer player, Component message) {
        if (now != null && now.player == player && now.tick == player.server.getTickCount() && now.heard.size() < 4) now.heard.add(message);
    }

    public static void end() {
        Now was = now;
        now = null;
        if (was == null || was.contact == null || was.heard.isEmpty()) return;
        String name = name(was.player, was.contact, was.heard.getFirst());
        if (!was.action.isEmpty()) add(was.player, was.contact, name, true, said(was.action, was.device));
        for (Component message : was.heard) add(was.player, was.contact, name, false, words(message, was.action.isEmpty()));
        send(was.player, was.contact, was.device, false);
    }

    /** The message without the name in front: that mod puts what was said after it. */
    public static Component words(Component message, boolean onlyLast) {
        List<Component> parts = message.getSiblings();
        if (parts.isEmpty()) return message;
        if (onlyLast) return parts.getLast();
        MutableComponent all = Component.empty();
        parts.forEach(all::append);
        return all;
    }

    private static String name(ServerPlayer player, UUID contact, Component message) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Entity e = level.getEntity(contact);
            if (e != null) return e.getName().getString();
        }
        String kept = TextThreads.get(player.server).of(player.getUUID(), contact).name;
        return kept.isEmpty() ? front(message.plainCopy().getString()) : kept;
    }

    /** "[Phone] Anna: " is Anna. */
    public static String front(String text) { return text.replaceAll("\u00a7.", "").replaceAll("^\\s*\\[[^\\]]*\\]\\s*", "").replaceAll("\\s*:\\s*$", "").strip(); }

    /** What the player said, in words when we have some, otherwise the other mod's name for it. */
    public static Component said(String action, int device) {
        String own = "text." + TensuraHearthwrightMod.MOD_ID + ".say." + action;
        Language words = Language.getInstance();
        if (words.has(own)) return Component.translatable(own);
        String how = switch (device) { case 1 -> ".letter"; case 2, 3, 4 -> ".crystal"; default -> ".phone"; };
        for (String key : List.of("gui.mcasocial.relationship.action." + action, "gui.mcasocial.relationship.action." + action + how, "gui.mcasocial.humor.action." + action.replaceFirst("^humor_", "")))
            if (words.has(key)) return Component.literal("(").append(Component.translatable(key)).append(")");
        return Component.translatable("text." + TensuraHearthwrightMod.MOD_ID + ".say.something");
    }

    private static void add(ServerPlayer player, UUID contact, String name, boolean mine, Component text) {
        ServerLevel world = player.server.overworld();
        TextThreads.get(player.server).add(player.getUUID(), contact, name, new TextThreads.Line(mine, text, world.getDayTime() / 24000 + 1), world.getGameTime());
    }

    // ---- for the add-on ----

    /** Who this is, or null when the player has no such contact. */
    public static TextContact about(ServerPlayer player, UUID contact) {
        try {
            Object contacts = ((java.util.Optional<?>) Class.forName("com.joelj.mcasocial.social.SocialAccess").getMethod("contacts", net.minecraft.world.entity.player.Player.class).invoke(null, player)).orElse(null);
            Object c = contacts == null ? null : Class.forName("com.joelj.mcasocial.social.ISocialContacts").getMethod("getContact", UUID.class).invoke(contacts, contact);
            if (c == null) return null;
            Class<?> type = c.getClass();
            return new TextContact((String) type.getMethod("getName").invoke(c), (String) type.getMethod("getPersonality").invoke(c), (Integer) type.getMethod("getAffinity").invoke(c),
                (Integer) type.getMethod("getRomance").invoke(c), (Integer) type.getMethod("getTrust").invoke(c), (Boolean) type.getMethod("isMinor").invoke(c),
                (Boolean) type.getMethod("isFamily").invoke(c), (Boolean) type.getMethod("isSpouse").invoke(c));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            TensuraHearthwrightMod.LOGGER.debug("[Texts] nothing is known about {}: {}", contact, e.toString());
            return null;
        }
    }

    /** What the two wrote lately, oldest first. */
    public static List<TextThreads.Line> recent(ServerPlayer player, UUID contact) { return List.copyOf(TextThreads.get(player.server).of(player.getUUID(), contact).lines); }

    // ---- the window ----

    private static void send(ServerPlayer player, UUID contact, int device, boolean asked) {
        TextThreads.Thread t = TextThreads.get(player.server).of(player.getUUID(), contact);
        TextBrain b = brain;
        PacketDistributor.sendToPlayer(player, new TextThreadPayload(contact, t.name, device, b != null && b.ready(player, contact), asked, List.copyOf(t.lines)));
    }

    /** The player opened the window, or typed something himself. */
    public static void asked(ServerPlayer player, UUID contact, String typed) {
        String text = typed.strip();
        TextBrain b = brain;
        if (!text.isEmpty() && b != null && b.ready(player, contact) && about(player, contact) != null) {
            add(player, contact, "", true, Component.literal(text));
            if (!b.typed(player, contact, text)) add(player, contact, "", false, Component.translatable("text." + TensuraHearthwrightMod.MOD_ID + ".silence"));
        }
        send(player, contact, -1, true);
    }

    /** For the add-on: what somebody answers to a typed message. */
    public static void reply(ServerPlayer player, UUID contact, String name, String text) {
        add(player, contact, name, false, Component.literal(text.length() > 600 ? text.substring(0, 600) : text));
        send(player, contact, -1, false);
    }
}
