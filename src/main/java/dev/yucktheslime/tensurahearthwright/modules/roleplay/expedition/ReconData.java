package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.LoadedStructureProof;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Bounded exact structure/NPC/player context, never a reward ledger. */
final class ReconData extends SavedData {
    static final long OFFER_TICKS=2400L, DEADLINE=24000L, REST=48000L, DWELL=100L, MAX_GAP=40L;
    static final int MAX=4,MAX_REST=256;
    enum Phase { OFFERED, ACTIVE, OBSERVED, EXPIRED }
    record Trip(UUID player,UUID npc,LoadedStructureProof.Evidence evidence,long offeredAt,Phase phase,UUID quest,long acceptedAt,long first,long last){
        Trip {
            Objects.requireNonNull(player);Objects.requireNonNull(npc);Objects.requireNonNull(evidence);Objects.requireNonNull(phase);
            if(player.equals(npc)||offeredAt<0||acceptedAt<0||offeredAt>Long.MAX_VALUE-REST-DEADLINE||acceptedAt>Long.MAX_VALUE-REST-DEADLINE
                ||(phase==Phase.ACTIVE||phase==Phase.OBSERVED)&&quest==null||evidence.dimension().length()>128||evidence.structureId().length()>128)
                throw new IllegalArgumentException("Invalid recon context");
        }
        long limit(){return phase==Phase.OFFERED?offeredAt+OFFER_TICKS:acceptedAt+DEADLINE;}
        Trip bind(UUID instance,long at){return new Trip(player,npc,evidence,offeredAt,Phase.ACTIVE,instance,at,-1,-1);}
        Trip expired(){return new Trip(player,npc,evidence,offeredAt,Phase.EXPIRED,quest,acceptedAt,-1,-1);}
        Trip observe(long now,boolean together){
            if(phase!=Phase.ACTIVE||now<acceptedAt||now>=limit())return this;
            if(!together)return first<0?this:new Trip(player,npc,evidence,offeredAt,phase,quest,acceptedAt,-1,-1);
            long began=first;
            if(began<0||last<0||now<last||now-last>MAX_GAP)began=now;
            Phase result=now-began>=DWELL?Phase.OBSERVED:Phase.ACTIVE;
            return new Trip(player,npc,evidence,offeredAt,result,quest,acceptedAt,began,now);
        }
    }
    private final LinkedHashMap<UUID,Trip> trips=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Long> rest=new LinkedHashMap<>();
    static ReconData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ReconData::new,ReconData::load,null),"tensura_hearthwright_ruin_recon");
    }
    List<Trip> all(){return List.copyOf(trips.values());}
    Trip of(UUID player){return trips.get(player);}
    boolean busy(UUID npc){return trips.values().stream().anyMatch(t->t.npc().equals(npc)&&t.phase()!=Phase.EXPIRED);}
    private static boolean sameSite(Trip a,Trip b){
        return a.evidence().dimension().equals(b.evidence().dimension())&&a.evidence().structureId().equals(b.evidence().structureId())
            &&a.evidence().startChunk()==b.evidence().startChunk();
    }
    boolean reserve(Trip t,long now){
        if(t.phase()!=Phase.OFFERED||t.offeredAt()!=now||trips.size()>=MAX||trips.containsKey(t.player())
            ||trips.values().stream().anyMatch(o->o.npc().equals(t.npc())||sameSite(o,t)))return false;
        if(rest.entrySet().removeIf(e->e.getValue()<=now))setDirty();
        if(rest.containsKey(t.player())||rest.size()>=MAX_REST)return false;
        trips.put(t.player(),t);rest.put(t.player(),now+REST);setDirty();return true;
    }
    void change(Trip old,Trip next){if(!old.equals(next)&&trips.replace(old.player(),old,next))setDirty();}
    void remove(Trip t){if(trips.remove(t.player(),t))setDirty();}
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        ListTag rows=new ListTag(),cooldowns=new ListTag();
        for(Trip t:trips.values()){
            CompoundTag tag=new CompoundTag();tag.putUUID("player",t.player());tag.putUUID("npc",t.npc());
            var e=t.evidence();var b=e.piece();tag.putString("dimension",e.dimension());tag.putString("structure",e.structureId());
            tag.putLong("startChunk",e.startChunk());tag.putLong("witness",e.witness().asLong());
            tag.putIntArray("piece",new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()});
            tag.putString("phase",t.phase().name());tag.putLong("offeredAt",t.offeredAt());tag.putLong("acceptedAt",t.acceptedAt());
            if(t.quest()!=null)tag.putUUID("quest",t.quest());rows.add(tag);
            // An in-progress dwell is deliberately not persisted; restart must reobserve the full five seconds.
        }
        rest.forEach((p,t)->{CompoundTag tag=new CompoundTag();tag.putUUID("player",p);tag.putLong("until",t);cooldowns.add(tag);});
        root.putInt("schema",1);root.put("trips",rows);root.put("rest",cooldowns);return root;
    }
    static ReconData load(CompoundTag root,HolderLookup.Provider provider){
        ReconData data=new ReconData();if(root.getInt("schema")!=1)return data;
        for(Tag row:root.getList("trips",Tag.TAG_COMPOUND)){
            if(data.trips.size()>=MAX)break;
            try{
                CompoundTag t=(CompoundTag)row;int[] b=t.getIntArray("piece");
                if(b.length!=6||b[0]>b[3]||b[1]>b[4]||b[2]>b[5])continue;
                var e=new LoadedStructureProof.Evidence(t.getString("dimension"),t.getString("structure"),t.getLong("startChunk"),BlockPos.of(t.getLong("witness")),
                    new LoadedStructureProof.Bounds(b[0],b[1],b[2],b[3],b[4],b[5]));
                Trip trip=new Trip(t.getUUID("player"),t.getUUID("npc"),e,t.getLong("offeredAt"),Phase.valueOf(t.getString("phase")),t.hasUUID("quest")?t.getUUID("quest"):null,t.getLong("acceptedAt"),-1,-1);
                if(data.trips.values().stream().noneMatch(o->o.npc().equals(trip.npc())||sameSite(o,trip)))data.trips.putIfAbsent(trip.player(),trip);
            }catch(RuntimeException ignored){}
        }
        for(Tag row:root.getList("rest",Tag.TAG_COMPOUND)){
            if(data.rest.size()>=MAX_REST)break;
            try{CompoundTag t=(CompoundTag)row;long until=t.getLong("until");if(until>0)data.rest.putIfAbsent(t.getUUID("player"),until);}catch(RuntimeException ignored){}
        }
        return data;
    }
}
