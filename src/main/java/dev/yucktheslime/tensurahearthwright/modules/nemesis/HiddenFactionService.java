package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerEditAccess;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryFactionAuthority;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.*;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;

/** Server-only hidden allegiance. Rank is not evidence of hostility. No actors replaced or spawned. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HiddenFactionService {
    public static final String OUTLAW="legacy:outlaw_coalition";
    private static final String ROLLED="hw_allegiance_rolled", TARGET="hw_faction_target";
    private static final List<String> LEGACY=List.of("Crimson Syndicate","Shadow Sovereign","Fallen Court","Iron Hand");
    private static final int RANGE=24;
    private HiddenFactionService(){}
    public static boolean enabled(){return SuperPatchConfig.NEMESIS_ENABLED.get()&&SuperPatchConfig.FACTION_ENABLED.get();}
    private static long now(ServerLevel level){return level.getServer().overworld().getGameTime();}
    private static String type(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    private static String legacyId(String name){String s=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_");return "legacy:"+s;}
    private static void legacyFactions(FactionLedger ledger){for(String name:LEGACY)ledger.ensure(legacyId(name),name);ledger.ensure(OUTLAW,"Outlaw Coalition");}
    public static boolean combatAge(Entity e){return McaBridge.isMcaCombatAge(e);}
    /** Exact live native actors only, dynamically leave protection on surrender/defection. */
    public static boolean nativeOutlaw(Entity e){
        if(e==null||!e.isAlive())return false;String id=type(e);
        if(OutlawBanditGrimPolicy.isVerifiedBanditEntityId(id)){
            var state=BanditsNotorietyNativeBridge.read(e);return state.apiAvailable()&&!state.defector();
        }
        if(OutlawBanditGrimPolicy.isVerifiedOutlawIllagerId(id)){
            var state=McaOutlawsNativeBridge.read(e);return state.apiAvailable()&&!state.surrendered()&&!state.looksSurrendered();
        }
        return false;
    }
    private static boolean nativeLane(Entity e){String id=type(e);return OutlawBanditGrimPolicy.isVerifiedBanditEntityId(id)||OutlawBanditGrimPolicy.isVerifiedOutlawIllagerId(id);}
    private static boolean possibleActor(Entity e){if(e==null)return false;String id=type(e);return id.equals("mca:male_villager")||id.equals("mca:female_villager")||!MajorFactionRoster.factionFor(id).isBlank()||e.getPersistentData().hasUUID("hw_story")||nativeLane(e);}
    public static boolean hasFactionIdentity(Entity e){return possibleActor(e)&&e.level() instanceof ServerLevel l&&FactionLedger.get(l).affiliation(e.getUUID()).isPresent();}
    private static Optional<String> affiliation(FactionLedger ledger,Entity e){
        if(e==null)return Optional.empty();
        if(nativeLane(e))return nativeOutlaw(e)?Optional.of(OUTLAW):Optional.empty();
        return ledger.affiliation(e.getUUID());
    }
    public static boolean sameFaction(Entity a,Entity b){
        if(!enabled()||!possibleActor(a)||!possibleActor(b)||a==b||!(a.level() instanceof ServerLevel level)||b.level()!=level)return false;
        FactionLedger ledger=FactionLedger.get(level);var x=affiliation(ledger,a);var y=affiliation(ledger,b);
        return x.isPresent()&&y.isPresent()&&(x.equals(y)||ledger.same(a.getUUID(),b.getUUID()));
    }
    public static boolean isHostileTo(Entity npc,ServerPlayer player){
        if(!enabled()||!possibleActor(npc)||player==null||!npc.isAlive()||!player.isAlive()||player.isCreative()||player.isSpectator()
            ||!(npc.level() instanceof ServerLevel level)||player.level()!=level)return false;
        if(McaBridge.isMcaVillager(npc)&&!combatAge(npc))return false;
        FactionLedger ledger=FactionLedger.get(level);
        return affiliation(ledger,npc).map(id->ledger.hostile(id,player.getUUID(),now(level))).orElse(false);
    }
    public static boolean coldTo(Entity npc,ServerPlayer p){
        if(!enabled()||npc==null||p==null||!npc.isAlive()||!p.isAlive()||p.isCreative()||p.isSpectator()
            ||!combatAge(npc)||!(npc.level() instanceof ServerLevel level)||p.level()!=level)return false;
        FactionLedger ledger=FactionLedger.get(level);
        return affiliation(ledger,npc).map(id->ledger.cold(id,p.getUUID(),now(level))).orElse(false);
    }
    private static boolean claimBoss(FactionLedger ledger,LivingEntity e){
        if(McaBridge.isMcaVillager(e)&&!combatAge(e))return false;
        String id=MajorFactionRoster.factionFor(type(e));if(id.isBlank())id=StoryFactionAuthority.factionId(e);
        if(id.isBlank())return false;
        if(ledger.affiliation(e.getUUID()).isPresent())return false;
        if(!ledger.ensure(id,e.getName().getString()))return false;
        return ledger.claim(id,e.getUUID());
    }
    private static void syncLegacy(LivingEntity e,FactionLedger ledger,String id,NemesisRank rank){
        var faction=ledger.faction(id).orElseThrow();var data=e.getData(ModAttachments.NEMESIS_DATA.get());
        e.setData(ModAttachments.NEMESIS_DATA.get(),data.withAllegiance(Optional.ofNullable(faction.owner()),faction.name(),rank));
        e.getPersistentData().putBoolean(ROLLED,true);
    }
    /** Existing legacy names/ranks/UUIDs survive unchanged; no phantom owner is inferred. */
    private static void migrate(LivingEntity e,FactionLedger ledger){
        NemesisData data=e.getData(ModAttachments.NEMESIS_DATA.get());
        if(data.rank()==NemesisRank.NONE||data.allegianceBossName().isBlank()||ledger.affiliation(e.getUUID()).isPresent())return;
        String id=legacyId(data.allegianceBossName());
        if(data.allegianceBossId().isPresent()&&e.level() instanceof ServerLevel level){
            Entity leader=level.getEntity(data.allegianceBossId().get());
            if(leader instanceof LivingEntity live&&live.isAlive()&&live!=e&&(combatAge(live)||!MajorFactionRoster.factionFor(type(live)).isBlank()||StoryFactionAuthority.isLeader(live))){
                var known=ledger.owner(live.getUUID());if(known.isPresent()){ledger.join(known.get().id(),e.getUUID(),data.rank());return;}
                if(ledger.ensure(id,data.allegianceBossName()))ledger.claim(id,live.getUUID());
            }
        }
        if(ledger.ensure(id,data.allegianceBossName()))ledger.join(id,e.getUUID(),data.rank());
    }
    public static void evaluate(LivingEntity e){
        if(!enabled()||!combatAge(e)||!e.isAlive()||!(e.level() instanceof ServerLevel level))return;
        var ledger=FactionLedger.get(level);legacyFactions(ledger);migrate(e,ledger);
        if(ledger.affiliation(e.getUUID()).isPresent()||e.getPersistentData().getBoolean(ROLLED))return;
        e.getPersistentData().putBoolean(ROLLED,true);
        if(e.getRandom().nextDouble()>=SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.get())return;
        // Prefer real local leaders, otherwise preserve the four legacy groups with unresolved owner.
        List<FactionLedger.Faction> choices=ledger.factions().stream().filter(x->x.owner()!=null&&!x.fallen()&&
           level.getEntity(x.owner()) instanceof LivingEntity owner&&owner.isAlive()&&owner.distanceToSqr(e)<128*128).toList();
        String id=choices.isEmpty()?legacyId(LEGACY.get(e.getRandom().nextInt(LEGACY.size()))):choices.get(e.getRandom().nextInt(choices.size())).id();
        NemesisRank rank=NemesisHandler.rollRank(e.getRandom().nextDouble());
        if(ledger.join(id,e.getUUID(),rank))syncLegacy(e,ledger,id,rank);
    }
    /** A real hostile veteran betrayal can found a capped world-local emergent faction, never a new entity. */
    public static boolean maybeFound(LivingEntity npc,ServerPlayer player){
        if(!enabled()||!combatAge(npc)||!(npc.level() instanceof ServerLevel level)||player==null||player.level()!=level)return false;
        var data=npc.getData(ModAttachments.NEMESIS_DATA.get());
        if(!data.isBetrayedAgainst(player.getUUID())||McaBridge.getHearts(npc,player)>=-20)return false;
        FactionLedger ledger=FactionLedger.get(level);
        // A previous faction owner is never displaced; existing member rank is authoritative.
        if(ledger.owner(npc.getUUID()).isPresent())return false;
        var prior=ledger.member(npc.getUUID()).orElse(null);
        NemesisRank rank=prior==null?data.rank():prior.rank();
        if(!(rank==NemesisRank.LIEUTENANT||rank==NemesisRank.GENERAL||npc.getData(ModAttachments.REAWAKENING_DATA.get()).isMaxTier()))return false;
        String former=prior==null?"":prior.faction();long now=now(level);
        // A native personal betrayal of a player already opposed by the faction is loyal defense, not defection.
        if(prior!=null&&ledger.hostile(former,player.getUUID(),now))return false;
        if(ledger.factions().stream().filter(x->x.id().startsWith("wild:")).count()>=SuperPatchConfig.FACTION_EMERGENT_CAP.get()
            ||npc.getRandom().nextDouble()>=SuperPatchConfig.FACTION_EMERGENT_CHANCE.get())return false;
        String id="wild:"+npc.getUUID();String name=npc.getName().getString()+"'s Company";
        if(!ledger.foundEmergent(id,name,npc.getUUID(),former,rank,player.getUUID(),now))return false;
        // withAllegiance retains the actual nemesis/grudge/warning/resentment/escape data. The original MCA actor remains.
        syncLegacy(npc,ledger,id,NemesisRank.GENERAL);return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void join(EntityJoinLevelEvent event){
        if(event.isCanceled()||!enabled()||!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof LivingEntity e)||!possibleActor(e))return;
        FactionLedger ledger=FactionLedger.get(level);
        if(claimBoss(ledger,e))return;
        if(nativeOutlaw(e)&&BanditsNotorietyNativeBridge.read(e).leader()){
            legacyFactions(ledger);ledger.claim(OUTLAW,e.getUUID());
        }
        if(combatAge(e)&&!e.getPersistentData().hasUUID("hw_story"))evaluate(e);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent event){
        if(!event.isCanceled()&&possibleActor(event.getEntity())&&event.getEntity().level() instanceof ServerLevel level)FactionLedger.get(level).death(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        Entity e=event.getEntity();if(possibleActor(e)&&event.getLevel() instanceof ServerLevel level&&e.getRemovalReason()==Entity.RemovalReason.DISCARDED)
            FactionLedger.get(level).death(e.getUUID());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void target(LivingChangeTargetEvent event){
        if(event.getNewAboutToBeSetTarget()!=null&&sameFaction(event.getEntity(),event.getNewAboutToBeSetTarget()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void damageGuard(LivingIncomingDamageEvent event){
        if(event.getSource().getEntity() instanceof LivingEntity attacker&&sameFaction(attacker,event.getEntity()))event.setCanceled(true);
    }
    /** Actual owner-player combat is the only automatic opposition evidence. No passive proximity hostility. */
    @SubscribeEvent public static void combat(LivingDamageEvent.Post event){
        if(!enabled()||!(event.getEntity().level() instanceof ServerLevel level)||!(event.getNewDamage()>0))return;
        LivingEntity victim=event.getEntity();Entity attacker=event.getSource().getEntity();
        LivingEntity owner;ServerPlayer player;
        if(attacker instanceof ServerPlayer p){owner=victim;player=p;}
        else if(victim instanceof ServerPlayer p&&attacker instanceof LivingEntity a){owner=a;player=p;}
        else return;
        if(!player.isAlive()||player.isCreative()||player.isSpectator())return;
        if(!possibleActor(owner)||nativeLane(owner)&&!nativeOutlaw(owner))return;
        FactionLedger ledger=FactionLedger.get(level);var faction=ledger.owner(owner.getUUID()).orElse(null);
        if(faction==null||faction.fallen())return;
        boolean actual=owner==attacker||StoryFactionAuthority.opposes(owner,player)
            ||owner instanceof Mob m&&m.getTarget()==player||McaBridge.getCurrentAttackTarget(owner)==player;
        if(actual)ledger.oppose(faction.id(),player.getUUID(),now(level)+1200,now(level));
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob mob)||!(mob.level() instanceof ServerLevel level)||mob.tickCount%40!=0)return;
        if(mob.getPersistentData().hasUUID("hw_story")){if(enabled()&&mob.tickCount%200==0)claimBoss(FactionLedger.get(level),mob);return;}
        if(!ModCompat.isMcaLoaded()||!McaBridge.isMcaVillager(mob))return;
        if(!enabled()||!combatAge(mob)){clearOurTarget(mob);return;}
        if(mob.tickCount%200==0)evaluate(mob);
        var ledger=FactionLedger.get(level);Optional<FactionLedger.Membership> member=ledger.member(mob.getUUID());
        if(member.isEmpty()||mob.getPersistentData().hasUUID("hw_story")||McaBridge.getFollowingPlayerUuid(mob).isPresent()){clearOurTarget(mob);return;}
        if(mob.getPersistentData().hasUUID(TARGET)){
            UUID id=mob.getPersistentData().getUUID(TARGET);ServerPlayer p=level.getServer().getPlayerList().getPlayer(id);
            if(!isHostileTo(mob,p)||mob.distanceToSqr(p)>RANGE*RANGE)clearOurTarget(mob);
        }
        if(McaBridge.getCurrentAttackTarget(mob)!=null||mob.getTarget()!=null)return;
        for(UUID id:ledger.opponents(member.get().faction(),now(level))){
            ServerPlayer p=level.getServer().getPlayerList().getPlayer(id);
            if(isHostileTo(mob,p)&&mob.distanceToSqr(p)<=RANGE*RANGE&&mob.hasLineOfSight(p)){
                McaBridge.setAttackTarget(mob,p);mob.getPersistentData().putUUID(TARGET,id);break;
            }
        }
    }
    private static void clearOurTarget(Mob mob){
        if(!mob.getPersistentData().hasUUID(TARGET))return;UUID target=mob.getPersistentData().getUUID(TARGET);
        McaBridge.clearAttackTargetIfMatches(mob,target);if(mob.getTarget()!=null&&mob.getTarget().getUUID().equals(target))mob.setTarget(null);
        mob.getPersistentData().remove(TARGET);
    }
    @SubscribeEvent public static void click(PlayerInteractEvent.EntityInteract event){
        if(event.getEntity() instanceof ServerPlayer p&&!VillagerEditAccess.holdsEditor(p)&&coldTo(event.getTarget(),p))
            p.displayClientMessage(Component.literal("They regard you coldly."),true);
    }
    public static boolean editAllowed(ServerPlayer p,Entity target){
        return enabled()&&p!=null&&p.isAlive()&&!p.isSpectator()&&target instanceof LivingEntity e&&e.isAlive()
            &&target.level()==p.level()&&combatAge(e)&&VillagerEditAccess.mayEdit(p,e)&&VillagerEditAccess.inRange(p,e);
    }
    /** Private editor reads use exactly the same native held-tool and range gate as mutations. */
    public static Optional<FactionLedger> editorLedger(ServerPlayer p,UUID target){
        if(p==null||target==null||!editAllowed(p,p.serverLevel().getEntity(target)))return Optional.empty();
        FactionLedger ledger=FactionLedger.get(p.serverLevel());legacyFactions(ledger);return Optional.of(ledger);
    }
    /** Same server entry for editor payload and command. No public packet containing secret faction data. */
    public static boolean editor(ServerPlayer p,UUID target,String action,String faction,String rank){
        if(p==null)return false;Entity e=p.serverLevel().getEntity(target);
        if(!editAllowed(p,e))return false;LivingEntity npc=(LivingEntity)e;
        FactionLedger ledger=FactionLedger.get(p.serverLevel());legacyFactions(ledger);
        if("inspect".equals(action)){tell(p,ledger.affiliation(target).map(id->id+" / "+ledger.member(target).map(m->m.rank().getSerializedName()).orElse("owner")).orElse("No affiliation"));return true;}
        if("list".equals(action)){for(var row:ledger.factions())tell(p,row.id()+" | "+row.name()+" | "+(row.fallen()?"fallen":row.owner()==null?"unclaimed":"owned"));return true;}
        if("leave".equals(action)){
            if(!ledger.leave(target))return false;var data=npc.getData(ModAttachments.NEMESIS_DATA.get());
            npc.setData(ModAttachments.NEMESIS_DATA.get(),data.withAllegiance(Optional.empty(),"",NemesisRank.NONE));npc.getPersistentData().putBoolean(ROLLED,true);if(npc instanceof Mob mob)clearOurTarget(mob);return true;
        }
        if(!FactionLedger.validId(faction)||ledger.faction(faction).isEmpty())return false;
        if("link".equals(action))return ledger.owner(target).map(x->x.id().equals(faction)&&ledger.link(faction,rank)).orElse(false);
        NemesisRank r=NemesisRank.fromString(rank);
        if("claim".equals(action)){
            if(!ledger.claim(faction,target))return false;syncLegacy(npc,ledger,faction,NemesisRank.GENERAL);return true;
        }
        if(!"join".equals(action)||r==NemesisRank.NONE||!ledger.join(faction,target,r))return false;
        syncLegacy(npc,ledger,faction,r);return true;
    }
    private static void tell(ServerPlayer player,String text){player.sendSystemMessage(Component.literal(text));}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_allegiance")
            .then(Commands.argument("villager",EntityArgument.entity())
                .then(Commands.literal("inspect").executes(c->command(c,"inspect","","")))
                .then(Commands.literal("list").executes(c->command(c,"list","","")))
                .then(Commands.literal("leave").executes(c->command(c,"leave","","")))
                .then(Commands.literal("claim").then(Commands.argument("faction",StringArgumentType.string()).executes(c->command(c,"claim",StringArgumentType.getString(c,"faction"),""))))
                .then(Commands.literal("link").then(Commands.argument("side",StringArgumentType.string()).then(Commands.argument("main",StringArgumentType.string()).executes(c->command(c,"link",StringArgumentType.getString(c,"side"),StringArgumentType.getString(c,"main"))))))
                .then(Commands.literal("join").then(Commands.argument("faction",StringArgumentType.string())
                     .then(Commands.argument("rank",StringArgumentType.word()).executes(c->command(c,"join",StringArgumentType.getString(c,"faction"),StringArgumentType.getString(c,"rank"))))))));
    }
    private static int command(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c,String action,String faction,String rank) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        ServerPlayer p=c.getSource().getPlayerOrException();boolean ok=editor(p,EntityArgument.getEntity(c,"villager").getUUID(),action,faction,rank);
        if(!ok)c.getSource().sendFailure(Component.literal("Requires eligible native villager, held editor, valid faction and rank, and nearby access."));
        else if(!action.equals("inspect")&&!action.equals("list"))tell(p,"Allegiance updated privately.");
        return ok?1:0;
    }
}
