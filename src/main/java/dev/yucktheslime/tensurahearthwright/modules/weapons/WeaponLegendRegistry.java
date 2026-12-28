package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Overworld SavedData persisting every awakened Named Weapon Legend and its explicit
 * lifecycle state ({@link LegendState#HELD}, {@link LegendState#LOST}, {@link LegendState#NEMESIS}).
 * Never resurfaces a legend whose state is HELD or NEMESIS.
 */
public final class WeaponLegendRegistry extends SavedData {
    private static final String DATA_NAME = "tensura_hearthwright_weapon_legends";

    public record LegendRecord(
        UUID legendId,
        CompoundTag itemSnapshot,
        int kills,
        String title,
        WeaponAlignment alignment,
        String ownerName,
        LegendState state,
        long lostTick
    ) {
        public LegendRecord {
            legendId = (legendId == null || legendId.equals(WeaponLegendComponent.ZERO_UUID)) ? UUID.randomUUID() : legendId;
            itemSnapshot = itemSnapshot == null ? new CompoundTag() : itemSnapshot.copy();
            kills = Math.max(0, kills);
            title = title == null ? "" : title;
            alignment = alignment == null ? WeaponAlignment.NEUTRAL : alignment;
            ownerName = ownerName == null ? "" : ownerName;
            // An internal owner-bound slime blade never enters the world relic circulation,
            // including legacy records already saved as LOST/NEMESIS.
            state = ownerBoundBlade(itemSnapshot) || state == null ? LegendState.HELD : state;
            lostTick = state == LegendState.LOST ? Math.max(0L, lostTick) : 0L;
        }

        /** Legacy convenience constructor mapping boolean lostInWorld to LegendState. */
        public LegendRecord(
            UUID legendId,
            CompoundTag itemSnapshot,
            int kills,
            String title,
            WeaponAlignment alignment,
            String ownerName,
            boolean lostInWorld,
            long lostTick
        ) {
            this(legendId, itemSnapshot, kills, title, alignment, ownerName,
                lostInWorld ? LegendState.LOST : LegendState.HELD, lostTick);
        }

        public boolean lostInWorld() {
            return state == LegendState.LOST;
        }

        public LegendRecord withState(LegendState newState, long tick) {
            LegendState safe = newState == null ? LegendState.HELD : newState;
            return new LegendRecord(legendId, itemSnapshot, kills, title, alignment, ownerName,
                safe, safe == LegendState.LOST ? tick : 0L);
        }

        public LegendRecord withLost(boolean lost, long tick) {
            return withState(lost ? LegendState.LOST : LegendState.HELD, tick);
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("legend_id", legendId.toString());
            tag.put("item_snapshot", itemSnapshot.copy());
            tag.putInt("kills", kills);
            tag.putString("title", title);
            tag.putString("alignment", alignment.getSerializedName());
            tag.putString("owner_name", ownerName);
            tag.putString("state", state.getSerializedName());
            tag.putBoolean("lost_in_world", state == LegendState.LOST);
            tag.putLong("lost_tick", lostTick);
            return tag;
        }

        public static LegendRecord fromTag(CompoundTag tag) {
            UUID id = NemesisData.parseUuid(tag.getString("legend_id")).orElseGet(UUID::randomUUID);
            LegendState parsedState = tag.contains("state", Tag.TAG_STRING)
                ? LegendState.fromString(tag.getString("state"))
                : (tag.getBoolean("lost_in_world") ? LegendState.LOST : LegendState.HELD);
            return new LegendRecord(
                id,
                tag.getCompound("item_snapshot"),
                tag.getInt("kills"),
                tag.getString("title"),
                WeaponAlignment.fromString(tag.getString("alignment")),
                tag.getString("owner_name"),
                parsedState,
                tag.getLong("lost_tick")
            );
        }
    }

    static boolean ownerBoundBlade(CompoundTag snapshot) {
        return "tensura_hearthwright:shadow_slime_blade".equals(snapshot.getString("id"));
    }

    private final Map<UUID, LegendRecord> legends = new LinkedHashMap<>();
    private final Map<UUID,UUID> generations = new LinkedHashMap<>();
    private final Map<UUID,UUID> custody = new LinkedHashMap<>();
    private static final String TOKEN="hearthwright_legend_generation";

    public UUID generation(UUID id){return generations.getOrDefault(id,LegendRecoveryPolicy.LEGACY);}
    public UUID custodian(UUID id){return custody.get(id);}
    static UUID token(ItemStack stack){
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return data.hasUUID(TOKEN)?data.getUUID(TOKEN):LegendRecoveryPolicy.LEGACY;
    }
    static void stamp(ItemStack stack,UUID token){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putUUID(TOKEN,token));}
    public boolean current(UUID id,UUID token){
        var rec=legends.get(id);
        return LegendRecoveryPolicy.current(generation(id),token,rec!=null&&rec.state()==LegendState.LOST);
    }
    /** Owner-bound blades already have a separate manifestation lease. New unawakened items never need registry validation. */
    public boolean current(ItemStack stack){
        if(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.isBlade(stack))return true;
        var c=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        return c==null||!c.awakened()||stack.getCount()==1&&current(c.legendId(),token(stack));
    }
    void observeCustody(UUID id,UUID holder){
        if(!legends.containsKey(id)||holder==null||holder.equals(custody.get(id)))return;
        custody.put(id,holder);setDirty();
    }
    /** Atomic server-thread reissue. Old generations remain inert even if in an unloaded chest.
     * Represents the same legend UUID; a rotated lease is never a new legend. */
    boolean reissue(LegendRecord expected,CompoundTag snapshot,UUID next,UUID holder){
        if(expected==null||legends.get(expected.legendId())!=expected||expected.state()==LegendState.LOST
            ||ownerBoundBlade(expected.itemSnapshot())||snapshot==null||snapshot.isEmpty()
            ||next.equals(LegendRecoveryPolicy.LEGACY)||next.equals(generation(expected.legendId())))return false;
        var id=expected.legendId();
        legends.put(id,new LegendRecord(id,snapshot,expected.kills(),expected.title(),expected.alignment(),expected.ownerName(),expected.state(),0));
        generations.put(id,next);custody.put(id,holder);setDirty();return true;
    }


    public static WeaponLegendRegistry get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(WeaponLegendRegistry::new, WeaponLegendRegistry::load, null),
            DATA_NAME
        );
    }

    public void upsert(LegendRecord record) {
        if (record == null) return;
        if(record.equals(legends.get(record.legendId())))return;
        legends.put(record.legendId(), record);
        setDirty();
    }

    public Optional<LegendRecord> get(UUID legendId) {
        return Optional.ofNullable(legends.get(legendId));
    }

    public List<LegendRecord> getAll() {
        return List.copyOf(legends.values());
    }

    public int count() {
        return legends.size();
    }

    public boolean markState(UUID legendId, LegendState newState, long gameTime) {
        if (legendId == null || newState == null) return false;
        LegendRecord rec = legends.get(legendId);
        if (rec == null || ownerBoundBlade(rec.itemSnapshot()) && newState!=LegendState.HELD) return false;
        legends.put(legendId, rec.withState(newState, gameTime));
        setDirty();
        return true;
    }

    public boolean markLost(UUID legendId, long gameTime) {
        return markState(legendId, LegendState.LOST, gameTime);
    }

    public boolean markHeld(UUID legendId) {
        return markState(legendId, LegendState.HELD, 0L);
    }

    public boolean markNemesis(UUID legendId) {
        return markState(legendId, LegendState.NEMESIS, 0L);
    }

    /** Returns true only if the legend exists and is strictly in {@link LegendState#LOST} state. */
    public boolean canResurface(UUID legendId) {
        LegendRecord rec = legends.get(legendId);
        return rec != null && rec.state() == LegendState.LOST;
    }

    /** Claims the next LOST legend and transitions it to HELD. Never resurfaces HELD or NEMESIS legends. */
    public Optional<LegendRecord> claimNextLost() {
        return claimNextLost(LegendState.HELD);
    }

    /** Claims the next LOST legend and transitions it to {@code nextState} (HELD or NEMESIS). */
    public Optional<LegendRecord> claimNextLost(LegendState nextState) {
        LegendState target = (nextState == null || nextState == LegendState.LOST) ? LegendState.HELD : nextState;
        for (Map.Entry<UUID, LegendRecord> e : legends.entrySet()) {
            LegendRecord rec = e.getValue();
            if (rec.state() == LegendState.LOST) {
                LegendRecord claimed = rec.withState(target, 0L);
                legends.put(e.getKey(), claimed);
                setDirty();
                return Optional.of(claimed);
            }
        }
        return Optional.empty();
    }

    /** Attempts to claim a specific legend by UUID; refuses if its state is HELD or NEMESIS. */
    public Optional<LegendRecord> claimSpecificLost(UUID legendId, LegendState nextState) {
        LegendRecord rec = legends.get(legendId);
        if (rec == null || rec.state() != LegendState.LOST) return Optional.empty();
        LegendState target = (nextState == null || nextState == LegendState.LOST) ? LegendState.HELD : nextState;
        LegendRecord claimed = rec.withState(target, 0L);
        legends.put(legendId, claimed);
        setDirty();
        return Optional.of(claimed);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (LegendRecord rec : legends.values()) {
            var entry=rec.toTag();
            UUID generation=generations.get(rec.legendId()),owner=custody.get(rec.legendId());
            if(generation!=null)entry.putUUID("recovery_generation",generation);
            if(owner!=null)entry.putUUID("recovery_custodian",owner);
            list.add(entry);
        }
        tag.put("legends", list);
        return tag;
    }

    public static WeaponLegendRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        WeaponLegendRegistry reg = new WeaponLegendRegistry();
        if (tag.contains("legends", Tag.TAG_LIST)) {
            ListTag list = tag.getList("legends", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                var entry=list.getCompound(i);
                LegendRecord rec = LegendRecord.fromTag(entry);
                reg.legends.put(rec.legendId(), rec);
                if(entry.hasUUID("recovery_generation"))reg.generations.put(rec.legendId(),entry.getUUID("recovery_generation"));
                if(entry.hasUUID("recovery_custodian"))reg.custody.put(rec.legendId(),entry.getUUID("recovery_custodian"));
            }
        }
        return reg;
    }
}
