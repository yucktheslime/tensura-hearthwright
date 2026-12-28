package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One persistent reservation per save, stored in the overworld irrespective of dimension. */
public final class ShadowOwnership extends SavedData {
    public static final String ID = "hearthwright_shadow_owner";
    private UUID owner;
    private final Set<UUID> attempted = new HashSet<>();
    private final Set<UUID> warned = new HashSet<>();
    private final Set<UUID> supported = new HashSet<>();
    public static ShadowOwnership get(ServerPlayer p) {
        return get(p.serverLevel());
    }
    public static ShadowOwnership get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(ShadowOwnership::new, ShadowOwnership::load, null), ID);
    }
    /** Explicit recipient UUIDs survive disconnects, dimension changes and server restarts. */
    public synchronized boolean supports(UUID id) { return supported.contains(id); }
    public synchronized boolean grant(UUID from, UUID to) {
        if (!owns(from) || from.equals(to)) return false;
        if (supported.add(to)) setDirty();
        return true;
    }
    public synchronized void revoke(UUID from, UUID to) {
        if (owns(from) && supported.remove(to)) setDirty();
    }
    public synchronized void clearSupport(UUID from) {
        if (owns(from) && !supported.isEmpty()) { supported.clear(); setDirty(); }
    }
    public synchronized boolean owns(UUID id) { return id.equals(owner); }
    public synchronized boolean claim(UUID id) {
        if (owner != null) return owner.equals(id);
        owner=id; setDirty(); return true;
    }
    /** A failed first eligible choice is permanent; later resets cannot reroll it. */
    public synchronized boolean roll(UUID id, double chance, double draw) {
        if (owns(id)) return true;
        if (!attempted.add(id)) return false;
        setDirty();
        return owner == null && chance > 0 && draw < chance && claim(id);
    }
    public synchronized boolean warnOnce(UUID id) {
        if (!warned.add(id)) return false;
        setDirty(); return true;
    }
    public static ShadowOwnership load(CompoundTag tag, HolderLookup.Provider lookup) {
        var d=new ShadowOwnership();
        if (tag.hasUUID("owner")) d.owner=tag.getUUID("owner");
        read(tag,"attempted",d.attempted); read(tag,"warned",d.warned); read(tag,"supported",d.supported);
        return d;
    }
    private static void read(CompoundTag tag,String key,Set<UUID> out) {
        var list=tag.getList(key,8);
        for(int i=0;i<list.size();i++) {
            try { out.add(UUID.fromString(list.getString(i))); } catch(IllegalArgumentException ignored) {}
        }
    }
    private static ListTag write(Set<UUID> from) {
        var list=new ListTag(); from.stream().sorted().forEach(id->list.add(StringTag.valueOf(id.toString())));return list;
    }
    @Override public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        if(owner!=null)tag.putUUID("owner",owner);
        tag.put("attempted",write(attempted));tag.put("warned",write(warned));tag.put("supported",write(supported));return tag;
    }
}
