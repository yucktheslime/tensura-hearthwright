package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.Phase;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Party;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One story going on around one village. The step and the goals belong to MCA: Quests; step here is only the last one we staged. */
final class StoryRecord {
    final UUID id;
    final String story, villageName, giverName, captiveName, wind;
    /** Changes once if the hero gives him a true name. */
    String leaderName;
    /** The captive is somebody the goblins really took, by the UUID on the poster. Empty: nobody is missing, a new person is held. */
    String missing;
    final int village;
    final BlockPos center, camp;
    final UUID giver;
    UUID circumstance;
    /** Who may take it: decided by how it began. */
    StoryWeb.Gate gate = StoryWeb.Gate.TEST;
    Phase phase = Phase.OFFERED;
    /** Game time when the offer ends, or when a story somebody took should long be over. */
    long late;
    UUID player;
    String playerName = "", step = "";
    Party party = Party.WAIT;
    boolean found, hostile, leaderDown, captiveDead, named;
    /** The way to the Star-King has been opened, and he has fallen since. */
    boolean sent, starKingDown;
    /** raised: the camp has been put up. cleared: everybody has gone again. */
    boolean raised, cleared;
    /** The world has been told of it. */
    boolean announced;
    /** The villager was too far away to hear of a cruel ending yet. */
    boolean grudge;
    UUID leader, captive;
    /** Where the prisoner stands behind bars. Null without one. */
    BlockPos cage;
    final List<UUID> crew = new ArrayList<>();
    /** Game time when the rest of the camp is gone, and when the freed captive is home. 0: not on the way. */
    long goneAt, homeAt;
    /** Who has been called, and who has looked at the offer. */
    final Set<UUID> told = new HashSet<>(), listened = new HashSet<>();

    // Only for the moment, not saved.
    boolean offered, talking, resting, hinted;
    int calling, away, fighting, unseen;
    /** Who asked the villager for it and is thinking about it, whether they said yes, and until when that counts. See StoryBoard. */
    UUID asking;
    boolean wanted;
    long patience;
    /** Game time when the hero is taken there, and until when a second click on the herald opens the way again. */
    long leavesAt, againUntil;

    StoryRecord(UUID id, String story, int village, String villageName, BlockPos center, BlockPos camp, String wind, UUID giver, String giverName, String leaderName,
                String captiveName, String missing) {
        this.id = id;
        this.story = story;
        this.village = village;
        this.villageName = villageName;
        this.center = center;
        this.camp = camp;
        this.wind = wind;
        this.giver = giver;
        this.giverName = giverName;
        this.leaderName = leaderName;
        this.captiveName = captiveName;
        this.missing = missing;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("story", story);
        t.putInt("village", village);
        t.putString("village_name", villageName);
        t.putLong("center", center.asLong());
        t.putLong("camp", camp.asLong());
        t.putString("wind", wind);
        t.putUUID("giver", giver);
        t.putString("giver_name", giverName);
        t.putString("leader_name", leaderName);
        t.putString("captive_name", captiveName);
        t.putString("missing", missing);
        put(t, "circumstance", circumstance);
        t.putString("phase", phase.name());
        t.putString("gate", gate.name());
        t.putLong("late", late);
        put(t, "player", player);
        t.putString("player_name", playerName);
        t.putString("step", step);
        t.putString("party", party.name());
        t.putBoolean("found", found);
        t.putBoolean("hostile", hostile);
        t.putBoolean("leader_down", leaderDown);
        t.putBoolean("captive_dead", captiveDead);
        t.putBoolean("named", named);
        t.putBoolean("sent", sent);
        t.putBoolean("star_king_down", starKingDown);
        t.putBoolean("raised", raised);
        t.putBoolean("cleared", cleared);
        t.putBoolean("announced", announced);
        t.putBoolean("grudge", grudge);
        put(t, "leader", leader);
        put(t, "captive", captive);
        if (cage != null) t.putLong("cage", cage.asLong());
        t.put("crew", list(crew));
        t.put("told", list(told));
        t.put("listened", list(listened));
        t.putLong("gone_at", goneAt);
        t.putLong("home_at", homeAt);
        return t;
    }

    /** @throws RuntimeException when the tag is damaged; the caller leaves that story out. */
    static StoryRecord load(CompoundTag t) {
        StoryRecord r = new StoryRecord(t.getUUID("id"), t.getString("story"), t.getInt("village"), t.getString("village_name"), BlockPos.of(t.getLong("center")),
            BlockPos.of(t.getLong("camp")), t.getString("wind"), t.getUUID("giver"), t.getString("giver_name"), t.getString("leader_name"), t.getString("captive_name"),
            t.getString("missing"));
        r.circumstance = get(t, "circumstance");
        r.phase = Phase.valueOf(t.getString("phase"));
        if (t.contains("gate")) r.gate = StoryWeb.Gate.valueOf(t.getString("gate"));
        r.late = t.getLong("late");
        r.player = get(t, "player");
        r.playerName = t.getString("player_name");
        r.step = t.getString("step");
        r.party = Party.valueOf(t.getString("party"));
        r.found = t.getBoolean("found");
        r.hostile = t.getBoolean("hostile");
        r.leaderDown = t.getBoolean("leader_down");
        r.captiveDead = t.getBoolean("captive_dead");
        r.named = t.getBoolean("named");
        r.sent = t.getBoolean("sent");
        r.starKingDown = t.getBoolean("star_king_down");
        r.raised = t.getBoolean("raised");
        r.cleared = t.getBoolean("cleared");
        r.announced = t.getBoolean("announced");
        r.grudge = t.getBoolean("grudge");
        r.leader = get(t, "leader");
        r.captive = get(t, "captive");
        if (t.contains("cage")) r.cage = BlockPos.of(t.getLong("cage"));
        for (Tag u : t.getList("crew", Tag.TAG_INT_ARRAY)) r.crew.add(NbtUtils.loadUUID(u));
        for (Tag u : t.getList("told", Tag.TAG_INT_ARRAY)) r.told.add(NbtUtils.loadUUID(u));
        for (Tag u : t.getList("listened", Tag.TAG_INT_ARRAY)) r.listened.add(NbtUtils.loadUUID(u));
        r.goneAt = t.getLong("gone_at");
        r.homeAt = t.getLong("home_at");
        r.resting = true; // after a restart nobody attacks out of nowhere
        return r;
    }

    private static ListTag list(Collection<UUID> all) {
        ListTag l = new ListTag();
        for (UUID u : all) l.add(NbtUtils.createUUID(u));
        return l;
    }

    private static void put(CompoundTag t, String key, UUID value) { if (value != null) t.putUUID(key, value); }
    private static UUID get(CompoundTag t, String key) { return t.hasUUID(key) ? t.getUUID(key) : null; }
}
