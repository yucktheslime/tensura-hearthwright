package dev.yucktheslime.tensurahearthwright.modules.evolution;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.UUID;

/** Background progression, MCA bodies only, owner credit and verified job completion counters. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NpcProgression {
    private NpcProgression(){}
    private static final String ROOT="hearthwright_native_evolution", KILLER="hearthwright_evolution_killer", GUARD_KILL="hearthwright_evolution_guard_kill";
    private static final int LIMIT=1000000, STAGE_COST=100;
    public enum Job { BUILDER, MINER, FARMER, GUARD, CRAFTER, COURIER, FORESTER, FISHER, OTHER }
    private static boolean eligible(LivingEntity npc){
        return npc!=null&&npc.isAlive()&&!npc.level().isClientSide&&McaBridge.isMcaVillager(npc)&&McaBridge.isMcaCombatAge(npc);
    }
    // Plain MCA actors keep their appearance. Only actual progressing workers are initialized
    // to native human when no explicit race is present; custom/registered race always wins.
    private static String effectiveRace(LivingEntity npc) {
        String visual=VillagerRaceChange.current(npc);
        if(!visual.isBlank())return visual;
        String nativeRace=NativeNpcEvolution.current(npc);
        return nativeRace.isBlank()?"tensura:human":nativeRace;
    }
    private static CompoundTag data(LivingEntity npc){return npc.getPersistentData().getCompound(ROOT);}
    private static void save(LivingEntity npc,CompoundTag d){npc.getPersistentData().put(ROOT,d);}
    private static void credit(CompoundTag d,int count){d.putInt("points",Math.min(LIMIT,Math.max(0,d.getInt("points"))+count));}
    public static boolean named(LivingEntity npc,ServerPlayer master,boolean initialCredit){
        if(!eligible(npc)||!TensuraBridge.isNamedBy(npc,master.getUUID()))return false;
        CompoundTag d=data(npc);
        if(!d.hasUUID("owner")||!d.getUUID("owner").equals(master.getUUID())){
            d.putUUID("owner",master.getUUID());d.putString("owner_stage",NativeNpcEvolution.current(master));
            d.put("owner_seen",new CompoundTag());if(initialCredit)credit(d,STAGE_COST);
            String s=NativeNpcEvolution.current(master);
            if(!s.isBlank()){CompoundTag seen=d.getCompound("owner_seen");seen.putBoolean(s,true);d.put("owner_seen",seen);}
            save(npc,d);
        }
        return initialCredit&&attempt(npc);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void dying(LivingDeathEvent event){
        if(event.getEntity().level().isClientSide||event.getEntity() instanceof ServerPlayer)return;
        var victimData=event.getEntity().getPersistentData();
        victimData.remove(KILLER);victimData.remove(GUARD_KILL);
        if(event.getSource().getEntity() instanceof LivingEntity npc&&eligible(npc)&&npc!=event.getEntity()){
            victimData.putUUID(KILLER,npc.getUUID());
            if(dev.yucktheslime.tensurahearthwright.compat.ModCompat.isMineColoniesLoaded()
                    &&dev.yucktheslime.tensurahearthwright.compat.ModCompat.isMcaLoaded()
                    &&npc.getPersistentData().contains("hearthwright_native_guard")
                    &&dev.yucktheslime.tensurahearthwright.compat.NativeMcaGuardJobs.confirmedTarget(npc,event.getEntity()))
                victimData.putBoolean(GUARD_KILL,true);
        }
    }
    @SubscribeEvent public static void removed(EntityLeaveLevelEvent event){
        Entity victim=event.getEntity();
        if(!(event.getLevel() instanceof ServerLevel level)||victim.getRemovalReason()!=Entity.RemovalReason.KILLED||!(victim instanceof LivingEntity))return;
        var nbt=victim.getPersistentData();if(!nbt.hasUUID(KILLER))return;
        UUID id=nbt.getUUID(KILLER);nbt.remove(KILLER);
        boolean guardKill=nbt.getBoolean(GUARD_KILL);nbt.remove(GUARD_KILL);
        if(level.getEntity(id) instanceof LivingEntity npc&&eligible(npc)){
            CompoundTag d=data(npc);credit(d,12);save(npc,d);
            // Tensura already awards native combat EP; never duplicate the kill reward here.
            if(guardKill){
                long seq=data(npc).getCompound("work").getLong(Job.GUARD.name());
                if(seq<Long.MAX_VALUE)verifiedWorkInternal(npc,Job.GUARD,seq+1,false);
            }
        }
    }
    /** Future job adapter calls only after a real MCA worker completion. A persistent increasing
     * job counter prevents replay; calls must come from a verified server-side work authority.
     * No caller is exposed to chat, commands, or packets. This is not a work AI implementation. */
    public static boolean verifiedWork(LivingEntity npc,Job job,long completedSequence){
        // Guard completion is exclusively from tracked actual death + KILLED removal.
        return job!=Job.GUARD&&verifiedWorkInternal(npc,job,completedSequence,true);
    }
    private static boolean verifiedWorkInternal(LivingEntity npc,Job job,long completedSequence,boolean creditNativeEp){
        if(!eligible(npc)||job==null||completedSequence<=0||!McaBridge.isMcaVillagerAdult(npc))return false;
        CompoundTag d=data(npc),work=d.getCompound("work");String key=job.name();
        if(completedSequence<=work.getLong(key))return false;
        work.putLong(key,completedSequence);d.put("work",work);
        CompoundTag counts=d.getCompound("work_completed_count");
        long old=counts.getLong(key);
        long count=old==Long.MAX_VALUE?old:old+1;
        counts.putLong(key,count);d.put("work_completed_count",counts);
        // Persist genuine job experience for every adult MCA worker, including custom looks/lineages.
        // Lazily seed old worlds from already confirmed counters (no retroactive EP or skill credit).
        CompoundTag training=d.getCompound("work_xp");
        long prior=training.contains(key)?Math.max(0,training.getLong(key)):Math.min(50500L,Math.max(0L,old))*10L;
        String race=effectiveRace(npc);
        String subtype=VillagerRaceChange.subtype(npc);
        int xp=NpcJobTraining.award(race,subtype,job);
        long next=Math.min(505000L,Math.min(505000L,prior)+xp);
        int levels=Math.max(0,NpcJobTraining.level(next)-NpcJobTraining.level(prior));
        training.putLong(key,next);d.put("work_xp",training);
        credit(d,(job==Job.BUILDER?20:8)+Math.max(0,xp-10)+levels*15);save(npc,d);
        // Set the already established/default native race before the first permanent
        // work reward. The ordinary progression tick would do this later, potentially
        // resetting native base stats and losing the first completed order's reward.
        // Never overwrite an existing native race or appearance.
        if(creditNativeEp) {
            if(SuperPatchConfig.NAMED_EVOLUTION.get()&&NativeNpcEvolution.current(npc).isBlank())
                NativeNpcEvolution.initialize(npc,race);
            // Same total, actual max capacity and corresponding charge; no combat duplication.
            TensuraBridge.creditNativeWorkEp(npc,job==Job.BUILDER?125:50);
        }
        NpcJobSkills.milestone(npc,job,count);
        return true;
    }
    /** Only the native builder adapter calls this after verified removal AND upgraded building.
     * Uses a monotonic persistent sequence, never counts individual blocks. */
    public static boolean confirmedNativeBuilder(LivingEntity npc){
        if(!eligible(npc)||!McaBridge.isMcaVillagerAdult(npc))return false;
        long sequence=data(npc).getCompound("work").getLong(Job.BUILDER.name());
        return sequence<Long.MAX_VALUE&&verifiedWork(npc,Job.BUILDER,sequence+1L);
    }
    /** Only the marked native miner adapter calls this after a real authorized ore removal. */
    public static boolean confirmedNativeMiner(LivingEntity npc){
        if(!eligible(npc)||!McaBridge.isMcaVillagerAdult(npc))return false;
        long sequence=data(npc).getCompound("work").getLong(Job.MINER.name());
        return sequence<Long.MAX_VALUE&&verifiedWork(npc,Job.MINER,sequence+1L);
    }
    /** Read-only hidden training level: no new tracked UI or false MineColonies citizen level. */
    public static int workLevel(LivingEntity npc,Job job) {
        if(npc==null||job==null||!McaBridge.isMcaVillager(npc))return 0;
        CompoundTag d=data(npc),xp=d.getCompound("work_xp");String key=job.name();
        long count=d.getCompound("work_completed_count").getLong(key);
        return NpcJobTraining.level(xp.contains(key)?xp.getLong(key):Math.min(50500L,Math.max(0,count))*10L);
    }
    /** Actual MCA chore completion. Only mixins on confirmed native work can call this.
     * A tree harvested in a single tick counts once, not once per log. */
    public static boolean completedNativeChore(LivingEntity npc,Job job){
        if(!eligible(npc)||!McaBridge.isMcaVillagerAdult(npc)||!SuperPatchConfig.NAMED_EVOLUTION.get()
                ||!(npc.level() instanceof ServerLevel level)
                ||(job!=Job.FARMER&&job!=Job.FORESTER&&job!=Job.FISHER))return false;
        CompoundTag d=data(npc),seen=d.getCompound("chore_tick");
        String key=job.name();long tick=level.getGameTime();
        if(seen.contains(key)&&seen.getLong(key)==tick)return false;
        long sequence=d.getCompound("work").getLong(key);
        if(sequence==Long.MAX_VALUE||!verifiedWork(npc,job,sequence+1L))return false;
        d=data(npc);seen=d.getCompound("chore_tick");seen.putLong(key,tick);
        d.put("chore_tick",seen);save(npc,d);return true;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity npc)||!eligible(npc)||npc.tickCount%100!=Math.floorMod(npc.getId(),100)
                ||!SuperPatchConfig.NAMED_EVOLUTION.get())return;
        CompoundTag d=data(npc);
        if(VillagerRaceChange.current(npc).isBlank()&&d.isEmpty())return;
        String visual=effectiveRace(npc);
        String actual=NativeNpcEvolution.current(npc);
        if(!actual.isBlank()&&!actual.equals(visual)&&visual.equals(d.getString("native_stage"))&&NativeNpcEvolution.follows(npc,visual)){
            VillagerRaceChange.evolveAppearance(npc,actual);visual=actual;
        }
        if(!NativeNpcEvolution.initialize(npc,visual))return;
        SkeletonWarriorStarter.consider(npc);
        dev.yucktheslime.tensurahearthwright.compat.learned.DeathKnightClassSpells.update(npc);
        if(!visual.equals(d.getString("native_stage"))){d.putString("native_stage",visual);save(npc,d);}
        if(d.hasUUID("owner")&&TensuraBridge.isNamedBy(npc,d.getUUID("owner"))&&npc.level() instanceof ServerLevel level){
            ServerPlayer owner=level.getServer().getPlayerList().getPlayer(d.getUUID("owner"));
            if(owner!=null){
                String stage=NativeNpcEvolution.current(owner);
                CompoundTag seen=d.getCompound("owner_seen");
                if(!stage.isBlank()&&!stage.equals(d.getString("owner_stage"))){
                    boolean evolution=NativeNpcEvolution.follows(owner,d.getString("owner_stage"));
                    if(evolution&&!seen.getBoolean(stage)){seen.putBoolean(stage,true);credit(d,STAGE_COST);}
                    d.put("owner_seen",seen);d.putString("owner_stage",stage);save(npc,d);
                }
            }
        }
        attempt(npc);
    }
    private static boolean playerNearby(LivingEntity npc){
        // Workers accumulate XP while away; native evolution and the visual change occur
        // only in an active player's vicinity. Named workers require their own namer nearby.
        if(!(npc.level() instanceof ServerLevel level))return false;
        CompoundTag d=data(npc);
        if(d.hasUUID("owner")&&TensuraBridge.isNamedBy(npc,d.getUUID("owner"))){
            ServerPlayer owner=level.getServer().getPlayerList().getPlayer(d.getUUID("owner"));
            return owner!=null&&owner.level()==level&&owner.isAlive()&&!owner.isSpectator()&&owner.distanceToSqr(npc)<=64.0*64.0;
        }
        return level.players().stream().anyMatch(player->player.isAlive()&&!player.isSpectator()&&player.distanceToSqr(npc)<=64.0*64.0);
    }
    public static boolean attempt(LivingEntity npc){
        if(!eligible(npc)||!SuperPatchConfig.NAMED_EVOLUTION.get()||!playerNearby(npc))return false;
        CompoundTag d=data(npc);if(d.getInt("points")<STAGE_COST)return false;
        String visual=effectiveRace(npc);if(!NativeNpcEvolution.initialize(npc,visual))return false;
        var ready=NativeNpcEvolution.ready(npc);if(ready.isEmpty())return false;
        String next=ready.get(0);UUID identity=npc.getUUID();
        if(!NativeNpcEvolution.evolve(npc,next)||!npc.getUUID().equals(identity)||npc.isRemoved())return false;
        VillagerRaceChange.evolveAppearance(npc,next);
        SkeletonWarriorStarter.consider(npc);
        d.putString("native_stage",next);d.putInt("points",d.getInt("points")-STAGE_COST);save(npc,d);
        return true;
    }
}
