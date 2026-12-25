package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local bounded observation log; not quest, standing, title, or reward authority. */
public final class EncounterEvidenceData extends SavedData {
    private static final int MAX_DEATHS=128;
    public record ObservedDeath(UUID entity,UUID player,String entityType,String dimension,long tick){
        public ObservedDeath {
            Objects.requireNonNull(entity);Objects.requireNonNull(player);
            if(entityType==null||dimension==null||entityType.length()>128||dimension.length()>128||tick<0)
                throw new IllegalArgumentException("invalid boss death evidence");
        }
    }
    private final LinkedHashMap<UUID,ObservedDeath> deaths=new LinkedHashMap<>();
    public static EncounterEvidenceData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(EncounterEvidenceData::new,EncounterEvidenceData::load,null),"tensura_hearthwright_encounter_evidence");
    }
    public List<ObservedDeath> recent(){return List.copyOf(deaths.values());}
    public boolean record(ObservedDeath death){
        if(deaths.containsKey(death.entity()))return false;
        if(deaths.size()>=MAX_DEATHS)deaths.remove(deaths.keySet().iterator().next());
        deaths.put(death.entity(),death);setDirty();return true;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        ListTag list=new ListTag();
        for(var d:deaths.values()){
            CompoundTag item=new CompoundTag();
            item.putUUID("entity",d.entity());item.putUUID("player",d.player());
            item.putString("type",d.entityType());item.putString("dimension",d.dimension());item.putLong("tick",d.tick());
            list.add(item);
        }
        tag.putInt("schema",1);tag.put("deaths",list);return tag;
    }
    public static EncounterEvidenceData load(CompoundTag tag,HolderLookup.Provider provider){
        EncounterEvidenceData data=new EncounterEvidenceData();
        if(tag.getInt("schema")!=1)return data;
        for(Tag value:tag.getList("deaths",Tag.TAG_COMPOUND)){
            if(data.deaths.size()>=MAX_DEATHS)break;
            try{
                CompoundTag t=(CompoundTag)value;
                var death=new ObservedDeath(t.getUUID("entity"),t.getUUID("player"),t.getString("type"),t.getString("dimension"),t.getLong("tick"));
                data.deaths.putIfAbsent(death.entity(),death);
            }catch(RuntimeException ignored){}
        }
        return data;
    }
}
