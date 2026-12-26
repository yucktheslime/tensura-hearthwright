package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-local ownership and membership. No entity spawning, loading, or client synchronization. */
public final class FactionLedger extends SavedData {
    public static final int MAX_FACTIONS=52, MAX_MEMBERS=1024, MAX_OPPONENTS=32;
    public static final long COLD_MEMORY_TICKS=3L*24000;
    public record Faction(String id,String name,UUID owner,boolean fallen,String parent){}
    public record Membership(String faction,NemesisRank rank){}
    public record FoundingEvidence(UUID founder,String formerFaction,NemesisRank formerRank,UUID betrayedPlayer,long tick){}
    private record Opposition(long combatUntil,long coldUntil){}
    private final Map<String,Faction> factions=new LinkedHashMap<>();
    private final Map<UUID,Membership> members=new LinkedHashMap<>();
    private final Map<UUID,String> owners=new HashMap<>();
    private final Map<String,Map<UUID,Opposition>> opposition=new HashMap<>();
    private final Map<String,FoundingEvidence> founding=new LinkedHashMap<>();
    public static FactionLedger get(ServerLevel l){return l.getServer().overworld().getDataStorage().computeIfAbsent(
        new Factory<>(FactionLedger::new,FactionLedger::load,null),"hearthwright_hidden_factions");}
    public static boolean validId(String id){return id!=null&&id.length()<=80&&id.matches("[a-z0-9_:-]+");}
    public Optional<Faction> faction(String id){return Optional.ofNullable(factions.get(id));}
    public Optional<Membership> member(UUID id){return Optional.ofNullable(members.get(id));}
    public Optional<Faction> owner(UUID id){return faction(owners.get(id));}
    public Optional<String> affiliation(UUID id){return Optional.ofNullable(owners.get(id)).or(()->member(id).map(Membership::faction));}
    public List<Faction> factions(){return List.copyOf(factions.values());}
    public static int kindCap(String id){return id.startsWith("main:")?MajorFactionRoster.CANONICAL.size()+MajorFactionRoster.STORY_SLOTS:id.startsWith("side:")?8:id.startsWith("wild:")?8:id.startsWith("legacy:")?16:0;}
    public boolean ensure(String id,String name){
        if(!validId(id)||name==null||name.isBlank()||name.length()>128)return false;
        if(factions.containsKey(id))return true;
        if(factions.size()>=MAX_FACTIONS||kindCap(id)==0)return false;
        String prefix=id.substring(0,id.indexOf(':')+1);
        if(factions.keySet().stream().filter(k->k.startsWith(prefix)).count()>=kindCap(id))return false;
        if(id.startsWith("main:")&&!MajorFactionRoster.CANONICAL.contains(id)&&factions.keySet().stream().filter(k->k.startsWith("main:")&&!MajorFactionRoster.CANONICAL.contains(k)).count()>=MajorFactionRoster.STORY_SLOTS)return false;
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
    public Optional<FoundingEvidence> founding(String id){return Optional.ofNullable(founding.get(id));}
    /** Atomic server-authorized split after actual eligible native betrayal; never displaces an existing owner.
     * expectedFormer is the exact already-observed membership, or the empty string for no membership.
     * The service verifies native age, hostility, rank, real betrayal and configured cap/chance first. */
    public boolean foundEmergent(String id,String name,UUID actor,String expectedFormer,NemesisRank previousRank,UUID player,long now){
        if(id==null||previousRank==null||actor==null||player==null||now<0||expectedFormer==null||!id.equals("wild:"+actor)||factions.containsKey(id)||owners.containsKey(actor))return false;
        Membership old=members.get(actor);
        if(!expectedFormer.equals(old==null?"":old.faction())||old!=null&&old.rank()!=previousRank)return false;
        if(old!=null&&hostile(old.faction(),player,now))return false;
        if(!ensure(id,name))return false;
        // No owner can be removed by this operation; preserve exact prior membership if anything unexpectedly fails.
        members.remove(actor);
        if(!claim(id,actor)){
            factions.remove(id);if(old!=null)members.put(actor,old);setDirty();return false;
        }
        founding.put(id,new FoundingEvidence(actor,expectedFormer,previousRank,player,now));
        oppose(id,player,now+1200,now);setDirty();return true;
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
        if(until<=now)return;
        restoreOpposition(faction,player,new Opposition(until,Math.max(until,now+COLD_MEMORY_TICKS)),now);
    }
    private void restoreOpposition(String faction,UUID player,Opposition record,long now){
        Faction f=factions.get(faction);if(f==null||f.owner()==null||f.fallen()||player==null||record.coldUntil()<=now)return;
        Map<UUID,Opposition> m=opposition.computeIfAbsent(faction,k->new LinkedHashMap<>());
        m.entrySet().removeIf(e->e.getValue().coldUntil()<=now);
        if(!m.containsKey(player)&&m.size()>=MAX_OPPONENTS){
            var stale=m.entrySet().stream().filter(e->e.getValue().combatUntil()<=now).min(Comparator.comparingLong(e->e.getValue().coldUntil())).orElse(null);
            if(stale==null)return;m.remove(stale.getKey());
        }
        m.merge(player,record,(a,b)->new Opposition(Math.max(a.combatUntil(),b.combatUntil()),Math.max(a.coldUntil(),b.coldUntil())));setDirty();
    }
    private Opposition conflict(String id,UUID player){return opposition.getOrDefault(id,Map.of()).getOrDefault(player,new Opposition(0,0));}
    private boolean activeOwner(String id){Faction f=factions.get(id);return f!=null&&f.owner()!=null&&!f.fallen();}
    public boolean hostile(String id,UUID player,long now){return activeOwner(id)&&conflict(id,player).combatUntil()>now;}
    /** Remembers proven opposition without extending or initiating combat. */
    public boolean cold(String id,UUID player,long now){return activeOwner(id)&&conflict(id,player).coldUntil()>now;}
    public List<UUID> opponents(String id,long now){return opposition.getOrDefault(id,Map.of()).entrySet().stream().filter(e->e.getValue().combatUntil()>now).map(Map.Entry::getKey).toList();}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider reg){
        t.putInt("version",1);ListTag fs=new ListTag(),ms=new ListTag(),os=new ListTag(),es=new ListTag();
        for(var f:factions.values()){CompoundTag x=new CompoundTag();x.putString("id",f.id());x.putString("name",f.name());if(f.owner()!=null)x.putUUID("owner",f.owner());x.putBoolean("fallen",f.fallen());x.putString("parent",f.parent());fs.add(x);}
        for(var e:members.entrySet()){CompoundTag x=new CompoundTag();x.putUUID("uuid",e.getKey());x.putString("faction",e.getValue().faction());x.putString("rank",e.getValue().rank().getSerializedName());ms.add(x);}
        for(var e:opposition.entrySet())for(var p:e.getValue().entrySet()){CompoundTag x=new CompoundTag();x.putString("faction",e.getKey());x.putUUID("player",p.getKey());x.putLong("until",p.getValue().combatUntil());x.putLong("cold_until",p.getValue().coldUntil());os.add(x);}
        for(var e:founding.entrySet()){var d=e.getValue();CompoundTag x=new CompoundTag();x.putString("id",e.getKey());x.putUUID("founder",d.founder());x.putString("former",d.formerFaction());x.putString("former_rank",d.formerRank().getSerializedName());x.putUUID("player",d.betrayedPlayer());x.putLong("tick",d.tick());es.add(x);}
        t.put("factions",fs);t.put("members",ms);t.put("opposition",os);t.put("founding",es);return t;
    }
    public static FactionLedger load(CompoundTag t,HolderLookup.Provider reg){
        FactionLedger l=new FactionLedger();if(t.getInt("version")!=1)return l;
        int n=0;for(Tag v:t.getList("factions",Tag.TAG_COMPOUND)){if(n++>=MAX_FACTIONS)break;CompoundTag x=(CompoundTag)v;String id=x.getString("id");if(!l.ensure(id,x.getString("name")))continue;
            if(x.hasUUID("owner")&&l.claim(id,x.getUUID("owner"))&&x.getBoolean("fallen"))l.death(x.getUUID("owner"));}
        for(Tag v:t.getList("factions",Tag.TAG_COMPOUND)){CompoundTag x=(CompoundTag)v;if(!x.getString("parent").isBlank())l.link(x.getString("id"),x.getString("parent"));}
        n=0;for(Tag v:t.getList("members",Tag.TAG_COMPOUND)){if(n++>=MAX_MEMBERS)break;CompoundTag x=(CompoundTag)v;if(x.hasUUID("uuid"))l.join(x.getString("faction"),x.getUUID("uuid"),NemesisRank.fromString(x.getString("rank")));}
        n=0;for(Tag v:t.getList("opposition",Tag.TAG_COMPOUND)){if(n++>=MAX_FACTIONS*MAX_OPPONENTS)break;CompoundTag x=(CompoundTag)v;if(x.hasUUID("player")){long combat=x.getLong("until");long cold=x.contains("cold_until",Tag.TAG_LONG)?x.getLong("cold_until"):combat;l.restoreOpposition(x.getString("faction"),x.getUUID("player"),new Opposition(combat,Math.max(combat,cold)),0);}}
        n=0;for(Tag v:t.getList("founding",Tag.TAG_COMPOUND)){if(n++>=8)break;CompoundTag x=(CompoundTag)v;String id=x.getString("id"),former=x.getString("former");if(x.hasUUID("founder")&&x.hasUUID("player")&&id.equals("wild:"+x.getUUID("founder"))&&l.factions.containsKey(id)&&(former.isEmpty()||validId(former))&&x.getLong("tick")>=0)l.founding.put(id,new FoundingEvidence(x.getUUID("founder"),former,NemesisRank.fromString(x.getString("former_rank")),x.getUUID("player"),x.getLong("tick")));}
        l.setDirty(false);return l;
    }
}
