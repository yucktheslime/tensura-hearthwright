package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * One living True Dragon of each kind in the whole world. The seat is saved with the world, so a dragon in an unloaded place or another
 * dimension still holds it. Only death, or being removed for good, gives it up. An Ice and Fire dragon that became a True Dragon counts for
 * its element: fire is Scorch, ice is Frost, lightning is Storm.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonThrones extends SavedData {
    public record Seat(UUID id, String name) {}

    private final Map<String, Seat> seats = new TreeMap<>();

    public static DragonThrones get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(DragonThrones::new, DragonThrones::load, null), "tensura_hearthwright_dragon_thrones");
    }

    public Map<String, Seat> seats() { return Map.copyOf(seats); }

    /** Who already is the dragon of this kind, or null when this one may be. */
    public static Seat takenBy(ServerLevel level, String kind, UUID me) {
        if (!SuperPatchConfig.ONE_DRAGON_PER_LINEAGE.get()) return null;
        Seat s = get(level).seats.get(kind);
        return s == null || s.id().equals(me) ? null : s;
    }

    /** Takes the seat if it is free. Never pushes anyone off it. */
    public static void claim(ServerLevel level, String kind, LivingEntity dragon) {
        DragonThrones all = get(level);
        Seat now = all.seats.get(kind), mine = new Seat(dragon.getUUID(), dragon.getName().getString());
        if (mine.equals(now) || now != null && !now.id().equals(mine.id())) return;
        all.seats.put(kind, mine);
        all.setDirty();
    }

    public static void leave(ServerLevel level, UUID dragon) {
        DragonThrones all = get(level);
        if (all.seats.values().removeIf(s -> s.id().equals(dragon))) all.setDirty();
    }

    public boolean clear(String kind) {
        boolean gone = seats.remove(kind) != null;
        if (gone) setDirty();
        return gone;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof TrueDragonEntity d && !d.isDeadOrDying()) claim(level, d.getSpecies(), d);
    }

    /** Totems and the like cancel a death, so this comes last. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level() instanceof ServerLevel level && DragonHumanizationService.supported(e)) leave(level, e.getUUID());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        seats.forEach((kind, s) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", s.id());
            t.putString("name", s.name());
            all.put(kind, t);
        });
        tag.put("seats", all);
        return tag;
    }

    public static DragonThrones load(CompoundTag tag, HolderLookup.Provider registries) {
        DragonThrones out = new DragonThrones();
        CompoundTag all = tag.getCompound("seats");
        for (String kind : all.getAllKeys()) {
            CompoundTag t = all.getCompound(kind);
            if (t.hasUUID("id")) out.seats.put(kind, new Seat(t.getUUID("id"), t.getString("name")));
        }
        return out;
    }
}
