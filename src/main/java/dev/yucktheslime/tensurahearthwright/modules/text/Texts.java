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
import java.util.Map;
import java.util.WeakHashMap;
import java.util.HashMap;
import net.minecraft.server.MinecraftServer;
import static dev.yucktheslime.tensurahearthwright.modules.text.TextThreads.Delivery;

/**
 * Text messages for MCA Social Expansion. That mod decides who can be written to, what can be said, how long it takes and what is answered; it only
 * drops the answer into the chat, where MCA: Conversations turns it into a bubble over a head that may be far away. This listens while an answer is
 * being given, keeps it with what was said, and shows both in one window. Nothing of that mod is changed, and without Social Expansion nothing here happens. Typed lines can be composed even when the optional provider is not available.
 */
public final class Texts {
    /** What is being answered right now. Everything here runs on the server thread. */
    private static final class Now {
        final ServerPlayer player;
        final String action;
        final int device, tick;
        final TextContact before;
        UUID contact;
        final List<Component> heard = new ArrayList<>();

        Now(ServerPlayer player, UUID contact, String action, int device) {
            this.player = player;
            this.contact = contact;
            this.action = action;
            this.device = device;
            this.tick = player.server.getTickCount();
            this.before = contact!=null&&List.of("chismear","preguntar_dia","contar_anecdota").contains(action)?about(player,contact):null;
        }
    }

    private static Now now;
    private static volatile TextBrain brain;
    private record Pair(UUID player, UUID contact) {}
    // Server lifecycle owns this state; never persist transient requests or provider selections.
    private static final Map<MinecraftServer, Map<Pair, TextMode.Session>> MODES = new WeakHashMap<>();
    private static TextMode.Session mode(ServerPlayer player, UUID contact) {
        return MODES.computeIfAbsent(player.server, s -> new HashMap<>())
            .computeIfAbsent(new Pair(player.getUUID(), contact), key -> new TextMode.Session());
    }
    private static TextMode.Session existingMode(ServerPlayer player, UUID contact) {
        return MODES.getOrDefault(player.server, Map.of()).get(new Pair(player.getUUID(), contact));
    }
    private static TextMode.Status ready(TextBrain provider, ServerPlayer player, UUID contact) {
        if (provider == null) return TextMode.Status.UNAVAILABLE;
        try { return provider.ready(player, contact) ? TextMode.Status.READY : TextMode.Status.UNAVAILABLE; }
        catch (RuntimeException | LinkageError e) {
            TensuraHearthwrightMod.LOGGER.warn("[Texts] Optional provider readiness failed; generic messages remain available: {}", e.toString());
            return TextMode.Status.ERROR;
        }
    }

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

    public static void end() { end(false); }

    public static void end(boolean accepted) {
        Now was = now;
        now = null;
        if (was == null || was.contact == null || was.heard.isEmpty()) return;
        String name = name(was.player, was.contact, was.heard.getFirst());
        if (!was.action.isEmpty()) add(was.player, was.contact, name, true, said(was.action, was.device));
        for (Component message : was.heard) add(was.player, was.contact, name, false, words(message, was.action.isEmpty()));
        // The native reply and its relationship outcome remain untouched. An optional local
        // observation augments a successful, relevant Generic action; it never calls a provider.
        TextContact after=accepted&&was.before!=null?about(was.player,was.contact):null;
        // perform=true merely means the native action completed, not that it received a positive answer.
        // Require an actual positive native affinity change to avoid speaking after refusals/cooldowns.
        if(after!=null&&after.friendship()>was.before.friendship()){
            String local=dev.yucktheslime.tensurahearthwright.api.WorldAwareness.genericReply(was.player,was.contact,was.action);
            if(!local.isBlank())add(was.player,was.contact,name,false,Component.literal(local));
        }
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
        add(player, contact, name, mine, text, Delivery.DELIVERED, null);
    }
    private static void add(ServerPlayer player, UUID contact, String name, boolean mine, Component text, Delivery delivery, UUID request) {
        ServerLevel world = player.server.overworld();
        TextThreads.get(player.server).add(player.getUUID(), contact, name, new TextThreads.Line(mine, text, world.getDayTime() / 24000 + 1, delivery, request), world.getGameTime());
    }
    private static void expire(ServerPlayer player, UUID contact, TextMode.Session session) {
        UUID expired = session.expire(player.server.getTickCount());
        if (expired != null) delivery(player, contact, expired, Delivery.FAILED_TIMEOUT);
    }
    private static boolean delivery(ServerPlayer player, UUID contact, UUID token, Delivery delivery) {
        return TextThreads.get(player.server).updateDelivery(player.getUUID(), contact, token, delivery);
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
        TextMode.Session session = existingMode(player, contact);
        if (session != null) expire(player, contact, session);
        TextMode.Status status = session == null ? TextMode.Status.UNAVAILABLE : session.status();
        PacketDistributor.sendToPlayer(player, new TextThreadPayload(contact, t.name, device, status.offersTyping(), asked, List.copyOf(t.lines), status));
    }

