package dev.yucktheslime.tensurahearthwright.compat.learned;

import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Per-entity, server-owned persistent spell knowledge. Bounded and never grants a wildcard. */
public final class SpellLearningLedger {
    private SpellLearningLedger() {}
    public static final String KEY = "hearthwright_learned_iron_spells";
    public static final int MAX_LEARNED=16, MAX_STUDIED=24, MAX_LEVEL=5, WITNESSES=3;
    private static boolean valid(LivingEntity who){ return who!=null && who.isAlive() && !(who instanceof Player) && !who.level().isClientSide; }
    static boolean concrete(String id) {
        return id!=null && id.length()<=160 && id.matches("[a-z0-9_.-]+:[a-z0-9/_.-]+") && !id.equals("irons_spellbooks:none");
    }
    static int clampLevel(int level){return Math.max(1,Math.min(MAX_LEVEL,level));}
    public static List<String> getLearnedSpellIds(LivingEntity who) {
        if (!valid(who)) return List.of();
        var entries=who.getPersistentData().getCompound(KEY).getCompound("learned");
        var result=new ArrayList<String>();
        for(String id:entries.getAllKeys().stream().sorted().toList()){
            if(result.size()>=MAX_LEARNED) break;
            if(concrete(id)&&entries.getCompound(id).getInt("level")>0) result.add(id);
        }
        return List.copyOf(result);
    }
    public static int learnedLevel(LivingEntity who,String id){
        if(!valid(who)||!concrete(id))return 0;
        int n=who.getPersistentData().getCompound(KEY).getCompound("learned").getCompound(id).getInt("level");
        return n>0?clampLevel(n):0;
    }
    static boolean learn(LivingEntity who,String id,int level,String source,UUID teacher) {
        if(!valid(who)||!concrete(id)||!IronsSpellsBridge.isExactEnabled(id)
            ||McaBridge.isMcaVillager(who)&&!IronsSpellsBridge.isVillagerSpellAllowed(id))return false;
        CompoundTag root=who.getPersistentData().getCompound(KEY), known=root.getCompound("learned");
        boolean existing=known.contains(id);
        int wanted=clampLevel(level);
        if(existing && learnedLevel(who,id)>=wanted || !existing && known.getAllKeys().size()>=MAX_LEARNED)return false;
        var entry=new CompoundTag(); entry.putInt("level",wanted);entry.putString("source",source);
        if(teacher!=null)entry.putUUID("teacher",teacher);
        known.put(id,entry);root.put("learned",known);
        var study=root.getCompound("study");study.remove(id);root.put("study",study);
        who.getPersistentData().put(KEY,root);return true;
    }
    /** How often this one has seen the spell from this teacher, 0 to 3. */
    static int studied(LivingEntity who,UUID teacher,String id){
        if(!valid(who)||teacher==null)return 0;
        CompoundTag row=who.getPersistentData().getCompound(KEY).getCompound("study").getCompound(id);
        return row.hasUUID("teacher")&&teacher.equals(row.getUUID("teacher"))?row.getInt("count"):0;
    }
    /** One observation per 40 ticks, three legit completed-cast events from same named master. */
    static boolean witness(LivingEntity who,UUID teacher,String id,int level,long now){
        if(!valid(who)||teacher==null||!concrete(id)||!IronsSpellsBridge.isExactEnabled(id)
            ||learnedLevel(who,id)>=clampLevel(level)
            ||McaBridge.isMcaVillager(who)&&!IronsSpellsBridge.isVillagerSpellAllowed(id)) return false;
        CompoundTag root=who.getPersistentData().getCompound(KEY), study=root.getCompound("study");
        if(!study.contains(id)&&study.getAllKeys().size()>=MAX_STUDIED)return false;
        CompoundTag row=study.getCompound(id);
        boolean same=row.hasUUID("teacher")&&teacher.equals(row.getUUID("teacher"));
        long prior=row.getLong("last");
        if(same&&row.contains("last")&&now>=prior&&now-prior<40)return false;
        int count=same?Math.max(0,Math.min(WITNESSES-1,row.getInt("count")))+1:1;
        row.putUUID("teacher",teacher);row.putLong("last",now);row.putInt("count",count);
        int observed=same?Math.min(clampLevel(level),clampLevel(row.getInt("level"))):clampLevel(level);
        row.putInt("level",observed);study.put(id,row);root.put("study",study);who.getPersistentData().put(KEY,root);
        return count>=WITNESSES&&learn(who,id,observed,"teacher",teacher);
    }
}
