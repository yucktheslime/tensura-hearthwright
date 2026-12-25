package dev.yucktheslime.tensurahearthwright.modules.roleplay.title;

import java.util.*;

/** Pure rules shared by the native event handler and persistent ledger. */
public final class TitleProgression {
    public static final int MAX_RECORDS = 128, MAX_RECENT_VICTIMS = 32, MAX_KILLS = 1000;
    public static final long CANDIDATE_TTL = 7 * 24000L;
    public static final int CHAMPION_KILLS = 12;
    public enum Role {
        CANDIDATE("Unclaimed"), CHAMPION("Village Champion"), RAID_CAPTAIN("Raid Captain");
        private final String title;
        Role(String title) { this.title = title; }
        public String title() { return title; }
    }

    /** Title, exact original MCA UUID, and auditable progression. The name is a snapshot, never a write to MCA. */
    public record Record(UUID npc, String name, Role role, int victories, long lastEvidence, long appointed,
                         UUID grudge, boolean dead, List<UUID> recentVictims) {
        public Record {
            Objects.requireNonNull(npc);
            Objects.requireNonNull(role);
            name = name == null ? "" : name.substring(0, Math.min(name.length(), 128));
            if (victories < 0 || victories > MAX_KILLS || lastEvidence < 0 || appointed < 0)
                throw new IllegalArgumentException("invalid title progress");
            if (role == Role.RAID_CAPTAIN && grudge == null) throw new IllegalArgumentException("captain needs native grudge");
            if (role != Role.RAID_CAPTAIN && grudge != null) throw new IllegalArgumentException("unexpected grudge");
            if (recentVictims.size() > MAX_RECENT_VICTIMS || new HashSet<>(recentVictims).size() != recentVictims.size())
                throw new IllegalArgumentException("invalid victim history");
            recentVictims = List.copyOf(recentVictims);
        }
        public boolean activeTitle() { return role != Role.CANDIDATE && !dead; }
        public int tier() { return activeTitle() ? (victories >= 48 ? 3 : victories >= 24 ? 2 : 1) : 0; }
    }

    private TitleProgression() {}
    public static Record candidate(UUID id, String name, long now) {
        return new Record(id, name, Role.CANDIDATE, 0, now, 0, null, false, List.of());
    }
    public static Record victory(Record r, UUID victim, long now) {
        Objects.requireNonNull(victim);
        if (r.dead() || r.npc().equals(victim) || r.recentVictims().contains(victim) || now < r.lastEvidence()) return r;
        var recent = new ArrayList<>(r.recentVictims());
        if (recent.size() == MAX_RECENT_VICTIMS) recent.remove(0);
        recent.add(victim);
        return new Record(r.npc(), r.name(), r.role(), Math.min(MAX_KILLS, r.victories() + 1), now,
            r.appointed(), r.grudge(), false, recent);
    }
    public static boolean qualifiedCaptain(boolean adult, boolean nativeBetrayal, boolean hostileHearts,
                                            boolean veteran, boolean eligibleTarget) {
        return adult && nativeBetrayal && hostileHearts && veteran && eligibleTarget;
    }
    public static boolean canAppoint(Record r, Role desired, boolean slotFree, boolean qualified, long now) {
        return r != null && !r.dead() && r.role() == Role.CANDIDATE && desired != Role.CANDIDATE
            && slotFree && qualified && now >= r.lastEvidence();
    }
    public static Record appoint(Record r, Role desired, UUID grudge, long now) {
        if (!canAppoint(r, desired, true, true, now)) throw new IllegalArgumentException("not a candidate");
        return new Record(r.npc(), r.name(), desired, r.victories(), now, now, grudge, false, r.recentVictims());
    }
    public static Record retire(Record r, long now) {
        return r.dead() ? r : new Record(r.npc(), r.name(), r.role(), r.victories(), Math.max(now, r.lastEvidence()),
            r.appointed(), r.grudge(), true, r.recentVictims());
    }
    public static boolean expiredCandidate(Record r, long now) {
        return !r.activeTitle() && r.role() == Role.CANDIDATE && now >= r.lastEvidence()
            && now - r.lastEvidence() > CANDIDATE_TTL;
    }
    public static boolean hostileTo(Record r, UUID player, boolean nativeBetrayal, boolean hostileHearts, boolean eligibleTarget) {
        return r != null && r.activeTitle() && r.role() == Role.RAID_CAPTAIN && r.grudge().equals(player)
            && nativeBetrayal && hostileHearts && eligibleTarget;
    }
    public static int hpBonus(Record r) { return switch (r.tier()) { case 1 -> 80; case 2 -> 140; case 3 -> 240; default -> 0; }; }
    public static int damageBonus(Record r) { return switch (r.tier()) { case 1 -> 5; case 2 -> 9; case 3 -> 15; default -> 0; }; }
    public static int armorBonus(Record r) { return switch (r.tier()) { case 1 -> 4; case 2 -> 6; case 3 -> 10; default -> 0; }; }
}
