package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.google.gson.JsonElement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import java.util.*;

/** Lets the pretend world look inside. */
public final class SimAccess {
    public static void load(Map<ResourceLocation, JsonElement> files) { new StoryCatalog().apply(files, null, null); }
    public static StorySavedData data(ServerLevel l) { return StorySavedData.get(l); }
    static StoryRecord r(ServerLevel l) { var live = data(l).live(); return live.isEmpty() ? null : live.get(0); }
    public static String start(ServerLevel l, String story, Mob giver) { return StoryDirector.start(l, data(l), StoryCatalog.get(story), giver); }
    public static void web(JsonElement web) { new StoryWeb.Loader().apply(Map.of(ResourceLocation.parse("tensura_hearthwright:web"), web), null, null); }
    public static String state(net.minecraft.server.level.ServerPlayer p, String story) { return StoryWeb.state(p, story).name(); }
    public static void forget(net.minecraft.server.level.ServerPlayer p) { StoryWeb.forget(p); }
    public static void begin(ServerLevel l, String story, Mob giver) { String no = start(l, story, giver); if (no != null) throw new IllegalStateException(no); r(l).gate = StoryWeb.Gate.WEB; }
    public static StoryScript script(String id) { return StoryCatalog.get(id); }
    public static StoryScript current(ServerLevel l) { return StoryCatalog.get(r(l).story); }
    public static UUID giver(ServerLevel l) { return r(l).giver; }
    public static boolean live(ServerLevel l) { return r(l) != null; }
    public static BlockPos camp(ServerLevel l) { return r(l).camp; }
    public static boolean raised(ServerLevel l) { return r(l).raised; }
    public static boolean captiveDead(ServerLevel l) { return r(l) != null && r(l).captiveDead; }
    public static boolean cleared(ServerLevel l) { return r(l).cleared; }
    public static boolean hostile(ServerLevel l) { return r(l).hostile; }
    public static String party(ServerLevel l) { return r(l).party.name(); }
    public static boolean resting(ServerLevel l) { return r(l).resting; }
    public static String wind(ServerLevel l) { return r(l).wind; }
    public static Mob leader(ServerLevel l) { return r(l) == null ? null : StoryStage.mob(l, r(l).leader); }
    public static UUID leaderId(ServerLevel l) { return r(l) == null ? null : r(l).leader; }
    public static UUID captive(ServerLevel l) { return r(l) == null ? null : r(l).captive; }
    public static List<Mob> crew(ServerLevel l) { List<Mob> out = new ArrayList<>(); if (r(l) != null) for (UUID u : r(l).crew) if (StoryStage.mob(l, u) != null) out.add(StoryStage.mob(l, u)); return out; }
    public static boolean tagged(Entity e) { return StoryStage.tagged(e); }
    public static boolean truce(ServerLevel l) { return StoryDirector.truceAt(l, new BlockPos(0, 64, 0)); }
    public static boolean rests(ServerLevel l, String story) { return data(l).resting(7, story, l.getGameTime()); }
    public static int embers(ServerLevel l) { return data(l).emberCount(); }
}
