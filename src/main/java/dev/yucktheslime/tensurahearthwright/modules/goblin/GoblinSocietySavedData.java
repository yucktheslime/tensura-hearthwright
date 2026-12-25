package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * World-persisted state for v0.6.2 Tensura Goblin Society:
 * - Missing person records & rescued villager UUIDs (guarantees zero duplicate rescues)
 * - Generated Forest Goblin Camp coordinates (spacing & idempotency)
 * - Per-player rescue reputation standing tally
 */
public final class GoblinSocietySavedData extends SavedData {
    private static final String DATA_NAME = "tensura_hearthwright_goblin_society";

    private final Map<String, MissingPersonData> missingPersons = new HashMap<>();
    private final Set<String> rescuedUuids = new HashSet<>();
    private final List<BlockPos> campPositions = new ArrayList<>();
    private final Set<String> seededNativeVillages = new HashSet<>();
    private final Map<UUID, Integer> playerRescueStanding = new HashMap<>();

    public GoblinSocietySavedData() {}

    public static GoblinSocietySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new Factory<>(GoblinSocietySavedData::new, GoblinSocietySavedData::load),
            DATA_NAME
        );
    }

    public void recordMissingPerson(MissingPersonData data) {
        if (data == null || !data.isValid()) return;
        missingPersons.put(data.villagerUuid(), data);
        setDirty();
    }

    public Optional<MissingPersonData> getMissingPerson(String villagerUuid) {
        if (villagerUuid == null) return Optional.empty();
        return Optional.ofNullable(missingPersons.get(villagerUuid));
    }

    public boolean isAlreadyRescued(String villagerUuid) {
        if (villagerUuid == null) return false;
        if (rescuedUuids.contains(villagerUuid)) return true;
        MissingPersonData d = missingPersons.get(villagerUuid);
        return d != null && d.rescued();
    }

    public void markRescued(String villagerUuid) {
        if (villagerUuid == null || villagerUuid.isBlank()) return;
        rescuedUuids.add(villagerUuid);
        MissingPersonData existing = missingPersons.get(villagerUuid);
        if (existing != null) {
            missingPersons.put(villagerUuid, existing.markRescued());
        }
        setDirty();
    }

    /** Somebody who is still missing and was taken near here, the nearest first. Null when nobody is. */
    public MissingPersonData missingNear(BlockPos pos, int radius) {
        MissingPersonData best = null;
        double bestSq = (double) radius * radius;
        for (MissingPersonData d : missingPersons.values()) {
            double dx = d.abductedX() - pos.getX(), dz = d.abductedZ() - pos.getZ();
            if (isAlreadyRescued(d.villagerUuid()) || dx * dx + dz * dz > bestSq) continue;
            best = d;
            bestSq = dx * dx + dz * dz;
        }
        return best;
    }

    /** A rescue that came to nothing: the person counts as missing again and the poster works again. */
    public void reopen(String villagerUuid) {
        MissingPersonData d = missingPersons.get(villagerUuid);
        if (d == null) return;
        rescuedUuids.remove(villagerUuid);
        missingPersons.put(villagerUuid, new MissingPersonData(d.villagerUuid(), d.name(), d.gender(), d.profession(), d.originalRace(), d.entityTypeId(),
            d.entityNbt(), d.abductedX(), d.abductedY(), d.abductedZ(), false));
        setDirty();
    }

    public void addCampPosition(BlockPos pos) {
        if (pos == null) return;
        campPositions.add(pos.immutable());
        setDirty();
    }

    public boolean hasCampNear(BlockPos pos, int minDistance) {
        long minSq = (long) minDistance * (long) minDistance;
        for (BlockPos existing : campPositions) {
            long dx = existing.getX() - pos.getX();
            long dz = existing.getZ() - pos.getZ();
            if (dx * dx + dz * dz < minSq) {
                return true;
            }
        }
        return false;
    }

    public boolean isNativeVillageSeeded(String key) { return seededNativeVillages.contains(key); }

    public void markNativeVillageSeeded(String key) {
        if (seededNativeVillages.add(key)) setDirty();
    }

    public List<BlockPos> getCampPositions() {
        return List.copyOf(campPositions);
    }

    public int addPlayerRescueStanding(UUID playerUuid, int delta) {
        if (playerUuid == null) return 0;
        int next = playerRescueStanding.getOrDefault(playerUuid, 0) + delta;
        playerRescueStanding.put(playerUuid, next);
        setDirty();
        return next;
    }

    public int getPlayerRescueStanding(UUID playerUuid) {
        return playerUuid == null ? 0 : playerRescueStanding.getOrDefault(playerUuid, 0);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag missingList = new ListTag();
        for (MissingPersonData d : missingPersons.values()) {
            missingList.add(d.toTag());
        }
        tag.put("missingPersons", missingList);

        ListTag rescuedList = new ListTag();
        for (String u : rescuedUuids) {
            CompoundTag entry = new CompoundTag();
            entry.putString("uuid", u);
            rescuedList.add(entry);
        }
        tag.put("rescuedUuids", rescuedList);

        ListTag camps = new ListTag();
        for (BlockPos p : campPositions) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", p.getX());
            c.putInt("y", p.getY());
            c.putInt("z", p.getZ());
            camps.add(c);
        }
        tag.put("campPositions", camps);
        ListTag nativeVillages = new ListTag();
        for (String key : seededNativeVillages) {
            CompoundTag entry = new CompoundTag();
            entry.putString("key", key);
            nativeVillages.add(entry);
        }
        tag.put("seededNativeVillages", nativeVillages);

        ListTag standings = new ListTag();
        for (Map.Entry<UUID, Integer> e : playerRescueStanding.entrySet()) {
            CompoundTag s = new CompoundTag();
            s.putUUID("player", e.getKey());
            s.putInt("standing", e.getValue());
            standings.add(s);
        }
        tag.put("playerRescueStanding", standings);
        return tag;
    }

    public static GoblinSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        GoblinSocietySavedData data = new GoblinSocietySavedData();
        ListTag missingList = tag.getList("missingPersons", Tag.TAG_COMPOUND);
        for (int i = 0; i < missingList.size(); i++) {
            MissingPersonData d = MissingPersonData.fromTag(missingList.getCompound(i));
            if (d.isValid()) {
                data.missingPersons.put(d.villagerUuid(), d);
            }
        }
        ListTag rescuedList = tag.getList("rescuedUuids", Tag.TAG_COMPOUND);
        for (int i = 0; i < rescuedList.size(); i++) {
            String u = rescuedList.getCompound(i).getString("uuid");
            if (!u.isBlank()) data.rescuedUuids.add(u);
        }
        ListTag camps = tag.getList("campPositions", Tag.TAG_COMPOUND);
        for (int i = 0; i < camps.size(); i++) {
            CompoundTag c = camps.getCompound(i);
            data.campPositions.add(new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")));
        }
        ListTag nativeVillages = tag.getList("seededNativeVillages", Tag.TAG_COMPOUND);
        for (int i = 0; i < nativeVillages.size(); i++) {
            String key = nativeVillages.getCompound(i).getString("key");
            if (!key.isBlank()) data.seededNativeVillages.add(key);
        }
        ListTag standings = tag.getList("playerRescueStanding", Tag.TAG_COMPOUND);
        for (int i = 0; i < standings.size(); i++) {
            CompoundTag s = standings.getCompound(i);
            if (s.hasUUID("player")) {
                data.playerRescueStanding.put(s.getUUID("player"), s.getInt("standing"));
            }
        }
        return data;
    }
}
