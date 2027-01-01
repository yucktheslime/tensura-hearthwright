package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** One world-local ledger, including unloaded quest givers. Never force load or spawn entities. */
public final class RoleplaySavedData extends SavedData {
    public static final int MAX_BINDINGS=128, MAX_PROGRESS=2048;
    public record Key(UUID player, UUID npc, String tree) {
        public Key { Objects.requireNonNull(player); Objects.requireNonNull(npc); DialogueTree.identifier(tree); }
    }
    private final Map<UUID,String> bindings=new HashMap<>();
    private final Map<Key,QuestProgress> progress=new HashMap<>();
    public static RoleplaySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(RoleplaySavedData::new, RoleplaySavedData::load, null), "tensura_hearthwright_roleplay");
    }
    public String binding(UUID npc) { return bindings.get(npc); }
    public boolean canBind(UUID npc,String tree) {
        return bindings.containsKey(npc) ? bindings.get(npc).equals(tree) : bindings.size()<MAX_BINDINGS;
    }
    public boolean bind(UUID npc,String tree) {
        // Do not silently switch an NPC's live event; a new event generation needs explicit migration.
        if(!canBind(npc,tree)) return false;
        bindings.put(npc,DialogueTree.identifier(tree)); setDirty(); return true;
    }
    public QuestProgress get(Key k) { return progress.getOrDefault(k,QuestProgress.offered()); }
    public boolean canUpdate(Key k) { return progress.containsKey(k)||progress.size()<MAX_PROGRESS; }
    public boolean update(Key k,QuestProgress p) {
        if(!canUpdate(k)) return false;
        if(!p.equals(progress.get(k))) { progress.put(k,p);setDirty(); }
        return true;
    }
    public void recordKill(UUID player,String entity) {
        // Coarse bounded work on death only; no per-tick entity scan.
        for(var e:progress.entrySet()) if(e.getKey().player().equals(player)) {
            DialogueTree tree=RoleplayCatalog.get(e.getKey().tree());
            if(tree==null || !tree.id().equals(binding(e.getKey().npc()))) continue;
            QuestProgress next=e.getValue().kill(tree,entity);
            if(!next.equals(e.getValue())) { e.setValue(next);setDirty(); }
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider) {
        ListTag bs=new ListTag();
        bindings.forEach((uuid,tree)->{CompoundTag tag=new CompoundTag(); tag.putUUID("npc",uuid);tag.putString("tree",tree);bs.add(tag);});
        root.put("bindings",bs);
        ListTag ps=new ListTag();
        progress.forEach((key,p)->{CompoundTag tag=new CompoundTag();tag.putUUID("player",key.player());tag.putUUID("npc",key.npc());tag.putString("tree",key.tree());
            tag.putString("phase",p.phase().name());tag.putInt("kills",p.kills());if(p.terminalNode()!=null)tag.putString("ending",p.terminalNode());ps.add(tag);});
        root.put("progress",ps);root.putInt("schema",1);return root;
    }
    public static RoleplaySavedData load(CompoundTag root, HolderLookup.Provider provider) {
        RoleplaySavedData out=new RoleplaySavedData();
        if(root.getInt("schema")!=1)return out;
        for(Tag value:root.getList("bindings",Tag.TAG_COMPOUND)) {
            if(out.bindings.size()>=MAX_BINDINGS)break;
            try {CompoundTag tag=(CompoundTag)value;out.bindings.putIfAbsent(tag.getUUID("npc"),DialogueTree.identifier(tag.getString("tree")));}catch(RuntimeException ignored){}
        }
        for(Tag value:root.getList("progress",Tag.TAG_COMPOUND)) {
            if(out.progress.size()>=MAX_PROGRESS)break;
            try {CompoundTag tag=(CompoundTag)value;Key key=new Key(tag.getUUID("player"),tag.getUUID("npc"),tag.getString("tree"));
                QuestProgress p=new QuestProgress(DialogueTree.Phase.valueOf(tag.getString("phase")),tag.getInt("kills"),tag.contains("ending",Tag.TAG_STRING)?tag.getString("ending"):null);
                if(key.tree().equals(out.binding(key.npc())))out.progress.putIfAbsent(key,p);
            }catch(RuntimeException ignored){}
        }
        return out;
    }
}
