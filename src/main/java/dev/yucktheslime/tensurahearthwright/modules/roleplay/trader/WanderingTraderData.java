package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bounded per-world SavedData ledger for wandering trader quest observations.
 * Tracks seen entity UUIDs, per-village cooldowns, active offer expiry, and retention pruning.
 */
public final class WanderingTraderData extends SavedData {
    public static final String DATA_NAME = "tensura_hearthwright_wandering_trader";

    private static final String KEY_ENTITIES = "entities";
    private static final String KEY_VILLAGES = "villages";
    private static final String KEY_UUID = "uuid";
    private static final String KEY_RECORDED = "recorded";
    private static final String KEY_SOURCE = "source";
    private static final String KEY_VILLAGE = "village";
    private static final String KEY_LAST_TRIGGER = "lastTrigger";
    private static final String KEY_OFFER_EXPIRES = "offerExpires";

    public record EntityRecord(UUID entityId, long recordedTick, String source) {}
    public record VillageRecord(long lastTriggerTick, long offerExpiresTick) {}

    private final Map<UUID, EntityRecord> entities = new LinkedHashMap<>();
    private final Map<String, VillageRecord> villages = new LinkedHashMap<>();

    public static WanderingTraderData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(WanderingTraderData::new, WanderingTraderData::load),
                DATA_NAME
        );
    }

    public boolean hasSeen(UUID entityId) {
        return entityId != null && entities.containsKey(entityId);
    }

    public long lastVillageTrigger(String villageKey) {
        VillageRecord rec = villages.get(villageKey);
        return rec == null ? -1L : rec.lastTriggerTick();
    }

    public boolean hasActiveOffer(String villageKey, long nowTick) {
        VillageRecord rec = villages.get(villageKey);
        return rec != null && WanderingTraderPolicy.isOfferActive(rec.offerExpiresTick(), nowTick);
    }

    public int entityCount() {
        return entities.size();
    }

    public void recordTriggered(UUID entityId, String villageKey, WanderingTraderPolicy.SourceKind sourceKind, long nowTick) {
        if (entityId == null || villageKey == null || sourceKind == null) {
            return;
        }
        prune(nowTick);
        if (entities.size() >= WanderingTraderPolicy.MAX_LEDGER_ENTRIES) {
            return;
        }
        entities.put(entityId, new EntityRecord(entityId, nowTick, sourceKind.name()));
        villages.put(villageKey, new VillageRecord(nowTick, nowTick + WanderingTraderPolicy.OFFER_DURATION_TICKS));
        setDirty();
    }

    public int prune(long nowTick) {
        int removed = 0;
        Iterator<Map.Entry<UUID, EntityRecord>> eIt = entities.entrySet().iterator();
        while (eIt.hasNext()) {
            EntityRecord rec = eIt.next().getValue();
            if (WanderingTraderPolicy.isExpired(rec.recordedTick(), nowTick)) {
                eIt.remove();
                removed++;
            }
        }
        Iterator<Map.Entry<String, VillageRecord>> vIt = villages.entrySet().iterator();
        while (vIt.hasNext()) {
            VillageRecord rec = vIt.next().getValue();
            if (WanderingTraderPolicy.isExpired(rec.lastTriggerTick(), nowTick)) {
                vIt.remove();
                removed++;
            }
        }
        if (removed > 0) {
            setDirty();
        }
        return removed;
    }

    public static WanderingTraderData load(CompoundTag tag, HolderLookup.Provider provider) {
        WanderingTraderData data = new WanderingTraderData();
        ListTag entityList = tag.getList(KEY_ENTITIES, Tag.TAG_COMPOUND);
        for (int i = 0; i < entityList.size() && data.entities.size() < WanderingTraderPolicy.MAX_LEDGER_ENTRIES; i++) {
            CompoundTag row = entityList.getCompound(i);
            if (!row.hasUUID(KEY_UUID)) {
                continue;
            }
            UUID id = row.getUUID(KEY_UUID);
            long recorded = row.getLong(KEY_RECORDED);
            String source = row.getString(KEY_SOURCE);
            data.entities.put(id, new EntityRecord(id, recorded, source));
        }
        ListTag villageList = tag.getList(KEY_VILLAGES, Tag.TAG_COMPOUND);
        for (int i = 0; i < villageList.size() && data.villages.size() < WanderingTraderPolicy.MAX_LEDGER_ENTRIES; i++) {
            CompoundTag row = villageList.getCompound(i);
            String key = row.getString(KEY_VILLAGE);
            if (key.isEmpty()) {
                continue;
            }
            data.villages.put(key, new VillageRecord(row.getLong(KEY_LAST_TRIGGER), row.getLong(KEY_OFFER_EXPIRES)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag entityList = new ListTag();
        for (EntityRecord rec : entities.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID(KEY_UUID, rec.entityId());
            row.putLong(KEY_RECORDED, rec.recordedTick());
            row.putString(KEY_SOURCE, rec.source());
            entityList.add(row);
        }
        tag.put(KEY_ENTITIES, entityList);

        ListTag villageList = new ListTag();
        for (Map.Entry<String, VillageRecord> entry : villages.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString(KEY_VILLAGE, entry.getKey());
            row.putLong(KEY_LAST_TRIGGER, entry.getValue().lastTriggerTick());
            row.putLong(KEY_OFFER_EXPIRES, entry.getValue().offerExpiresTick());
            villageList.add(row);
        }
        tag.put(KEY_VILLAGES, villageList);
        return tag;
    }
}
