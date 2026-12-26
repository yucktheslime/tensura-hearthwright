package dev.yucktheslime.tensurahearthwright.client.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryBoard.State;
import dev.yucktheslime.tensurahearthwright.network.StoryBoardPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Three folders in the Quests tab of MCA Conversations: world quests, side quests and the everyday work that MCA: Quests makes up. The tab builds its rows
 * anew for every picture; this only rearranges them (StoryBoardMixin). That mod is reached by reflection and nothing of it is copied. Should it ever look
 * different, its own list stays as it was.
 */
public final class StoryBoardRows {
    private enum Folder { NONE, WORLD, SIDE, EVERYDAY }
    private static final String HOME = "dev.otectus.mcaconversations.client.dialogue.cinematic.", QUESTS = "quests";
    private static StoryBoardPayload known;
    private static UUID villager;
    private static Folder folder = Folder.NONE;
    private static long asked;
    private static boolean broken;

    private StoryBoardRows() {}

    public static void receive(StoryBoardPayload board) { known = board; }

    /** in: what the tab knows about this talk. rows: the finished list, to be changed in place. */
    public static void arrange(Object in, List<Object> rows) {
        if (broken) return;
        List<Object> before = List.copyOf(rows);
        try {
            UUID who = (UUID) in.getClass().getMethod("villagerId").invoke(in);
            if (who == null) return;
            if (!who.equals(villager)) {
                villager = who;
                folder = Folder.NONE;
                known = null;
                asked = 0;
            }
            long now = Util.getMillis();
            if (now - asked > 3000) {
                asked = now;
                PacketDistributor.sendToServer(new StoryBoardPayload.Ask(who, ""));
            }
            if (known == null || !known.villager().equals(who) || known.rows().isEmpty()) return;
            List<Object> out = build(who, before);
            rows.clear();
            rows.addAll(out);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            broken = true;
            rows.clear();
            rows.addAll(before);
            TensuraHearthwrightMod.LOGGER.warn("[Stories] the Quests tab of MCA Conversations is different from 2.1.3, its list stays as it was", ex);
        }
    }

    private static List<Object> build(UUID who, List<Object> before) throws ReflectiveOperationException {
        List<Object> active = new ArrayList<>(), everyday = new ArrayList<>(), out = new ArrayList<>();
        for (Object row : before) {
            String badge = row.getClass().getMethod("badgeKind").invoke(row).toString(), id = (String) row.getClass().getMethod("id").invoke(row);
            if (badge.equals("READY_GOLD") || badge.equals("ACTIVE_GOLD")) active.add(row); // what the player has is always in sight
            else if (known.rows().stream().noneMatch(r -> id.contains(TensuraHearthwrightMod.MOD_ID + ":" + r.id()))) everyday.add(row); // ours are in their own folders
        }
        if (folder == Folder.NONE) {
            out.addAll(active);
            for (Folder f : List.of(Folder.WORLD, Folder.SIDE, Folder.EVERYDAY)) {
                long open = f == Folder.EVERYDAY ? everyday.stream().filter(StoryBoardRows::usable).count() : of(f).stream().filter(r -> state(r) == State.OPEN).count();
                String key = "folder." + f.name().toLowerCase(java.util.Locale.ROOT);
                out.add(row("hw_folder:" + f, text(key), List.of(text(key).withStyle(ChatFormatting.GOLD), text(key + ".hint").withStyle(ChatFormatting.GRAY)),
                    open > 0 ? "NEWLY_UNLOCKED" : "AVAILABLE", open > 0 ? String.valueOf(open) : "", "CONTEXT_AMBER", "QUESTS", () -> folder = f, out.size()));
            }
            return out;
        }
        out.add(row("hw_folder:back", text("folder.back"), List.of(), "AVAILABLE", "", "NONE", "CONVERSATIONS", () -> folder = Folder.NONE, 0));
        if (folder == Folder.EVERYDAY) {
            out.addAll(everyday);
            return out;
        }
        int locked = 0;
        for (StoryBoardPayload.Row r : of(folder)) {
            State s = state(r);
            if (s == State.LOCKED) locked++;
            if (s == State.LOCKED || s == State.TAKEN) continue;
            boolean usable = s == State.OPEN;
            MutableComponent title = Component.translatable(r.title());
            List<Component> about = new ArrayList<>(List.of(title.copy().withStyle(ChatFormatting.GOLD)));
            if (s != State.DONE && s != State.LOST) about.add(Component.translatable(r.notice()).withStyle(ChatFormatting.GRAY));
            if (!usable) about.add(text("state." + s.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED));
            out.add(row("hw_story:" + r.id(), title, about, usable ? "NEWLY_UNLOCKED" : "DISABLED", usable ? "" : text("badge." + s.name().toLowerCase(java.util.Locale.ROOT)).getString(),
                "CONTEXT_AMBER", "QUESTS", usable ? () -> PacketDistributor.sendToServer(new StoryBoardPayload.Ask(who, r.id())) : null, out.size()));
        }
        if (locked > 0) out.add(row("hw_locked", text("locked", locked), List.of(text("locked.hint").withStyle(ChatFormatting.GRAY)), "DISABLED", "", "NONE", "LOCKED", null, out.size()));
        if (out.size() == 1) out.add(row("hw_nothing", text("nothing"), List.of(), "DISABLED", "", "NONE", "QUESTS", null, 1));
        return out;
    }

    /** What can be done now first, what is over last. */
    private static List<StoryBoardPayload.Row> of(Folder f) {
        return known.rows().stream().filter(r -> r.world() == (f == Folder.WORLD)).sorted(java.util.Comparator.comparingInt(StoryBoardPayload.Row::state)).toList();
    }

    private static State state(StoryBoardPayload.Row r) { return State.values()[Math.floorMod(r.state(), State.values().length)]; }

    private static boolean usable(Object row) {
        try { return !(Boolean) row.getClass().getMethod("informational").invoke(row); } catch (ReflectiveOperationException ex) { return false; }
    }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".board." + key, args); }

    private static Constructor<?> make;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object named(String type, String name) throws ClassNotFoundException { return Enum.valueOf((Class) Class.forName(HOME + type), name); }

    /** One row of the tab, in the order of its record. action null: only to read. */
    private static Object row(String id, Component label, List<Component> about, String state, String badge, String badgeKind, String icon, Runnable action, int order)
        throws ReflectiveOperationException {
        if (make == null) for (Constructor<?> c : Class.forName(HOME + "CinematicMenuModel$OptionEntry").getConstructors()) if (c.getParameterCount() == 30) make = c;
        return make.newInstance(id, QUESTS, label, action == null && !about.isEmpty() ? about.get(about.size() - 1) : null, named("CinematicTextures$Icon", icon), Optional.empty(),
            null, 0, 0, 16, 16, 16, 16, named("CinematicMenuModel$OptionState", state), action == null, badge, named("CinematicMenuModel$BadgeKind", badge.isEmpty() ? "NONE" : badgeKind), about,
            named("CinematicMenuModel$ActionKind", "CUSTOM_CALLBACK"), -1, 0, "", id, null, null, action, null, null, null, order);
    }
}
