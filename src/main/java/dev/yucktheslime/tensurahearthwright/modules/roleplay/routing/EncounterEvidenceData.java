package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local bounded observation log; not quest, standing, title, or reward authority. */
public final class EncounterEvidenceData extends SavedData {
    private static final int MAX_DEATHS=128;
    public static final long OFFER_DURATION=72000L, VILLAGE_COOLDOWN=168000L, CLAIM_RETENTION=336000L;
    private record Claim(int village,long tick,UUID circumstance,int family,String scope,long familyUntil) {}
    private static String scope(ObservedDeath death,WorldEventRouting.Family family,int village){
        BlockPos p=BlockPos.of(death.position());
        return NativeStoryRoutes.cooldownScope(family,death.dimension(),p.getX(),p.getZ(),village);
    }
    public record ObservedDeath(UUID entity,UUID player,String entityType,String dimension,long tick,Long position){
        /** Old schema and historical fixture records lack a witnessed location; never seed an offer from them. */
        public ObservedDeath(UUID entity,UUID player,String entityType,String dimension,long tick){this(entity,player,entityType,dimension,tick,null);}
        public ObservedDeath {
            Objects.requireNonNull(entity);Objects.requireNonNull(player);
            if(entityType==null||dimension==null||entityType.length()>128||dimension.length()>128||tick<0)
                throw new IllegalArgumentException("invalid boss death evidence");
        }
    }
    private final LinkedHashMap<UUID,ObservedDeath> deaths=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Claim> claims=new LinkedHashMap<>();
    public static EncounterEvidenceData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(EncounterEvidenceData::new,EncounterEvidenceData::load,null),"tensura_hearthwright_encounter_evidence");
    }
    public List<ObservedDeath> recent(){return List.copyOf(deaths.values());}
    public boolean record(ObservedDeath death){
        if(deaths.containsKey(death.entity())||claims.containsKey(death.entity()))return false;
        if(deaths.size()>=MAX_DEATHS)deaths.remove(deaths.keySet().iterator().next());
        deaths.put(death.entity(),death);setDirty();return true;
    }
    /** Reservation immediately precedes the native call. An ambiguous exception leaves it reserved, not retried. */
    public boolean reserve(ObservedDeath death,int village,long now,int worldCap){
        return reserve(death,village,now,worldCap,null);
    }
    public boolean cooledForStory(ObservedDeath death,WorldEventRouting.Family family,int village,long now){
        if(death.position()==null||family==null||now<death.tick())return false;
        String key=scope(death,family,village);
        for(Claim c:claims.values()){
            if(now<c.tick())return false;
            if(c.family()==family.number()&&c.scope().equals(key)&&now<c.familyUntil())return false;
        }
        return true;
    }
    /** Same victim claim as the generic aftermath quest, plus the native family-sector cooldown. */
    public boolean reserveStory(ObservedDeath death,int village,long now,int worldCap,WorldEventRouting.Family family){
        return family!=null&&cooledForStory(death,family,village,now)&&reserve(death,village,now,worldCap,family);
    }
    private boolean reserve(ObservedDeath death,int village,long now,int worldCap,WorldEventRouting.Family family){
        if(village<0||worldCap<1||death.position()==null||now<death.tick()||!death.equals(deaths.get(death.entity()))||claims.containsKey(death.entity()))return false;
        if(claims.entrySet().removeIf(e->now>=e.getValue().tick()&&now-e.getValue().tick()>=CLAIM_RETENTION&&now>=e.getValue().familyUntil()))setDirty();
        if(claims.size()>=MAX_DEATHS)return false;
        int active=0;
        for(Claim c:claims.values()){
            if(now<c.tick())return false; // an unexpected backward clock is not a new opportunity
            if(now-c.tick()<OFFER_DURATION)active++;
            if(c.village()==village&&now-c.tick()<VILLAGE_COOLDOWN)return false;
        }
        if(active>=worldCap)return false;
        claims.put(death.entity(),new Claim(village,now,null,family==null?0:family.number(),family==null?"":scope(death,family,village),family==null?0:now+family.cooldownTicks()));setDirty();return true;
    }
    public boolean claimed(UUID entity){return claims.containsKey(entity);}
    public Optional<UUID> publishedCircumstance(UUID entity){Claim c=claims.get(entity);return Optional.ofNullable(c==null?null:c.circumstance());}
    /** Only an explicit native null (no circumstance) releases the reservation; exceptions remain fail-closed. */
    public void rejected(UUID entity){Claim c=claims.get(entity);if(c!=null&&c.circumstance()==null){claims.remove(entity);setDirty();}}
    public void published(UUID entity,UUID circumstance){
        Claim c=claims.get(entity);
        if(c!=null&&c.circumstance()==null&&circumstance!=null){claims.put(entity,new Claim(c.village(),c.tick(),circumstance,c.family(),c.scope(),c.familyUntil()));setDirty();}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        ListTag list=new ListTag();
        for(var d:deaths.values()){
            CompoundTag item=new CompoundTag();
            item.putUUID("entity",d.entity());item.putUUID("player",d.player());
            item.putString("type",d.entityType());item.putString("dimension",d.dimension());item.putLong("tick",d.tick());if(d.position()!=null)item.putLong("position",d.position());
            list.add(item);
        }
        ListTag reservations=new ListTag();
        claims.forEach((entity,c)->{CompoundTag entry=new CompoundTag();entry.putUUID("entity",entity);entry.putInt("village",c.village());entry.putLong("tick",c.tick());if(c.circumstance()!=null)entry.putUUID("circumstance",c.circumstance());if(c.family()!=0){entry.putInt("family",c.family());entry.putString("scope",c.scope());entry.putLong("family_until",c.familyUntil());}reservations.add(entry);});
        tag.putInt("schema",3);tag.put("deaths",list);tag.put("claims",reservations);return tag;
    }
    public static EncounterEvidenceData load(CompoundTag tag,HolderLookup.Provider provider){
        EncounterEvidenceData data=new EncounterEvidenceData();
        int schema=tag.getInt("schema");if(schema!=1&&schema!=2&&schema!=3)return data;
        for(Tag value:tag.getList("deaths",Tag.TAG_COMPOUND)){
            if(data.deaths.size()>=MAX_DEATHS)break;
            try{
                CompoundTag t=(CompoundTag)value;
                var death=new ObservedDeath(t.getUUID("entity"),t.getUUID("player"),t.getString("type"),t.getString("dimension"),t.getLong("tick"),schema>=2&&t.contains("position",Tag.TAG_LONG)?t.getLong("position"):null);
                data.deaths.putIfAbsent(death.entity(),death);
            }catch(RuntimeException ignored){}
        }
        if(schema>=2)for(Tag value:tag.getList("claims",Tag.TAG_COMPOUND)){
            if(data.claims.size()>=MAX_DEATHS)break;
            try{
                CompoundTag t=(CompoundTag)value;int village=t.getInt("village");long tick=t.getLong("tick");
                int family=schema==3?t.getInt("family"):0;
                String scope=schema==3?t.getString("scope"):"";
                long until=schema==3?t.getLong("family_until"):0;
                if(family<0||family>36||scope.length()>196||family==0&&(!scope.isEmpty()||until!=0)||family!=0&&(scope.isBlank()||until<tick||until-tick>30*WorldEventRouting.TICKS_PER_DAY))continue;
                if(village>=0&&tick>=0)data.claims.putIfAbsent(t.getUUID("entity"),new Claim(village,tick,t.hasUUID("circumstance")?t.getUUID("circumstance"):null,family,scope,until));
            }catch(RuntimeException ignored){}
        }
        return data;
    }
}
