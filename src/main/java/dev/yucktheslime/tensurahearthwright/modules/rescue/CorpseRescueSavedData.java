package dev.yucktheslime.tensurahearthwright.modules.rescue;

import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Overworld SavedData persisting pending/completed subordinate corpse rescue jobs.
 */
public final class CorpseRescueSavedData extends SavedData {
    private static final String DATA_NAME = "tensura_hearthwright_corpse_rescue";

    public record RescueJob(
        UUID jobId,
        UUID playerUuid,
        UUID rescuerUuid,
        String rescuerName,
        String deathDimension,
        BlockPos deathPos,
        List<CompoundTag> itemTags,
        long readyTick,
        boolean betrayed,
        boolean completed
    ) {
        public RescueJob {
            jobId = jobId == null ? UUID.randomUUID() : jobId;
            playerUuid = playerUuid == null ? new UUID(0L, 0L) : playerUuid;
            rescuerUuid = rescuerUuid == null ? new UUID(0L, 0L) : rescuerUuid;
            rescuerName = rescuerName == null || rescuerName.isBlank() ? "Companion" : rescuerName;
            deathDimension = deathDimension == null ? "minecraft:overworld" : deathDimension;
            deathPos = deathPos == null ? BlockPos.ZERO : deathPos;
            itemTags = itemTags == null ? List.of() : itemTags.stream().map(CompoundTag::copy).toList();
            readyTick = Math.max(0L, readyTick);
        }

        public RescueJob withCompleted() {
            return new RescueJob(jobId, playerUuid, rescuerUuid, rescuerName, deathDimension, deathPos, itemTags, readyTick, betrayed, true);
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("job_id", jobId.toString());
            tag.putString("player_uuid", playerUuid.toString());
            tag.putString("rescuer_uuid", rescuerUuid.toString());
            tag.putString("rescuer_name", rescuerName);
            tag.putString("death_dimension", deathDimension);
            tag.putInt("death_x", deathPos.getX());
            tag.putInt("death_y", deathPos.getY());
            tag.putInt("death_z", deathPos.getZ());
            ListTag list = new ListTag();
            for (CompoundTag item : itemTags) {
                list.add(item.copy());
            }
            tag.put("items", list);
            tag.putLong("ready_tick", readyTick);
            tag.putBoolean("betrayed", betrayed);
            tag.putBoolean("completed", completed);
            return tag;
        }

        public static RescueJob fromTag(CompoundTag tag) {
            UUID jid = NemesisData.parseUuid(tag.getString("job_id")).orElseGet(UUID::randomUUID);
            UUID pid = NemesisData.parseUuid(tag.getString("player_uuid")).orElse(new UUID(0L, 0L));
            UUID rid = NemesisData.parseUuid(tag.getString("rescuer_uuid")).orElse(new UUID(0L, 0L));
            BlockPos pos = new BlockPos(tag.getInt("death_x"), tag.getInt("death_y"), tag.getInt("death_z"));
            List<CompoundTag> items = new ArrayList<>();
            if (tag.contains("items", Tag.TAG_LIST)) {
                ListTag list = tag.getList("items", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    items.add(list.getCompound(i).copy());
                }
            }
            return new RescueJob(
                jid,
                pid,
                rid,
                tag.getString("rescuer_name"),
                tag.getString("death_dimension"),
                pos,
                items,
                tag.getLong("ready_tick"),
                tag.getBoolean("betrayed"),
                tag.getBoolean("completed")
            );
        }
    }

    private final Map<UUID, RescueJob> jobs = new LinkedHashMap<>();

    public static CorpseRescueSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CorpseRescueSavedData::new, CorpseRescueSavedData::load, null),
            DATA_NAME
        );
    }

    public void addJob(RescueJob job) {
        if (job == null) return;
        jobs.put(job.jobId(), job);
        setDirty();
    }

    public List<RescueJob> getPendingForPlayer(UUID playerUuid) {
        List<RescueJob> out = new ArrayList<>();
        for (RescueJob job : jobs.values()) {
            if (!job.completed() && job.playerUuid().equals(playerUuid)) {
                out.add(job);
            }
        }
        return out;
    }

    public List<RescueJob> getAllPending() {
        List<RescueJob> out = new ArrayList<>();
        for (RescueJob job : jobs.values()) {
            if (!job.completed()) out.add(job);
        }
        return out;
    }

    public void markCompleted(UUID jobId) {
        RescueJob existing = jobs.get(jobId);
        if (existing != null && !existing.completed()) {
            jobs.put(jobId, existing.withCompleted());
            setDirty();
        }
    }

    public void pruneCompleted(int maxKeep) {
        int completedCount = 0;
        for (RescueJob j : jobs.values()) if (j.completed()) completedCount++;
        if (completedCount <= maxKeep) return;
        int toRemove = completedCount - maxKeep;
        Iterator<Map.Entry<UUID, RescueJob>> it = jobs.entrySet().iterator();
        while (it.hasNext() && toRemove > 0) {
            if (it.next().getValue().completed()) {
                it.remove();
                toRemove--;
            }
        }
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (RescueJob job : jobs.values()) {
            list.add(job.toTag());
        }
        tag.put("jobs", list);
        return tag;
    }

    public static CorpseRescueSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CorpseRescueSavedData data = new CorpseRescueSavedData();
        if (tag.contains("jobs", Tag.TAG_LIST)) {
            ListTag list = tag.getList("jobs", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                RescueJob job = RescueJob.fromTag(list.getCompound(i));
                data.jobs.put(job.jobId(), job);
            }
        }
        return data;
    }
}
