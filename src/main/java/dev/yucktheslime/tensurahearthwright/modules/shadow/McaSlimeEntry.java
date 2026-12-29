package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.server.ServerInteractionManager;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.Collections;
import java.util.Set;
import java.util.Map;
import java.util.WeakHashMap;

/** Orders the native first-join UIs. Native Destiny launcher/closing packet are the authority;
 * intermediate editor saves cannot lock color. Existing players keep their saved color/form. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class McaSlimeEntry {
    private McaSlimeEntry(){}
    private static final String KEY="hearthwright_mca_slime_entry", PERSISTED="PlayerPersisted";
    private static final int NONE=0,DEFERRED=1,EDITING=2,COMMITTED=3,DONE=4;
    private static final Set<ServerPlayer> ACTIVE=Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerPlayer,CloseSample> CLOSED=new WeakHashMap<>();
    private record CloseSample(int start,int lastChange,CompoundTag actual) {}
    private static final int STABLE=10, MAX_WAIT=80;
    private static CompoundTag record(ServerPlayer p){
        return p.getPersistentData().getCompound(PERSISTED).getCompound(KEY);
    }
    private static void save(ServerPlayer p,CompoundTag record){
        var persisted=p.getPersistentData().getCompound(PERSISTED);
        persisted.put(KEY,record);p.getPersistentData().put(PERSISTED,persisted);
    }
    private static void stage(ServerPlayer p,int stage,int candidate){
        CompoundTag n=record(p);n.putInt("stage",stage);n.putInt("candidate",candidate);save(p,n);
    }
    private static int stage(ServerPlayer p){return record(p).getInt("stage");}
    private static boolean available(){return ModCompat.isMcaLoaded()&&ModCompat.isTensuraLoaded();}
    private static boolean ready(ServerPlayer p){
        // Skill-before-race temporarily assigns a Human before Great Sage's actual race submit.
        // Native reset progress is zero only after the actual reincarnation choice completes.
        if(!TensuraBridge.getRaceId(p).isPresent()||p.containerMenu!=p.inventoryMenu)return false;
        try{var data=TensuraStorages.getPlayerDataFrom(p);return data!=null&&data.getInResetProgress()==0;}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    /** Narrow proof: first untouched MCA Destiny launch while native reincarnation is still pending.
     * The play-time guard rejects veterans whose MCA editor is new or reset. Never guess from a
     * temporary Human race before Great Sage's final selection.
     */
    private static void recordCrossReverieStart(ServerPlayer p) {
        if(p.isCreative()||p.isSpectator()||p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME))>1200)return;
        try {
            var data=TensuraStorages.getPlayerDataFrom(p);
            if(data!=null&&data.getInResetProgress()>0){var saved=record(p);saved.putBoolean("cross_reverie_first_start",true);save(p,saved);}
        } catch(RuntimeException|LinkageError unavailable){/* fail closed */}
    }
    /** Native MCA launch HEAD: postpone only this player's initial Destiny, not ordinary edit commands. */
    public static boolean deferDestiny(ServerPlayer p){
        if(!available()||p.isSpectator())return false;
        int at=stage(p);
        if(at==DONE||at==COMMITTED||ShadowSlime.of(p).color()>=0)return false;
        if(at==NONE&&PlayerSaveData.get(p).isEntityDataSet())return false;
        if(at==NONE)recordCrossReverieStart(p);
        if(!ready(p)){stage(p,DEFERRED,McaSlimeColor.PICKER);return true;}
        stage(p,EDITING,McaSlimeColor.PICKER);ACTIVE.add(p);return false;
    }
    public static boolean deferred(ServerPlayer p){return available()&&stage(p)==DEFERRED;}
    /** Native closing ack after the native editor sync. No caller-supplied color. */
    public static void destinyClosed(ServerPlayer p){
        if(!available()||stage(p)!=EDITING||!ACTIVE.remove(p))return;
        // Native close ack establishes finalization but the native editor save may still
        // arrive on the next server task. Sample the authoritative native save, not a draft packet.
        stage(p,COMMITTED,McaSlimeColor.PICKER);
        CLOSED.remove(p);
    }
    private static void finish(ServerPlayer p){
        if(stage(p)!=COMMITTED||!ready(p))return;
        int tick=p.tickCount;
        var saved=PlayerSaveData.get(p);
        CompoundTag actual=null;
        if(saved.isEntityDataSet()){
            actual=new CompoundTag();var nativeTag=saved.getEntityData();
            for(String key:new String[]{"PlayerModel","HairColor","GeneEumelanin","GenePheomelanin","Traits"})
                if(nativeTag.contains(key))actual.put(key,nativeTag.get(key).copy());
        }
        CloseSample prior=CLOSED.get(p);
        if(prior==null || tick<prior.start()) {CLOSED.put(p,new CloseSample(tick,tick,actual));return;}
        if(!java.util.Objects.equals(prior.actual(),actual)) {
            if(tick-prior.start()<MAX_WAIT){CLOSED.put(p,new CloseSample(prior.start(),tick,actual));return;}
            actual=null; // unsettled final data must not be guessed
        }
        int candidate=actual==null?McaSlimeColor.PICKER:McaSlimeColor.committed(actual);
        // Stable native save supports early commit; missing/rainbow/Player/Vanilla wait a
        // bounded settlement so a delayed actual sync can replace incomplete native data.
        if(tick-prior.start()<MAX_WAIT && (tick-prior.lastChange()<STABLE || candidate<0)) return;
        CLOSED.remove(p);
        stage(p,DONE,candidate);
        // Actual native ready stage was observed above, and only genuine first-entry proof is
        // consumed. Commit the mark first, so editor reopening/relog cannot repeat the roll.
        var entry=record(p);
        if(entry.getBoolean("cross_reverie_first_start")&&!entry.getBoolean("cross_reverie_checked")){
            // A Lesser Daemon still in Hell (or whose native body state is unreadable) keeps its
            // single roll pending; tick retries once it is genuinely in the Overworld.
            var outcome=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAuthority.finalizedFirstStartOutcome(p,true);
            if(outcome.deferred()){entry.putBoolean("cross_reverie_daemon_pending",true);save(p,entry);}
            else {entry.putBoolean("cross_reverie_checked",true);save(p,entry);}
        }
        if(!TensuraBridge.isSlimeRace(p)||ShadowSlime.of(p).color()>=0)return;
        if(seedCommitted(p))return;
        // Vanilla/Player/unavailable stable hair: existing picker after native screen. Its pick
        // immediately enters slime form; until then no invented color or stats are applied.
        ShadowSlime.askColor(p);
    }
    /** Deferred Lesser Daemon first start: consume the pending genuine-start proof only when the
     * authority no longer defers it. Never creates a new first-start proof. */
    private static void retryPendingDaemonStart(ServerPlayer p){
        var entry=record(p);
        if(!entry.getBoolean("cross_reverie_daemon_pending")||entry.getBoolean("cross_reverie_checked")
            ||!entry.getBoolean("cross_reverie_first_start")||!ready(p))return;
        var outcome=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAuthority.finalizedFirstStartOutcome(p,true);
        if(outcome.deferred())return;
        entry=record(p);
        entry.putBoolean("cross_reverie_daemon_pending",false);
        entry.putBoolean("cross_reverie_checked",true);save(p,entry);
    }
    /** If Great Sage finalized MCA while a provisional Human was selected, consume the one
     * committed hair snapshot only after native Slime race selection completes. No later edits
     * or ownership rerolls. Existing saves with no tracked initial commit are never guessed. */
    static boolean seedCommitted(ServerPlayer p){
        if(stage(p)!=DONE||!ready(p)||!TensuraBridge.isSlimeRace(p)||ShadowSlime.of(p).color()>=0)return false;
        CompoundTag saved=record(p);
        int candidate=saved.getInt("candidate");
        if(saved.getBoolean("seeded")||candidate<0)return false;
        saved.putBoolean("seeded",true);save(p,saved);
        return ShadowSlime.pick(p,candidate);
    }

    /** Prevent fallback or direct color packets while native first-join UI is pending/active. */
    public static boolean blocksColor(ServerPlayer p){
        if(!available())return false;
        int at=stage(p);return at==DEFERRED||at==EDITING||at==COMMITTED;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!available()||p.tickCount%5!=0)return;
        int at=stage(p);
        if(at==COMMITTED){finish(p);return;}
        if(at==DONE)retryPendingDaemonStart(p);
        // Resume interrupted native first-join on reconnect even if interim MCA model saves set
        // entityDataSet. The weak per-connection set avoids launching again while Destiny is open.
        if((at==DEFERRED||at==EDITING&&!ACTIVE.contains(p))&&ready(p))ServerInteractionManager.launchDestiny(p);
    }
}
