package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;
import java.util.function.UnaryOperator;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Whole-world SavedData shared by Human and Lesser Daemon, separate from the Shadow ledger.
 * Native source hooks are candidates; actual NBT lifecycle remains unverified.
 */
public final class CrossReverieSavedData extends SavedData {
    public static final String ID="hearthwright_cross_reverie";
    private CrossReverieLedger ledger=new CrossReverieLedger();
    private boolean choiceProtectionUsed;
    private final EnumSet<Relic> archiveClaimed=EnumSet.noneOf(Relic.class);
    private CrossReverieCooldowns cooldowns=new CrossReverieCooldowns();
    public static CrossReverieSavedData get(ServerPlayer player) {
        return player.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CrossReverieSavedData::new,CrossReverieSavedData::load,null),ID);
    }
    public Optional<CrossReverieProgress> progress(UUID actor){return ledger.progress(actor);}
    synchronized CrossReverieLedger.Claim tryClaim(UUID actor,Origin origin,boolean overworld,boolean genuineFirstStart,
        boolean creative,boolean spectator,double chance,double draw) {
        var result=ledger.tryClaim(actor,origin,overworld,genuineFirstStart,creative,spectator,chance,draw);
        if(result==CrossReverieLedger.Claim.CLAIMED||result==CrossReverieLedger.Claim.MISSED)setDirty();
        return result;
    }
    synchronized boolean update(UUID actor,UnaryOperator<CrossReverieProgress> transition) {
        boolean changed=ledger.update(actor,transition);
        if(changed)setDirty();return changed;
    }
    synchronized boolean reserveChoiceProtection(UUID actor) {
        if(choiceProtectionUsed || progress(actor).filter(CrossReverieProgress::canChoose).isEmpty())return false;
        choiceProtectionUsed=true;setDirty();return true;
    }
    synchronized boolean claimedRelic(Relic relic){return relic!=null&&archiveClaimed.contains(relic);}
    /** Explicit one-time retrieval, not a respawn grant. Only the unique holder may collect
     * an entitled relic and a full inventory leaves the claim untouched. */
    synchronized boolean claimRelic(ServerPlayer player,Relic relic,net.minecraft.world.item.ItemStack stack){
        if(player==null||!player.serverLevel().getServer().isSameThread()||player.isCreative()||player.isSpectator()||!player.isAlive()
           ||relic==null||stack==null||stack.getCount()!=1||archiveClaimed.contains(relic)
           ||progress(player.getUUID()).filter(s->s.hasRelic(relic)).isEmpty())return false;
        var validItem=switch(relic){
            case DEMON_LORD_RING -> dev.yucktheslime.tensurahearthwright.registry.ModItems.DEMON_LORDS_RING.get();
            case STAFF_OF_CROSS_REVERIE -> dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get();
            default -> null;
        };
        if(validItem==null||!stack.is(validItem))return false;
        boolean already=relic==Relic.DEMON_LORD_RING&&CrossReverieReflection.wearingRing(player);
        for(int i=0;!already&&i<player.getInventory().getContainerSize();i++)already=player.getInventory().getItem(i).is(validItem);
        if(!already&&(!player.getInventory().add(stack)||!stack.isEmpty()))return false;
        archiveClaimed.add(relic);setDirty();
        return true;
    }
    synchronized long remaining(UUID actor,Page page,long now){
        return progress(actor).filter(s->s.hasPage(page)).isEmpty()?Long.MAX_VALUE:cooldowns.remaining(page,now);
    }
    synchronized boolean chainCast(UUID actor,long now){
        if(progress(actor).filter(s->s.hasPage(Page.MULTIPLEX_MAGIC)).isEmpty())return false;
        cooldowns.chain(now);setDirty();return true;
    }
    synchronized boolean commitCast(UUID actor,Page page,long now){
        if(progress(actor).filter(s->s.hasPage(page)).isEmpty()||!cooldowns.commit(page,now))return false;
        setDirty();return true;
    }
    public static CrossReverieSavedData load(CompoundTag tag,HolderLookup.Provider lookup) {
        var data=new CrossReverieSavedData();
        data.choiceProtectionUsed=tag.getBoolean("choice_protection_used");
        try{
            var claimed=tag.getList("archive_claimed",8);
            if(claimed.size()>Relic.values().length)throw new IllegalArgumentException("archive claims");
            for(int i=0;i<claimed.size();i++)if(!data.archiveClaimed.add(Relic.valueOf(claimed.getString(i))))throw new IllegalArgumentException("duplicate relic");
        }catch(RuntimeException invalid){data.archiveClaimed.addAll(EnumSet.allOf(Relic.class));}

        var deadlines=tag.getCompound("spell_deadlines");
        var savedDeadlines=new EnumMap<Page,Long>(Page.class);
        for(Page page:Page.values())if(deadlines.contains(page.name()))savedDeadlines.put(page,Math.max(0,deadlines.getLong(page.name())));
        data.cooldowns=new CrossReverieCooldowns(new CrossReverieCooldowns.Snapshot(savedDeadlines,Math.max(0,tag.getLong("grand_until"))));
        boolean locked=tag.getBoolean("locked");
        UUID holder=null;
        Set<UUID> attempted=new HashSet<>();
        try {
            attempted=readUuids(tag,"attempted",Integer.MAX_VALUE);
            holder=tag.hasUUID("holder")?tag.getUUID("holder"):null;
            CrossReverieProgress progress=null;
            // A valid claimed UUID is authoritative even if older/future progress fields are unusable.
            if(holder!=null){
                attempted.add(holder);locked=true;
                progress=readProgress(tag.getCompound("progress"));
            } else if(tag.contains("holder")||tag.contains("progress")) locked=true;
            data.ledger=new CrossReverieLedger(new CrossReverieLedger.Snapshot(locked,holder,attempted,progress));
        } catch(RuntimeException badSave) {
            if(holder!=null)attempted.add(holder);
            // Fail closed: malformed data cannot release the claimed entitlement to another player.
            data.ledger=new CrossReverieLedger(new CrossReverieLedger.Snapshot(true,holder,attempted,null));
        }
        return data;
    }
    @Override public synchronized CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        var state=ledger.snapshot();
        tag.putBoolean("choice_protection_used",choiceProtectionUsed);
        var claims=new ListTag();archiveClaimed.stream().sorted().forEach(r->claims.add(StringTag.valueOf(r.name())));tag.put("archive_claimed",claims);
        var deadlines=new CompoundTag();var casts=cooldowns.snapshot();
        casts.pages().forEach((page,until)->deadlines.putLong(page.name(),until));
        tag.put("spell_deadlines",deadlines);tag.putLong("grand_until",casts.grandUntil());
        if(state.holder()!=null)tag.putUUID("holder",state.holder());
        tag.putBoolean("locked",state.locked());tag.put("attempted",writeUuids(state.attempted()));
        if(state.progress()!=null)tag.put("progress",writeProgress(state.progress()));
        return tag;
    }
    private static CompoundTag writeProgress(CrossReverieProgress p){
        var t=new CompoundTag();t.putString("origin",p.origin().name());t.putBoolean("facade",p.facade());
        t.putString("route",p.route().name());t.putDouble("peak_bare_ep",p.peakBareEp());t.putInt("tier",p.tier());
        t.put("early_casts",writeUuids(p.earlyCasts()));t.put("survived_encounters",writeUuids(p.survivedEncounters()));
        var defeated=new ListTag();p.bosses().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry->{
            var proof=new CompoundTag();proof.putUUID("entity",entry.getKey());proof.putString("key",entry.getValue());defeated.add(proof);
        });
        t.put("bosses",defeated);
        var visits=new ListTag();p.visitedSites().stream().sorted().forEach(v->visits.add(StringTag.valueOf(v)));t.put("sites",visits);
        return t;
    }
    private static CrossReverieProgress readProgress(CompoundTag t) {
        var defeated=new LinkedHashMap<UUID,String>();var rows=t.getList("bosses",10);
        if(rows.size()>MAX_PROOF_RECORDS)throw new IllegalArgumentException("boss proofs");
        for(int i=0;i<rows.size();i++){
            var row=rows.getCompound(i);
            if(defeated.put(row.getUUID("entity"),row.getString("key"))!=null)throw new IllegalArgumentException("duplicate proof");
        }
        var visits=new HashSet<String>();var list=t.getList("sites",8);
        if(list.size()>MAX_PROOF_RECORDS)throw new IllegalArgumentException("site proofs");
        for(int i=0;i<list.size();i++)visits.add(list.getString(i));
        return new CrossReverieProgress(Origin.valueOf(t.getString("origin")),t.getBoolean("facade"),
            Route.valueOf(t.getString("route")),t.getDouble("peak_bare_ep"),readUuids(t,"early_casts",MAX_PROOF_CASTS),
            readUuids(t,"survived_encounters",MAX_PROOF_RECORDS),defeated,visits,t.getInt("tier"));
    }
    private static Set<UUID> readUuids(CompoundTag tag,String key,int max) {
        var rows=tag.getList(key,8);if(rows.size()>max)throw new IllegalArgumentException("uuid proofs");
        var out=new HashSet<UUID>();
        for(int i=0;i<rows.size();i++)out.add(UUID.fromString(rows.getString(i)));
        return out;
    }
    private static ListTag writeUuids(Set<UUID> ids) {
        var list=new ListTag();ids.stream().sorted().forEach(id->list.add(StringTag.valueOf(id.toString())));return list;
    }
}
