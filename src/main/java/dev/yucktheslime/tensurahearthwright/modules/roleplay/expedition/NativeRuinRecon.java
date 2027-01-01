package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.LoadedStructureProof;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.Comparator;

/** Native MCA reconnaissance of a proved generated structure piece. Not a clear, conquest, or chest/occupant claim. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeRuinRecon {
    private static final double INVITE_RANGE=20,TALK_RANGE=6,SITE_RANGE=32,PAIR_RANGE=24,SURVEY_RANGE=4;
    private NativeRuinRecon(){}
    private static long now(ServerLevel l){return l.getServer().overworld().getGameTime();}
    private static String dim(ServerLevel l){return l.dimension().location().toString();}
    private static double distance(Entity e,BlockPos pos){return e.distanceToSqr(Vec3.atCenterOf(pos));}
    private static boolean hurt(LivingEntity e){return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;}
    private static boolean safe(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!hurt(p);}
    private static boolean enabled(){
        try{return SuperPatchConfig.STORIES_ENABLED.get()&&RuinReconQuestType.definitionLoaded();}
        catch(IllegalStateException ex){return false;}
    }
    static boolean hasTrip(ServerPlayer p){return ReconData.get(p.serverLevel()).of(p.getUUID())!=null||(RuinReconQuestType.ready()&&RuinReconQuestType.hasAny(p));}
    private static boolean otherJourney(ServerPlayer p){
        return ExpeditionData.get(p.serverLevel()).of(p.getUUID())!=null||ExpeditionQuestType.hasAny(p)||NativeDungeonApproaches.hasTrip(p);
    }
    private static LoadedStructureProof.Evidence at(LoadedStructureProof.Evidence base,BlockPos pos){
        return new LoadedStructureProof.Evidence(base.dimension(),base.structureId(),base.startChunk(),pos,base.piece());
    }
    /** Same piece, same original start; at most nine immediate loaded standing candidates. No path or occupancy promise. */
    private static LoadedStructureProof.Evidence site(ServerLevel level,Mob npc,LoadedStructureProof.Evidence original){
        BlockPos point=original.witness();
        for(int[] offset:new int[][]{{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}){
            BlockPos candidate=point.offset(offset[0],0,offset[1]);var e=at(original,candidate);
            if(RoadAdventurers.reconStanding(npc,candidate)&&LoadedStructureProof.verify(level,e))return e;
        }
        return null;
    }
    /** Opt-in invitation boundary called from the bounded real-player nearby-adventurer pulse. */
    static boolean offerFor(ServerLevel level,ServerPlayer p,Mob npc){
        if(!enabled()||!safe(p)||p.serverLevel()!=level||npc.level()!=level||level.getEntity(npc.getUUID())!=npc
            ||!RoadAdventurers.expeditionEligible(npc)||!RoadAdventurers.usesNativeAdventurerJob(npc)
            ||p.distanceToSqr(npc)>INVITE_RANGE*INVITE_RANGE||hasTrip(p)||otherJourney(p))return false;
        var original=LoadedStructureProof.forAdventurer(p,npc).orElse(null);if(original==null)return false;
        var evidence=site(level,npc,original);if(evidence==null||distance(npc,evidence.witness())>SITE_RANGE*SITE_RANGE||distance(p,evidence.witness())>SITE_RANGE*SITE_RANGE)return false;
        ReconData data=ReconData.get(level);long now=now(level);
        var trip=new ReconData.Trip(p.getUUID(),npc.getUUID(),evidence,now,ReconData.Phase.OFFERED,null,0,-1,-1);
        if(!data.reserve(trip,now))return false;
        RoadAdventurers.setRuinReconBusy(npc,true);
        p.sendSystemMessage(Component.empty().append(npc.getName()).append(Component.literal(": There is a place nearby worth surveying. Let us look at it together."))
            .append(Component.literal(" [Discuss reconnaissance]").withStyle(s->s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/hearthwright_ruin_recon "+npc.getUUID())))));
        return true;
    }
    static boolean canOffer(ServerPlayer p,Entity npc){
        if(p==null||npc==null||!enabled()||!safe(p)||p.serverLevel()!=npc.level()||otherJourney(p)||RuinReconQuestType.hasAny(p)
            ||!(npc instanceof Mob guide)||!guide.isAlive()||guide.getTarget()!=null||hurt(guide)||!RoadAdventurers.usesNativeAdventurerJob(guide)
            ||p.distanceToSqr(guide)>TALK_RANGE*TALK_RANGE)return false;
        ServerLevel level=p.serverLevel();long now=now(level);var t=ReconData.get(level).of(p.getUUID());
        return t!=null&&t.phase()==ReconData.Phase.OFFERED&&t.npc().equals(npc.getUUID())&&t.evidence().dimension().equals(dim(level))
            &&now>=t.offeredAt()&&now<t.limit()&&distance(guide,t.evidence().witness())<=SITE_RANGE*SITE_RANGE
            &&distance(p,t.evidence().witness())<=SITE_RANGE*SITE_RANGE&&RoadAdventurers.reconStanding(guide,t.evidence().witness())
            &&LoadedStructureProof.verify(level,t.evidence());
    }
    private static ReconData.Trip bind(ReconData data,ReconData.Trip t,RuinReconQuestType.Held h,long now){
        if(h!=null&&t.phase()==ReconData.Phase.OFFERED&&h.start()>=t.offeredAt()&&h.start()<t.limit()&&h.start()<=now){
            var accepted=t.bind(h.instance(),h.start());data.change(t,accepted);return accepted;
        }
        return t;
    }
    /** Post-accept actual paired observation of the same exact loaded generated piece, continuous five seconds.
     * Both actor positions must independently revalidate against native structure references, not only proximity.
     */
    static void observe(ServerPlayer p){
        if(p==null)return;
        ServerLevel level=p.serverLevel();long now=now(level);ReconData data=ReconData.get(level);
        var t=data.of(p.getUUID());if(t==null)return;
        var held=RuinReconQuestType.held(p,t.npc());t=bind(data,t,held,now);
        if(t.phase()!=ReconData.Phase.ACTIVE||held==null||!held.instance().equals(t.quest())||now<t.acceptedAt()||now>=t.limit())return;
        var e=t.evidence();boolean together=false;
        if(enabled()&&safe(p)&&e.dimension().equals(dim(level))){
            Entity npc=level.getEntity(t.npc());BlockPos point=e.witness();
            if(npc instanceof Mob guide&&guide.isAlive()&&guide.getTarget()==null&&!hurt(guide)&&RoadAdventurers.usesNativeAdventurerJob(guide)
                &&distance(p,point)<=SURVEY_RANGE*SURVEY_RANGE&&distance(npc,point)<=SURVEY_RANGE*SURVEY_RANGE
                &&RoadAdventurers.reconStanding(guide,point)&&LoadedStructureProof.verify(level,e)
                &&LoadedStructureProof.verify(level,at(e,p.blockPosition()))&&LoadedStructureProof.verify(level,at(e,npc.blockPosition())))together=true;
        }
        var next=t.observe(now,together);data.change(t,next);
        if(next.phase()==ReconData.Phase.OBSERVED)p.sendSystemMessage(Component.literal("Your adventurer and you have surveyed the same verified structure piece. Report what you observed before the deadline."));
    }
    static boolean done(ServerPlayer p){
        if(p==null)return false;
        var t=ReconData.get(p.serverLevel()).of(p.getUUID());long now=now(p.serverLevel());
        if(t==null||t.phase()!=ReconData.Phase.OBSERVED||now<t.acceptedAt()||now>=t.limit())return false;
        var h=RuinReconQuestType.held(p,t.npc());return h!=null&&h.instance().equals(t.quest());
    }
    private static ServerLevel level(MinecraftServer server,String dim){
        for(ServerLevel l:server.getAllLevels())if(dim(l).equals(dim))return l;
        return null;
    }
    private static void release(Entity npc){if(npc!=null)RoadAdventurers.setRuinReconBusy(npc,false);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();ServerLevel overworld=server.overworld();long now=overworld.getGameTime();if(now%20!=0)return;
        ReconData data=ReconData.get(overworld);
        for(var original:data.all()){
            ServerLevel level=level(server,original.evidence().dimension());Entity npc=level==null?null:level.getEntity(original.npc());
            ServerPlayer p=server.getPlayerList().getPlayer(original.player());
            var held=p==null?null:RuinReconQuestType.held(p,original.npc());var t=bind(data,original,held,now);
            if(t.phase()==ReconData.Phase.EXPIRED){
                release(npc);
                if(p!=null&&held!=null&&held.instance().equals(t.quest()))RuinReconQuestType.fail(p,held,npc);
                if(p!=null&&RuinReconQuestType.held(p,t.npc())==null||now>t.limit()+ReconData.REST)data.remove(t);
                continue;
            }
            if(now>=t.limit()||now<(t.phase()==ReconData.Phase.OFFERED?t.offeredAt():t.acceptedAt())||!enabled()){
                release(npc);
                if(t.quest()==null){data.remove(t);continue;}
                data.change(t,t.expired());
                if(p!=null&&held!=null&&held.instance().equals(t.quest()))RuinReconQuestType.fail(p,held,npc);
                continue;
            }
            if(p==null)continue; // logout handler resets dwell; restart also drops unfinished dwell
            if(t.quest()!=null&&(held==null||!held.instance().equals(t.quest()))){release(npc);data.remove(t);continue;}
            if(t.phase()!=ReconData.Phase.ACTIVE)continue;
            observe(p);
            var current=data.of(p.getUUID());
            if(current==null||current.phase()!=ReconData.Phase.ACTIVE||!(npc instanceof Mob guide)||p.serverLevel()!=level||!safe(p)
                ||guide.getTarget()!=null||hurt(guide)||guide.distanceToSqr(p)>=PAIR_RANGE*PAIR_RANGE)continue;
            BlockPos point=current.evidence().witness();
            if((distance(guide,point)>2*2||!LoadedStructureProof.verify(level,at(current.evidence(),guide.blockPosition())))&&LoadedStructureProof.verify(level,current.evidence()))RoadAdventurers.guideRuinRecon(guide,point);
        }
        if(now%200!=0||!enabled()||data.all().size()>=ReconData.MAX)return;
        int checked=0;
        for(ServerPlayer p:server.getPlayerList().getPlayers()){
            if(p instanceof FakePlayer||!safe(p)||data.of(p.getUUID())!=null||p.getRandom().nextInt(30)!=0)continue;
            if(++checked>4)return;
            if(otherJourney(p))continue;
            var nearby=p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(INVITE_RANGE),m->RoadAdventurers.expeditionEligible(m)&&RoadAdventurers.usesNativeAdventurerJob(m));
            for(Mob npc:nearby.stream().sorted(Comparator.comparingDouble(n->p.distanceToSqr(n))).limit(2).toList())if(offerFor(p.serverLevel(),p,npc))return;
        }
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            ReconData data=ReconData.get(p.serverLevel());var t=data.of(p.getUUID());
            if(t!=null)data.change(t,t.observe(now(p.serverLevel()),false));
        }
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel level&&event.getEntity().getPersistentData().contains("hearthwright_recon_busy_until")
            &&!ReconData.get(level).busy(event.getEntity().getUUID()))release(event.getEntity());
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_ruin_recon").then(Commands.argument("adventurer",UuidArgument.uuid()).executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();Entity npc=p.serverLevel().getEntity(UuidArgument.getUuid(ctx,"adventurer"));
            if(npc==null||!canOffer(p,npc)||!RuinReconQuestType.menu(p,npc)){ctx.getSource().sendFailure(Component.literal("No verified reconnaissance invitation nearby."));return 0;}return 1;
        })));
    }
}
