package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;

/** The overworld is the single authority even when the summon changes dimension. */
public final class HerSummonSavedData extends SavedData {
    public static final String ID="hearthwright_her_summon";
    private State state=State.empty();
    private CompoundTag dormant=new CompoundTag();
    public static HerSummonSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(HerSummonSavedData::new,HerSummonSavedData::load,null),ID);
    }
    public State state(){return state;}
    public CompoundTag dormant(){return dormant.copy();}
    boolean change(State next){
        if(next.equals(state))return false;
        state=next;setDirty();return true;
    }
    void archive(CompoundTag snapshot){dormant=snapshot.copy();setDirty();}
    void forgetArchive(){dormant=new CompoundTag();setDirty();}
    public static HerSummonSavedData load(CompoundTag tag,HolderLookup.Provider lookup){
        HerSummonSavedData d=new HerSummonSavedData();
        UUID owner=null,actor=null;
        try{
            owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;
            actor=tag.hasUUID("Actor")?tag.getUUID("Actor"):null;
            if(!tag.contains("Phase")) throw new IllegalArgumentException("missing phase");
            Phase phase=Phase.valueOf(tag.getString("Phase"));
            ListTag list=tag.getList("Supplies",8);List<EarthItem> items=new ArrayList<>();
            for(int i=0;i<list.size();i++)items.add(EarthItem.valueOf(list.getString(i)));
            if(tag.contains("Tier")){
                int tier=tag.getInt("Tier");
                // Earlier CI candidate had five levels. Shift old progress without refill or resetting identity.
                if(!tag.contains("ProgressionSchema")&&tier>=2){tier++;if(tier==MAX_TIER)items=new ArrayList<>(ORDER);}
                d.state=new State(phase,owner,actor,tag.getLong("Generation"),items,tier,tag.getInt("Uses"),tag.getBoolean("Legendary"),tag.getBoolean("Permanent"));
            } else if(phase==Phase.UNBOUND) d.state=State.empty();
            else if(phase==Phase.LOCKED) d.state=State.locked(owner,actor);
            else if(phase==Phase.PREPARING_FIRST) d.state=new State(phase,owner,actor,0,List.of(),0,0,false,false);
            else {
                // Migration from pre-progression candidates: retain identity and one finite legacy utility.
                EarthItem item=items.isEmpty()?EarthItem.SPRAY:items.getFirst();
                d.state=new State(phase,owner,actor,tag.getLong("Generation"),items.isEmpty()?List.of():List.of(item),ORDER.indexOf(item)+1,items.isEmpty()?0:durability(item),false,false);
            }
            d.dormant=tag.getCompound("Dormant").copy();
            if((phase==Phase.DISMISSED||phase==Phase.PREPARING_RETURN)&&(!d.dormant.hasUUID("UUID")||!actor.equals(d.dormant.getUUID("UUID"))))throw new IllegalArgumentException("invalid dormant identity");
        }catch(RuntimeException ex){d.state=State.locked(owner,actor);d.dormant=new CompoundTag();}
        return d;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
        tag.putString("Phase",state.phase().name());
        if(state.owner()!=null)tag.putUUID("Owner",state.owner());
        if(state.actor()!=null)tag.putUUID("Actor",state.actor());
        tag.putLong("Generation",state.generation());tag.putInt("ProgressionSchema",2);tag.putInt("Tier",state.tier());tag.putInt("Uses",state.uses());tag.putBoolean("Legendary",state.legendary());tag.putBoolean("Permanent",state.permanent());
        ListTag items=new ListTag();state.supplies().forEach(i->items.add(StringTag.valueOf(i.name())));tag.put("Supplies",items);
        if(!dormant.isEmpty())tag.put("Dormant",dormant.copy());
        return tag;
    }
}
