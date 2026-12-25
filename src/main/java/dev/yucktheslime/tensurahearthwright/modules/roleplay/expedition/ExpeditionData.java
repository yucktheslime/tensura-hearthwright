package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Bounded world-local encounter context. Never a payout ledger; MCA owns quest history and rewards. */
final class ExpeditionData extends SavedData {
    static final long OFFER_TICKS=2400L, DEADLINE=24000L, REST=48000L;
    static final int MAX=6, MAX_REST=256;
    enum Phase { OFFERED, ACTIVE, KILLED, EXPIRED }
    record Trip(UUID player,UUID npc,UUID boss,String dimension,String bossType,long point,long offeredAt,
                Phase phase,UUID quest,long acceptedAt) {
        Trip {
            Objects.requireNonNull(player);Objects.requireNonNull(npc);Objects.requireNonNull(boss);Objects.requireNonNull(phase);
            if(player.equals(npc)||player.equals(boss)||npc.equals(boss)||dimension==null||bossType==null||dimension.length()>128||bossType.length()>128
                ||offeredAt<0||acceptedAt<0||offeredAt>Long.MAX_VALUE-REST-DEADLINE||acceptedAt>Long.MAX_VALUE-REST-DEADLINE||(phase==Phase.ACTIVE||phase==Phase.KILLED)&&quest==null)throw new IllegalArgumentException("invalid expedition");
        }
        long limit(){return phase==Phase.OFFERED?offeredAt+OFFER_TICKS:acceptedAt+DEADLINE;}
        Trip bind(UUID instance,long at){return new Trip(player,npc,boss,dimension,bossType,point,offeredAt,Phase.ACTIVE,instance,at);}
        Trip killed(){return new Trip(player,npc,boss,dimension,bossType,point,offeredAt,Phase.KILLED,quest,acceptedAt);}
        Trip expired(){return new Trip(player,npc,boss,dimension,bossType,point,offeredAt,Phase.EXPIRED,quest,acceptedAt);}
        Trip target(BlockPos pos){return new Trip(player,npc,boss,dimension,bossType,pos.asLong(),offeredAt,phase,quest,acceptedAt);}
    }
    private final LinkedHashMap<UUID,Trip> trips=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Long> rest=new LinkedHashMap<>();
    static ExpeditionData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ExpeditionData::new,ExpeditionData::load,null),"tensura_hearthwright_expeditions");
    }
    List<Trip> all(){return List.copyOf(trips.values());}
    Trip of(UUID player){return trips.get(player);}
    boolean busy(UUID npc){return trips.values().stream().anyMatch(t->t.npc().equals(npc)&&t.phase()!=Phase.EXPIRED);}
    boolean reserve(Trip t,long now){
        if(t.phase()!=Phase.OFFERED||t.offeredAt()!=now||trips.size()>=MAX||trips.containsKey(t.player())
            ||trips.values().stream().anyMatch(o->o.npc().equals(t.npc())||o.boss().equals(t.boss())))return false;
        if(rest.entrySet().removeIf(e->e.getValue()<=now))setDirty();
        if(rest.containsKey(t.player())||rest.size()>=MAX_REST)return false;
        trips.put(t.player(),t);rest.put(t.player(),now+REST);setDirty();return true;
    }
    void change(Trip old,Trip next){if(trips.replace(old.player(),old,next))setDirty();}
    void remove(Trip t){if(trips.remove(t.player(),t))setDirty();}
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        ListTag rows=new ListTag(),cooldowns=new ListTag();
        for(Trip t:trips.values()){
            CompoundTag tag=new CompoundTag();tag.putUUID("player",t.player());tag.putUUID("npc",t.npc());tag.putUUID("boss",t.boss());
            tag.putString("dimension",t.dimension());tag.putString("bossType",t.bossType());tag.putLong("point",t.point());
            tag.putLong("offeredAt",t.offeredAt());tag.putString("phase",t.phase().name());tag.putLong("acceptedAt",t.acceptedAt());
            if(t.quest()!=null)tag.putUUID("quest",t.quest());rows.add(tag);
        }
        rest.forEach((p,t)->{CompoundTag tag=new CompoundTag();tag.putUUID("player",p);tag.putLong("until",t);cooldowns.add(tag);});
        root.putInt("schema",1);root.put("trips",rows);root.put("rest",cooldowns);return root;
    }
    static ExpeditionData load(CompoundTag root,HolderLookup.Provider provider){
        ExpeditionData data=new ExpeditionData();
        if(root.getInt("schema")!=1)return data;
        for(Tag v:root.getList("trips",Tag.TAG_COMPOUND)){
            if(data.trips.size()>=MAX)break;
            try{
                CompoundTag t=(CompoundTag)v;
                Trip trip=new Trip(t.getUUID("player"),t.getUUID("npc"),t.getUUID("boss"),t.getString("dimension"),t.getString("bossType"),t.getLong("point"),t.getLong("offeredAt"),
                    Phase.valueOf(t.getString("phase")),t.hasUUID("quest")?t.getUUID("quest"):null,t.getLong("acceptedAt"));
                if(data.trips.values().stream().noneMatch(o->o.npc().equals(trip.npc())||o.boss().equals(trip.boss())))data.trips.putIfAbsent(trip.player(),trip);
            }catch(RuntimeException ignored){}
        }
        for(Tag v:root.getList("rest",Tag.TAG_COMPOUND)){
            if(data.rest.size()>=MAX_REST)break;
            try{CompoundTag t=(CompoundTag)v;long until=t.getLong("until");if(until>0)data.rest.putIfAbsent(t.getUUID("player"),until);}catch(RuntimeException ignored){}
        }
        return data;
    }
}