    /** Backward-compatible API for existing callers. */
    public static void asked(ServerPlayer player, UUID contact, String typed) {
        asked(player, contact, typed, typed.isBlank() ? TextMode.Request.OPEN : TextMode.Request.TYPED);
    }

    /** Generic and TOI share the original Social Expansion contact authorization and conversation history. */
    public static void asked(ServerPlayer player, UUID contact, String typed, TextMode.Request request) {
        if (player == null || contact == null || typed == null || request == null || typed.length() > TextThreadPayload.Ask.LONGEST) return;
        // A fabricated UUID must not create provider sessions, call the add-on or bypass its NPC contact rules.
        TextContact permitted = about(player, contact);
        if (permitted == null) { send(player, contact, -1, true); return; }
        TextMode.Session session = mode(player, contact);
        expire(player, contact, session);
        TextBrain provider = brain != null ? brain : ToiTextBrain.available();
        switch (request) {
            case GENERIC -> session.genericMode(); // no optional provider call
            case OPEN -> {
                // Opening the screen never probes an external provider.
                if (!session.opened()) session.providerMode(provider == null ? TextMode.Status.UNAVAILABLE : TextMode.Status.READY);
            }
            case TOI -> session.providerMode(provider == null ? TextMode.Status.UNAVAILABLE : TextMode.Status.READY);
            case POLL -> { /* expiry is applied above, no readiness re-query or provider call */ }
            case TYPED -> {
                String text = typed.strip();
                if (session.generic() || text.isEmpty() || session.pending() != null) break;
                // Quarantine an outstanding legacy callback rather than attach it to a newer line.
                TextMode.Status readiness = session.awaitingLegacy() ? TextMode.Status.TIMEOUT : ready(provider, player, contact);
                session.providerMode(readiness);
                UUID token = session.begin(player.server.getTickCount(), provider == null ? TextMode.TIMEOUT_TICKS : provider.timeoutTicks(), provider != null && provider.requestCorrelated());
                if (token == null) {
                    Delivery reason = readiness == TextMode.Status.ERROR ? Delivery.FAILED_ERROR :
                        readiness == TextMode.Status.TIMEOUT ? Delivery.FAILED_TIMEOUT : Delivery.FAILED_UNAVAILABLE;
                    add(player, contact, permitted.name(), true, Component.literal(text), reason, UUID.randomUUID());
                    break;
                }
                add(player, contact, permitted.name(), true, Component.literal(text), Delivery.SENDING, token);
                try {
                    if (!provider.typed(player, contact, text, token) && session.failed(token, false))
                        delivery(player, contact, token, Delivery.FAILED_ERROR);
                } catch (RuntimeException | LinkageError e) {
                    if (session.failed(token, true)) delivery(player, contact, token, Delivery.FAILED_ERROR);
                    TensuraHearthwrightMod.LOGGER.warn("[Texts] Optional provider message failed; use generic messages: {}", e.toString());
                }
            }
        }
        send(player, contact, -1, true);
    }

    /** Legacy TOI callback. Answers are accepted only for an outstanding message. */
    public static void reply(ServerPlayer player, UUID contact, String name, String text) {
        reply(player, contact, null, name, text);
    }

    /** Correlated TOI callback: ignore duplicate, late, cancelled or unsolicited replies. */
    public static void reply(ServerPlayer player, UUID contact, UUID request, String name, String text) {
        if (player == null || contact == null || text == null || text.isBlank()) return;
        if (!player.server.isSameThread()) {
            player.server.execute(() -> reply(player, contact, request, name, text));
            return;
        }
        deliver(player, contact, request, name, text);
    }

    /** Server-thread callback for token-aware providers. False means stale/unaccepted. */
    public static boolean deliver(ServerPlayer player, UUID contact, UUID request, String name, String text) {
        if (player == null || !player.server.isSameThread() || player.server.getPlayerList().getPlayer(player.getUUID()) != player || text == null || text.isBlank()) return false;
        TextMode.Session session = existingMode(player, contact);
        if (session == null) return false;
        expire(player, contact, session);
        UUID token = session.pending();
        if (!session.accept(request)) return false;
        TextContact permitted = about(player, contact);
        if (permitted == null) { delivery(player, contact, token, Delivery.FAILED_UNAVAILABLE); return false; }
        if (!delivery(player, contact, token, Delivery.DELIVERED)) return false;
        add(player, contact, name == null || name.isBlank() ? permitted.name() : name, false, Component.literal(text.length() > 600 ? text.substring(0, 600) : text));
        send(player, contact, -1, false);
        return true;
    }

    public static boolean isPending(ServerPlayer player, UUID contact, UUID token) {
        if (player.server.getPlayerList().getPlayer(player.getUUID()) != player) return false;
        TextMode.Session session = existingMode(player, contact);
        if (session == null) return false;
        expire(player, contact, session);
        return token != null && token.equals(session.pending());
    }

    public static void fail(ServerPlayer player, UUID contact, UUID token) {
        if (!isPending(player, contact, token)) return;
        TextMode.Session session = existingMode(player, contact);
        if (session.failed(token, false)) {
            delivery(player, contact, token, Delivery.FAILED_ERROR);
            send(player, contact, -1, false);
        }
    }
}
