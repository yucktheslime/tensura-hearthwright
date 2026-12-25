package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * World-local bounded dedup/expiry ledger for native MCA Outlaws parley opportunities.
 * Mirrors {@code EncounterEvidenceData}'s fail-closed reservation discipline:
 * <ul>
 *   <li>Reservation precedes the native {@code QuestsLink.open(...)} call.</li>
 *   <li>Explicit {@code null} return releases the reservation via {@link #rejected(UUID)}.</li>
 *   <li>Ambiguous exception leaves the reservation intact (never retried for the same UUID).</li>
 *   <li>Entries expire cleanly after {@link #CLAIM_RETENTION} ticks and stay capped at {@link #MAX_CLAIMS}.</li>
 * </ul>
 */
public final class OutlawParleyData extends SavedData {

    public static final String DATA_NAME = "tensura_hearthwright_outlaw_parley";
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_CLAIMS = 128;
    public static final int DEFAULT_WORLD_CAP = 2;
    public static final long OFFER_DURATION = 72_000L;
    public static final long VILLAGE_COOLDOWN = 168_000L;
    public static final long CLAIM_RETENTION = 336_000L;

    public record Claim(int villageId, long tick, UUID circumstanceId) {
    }

    private final LinkedHashMap<UUID, Claim> claims = new LinkedHashMap<>();

    public static OutlawParleyData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(OutlawParleyData::new, OutlawParleyData::load, null),
                DATA_NAME
        );
    }

    public boolean claimed(UUID entityUuid) {
        return entityUuid != null && claims.containsKey(entityUuid);
    }

    public Claim claimFor(UUID entityUuid) {
        return entityUuid == null ? null : claims.get(entityUuid);
    }

    public int size() {
        return claims.size();
    }

    /**
     * Reserves a slot immediately before invoking {@code QuestsLink.open(...)}.
     * Fails closed on invalid input, backward world clock, active village cooldown,
     * world active-offer cap, or full bounded ledger.
     */
    public boolean reserve(UUID entityUuid, int villageId, long now, int worldCap) {
        if (entityUuid == null || villageId < 0 || now < 0L || worldCap < 1) {
            return false;
        }
        if (claims.containsKey(entityUuid)) {
            return false;
        }
        if (claims.entrySet().removeIf(e -> now >= e.getValue().tick() && now - e.getValue().tick() >= CLAIM_RETENTION)) {
            setDirty();
        }
        if (claims.size() >= MAX_CLAIMS) {
            return false;
        }
        int active = 0;
        for (Claim c : claims.values()) {
            if (now < c.tick()) {
                return false;
            }
            if (now - c.tick() < OFFER_DURATION) {
                active++;
            }
            if (c.villageId() == villageId && now - c.tick() < VILLAGE_COOLDOWN) {
                return false;
            }
        }
        if (active >= worldCap) {
            return false;
        }
        claims.put(entityUuid, new Claim(villageId, now, null));
        setDirty();
        return true;
    }

    /**
     * Releases a pending reservation ONLY when {@code QuestsLink.open(...)} explicitly returned {@code null}.
     */
    public void rejected(UUID entityUuid) {
        Claim c = entityUuid == null ? null : claims.get(entityUuid);
        if (c != null && c.circumstanceId() == null) {
            claims.remove(entityUuid);
            setDirty();
        }
    }

    /**
     * Records the opened native MCA: Quests circumstance UUID for the reserved outlaw UUID.
     */
    public void published(UUID entityUuid, UUID circumstanceId) {
        Claim c = entityUuid == null ? null : claims.get(entityUuid);
        if (c != null && c.circumstanceId() == null && circumstanceId != null) {
            claims.put(entityUuid, new Claim(c.villageId(), c.tick(), circumstanceId));
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag reservations = new ListTag();
        claims.forEach((entityUuid, c) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("entity", entityUuid);
            entry.putInt("village", c.villageId());
            entry.putLong("tick", c.tick());
            if (c.circumstanceId() != null) {
                entry.putUUID("circumstance", c.circumstanceId());
            }
            reservations.add(entry);
        });
        tag.putInt("schema", SCHEMA_VERSION);
        tag.put("claims", reservations);
        return tag;
    }

    public static OutlawParleyData load(CompoundTag tag, HolderLookup.Provider provider) {
        OutlawParleyData data = new OutlawParleyData();
        if (tag.getInt("schema") != SCHEMA_VERSION) {
            return data;
        }
        for (Tag value : tag.getList("claims", Tag.TAG_COMPOUND)) {
            if (data.claims.size() >= MAX_CLAIMS) {
                break;
            }
            try {
                CompoundTag t = (CompoundTag) value;
                if (!t.hasUUID("entity")) {
                    continue;
                }
                int villageId = t.getInt("village");
                long tick = t.getLong("tick");
                if (villageId >= 0 && tick >= 0L) {
                    UUID circumstanceId = t.hasUUID("circumstance") ? t.getUUID("circumstance") : null;
                    data.claims.putIfAbsent(t.getUUID("entity"), new Claim(villageId, tick, circumstanceId));
                }
            } catch (RuntimeException ignored) {
                // Skip malformed entry safely.
            }
        }
        return data;
    }
}
