package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/**
 * An actual native boss defeat may lead to a matching authored story, or to a NEW local boundary patrol.
 * This dispatcher never marks a kill as completion, creates an entity, pays a reward, or loads a chunk.
 * Native MCA: Quests still owns acceptance, objectives, and reward. Its offer is a public settlement concern:
 * any eligible nearby resident's customer may accept it, not a retroactive bounty reserved for the killer.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class BossAftermathQuests {
    public static final String QUEST="tensura_hearthwright:boss_aftermath";
    private static final long MIN_AGE=200L, MAX_AGE=24000L;
    private static final double REGION=192.0, RESIDENT_RANGE=40.0;
    private static final int MAX_SCANS=4;
    private BossAftermathQuests(){}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        ServerLevel level=server.overworld();
        long now=level.getGameTime();
        if(now%100!=0||level.getDifficulty()==Difficulty.PEACEFUL||!enabled()||!QuestsLink.ready())return;
        EncounterEvidenceData ledger=EncounterEvidenceData.get(level);
        // At most four eligible records per scan; rotate through all recent records instead
        // of starving older evidence behind the same four waiting for a story window.
        var candidates=ledger.recent().reversed().stream()
            .filter(death->!ledger.claimed(death.entity())&&death.position()!=null
                &&NativeStoryRoutes.recent(death.tick(),now)&&NativeEncounterRouting.isBossEvidenceType(death.entityType()))
            .filter(death->{var p=server.getPlayerList().getPlayer(death.player());
                return p!=null&&!(p instanceof FakePlayer)&&p.serverLevel()==level&&p.isAlive()&&!p.isSpectator();}).toList();
        if(candidates.isEmpty())return;
        int offset=(int)Math.floorMod(now%600==0?now/600:now/100,(long)candidates.size());
        for(int scans=0;scans<Math.min(MAX_SCANS,candidates.size());scans++){
            var death=candidates.get((offset+scans)%candidates.size());
            var player=server.getPlayerList().getPlayer(death.player());
            if(player==null)continue;
            StoryDirector.NativeOffer routed;
            try{
                // Site selection is the expensive step; attempt it only every 30 seconds.
                routed=StoryDirector.offerNativeEncounter(level,ledger,death,player,now,now%600==0);
            }catch(RuntimeException|LinkageError ex){
                // Do not substitute a generic quest after an uncertain native-story attempt.
                if(now%600==0)TensuraHearthwrightMod.LOGGER.warn("[Roleplay] native story selection unavailable: {}",ex.toString());
                continue;
            }
            if(routed==StoryDirector.NativeOffer.STARTED)return;
            if(routed==StoryDirector.NativeOffer.WAIT||ledger.claimed(death.entity()))continue;
            // Unmapped, absent or late story: existing local aftermath remains available.
            if(eligible(death,level,player,now)&&offerFor(level,ledger,death,player,now)!=null)return;
        }
    }

    private static boolean enabled(){
        try{return SuperPatchConfig.STORIES_ENABLED.get();}
        catch(IllegalStateException unloaded){return false;}
    }

    private static boolean recent(EncounterEvidenceData.ObservedDeath death,ServerLevel level,long now){
        return death.position()!=null&&now>=death.tick()&&now-death.tick()>=MIN_AGE&&now-death.tick()<=MAX_AGE
            &&death.dimension().equals(level.dimension().location().toString())
            &&NativeEncounterRouting.isBossEvidenceType(death.entityType());
    }
    private static boolean eligible(EncounterEvidenceData.ObservedDeath death,ServerLevel level,ServerPlayer player,long now){
        if(!recent(death,level,now)||!death.player().equals(player.getUUID())||player.serverLevel()!=level||!player.isAlive()||player.isSpectator()
            ||recentlyHurt(player)||player.distanceToSqr(Vec3.atCenterOf(BlockPos.of(death.position())))>REGION*REGION)return false;
        return true;
    }
    private static boolean recentlyHurt(net.minecraft.world.entity.LivingEntity e){
        return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;
    }
    private record Home(int id,BlockPos center) {}
    private static Home home(Mob npc){
        try{
            Object residence=npc.getClass().getMethod("getResidency").invoke(npc);
            Object v=residence.getClass().getMethod("getHomeVillage").invoke(residence);
            if(!(v instanceof Optional<?> found)||found.isEmpty())return null;
            Object village=found.get();
            int id=(int)village.getClass().getMethod("getId").invoke(village);
            BlockPos center=new BlockPos((Vec3i)village.getClass().getMethod("getCenter").invoke(village));
            return id<0?null:new Home(id,center);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    public static boolean residentWelcomes(Mob npc,ServerPlayer player){
        try{
            Object brain=npc.getClass().getMethod("getVillagerBrain").invoke(npc);
            Object memories=brain.getClass().getMethod("getMemoriesForPlayer",net.minecraft.world.entity.player.Player.class).invoke(brain,player);
            return memories!=null&&(int)memories.getClass().getMethod("getHearts").invoke(memories)>=-20;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    public static boolean definitionLoaded(String quest){
        try{
            var definitions=Class.forName("dev.otectus.mcaquests.quest.situation.QuestDefinitions",false,BossAftermathQuests.class.getClassLoader());
            Object result=definitions.getMethod("resolve",ResourceLocation.class).invoke(null,ResourceLocation.parse(quest));
            return result instanceof Optional<?> found&&found.isPresent();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    /** Server-only publication entry point. Production callers come from the online-player tick above.
     * Real server GameTests may exercise this exact bounded operation with an official FakePlayer fixture.
     */
    static UUID offerFor(ServerLevel level,EncounterEvidenceData ledger,EncounterEvidenceData.ObservedDeath death,ServerPlayer player,long now){
        if(level!=level.getServer().overworld()||level.getDifficulty()==Difficulty.PEACEFUL||!enabled()||!QuestsLink.ready()
            ||ledger.claimed(death.entity())||!eligible(death,level,player,now)||!definitionLoaded(QUEST))return null;
        BlockPos incident=BlockPos.of(death.position());
        var people=new java.util.ArrayList<>(level.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(RESIDENT_RANGE),m->m.isAlive()&&!m.isBaby()
            &&McaBridge.isMcaVillagerAdult(m)&&!GoblinKidnappingService.isRestrainedCaptive(m)
            &&m.getTarget()==null&&!recentlyHurt(m)&&residentWelcomes(m,player)));
        people.sort(Comparator.comparingDouble(m->m.distanceToSqr(player)));
        for(Mob npc:people){
            Home home=home(npc);
            if(home==null||!home.center().closerThan(incident,REGION)||!npc.blockPosition().closerThan(home.center(),64))continue;
            if(!ledger.reserve(death,home.id(),now,2))continue;
            try{
                UUID circumstance=QuestsLink.open(level,QUEST,"safety",home.id(),npc.getUUID(),EncounterEvidenceData.OFFER_DURATION,"boss_aftermath/"+death.entity());
                if(circumstance==null){ledger.rejected(death.entity());return null;}
                ledger.published(death.entity(),circumstance);
                TensuraHearthwrightMod.LOGGER.info("[Roleplay] boss aftermath circumstance {} for {} in village {}",circumstance,death.entityType(),home.id());
                return circumstance;
            }catch(RuntimeException|LinkageError ex){
                // Unknown native outcome: retain reservation; never call open again for the same victim.
                TensuraHearthwrightMod.LOGGER.warn("[Roleplay] boss aftermath outcome uncertain; no retry for {}: {}",death.entity(),ex.toString());
                return null;
            }
        }
        return null;
    }
}
