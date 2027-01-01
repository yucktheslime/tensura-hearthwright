package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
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
    private record Site(String roostDimension, long roost, String lastDimension, long last) {}
    private final Map<String, Site> sites = new TreeMap<>();

    /** Guardian safety only: stable observed roost + latest known position, not a new war/land-claim system. */
    private void note(ServerLevel level, String kind, LivingEntity dragon) {
        Seat seat=seats.get(kind);
        if(seat==null||!seat.id().equals(dragon.getUUID()))return;
        String dim=level.dimension().location().toString(); long pos=dragon.blockPosition().asLong();
        Site old=sites.get(kind);
        Site next=old==null?new Site(dim,pos,dim,pos):new Site(old.roostDimension,old.roost,dim,pos);
        if(!next.equals(old)){sites.put(kind,next);setDirty();}
    }
    private static boolean near(BlockPos pos,long site,int radius){
        BlockPos p=BlockPos.of(site);double dx=(double)pos.getX()-p.getX(),dz=(double)pos.getZ()-p.getZ();
        return dx*dx+dz*dz<=radius*(double)radius;
    }
    public static boolean outsideOtherDomains(ServerLevel level,BlockPos pos,String ownKind,int radius) {
        DragonThrones t=get(level);String dim=level.dimension().location().toString();
        for(String kind:t.seats.keySet()){
            if(kind.equals(ownKind))continue;
            Site site=t.sites.get(kind);
            // Migrated legacy reservation with no location: fail closed until the entity is next observed.
            if(site==null)return false;
            if(dim.equals(site.roostDimension)&&near(pos,site.roost,radius)||dim.equals(site.lastDimension)&&near(pos,site.last,radius))return false;
        }
        return true;
    }
    @SubscribeEvent public static void observePosition(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof TrueDragonEntity d)||!(d.level() instanceof ServerLevel level)
            ||!d.isAlive()||(d.tickCount+d.getId())%200!=0)return;
        get(level).note(level,d.getSpecies(),d);
    }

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
        if (now != null && !now.id().equals(mine.id())) return;
        if(mine.equals(now)){all.note(level,kind,dragon);return;}
        all.seats.put(kind, mine);
        all.note(level,kind,dragon);
        all.setDirty();
    }

    public static void leave(ServerLevel level, UUID dragon) {
        DragonThrones all = get(level);
        if (all.seats.entrySet().removeIf(s -> {if(s.getValue().id().equals(dragon)){all.sites.remove(s.getKey());return true;}return false;})) all.setDirty();
    }

    public boolean clear(String kind) {
        boolean gone = seats.remove(kind) != null;
        if (gone) {sites.remove(kind);setDirty();}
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
            Site site=sites.get(kind);if(site!=null){t.putString("roostDimension",site.roostDimension);t.putLong("roost",site.roost);t.putString("lastDimension",site.lastDimension);t.putLong("last",site.last);}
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
            if (t.hasUUID("id")) {out.seats.put(kind, new Seat(t.getUUID("id"), t.getString("name")));
                if(t.contains("roostDimension")&&t.contains("lastDimension"))out.sites.put(kind,new Site(t.getString("roostDimension"),t.getLong("roost"),t.getString("lastDimension"),t.getLong("last")));
            }
        }
        return out;
    }
}
