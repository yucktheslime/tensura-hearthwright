package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.NativeEncounterRouting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.Comparator;
import java.util.UUID;

/** Rare opt-in expedition for a real, loaded boss and a real MCA road adventurer. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeExpeditions {
    private static final String ROAD="dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers";
    private static final double TRAVELER_RANGE=20, BOSS_RANGE=96, TALK_RANGE=6, PARTY_RANGE=24;
    private NativeExpeditions(){}
    private static boolean enabled(){
        try{return SuperPatchConfig.STORIES_ENABLED.get()&&ExpeditionQuestType.definitionLoaded();}
        catch(IllegalStateException unloaded){return false;}
    }
    private static boolean roadCheck(String method,Entity npc){
        try{return Boolean.TRUE.equals(Class.forName(ROAD,false,NativeExpeditions.class.getClassLoader()).getMethod(method,Entity.class).invoke(null,npc));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static boolean busy(Entity npc,boolean set){
        try{Class.forName(ROAD,false,NativeExpeditions.class.getClassLoader()).getMethod("setExpeditionBusy",Entity.class,boolean.class).invoke(null,npc,set);return true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static boolean safePlayer(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&!recentlyHurt(p);
    }
    private static boolean recentlyHurt(LivingEntity e){
        return e.getLastHurtByMob()!=null&&e.tickCount-e.getLastHurtByMobTimestamp()<200;
    }
    private static String dimension(ServerLevel l){return l.dimension().location().toString();}
    private static String entityId(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    private static boolean isBoss(Entity e){
        return e instanceof LivingEntity living&&living.isAlive()&&NativeEncounterRouting.isBossEvidenceType(entityId(e));
    }
    private static long now(ServerLevel l){return l.getServer().overworld().getGameTime();}
    private static ServerLevel inDimension(MinecraftServer server,String dimension){
        for(ServerLevel l:server.getAllLevels())if(dimension(l).equals(dimension))return l;
        return null;
    }

    /** Public encounter entry through the same bounded native offer gate. No entity creation or force loading. */
    static boolean offerFor(ServerLevel level,ServerPlayer player,Mob npc,LivingEntity boss){
        if(!enabled()||level.getDifficulty()==Difficulty.PEACEFUL||!safePlayer(player)||player.serverLevel()!=level
            ||npc.level()!=level||boss.level()!=level||level.getEntity(npc.getUUID())!=npc||level.getEntity(boss.getUUID())!=boss
            ||!roadCheck("expeditionEligible",npc)||!isBoss(boss)||player.distanceToSqr(npc)>TRAVELER_RANGE*TRAVELER_RANGE
            ||player.distanceToSqr(boss)>BOSS_RANGE*BOSS_RANGE||ExpeditionQuestType.hasAny(player)||NativeDungeonApproaches.hasTrip(player)||NativeRuinRecon.hasTrip(player))return false;
        ExpeditionData data=ExpeditionData.get(level);long now=now(level);
        var t=new ExpeditionData.Trip(player.getUUID(),npc.getUUID(),boss.getUUID(),dimension(level),entityId(boss),boss.blockPosition().asLong(),
            now,ExpeditionData.Phase.OFFERED,null,0L);
        if(!data.reserve(t,now))return false;
        if(!busy(npc,true)){data.remove(t);return false;}
        player.sendSystemMessage(Component.empty().append(npc.getName()).append(Component.literal(": An old trail leads to "+boss.getName().getString()+". I could use company."))
            .append(Component.literal(" [Discuss expedition]").withStyle(style->style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/hearthwright_expedition "+npc.getUUID())))));
        return true;
    }

    /** MCA calls this again at native acceptance, not only while drawing cards. */
    static boolean canOffer(ServerPlayer player,Entity npc){
        if(player==null||npc==null||!enabled()||!safePlayer(player)||player.serverLevel()!=npc.level()||!roadCheck("isAdventurer",npc)
            ||!(npc instanceof Mob mob)||!npc.isAlive()||mob.getTarget()!=null||recentlyHurt(mob)||player.distanceToSqr(npc)>TALK_RANGE*TALK_RANGE)return false;
        ServerLevel level=player.serverLevel();
        var t=ExpeditionData.get(level).of(player.getUUID());
        if(t==null||t.phase()!=ExpeditionData.Phase.OFFERED||!t.npc().equals(npc.getUUID())||!t.dimension().equals(dimension(level))
            ||now(level)<t.offeredAt()||now(level)>=t.limit())return false;
        Entity boss=level.getEntity(t.boss());
        return boss!=null&&isBoss(boss)&&entityId(boss).equals(t.bossType())&&!ExpeditionQuestType.hasAny(player)&&!NativeDungeonApproaches.hasTrip(player)&&!NativeRuinRecon.hasTrip(player);
    }
    private static ExpeditionData.Trip bind(ExpeditionData data,ExpeditionData.Trip t,ExpeditionQuestType.Held h,long now){
        if(h==null)return t;
        if(t.phase()==ExpeditionData.Phase.OFFERED&&h.start()>=t.offeredAt()&&h.start()<t.limit()&&h.start()<=now){
            var accepted=t.bind(h.instance(),h.start());data.change(t,accepted);return accepted;
        }
        return t;
    }
    /** Native objective asks this instead of independently counting any mob of the same type. */
    static boolean done(ServerPlayer player){
        if(player==null)return false;
        ServerLevel level=player.serverLevel();
        var t=ExpeditionData.get(level).of(player.getUUID());
        if(t==null||t.phase()!=ExpeditionData.Phase.KILLED||now(level)<t.acceptedAt()||now(level)>=t.limit())return false;
        var h=ExpeditionQuestType.held(player,t.npc());
        return h!=null&&h.instance().equals(t.quest());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void bossDeath(LivingDeathEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel level)||!(event.getSource().getEntity() instanceof ServerPlayer player))return;
        ExpeditionData data=ExpeditionData.get(level);
        var t=data.of(player.getUUID());long now=now(level);
        if(t==null||!t.boss().equals(event.getEntity().getUUID())||!t.bossType().equals(entityId(event.getEntity()))
            ||!t.dimension().equals(dimension(level))||player.serverLevel()!=level||player.distanceToSqr(event.getEntity())>64*64)return;
        var h=ExpeditionQuestType.held(player,t.npc());
        t=bind(data,t,h,now);
        if(t.phase()!=ExpeditionData.Phase.ACTIVE||h==null||!h.instance().equals(t.quest())||now<t.acceptedAt()||now>=t.limit())return;
        data.change(t,t.killed());
        player.sendSystemMessage(Component.literal("Expedition target defeated. Return to your adventurer before time runs out."));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();ServerLevel overworld=server.overworld();long now=overworld.getGameTime();
        if(now%20!=0)return;
        ExpeditionData data=ExpeditionData.get(overworld);
        for(var trip:data.all()){
            ServerLevel level=inDimension(server,trip.dimension());
            ServerPlayer p=server.getPlayerList().getPlayer(trip.player());
            Entity npc=level==null?null:level.getEntity(trip.npc());
            var h=p==null?null:ExpeditionQuestType.held(p,trip.npc());
            var t=bind(data,trip,h,now);
            if(t.phase()==ExpeditionData.Phase.EXPIRED){
                if(npc!=null)busy(npc,false);
                if(p!=null&&h!=null&&h.instance().equals(t.quest()))ExpeditionQuestType.fail(p,h,npc);
                if(p!=null&&ExpeditionQuestType.held(p,t.npc())==null||now>t.limit()+ExpeditionData.REST)data.remove(t);
                continue;
            }
            if(now>=t.limit()||now<(t.phase()==ExpeditionData.Phase.OFFERED?t.offeredAt():t.acceptedAt())||!enabled()){
                if(npc!=null){busy(npc,false);if(npc instanceof Mob m&&m.getTarget()==null)m.getNavigation().stop();}
                if(t.quest()==null){data.remove(t);continue;}
                data.change(t,t.expired());
                if(p!=null&&h!=null&&h.instance().equals(t.quest()))ExpeditionQuestType.fail(p,h,npc);
                continue;
            }
            if(p==null||level==null||npc==null)continue; // world stays untouched when player, giver or target unloads
            if(t.quest()!=null&&(h==null||!h.instance().equals(t.quest()))){
                busy(npc,false);data.remove(t);continue; // MCA completed/abandoned/failed; never pay here
            }
            if(!(npc instanceof Mob guide)||!guide.isAlive()||!roadCheck("isAdventurer",guide)||p.serverLevel()!=level||!p.isAlive()||guide.getTarget()!=null)continue;
            Entity boss=level.getEntity(t.boss());
            if(t.phase()==ExpeditionData.Phase.OFFERED&&boss!=null&&!boss.isAlive()){
                busy(guide,false);data.remove(t);continue;
            }
            if(t.phase()==ExpeditionData.Phase.ACTIVE&&boss!=null&&isBoss(boss)&&!boss.blockPosition().equals(BlockPos.of(t.point()))){
                var updated=t.target(boss.blockPosition());data.change(t,updated);t=updated;
            }
            if(t.phase()==ExpeditionData.Phase.OFFERED||t.phase()==ExpeditionData.Phase.KILLED){
                double distance=guide.distanceToSqr(p);
                if(distance>3*3&&distance<PARTY_RANGE*PARTY_RANGE)guide.getNavigation().moveTo(p,1.0);
                else guide.getNavigation().stop();
            }else if(t.phase()==ExpeditionData.Phase.ACTIVE&&boss!=null&&isBoss(boss)&&guide.distanceToSqr(p)<PARTY_RANGE*PARTY_RANGE
                &&level.isLoaded(boss.blockPosition())&&guide.distanceToSqr(boss)>12*12&&!recentlyHurt(guide)){
                // Guide to a known, loaded entity, never teleport or locate/generate structures.
                guide.getNavigation().moveTo(boss.getX(),boss.getY(),boss.getZ(),1.0);
            }else if(t.phase()==ExpeditionData.Phase.ACTIVE&&guide.distanceToSqr(p)>=PARTY_RANGE*PARTY_RANGE)guide.getNavigation().stop();
        }
        if(now%200!=0||!enabled()||data.all().size()>=ExpeditionData.MAX)return;
        int checked=0;
        for(ServerPlayer p:server.getPlayerList().getPlayers()){
            if(p instanceof FakePlayer||!safePlayer(p)||data.of(p.getUUID())!=null||p.getRandom().nextInt(30)!=0)continue;
            if(++checked>4)return;
            ServerLevel level=p.serverLevel();
            var guides=level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(TRAVELER_RANGE),n->roadCheck("expeditionEligible",n));
            Mob guide=guides.stream().min(Comparator.comparingDouble(n->p.distanceToSqr(n))).orElse(null);
            if(guide==null)continue;
            var bosses=level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(BOSS_RANGE),NativeExpeditions::isBoss);
            LivingEntity boss=bosses.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if(boss!=null&&offerFor(level,p,guide,boss))return;
        }
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel level&&event.getEntity().getPersistentData().contains("hearthwright_expedition_busy_until")
            &&!ExpeditionData.get(level).busy(event.getEntity().getUUID()))busy(event.getEntity(),false);
    }

    /** Click the offered line (or use native MCA interaction). Opening the menu does not accept anything. */
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_expedition").then(Commands.argument("adventurer",UuidArgument.uuid()).executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();
            Entity npc=p.serverLevel().getEntity(UuidArgument.getUuid(ctx,"adventurer"));
            if(npc==null||!canOffer(p,npc)||!ExpeditionQuestType.menu(p,npc)){
                ctx.getSource().sendFailure(Component.literal("No matching current expedition invitation nearby."));return 0;
            }
            return 1;
        })));
    }
}
