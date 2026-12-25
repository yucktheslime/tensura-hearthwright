package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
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
import java.util.UUID;

/** An honest road approach survey: no assertion that an endpoint contains any Dungeon, boss, or loot chest. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeDungeonApproaches {
    private static final double INVITE_RANGE=20, TALK_RANGE=6, MIN_ROUTE=16, MAX_ROUTE=96, PARTY_RANGE=24, ARRIVAL=4;
    private NativeDungeonApproaches(){}
    private static boolean enabled(){
        try{return SuperPatchConfig.STORIES_ENABLED.get()&&ApproachQuestType.definitionLoaded()&&RoadAdventurers.roadIntegrationAvailable();}
        catch(IllegalStateException unloaded){return false;}
    }
    private static boolean recentlyHurt(LivingEntity e){
        return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;
    }
    private static boolean safePlayer(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!recentlyHurt(p);}
    private static long now(ServerLevel level){return level.getServer().overworld().getGameTime();}
    private static String dimension(ServerLevel level){return level.dimension().location().toString();}
    private static double distance(Entity e,BlockPos p){return e.distanceToSqr(Vec3.atCenterOf(p));}
    static boolean hasTrip(ServerPlayer player){return ApproachData.get(player.serverLevel()).of(player.getUUID())!=null||(ApproachQuestType.ready()&&ApproachQuestType.hasAny(player));}
    private static boolean otherExpedition(ServerPlayer p){return ExpeditionData.get(p.serverLevel()).of(p.getUUID())!=null||ExpeditionQuestType.hasAny(p);}

    /** Production invitation entry; the world scan calls it only for actual online players. Test fixtures can use the same gate. */
    static boolean offerFor(ServerLevel level,ServerPlayer p,Mob guide){
        if(!enabled()||level!=level.getServer().overworld()||level.getDifficulty()==Difficulty.PEACEFUL||!safePlayer(p)||p.serverLevel()!=level
            ||guide.level()!=level||level.getEntity(guide.getUUID())!=guide||!RoadAdventurers.expeditionEligible(guide)||!RoadAdventurers.usesNativeAdventurerJob(guide)
            ||!RoadAdventurers.isOnDungeonRoute(guide)||RoadAdventurers.recentDungeonApproach(guide)
            ||p.distanceToSqr(guide)>INVITE_RANGE*INVITE_RANGE||hasTrip(p)||otherExpedition(p)||NativeRuinRecon.hasTrip(p))return false;
        var target=RoadAdventurers.verifiedDungeonApproach(guide,ApproachData.OFFER_TICKS+ApproachData.DEADLINE).orElse(null);
        if(target==null||distance(p,target)<MIN_ROUTE*MIN_ROUTE||distance(guide,target)<MIN_ROUTE*MIN_ROUTE
            ||distance(p,target)>MAX_ROUTE*MAX_ROUTE||distance(guide,target)>MAX_ROUTE*MAX_ROUTE)return false;
        ApproachData data=ApproachData.get(level);long now=now(level);
        var trip=new ApproachData.Trip(p.getUUID(),guide.getUUID(),dimension(level),target.asLong(),now,ApproachData.Phase.OFFERED,null,0L);
        if(!data.reserve(trip,now))return false;
        RoadAdventurers.setDungeonApproachBusy(guide,true);
        p.sendSystemMessage(Component.empty().append(guide.getName()).append(Component.literal(": This road leads toward a possible dungeon approach. Want to survey it together?"))
            .append(Component.literal(" [Discuss approach]").withStyle(style->style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/hearthwright_approach "+guide.getUUID())))));
        return true;
    }
    /** Native MCA's offer filter invokes this at drawing AND acceptance. */
    static boolean canOffer(ServerPlayer p,Entity npc){
        if(p==null||npc==null||!enabled()||!safePlayer(p)||p.serverLevel()!=npc.level()||otherExpedition(p)||NativeRuinRecon.hasTrip(p)
            ||!(npc instanceof Mob guide)||!guide.isAlive()||guide.getTarget()!=null||recentlyHurt(guide)
            ||!RoadAdventurers.isAdventurer(guide)||!RoadAdventurers.usesNativeAdventurerJob(guide)||p.distanceToSqr(guide)>TALK_RANGE*TALK_RANGE||ApproachQuestType.hasAny(p))return false;
        ServerLevel level=p.serverLevel();long now=now(level);
        var trip=ApproachData.get(level).of(p.getUUID());
        if(trip==null||trip.phase()!=ApproachData.Phase.OFFERED||!trip.npc().equals(npc.getUUID())||!trip.dimension().equals(dimension(level))
            ||now<trip.offeredAt()||now>=trip.limit())return false;
        BlockPos target=BlockPos.of(trip.point());
        return distance(p,target)>ARRIVAL*ARRIVAL&&distance(guide,target)>ARRIVAL*ARRIVAL
            &&RoadAdventurers.verifiedDungeonApproach(guide,ApproachData.DEADLINE).filter(target::equals).isPresent();
    }
    private static ApproachData.Trip bind(ApproachData data,ApproachData.Trip trip,ApproachQuestType.Held held,long now){
        if(held!=null&&trip.phase()==ApproachData.Phase.OFFERED&&held.start()>=trip.offeredAt()&&held.start()<trip.limit()&&held.start()<=now){
            var accepted=trip.bind(held.instance(),held.start());data.change(trip,accepted);return accepted;
        }
        return trip;
    }
    /** Arrival is a real pair of positions at the same verified physical road endpoint, never a timer or a structure claim. */
    static void observeArrival(ServerPlayer p){
        if(p==null||!p.isAlive()||p.isSpectator()||!enabled())return;
        ServerLevel level=p.serverLevel();long now=now(level);
        ApproachData data=ApproachData.get(level);var t=data.of(p.getUUID());
        if(t==null||!t.dimension().equals(dimension(level)))return;
        var held=ApproachQuestType.held(p,t.npc());t=bind(data,t,held,now);
        if(t.phase()!=ApproachData.Phase.ACTIVE||held==null||!held.instance().equals(t.quest())||now<t.acceptedAt()||now>=t.limit())return;
        BlockPos point=BlockPos.of(t.point());
        Entity npc=level.getEntity(t.npc());
        if(npc==null||!npc.isAlive()||!level.isLoaded(point)||distance(p,point)>ARRIVAL*ARRIVAL||distance(npc,point)>ARRIVAL*ARRIVAL
            ||!RoadAdventurers.verifiedDungeonApproach(npc,0).filter(point::equals).isPresent())return;
        data.change(t,t.arrived());
        p.sendSystemMessage(Component.literal("You and your adventurer reached the road approach. Report the survey to them before time runs out."));
    }
    /** Pure cheap native progress read; only the actual arrival observer can mark this context. */
    static boolean done(ServerPlayer p){
        if(p==null)return false;
        var t=ApproachData.get(p.serverLevel()).of(p.getUUID());long now=now(p.serverLevel());
        if(t==null||t.phase()!=ApproachData.Phase.ARRIVED||now<t.acceptedAt()||now>=t.limit())return false;
        var h=ApproachQuestType.held(p,t.npc());
        return h!=null&&h.instance().equals(t.quest());
    }
    private static ServerLevel level(MinecraftServer server,String dimension){
        for(ServerLevel l:server.getAllLevels())if(dimension(l).equals(dimension))return l;
        return null;
    }
    private static void release(Entity npc){if(npc!=null)RoadAdventurers.setDungeonApproachBusy(npc,false);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();ServerLevel overworld=server.overworld();long now=overworld.getGameTime();
        if(now%20!=0)return;
        ApproachData data=ApproachData.get(overworld);
        for(var original:data.all()){
            ServerLevel level=level(server,original.dimension());Entity npc=level==null?null:level.getEntity(original.npc());
            ServerPlayer p=server.getPlayerList().getPlayer(original.player());
            var h=p==null?null:ApproachQuestType.held(p,original.npc());var t=bind(data,original,h,now);
            if(t.phase()==ApproachData.Phase.EXPIRED){
                release(npc);
                if(p!=null&&h!=null&&h.instance().equals(t.quest()))ApproachQuestType.fail(p,h,npc);
                if(p!=null&&ApproachQuestType.held(p,t.npc())==null||now>t.limit()+ApproachData.REST)data.remove(t);
                continue;
            }
            if(now>=t.limit()||now<(t.phase()==ApproachData.Phase.OFFERED?t.offeredAt():t.acceptedAt())||!enabled()){
                release(npc);
                if(t.quest()==null){data.remove(t);continue;}
                data.change(t,t.expired());
                if(p!=null&&h!=null&&h.instance().equals(t.quest()))ApproachQuestType.fail(p,h,npc);
                continue;
            }
            if(p==null||level==null)continue;
            if(t.quest()!=null&&(h==null||!h.instance().equals(t.quest()))){release(npc);data.remove(t);continue;}
            if(npc==null||!(npc instanceof Mob guide)||!guide.isAlive()||p.serverLevel()!=level||!p.isAlive()||p.isSpectator())continue;
            // No movement during invitation/after arrival, native combat, or while the player is far away.
            if(t.phase()==ApproachData.Phase.ACTIVE){
                observeArrival(p);
                var current=data.of(p.getUUID());
                if(current!=null&&current.phase()==ApproachData.Phase.ACTIVE&&guide.getTarget()==null&&!recentlyHurt(guide)
                    &&guide.distanceToSqr(p)<PARTY_RANGE*PARTY_RANGE)RoadAdventurers.guideDungeonApproach(guide,BlockPos.of(t.point()));
            }
        }
        if(now%200!=0||!enabled()||data.all().size()>=ApproachData.MAX)return;
        int checked=0;
        for(ServerPlayer p:overworld.players()){
            if(p instanceof FakePlayer||!safePlayer(p)||data.of(p.getUUID())!=null||p.getRandom().nextInt(30)!=0)continue;
            if(++checked>4)return;
            var guides=overworld.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(INVITE_RANGE),n->RoadAdventurers.expeditionEligible(n)&&RoadAdventurers.isOnDungeonRoute(n));
            for(Mob guide:guides.stream().sorted(Comparator.comparingDouble(n->p.distanceToSqr(n))).limit(4).toList())if(offerFor(overworld,p,guide))return;
        }
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel level&&event.getEntity().getPersistentData().contains("hearthwright_approach_busy_until")
            &&!ApproachData.get(level).busy(event.getEntity().getUUID()))release(event.getEntity());
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_approach").then(Commands.argument("adventurer",UuidArgument.uuid()).executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();
            Entity npc=p.serverLevel().getEntity(UuidArgument.getUuid(ctx,"adventurer"));
            if(npc==null||!canOffer(p,npc)||!ApproachQuestType.menu(p,npc)){
                ctx.getSource().sendFailure(Component.literal("No verified current approach invitation nearby."));return 0;
            }
            return 1;
        })));
    }
}
