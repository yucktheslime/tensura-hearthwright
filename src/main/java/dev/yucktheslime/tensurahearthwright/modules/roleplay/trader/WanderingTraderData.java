package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local bounded claims, indexed by actual merchant UUID and actual MCA settlement ID. */
public final class WanderingTraderData extends SavedData {
    public static final String DATA_NAME="tensura_hearthwright_wandering_trader";
    public record Claim(int villageId,long tick,WanderingTraderPolicy.SourceKind source,UUID circumstance) {}
    private final LinkedHashMap<UUID,Claim> claims=new LinkedHashMap<>();

    public static WanderingTraderData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(WanderingTraderData::new,WanderingTraderData::load,null),DATA_NAME);
    }
    public boolean hasSeen(UUID entity){return claims.containsKey(entity);}
    public Claim claimFor(UUID entity){return claims.get(entity);}
    public int entityCount(){return claims.size();}
    public int prune(long now){
        int before=claims.size();
        if(claims.entrySet().removeIf(e->WanderingTraderPolicy.isExpired(e.getValue().tick(),now)))setDirty();
        return before-claims.size();
    }
    /** Reservation precedes exactly one native publication; ambiguous exceptions retain it. */
    public boolean reserve(UUID merchant,int village,WanderingTraderPolicy.SourceKind source,long now){
        if(merchant==null||village<0||source==null||source==WanderingTraderPolicy.SourceKind.OPTIONAL_COMPAT_TRADER||now<0)return false;
        for(Claim c:claims.values())if(now<c.tick())return false;
        prune(now);
        int active=0;long last=-1;boolean settlementActive=false;
        for(Claim c:claims.values()){
            if(now-c.tick()<WanderingTraderPolicy.OFFER_DURATION_TICKS)active++;
            if(c.villageId()==village){
                last=Math.max(last,c.tick());
                settlementActive|=now-c.tick()<WanderingTraderPolicy.OFFER_DURATION_TICKS;
            }
        }
        if(active>=WanderingTraderPolicy.MAX_WORLD_OFFERS||!WanderingTraderPolicy.evaluate(true,hasSeen(merchant),now,last,
            settlementActive,true,true,claims.size(),source).allow())return false;
        claims.put(merchant,new Claim(village,now,source,null));setDirty();return true;
    }
    public void rejected(UUID merchant){
        Claim c=claims.get(merchant);
        if(c!=null&&c.circumstance()==null){claims.remove(merchant);setDirty();}
    }
    public void published(UUID merchant,UUID circumstance){
        Claim c=claims.get(merchant);
        if(c!=null&&c.circumstance()==null&&circumstance!=null){
            claims.put(merchant,new Claim(c.villageId(),c.tick(),c.source(),circumstance));setDirty();
        }
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        ListTag list=new ListTag();
        claims.forEach((uuid,c)->{CompoundTag row=new CompoundTag();row.putUUID("entity",uuid);
            row.putInt("village",c.villageId());row.putLong("tick",c.tick());row.putString("source",c.source().name());
            if(c.circumstance()!=null)row.putUUID("circumstance",c.circumstance());list.add(row);});
        tag.putInt("schema",1);tag.put("claims",list);return tag;
    }
    public static WanderingTraderData load(CompoundTag tag,HolderLookup.Provider provider){
        WanderingTraderData data=new WanderingTraderData();
        if(tag.getInt("schema")!=1)return data;
        for(Tag value:tag.getList("claims",Tag.TAG_COMPOUND)){
            if(data.claims.size()>=WanderingTraderPolicy.MAX_LEDGER_ENTRIES)break;
            try{
                CompoundTag t=(CompoundTag)value;int village=t.getInt("village");long tick=t.getLong("tick");
                var source=WanderingTraderPolicy.SourceKind.valueOf(t.getString("source"));
                if(village>=0&&tick>=0&&source!=WanderingTraderPolicy.SourceKind.OPTIONAL_COMPAT_TRADER)
                    data.claims.putIfAbsent(t.getUUID("entity"),new Claim(village,tick,source,t.hasUUID("circumstance")?t.getUUID("circumstance"):null));
            }catch(RuntimeException ignored){}
        }
        return data;
    }
}
