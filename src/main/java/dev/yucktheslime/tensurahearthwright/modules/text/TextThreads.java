package dev.yucktheslime.tensurahearthwright.modules.text;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who wrote what to whom, kept with the world. Each player has his own messages with everybody he writes to. */
public final class TextThreads extends SavedData {
    public static final int KEPT = 40, PEOPLE = 64;

    public enum Delivery {
        DELIVERED, SENDING, FAILED_UNAVAILABLE, FAILED_ERROR, FAILED_TIMEOUT;
        public boolean failed() { return this == FAILED_UNAVAILABLE || this == FAILED_ERROR || this == FAILED_TIMEOUT; }
    }

    public record Line(boolean mine, Component text, long day, Delivery delivery, UUID request) {
        /** Native Social Expansion messages and existing integrations remain delivered by default. */
        public Line(boolean mine, Component text, long day) { this(mine, text, day, Delivery.DELIVERED, null); }
        public Line withDelivery(Delivery next) { return new Line(mine, text, day, next, request); }
    }

    public static final class Thread {
        public String name = "";
        long last;
        public final List<Line> lines = new ArrayList<>();
    }

    private final Map<UUID, Map<UUID, Thread>> all = new HashMap<>();

    public static TextThreads get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(TextThreads::new, TextThreads::load), "hearthwright_texts");
    }

    /** Never null; an empty one is not kept. */
    public Thread of(UUID player, UUID contact) {
        Thread t = all.getOrDefault(player, Map.of()).get(contact);
        return t == null ? new Thread() : t;
    }

    public Thread add(UUID player, UUID contact, String name, Line line, long now) {
        Map<UUID, Thread> mine = all.computeIfAbsent(player, p -> new HashMap<>());
        Thread t = mine.computeIfAbsent(contact, c -> new Thread());
        if (!name.isBlank()) t.name = name;
        t.last = now;
        t.lines.add(line);
        while (t.lines.size() > KEPT) t.lines.removeFirst();
        while (mine.size() > PEOPLE) mine.remove(mine.entrySet().stream().filter(e -> !e.getKey().equals(contact)).min(java.util.Comparator.comparingLong(e -> e.getValue().last)).orElseThrow().getKey());
        setDirty();
        return t;
    }

    /** Update this very outgoing message, not an extra fake incoming line. */
    public boolean updateDelivery(UUID player, UUID contact, UUID request, Delivery delivery) {
        if (request == null) return false;
        Thread t = all.getOrDefault(player, Map.of()).get(contact);
        if (t == null) return false;
        for (int i = 0; i < t.lines.size(); i++) {
            Line line = t.lines.get(i);
            if (line.mine && line.delivery == Delivery.SENDING && request.equals(line.request)) {
                t.lines.set(i, line.withDelivery(delivery));
                setDirty();
                return true;
            }
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag threads = new ListTag();
        all.forEach((player, mine) -> mine.forEach((contact, t) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("player", player);
            one.putUUID("contact", contact);
            one.putString("name", t.name);
            one.putLong("last", t.last);
            ListTag lines = new ListTag();
            for (Line l : t.lines) {
                CompoundTag c = new CompoundTag();
                c.putBoolean("mine", l.mine);
                c.putString("text", Component.Serializer.toJson(l.text, registries));
                c.putLong("day", l.day);
                c.putString("delivery", l.delivery.name());
                if (l.request != null) c.putUUID("request", l.request);
                lines.add(c);
            }
            one.put("lines", lines);
            threads.add(one);
        }));
        tag.put("threads", threads);
        return tag;
    }

    public static TextThreads load(CompoundTag tag, HolderLookup.Provider registries) {
        TextThreads data = new TextThreads();
        for (Tag raw : tag.getList("threads", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) raw;
            if (!one.hasUUID("player") || !one.hasUUID("contact")) continue;
            Thread t = new Thread();
            t.name = one.getString("name");
            t.last = one.getLong("last");
            for (Tag line : one.getList("lines", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) line;
                try {
                    Component text = Component.Serializer.fromJson(c.getString("text"), registries);
                    // Old worlds have no delivery marker. A server restart cannot promise a pending reply.
                    Delivery delivery = Delivery.DELIVERED;
                    if (c.contains("delivery", Tag.TAG_STRING)) {
                        try { delivery = Delivery.valueOf(c.getString("delivery")); } catch (IllegalArgumentException ignored) {}
                    }
                    if (delivery == Delivery.SENDING) delivery = Delivery.FAILED_TIMEOUT;
                    UUID request = c.hasUUID("request") ? c.getUUID("request") : null;
                    if (text != null) t.lines.add(new Line(c.getBoolean("mine"), text, c.getLong("day"), delivery, request));
                } catch (RuntimeException e) { /* one broken line costs only itself */ }
            }
            data.all.computeIfAbsent(one.getUUID("player"), p -> new HashMap<>()).put(one.getUUID("contact"), t);
        }
        return data;
    }
}
