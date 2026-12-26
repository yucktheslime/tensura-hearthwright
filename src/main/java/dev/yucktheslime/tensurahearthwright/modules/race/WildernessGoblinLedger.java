package dev.yucktheslime.tensurahearthwright.modules.race;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local living encounter IDs. Unloading and changing dimensions do not free a slot. */
public final class WildernessGoblinLedger extends SavedData {
    public static final int MAX_TRACKED=128;
    public static final int REGION_SPACING=128;
    private final Map<UUID,BlockPos> living=new LinkedHashMap<>();
    private long nextAttempt;
    private boolean overflow;
    public static WildernessGoblinLedger get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(WildernessGoblinLedger::new,WildernessGoblinLedger::load,null),"tensura_hearthwright_wilderness_goblins");
    }
    public long nextAttempt(){return nextAttempt;}
    public void defer(long now,int ticks){nextAttempt=Math.max(0,now)+Math.max(200,ticks);setDirty();}
    public int size(){return living.size();}
    public boolean contains(UUID id){return living.containsKey(id);}
    public List<UUID> ids(){return List.copyOf(living.keySet());}
    public boolean mayReserve(BlockPos pos,int cap){
        if(overflow||cap<=0||living.size()>=Math.min(cap,MAX_TRACKED)||pos==null)return false;
        for(BlockPos p:living.values()){
            long dx=(long)p.getX()-pos.getX(),dz=(long)p.getZ()-pos.getZ();
            if(dx*dx+dz*dz<(long)REGION_SPACING*REGION_SPACING)return false;
        }
        return true;
    }
    public boolean reserve(UUID id,BlockPos pos,int cap){
        if(id==null||living.containsKey(id)||!mayReserve(pos,cap))return false;
        living.put(id,pos.immutable());setDirty();return true;
    }
    /** Reconcile a loaded genuine marker after data rollback; never evict a different living NPC. */
    public void observe(UUID id,BlockPos pos){
        if(id==null||pos==null||living.containsKey(id))return;
        if(living.size()>=MAX_TRACKED){overflow=true;setDirty();return;}
        living.put(id,pos.immutable());setDirty();
    }
    public void removed(UUID id){if(living.remove(id)!=null)setDirty();}
    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider regs){
        out.putInt("schema",1);out.putLong("nextAttempt",nextAttempt);out.putBoolean("overflow",overflow);
        ListTag l=new ListTag();for(var e:living.entrySet()){CompoundTag t=new CompoundTag();t.putUUID("id",e.getKey());t.putLong("anchor",e.getValue().asLong());l.add(t);}
        out.put("living",l);return out;
    }
    public static WildernessGoblinLedger load(CompoundTag in,HolderLookup.Provider regs){
        WildernessGoblinLedger book=new WildernessGoblinLedger();
        if(in.getInt("schema")!=1){book.overflow=true;return book;}
        book.nextAttempt=Math.max(0,in.getLong("nextAttempt"));book.overflow=in.getBoolean("overflow");
        ListTag list=in.getList("living",Tag.TAG_COMPOUND);
        if(list.size()>MAX_TRACKED)book.overflow=true;
        for(int i=0;i<Math.min(MAX_TRACKED,list.size());i++){
            CompoundTag e=list.getCompound(i);
            if(!e.hasUUID("id")||!e.contains("anchor",Tag.TAG_LONG)){book.overflow=true;continue;}
            book.living.putIfAbsent(e.getUUID("id"),BlockPos.of(e.getLong("anchor")));
        }
        return book;
    }
}
