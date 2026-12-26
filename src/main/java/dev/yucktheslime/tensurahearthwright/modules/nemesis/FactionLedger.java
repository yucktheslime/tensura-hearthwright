package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local ownership and membership. No entity spawning, loading, or client synchronization. */
public final class FactionLedger extends SavedData {
    public static final int MAX_FACTIONS=48, MAX_MEMBERS=1024, MAX_OPPONENTS=32;
    public record Faction(String id,String name,UUID owner,boolean fallen,String parent){}
    public record Membership(String faction,NemesisRank rank){}
    private final Map<String,Faction> factions=new LinkedHashMap<>();
    private final Map<UUID,Membership> members=new LinkedHashMap<>();
    private final Map<UUID,String> owners=new HashMap<>();
    private final Map<String,Map<UUID,Long>> opposition=new HashMap<>();
    public static FactionLedger get(ServerLevel l){return l.getServer().overworld().getDataStorage().computeIfAbsent(
        new Factory<>(FactionLedger::new,FactionLedger::load,null),"hearthwright_hidden_factions");}
    public static boolean validId(String id){return id!=null&&id.length()<=80&&id.matches("[a-z0-9_:-]+");}
    public Optional<Faction> faction(String id){return Optional.ofNullable(factions.get(id));}
    public Optional<Membership> member(UUID id){return Optional.ofNullable(members.get(id));}
    public Optional<Faction> owner(UUID id){return faction(owners.get(id));}
    public Optional<String> affiliation(UUID id){return Optional.ofNullable(owners.get(id)).or(()->member(id).map(Membership::faction));}
    public List<Faction> factions(){return List.copyOf(factions.values());}
    public static int kindCap(String id){return id.startsWith("main:")?12:id.startsWith("side:")?8:id.startsWith("wild:")?8:id.startsWith("legacy:")?16:0;}
    public boolean ensure(String id,String name){
        if(!validId(id)||name==null||name.isBlank()||name.length()>128)return false;
        if(factions.containsKey(id))return true;
        if(factions.size()>=MAX_FACTIONS||kindCap(id)==0)return false;
        String prefix=id.substring(0,id.indexOf(':')+1);
        if(factions.keySet().stream().filter(k->k.startsWith(prefix)).count()>=kindCap(id))return false;
        factions.put(id,new Faction(id,name,null,false,""));setDirty();return true;
    }
    /** Owner identity is unique. Explicit succession to a recorded deceased owner is supported. */
    public boolean claim(String id,UUID actor){
        Faction f=factions.get(id);if(f==null||actor==null)return false;
        String existing=owners.get(actor);Membership member=members.get(actor);
        if(existing!=null&&!existing.equals(id)||member!=null&&!member.faction().equals(id))return false;
        if(actor.equals(f.owner())&&!f.fallen())return true;
        if(f.owner()!=null&&!f.fallen())return false;
        if(f.owner()!=null)owners.remove(f.owner(),id);
        factions.put(id,new Faction(id,f.name(),actor,false,f.parent()));owners.put(actor,id);members.remove(actor);opposition.remove(id);setDirty();return true;
    }
    public boolean join(String id,UUID actor,NemesisRank rank){
        if(!factions.containsKey(id)||actor==null||rank==null||rank==NemesisRank.NONE||owners.containsKey(actor))return false;
        if(!members.containsKey(actor)&&members.size()>=MAX_MEMBERS)return false;
        members.put(actor,new Membership(id,rank));setDirty();return true;
    }
    public boolean leave(UUID actor){if(owners.containsKey(actor))return false;if(members.remove(actor)!=null)setDirty();return true;}
    public void death(UUID actor){
        String id=owners.get(actor);if(id!=null){Faction f=factions.get(id);if(f!=null&&!f.fallen()){factions.put(id,new Faction(id,f.name(),actor,true,f.parent()));opposition.remove(id);setDirty();}}
        if(members.remove(actor)!=null)setDirty();
    }
    public boolean link(String side,String main){
        Faction child=factions.get(side),parent=factions.get(main);
        if(child==null||parent==null||!side.startsWith("side:")||!main.startsWith("main:"))return false;
        factions.put(side,new Faction(child.id(),child.name(),child.owner(),child.fallen(),main));setDirty();return true;
    }
    private String root(String id){Faction f=factions.get(id);return f!=null&&!f.parent().isBlank()?f.parent():id;}
    public boolean same(UUID a,UUID b){Optional<String> x=affiliation(a),y=affiliation(b);return x.isPresent()&&y.isPresent()&&root(x.get()).equals(root(y.get()));}
    public void oppose(String faction,UUID player,long until,long now){
        Faction f=factions.get(faction);if(f==null||f.owner()==null||f.fallen()||player==null||until<=now)return;
        Map<UUID,Long> m=opposition.computeIfAbsent(faction,k->new LinkedHashMap<>());
        m.entrySet().removeIf(e->e.getValue()<=now);
        if(!m.containsKey(player)&&m.size()>=MAX_OPPONENTS)return;
        m.merge(player,until,Math::max);setDirty();
    }
    public boolean hostile(String id,UUID player,long now){
        Faction f=factions.get(id);return f!=null&&f.owner()!=null&&!f.fallen()&&opposition.getOrDefault(id,Map.of()).getOrDefault(player,0L)>now;
    }
    public List<UUID> opponents(String id,long now){return opposition.getOrDefault(id,Map.of()).entrySet().stream().filter(e->e.getValue()>now).map(Map.Entry::getKey).toList();}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider reg){
        t.putInt("version",1);ListTag fs=new ListTag(),ms=new ListTag(),os=new ListTag();
        for(var f:factions.values()){CompoundTag x=new CompoundTag();x.putString("id",f.id());x.putString("name",f.name());if(f.owner()!=null)x.putUUID("owner",f.owner());x.putBoolean("fallen",f.fallen());x.putString("parent",f.parent());fs.add(x);}
        for(var e:members.entrySet()){CompoundTag x=new CompoundTag();x.putUUID("uuid",e.getKey());x.putString("faction",e.getValue().faction());x.putString("rank",e.getValue().rank().getSerializedName());ms.add(x);}
        for(var e:opposition.entrySet())for(var p:e.getValue().entrySet()){CompoundTag x=new CompoundTag();x.putString("faction",e.getKey());x.putUUID("player",p.getKey());x.putLong("until",p.getValue());os.add(x);}
        t.put("factions",fs);t.put("members",ms);t.put("opposition",os);return t;
    }
    public static FactionLedger load(CompoundTag t,HolderLookup.Provider reg){
        FactionLedger l=new FactionLedger();if(t.getInt("version")!=1)return l;
        int n=0;for(Tag v:t.getList("factions",Tag.TAG_COMPOUND)){if(n++>=MAX_FACTIONS)break;CompoundTag x=(CompoundTag)v;String id=x.getString("id");if(!l.ensure(id,x.getString("name")))continue;
            if(x.hasUUID("owner")&&l.claim(id,x.getUUID("owner"))&&x.getBoolean("fallen"))l.death(x.getUUID("owner"));}
        for(Tag v:t.getList("factions",Tag.TAG_COMPOUND)){CompoundTag x=(CompoundTag)v;if(!x.getString("parent").isBlank())l.link(x.getString("id"),x.getString("parent"));}
        n=0;for(Tag v:t.getList("members",Tag.TAG_COMPOUND)){if(n++>=MAX_MEMBERS)break;CompoundTag x=(CompoundTag)v;if(x.hasUUID("uuid"))l.join(x.getString("faction"),x.getUUID("uuid"),NemesisRank.fromString(x.getString("rank")));}
        n=0;for(Tag v:t.getList("opposition",Tag.TAG_COMPOUND)){if(n++>=MAX_FACTIONS*MAX_OPPONENTS)break;CompoundTag x=(CompoundTag)v;if(x.hasUUID("player"))l.oppose(x.getString("faction"),x.getUUID("player"),x.getLong("until"),0);}
        l.setDirty(false);return l;
    }
}
