package dev.yucktheslime.tensurahearthwright.modules.roleplay.title;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.TitleProgression.Record;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.TitleProgression.Role;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Exactly one world-local title record per MCA identity. Loaded/unloaded status never releases a title. */
public final class WorldTitleLedger extends SavedData {
    private final Map<UUID, Record> records = new LinkedHashMap<>();
    public static WorldTitleLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(WorldTitleLedger::new, WorldTitleLedger::load, null), "tensura_hearthwright_world_titles");
    }
    public Optional<Record> find(UUID npc) { return Optional.ofNullable(records.get(npc)); }
    public List<Record> records() { return List.copyOf(records.values()); }
    public Optional<Record> holder(Role role) {
        if (role == Role.CANDIDATE) return Optional.empty();
        return records.values().stream().filter(r -> r.activeTitle() && r.role() == role).findFirst();
    }

    private Record candidate(UUID npc, String name, long now) {
        Record current = records.get(npc);
        if (current != null) return current;
        if (records.values().removeIf(r -> TitleProgression.expiredCandidate(r, now))) setDirty();
        if (records.size() >= TitleProgression.MAX_RECORDS) {
            // A confirmed dead holder is historical, and may be pruned before we refuse new candidates.
            // Never evict a living title holder, even when the entity is unloaded.
            var oldest = records.values().stream().filter(Record::dead)
                .min(Comparator.comparingLong(Record::lastEvidence)).orElse(null);
            if (oldest != null) { records.remove(oldest.npc()); setDirty(); }
        }
        if (records.size() >= TitleProgression.MAX_RECORDS) return null;
        Record created = TitleProgression.candidate(npc, name, now);
        records.put(npc, created);
        setDirty();
        return created;
    }

    /** Called only by verified native events; a recent duplicate victory has no side effect. */
    public Optional<Record> recordVictory(UUID npc, String name, UUID victim, long now) {
        Record before = candidate(npc, name, now);
        if (before == null) return Optional.empty();
        Record after = TitleProgression.victory(before, victim, now);
        if (!after.equals(before)) { records.put(npc, after); setDirty(); }
        return Optional.of(after);
    }

    public Optional<Record> appoint(UUID npc, String name, Role role, UUID grudge, boolean qualified, long now) {
        if (!qualified || role == Role.CANDIDATE || holder(role).isPresent()
            || (role == Role.RAID_CAPTAIN) != (grudge != null)) return Optional.empty();
        Record before = candidate(npc, name, now);
        if (!TitleProgression.canAppoint(before, role, true, true, now)) return Optional.empty();
        Record after = TitleProgression.appoint(before, role, grudge, now);
        records.put(npc, after); setDirty(); return Optional.of(after);
    }

    /** Only an actual death releases a role. No entity is created or replaced. */
    public void recordDeath(UUID npc, long now) {
        Record before = records.get(npc);
        if (before != null && !before.dead()) { records.put(npc, TitleProgression.retire(before, now)); setDirty(); }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schema", 1);
        ListTag list = new ListTag();
        for (Record r : records.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("npc", r.npc()); t.putString("name", r.name()); t.putString("role", r.role().name());
            t.putInt("victories", r.victories()); t.putLong("evidence", r.lastEvidence()); t.putLong("appointed", r.appointed());
            if (r.grudge() != null) t.putUUID("grudge", r.grudge());
            t.putBoolean("dead", r.dead());
            ListTag recent = new ListTag();
            for (UUID id : r.recentVictims()) recent.add(NbtUtils.createUUID(id));
            t.put("recent", recent); list.add(t);
        }
        tag.put("records", list); return tag;
    }

    public static WorldTitleLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldTitleLedger ledger = new WorldTitleLedger();
        if (tag.getInt("schema") != 1) return ledger;
        int read = 0;
        for (Tag value : tag.getList("records", Tag.TAG_COMPOUND)) {
            if (++read > TitleProgression.MAX_RECORDS) break;
            try {
                CompoundTag t = (CompoundTag) value;
                ListTag recent = t.getList("recent", Tag.TAG_INT_ARRAY);
                if (recent.size() > TitleProgression.MAX_RECENT_VICTIMS) continue;
                var victims = new ArrayList<UUID>();
                for (Tag id : recent) victims.add(NbtUtils.loadUUID(id));
                Record r = new Record(t.getUUID("npc"), t.getString("name"), Role.valueOf(t.getString("role")),
                    t.getInt("victories"), t.getLong("evidence"), t.getLong("appointed"),
                    t.hasUUID("grudge") ? t.getUUID("grudge") : null, t.getBoolean("dead"), victims);
                if (r.activeTitle() && ledger.holder(r.role()).isPresent()) continue;
                ledger.records.putIfAbsent(r.npc(), r);
            } catch (RuntimeException ignored) { /* invalid record cannot spawn or grant a title */ }
        }
        return ledger;
    }
}
