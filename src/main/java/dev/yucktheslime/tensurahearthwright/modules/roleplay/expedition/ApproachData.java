package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Bounded world-local physical approach context. Never a payout ledger; MCA owns quest history and rewards. */
final class ApproachData extends SavedData {
    static final long OFFER_TICKS=2400L, DEADLINE=24000L, REST=48000L;
    static final int MAX=4, MAX_REST=256;
    enum Phase { OFFERED, ACTIVE, ARRIVED, EXPIRED }
    record Trip(UUID player,UUID npc,String dimension,long point,long offeredAt,
                Phase phase,UUID quest,long acceptedAt) {
        Trip {
            Objects.requireNonNull(player);Objects.requireNonNull(npc);Objects.requireNonNull(phase);
            if(player.equals(npc)||dimension==null||dimension.length()>128
                ||offeredAt<0||acceptedAt<0||offeredAt>Long.MAX_VALUE-REST-DEADLINE||acceptedAt>Long.MAX_VALUE-REST-DEADLINE||(phase==Phase.ACTIVE||phase==Phase.ARRIVED)&&quest==null)throw new IllegalArgumentException("invalid dungeon approach");
        }
        long limit(){return phase==Phase.OFFERED?offeredAt+OFFER_TICKS:acceptedAt+DEADLINE;}
        Trip bind(UUID instance,long at){return new Trip(player,npc,dimension,point,offeredAt,Phase.ACTIVE,instance,at);}
        Trip arrived(){return new Trip(player,npc,dimension,point,offeredAt,Phase.ARRIVED,quest,acceptedAt);}
        Trip expired(){return new Trip(player,npc,dimension,point,offeredAt,Phase.EXPIRED,quest,acceptedAt);}
    }
    private final LinkedHashMap<UUID,Trip> trips=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Long> rest=new LinkedHashMap<>();
    static ApproachData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ApproachData::new,ApproachData::load,null),"tensura_hearthwright_dungeon_approaches");
    }
    List<Trip> all(){return List.copyOf(trips.values());}
    Trip of(UUID player){return trips.get(player);}
    boolean busy(UUID npc){return trips.values().stream().anyMatch(t->t.npc().equals(npc)&&t.phase()!=Phase.EXPIRED);}
    boolean reserve(Trip t,long now){
        if(t.phase()!=Phase.OFFERED||t.offeredAt()!=now||trips.size()>=MAX||trips.containsKey(t.player())
            ||trips.values().stream().anyMatch(o->o.npc().equals(t.npc())||o.dimension().equals(t.dimension())&&o.point()==t.point()))return false;
        if(rest.entrySet().removeIf(e->e.getValue()<=now))setDirty();
        if(rest.containsKey(t.player())||rest.size()>=MAX_REST)return false;
        trips.put(t.player(),t);rest.put(t.player(),now+REST);setDirty();return true;
    }
    void change(Trip old,Trip next){if(trips.replace(old.player(),old,next))setDirty();}
    void remove(Trip t){if(trips.remove(t.player(),t))setDirty();}
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        ListTag rows=new ListTag(),cooldowns=new ListTag();
        for(Trip t:trips.values()){
            CompoundTag tag=new CompoundTag();tag.putUUID("player",t.player());tag.putUUID("npc",t.npc());
            tag.putString("dimension",t.dimension());tag.putLong("point",t.point());
            tag.putLong("offeredAt",t.offeredAt());tag.putString("phase",t.phase().name());tag.putLong("acceptedAt",t.acceptedAt());
            if(t.quest()!=null)tag.putUUID("quest",t.quest());rows.add(tag);
        }
        rest.forEach((p,t)->{CompoundTag tag=new CompoundTag();tag.putUUID("player",p);tag.putLong("until",t);cooldowns.add(tag);});
        root.putInt("schema",1);root.put("trips",rows);root.put("rest",cooldowns);return root;
    }
    static ApproachData load(CompoundTag root,HolderLookup.Provider provider){
        ApproachData data=new ApproachData();
        if(root.getInt("schema")!=1)return data;
        for(Tag v:root.getList("trips",Tag.TAG_COMPOUND)){
            if(data.trips.size()>=MAX)break;
            try{
                CompoundTag t=(CompoundTag)v;
                Trip trip=new Trip(t.getUUID("player"),t.getUUID("npc"),t.getString("dimension"),t.getLong("point"),t.getLong("offeredAt"),
                    Phase.valueOf(t.getString("phase")),t.hasUUID("quest")?t.getUUID("quest"):null,t.getLong("acceptedAt"));
                if(data.trips.values().stream().noneMatch(o->o.npc().equals(trip.npc())||o.dimension().equals(trip.dimension())&&o.point()==trip.point()))data.trips.putIfAbsent(trip.player(),trip);
            }catch(RuntimeException ignored){}
        }
        for(Tag v:root.getList("rest",Tag.TAG_COMPOUND)){
            if(data.rest.size()>=MAX_REST)break;
            try{CompoundTag t=(CompoundTag)v;long until=t.getLong("until");if(until>0)data.rest.putIfAbsent(t.getUUID("player"),until);}catch(RuntimeException ignored){}
        }
        return data;
    }
}
