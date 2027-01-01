package dev.yucktheslime.tensurahearthwright.api;

import dev.yucktheslime.tensurahearthwright.compat.*;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionHandler;
import dev.yucktheslime.tensurahearthwright.modules.text.Texts;
import dev.yucktheslime.tensurahearthwright.modules.awareness.AwarenessRules;
import dev.yucktheslime.tensurahearthwright.modules.awareness.WitnessMemory;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import java.util.*;

/** Read-only, server-thread, NPC-perspective facts. No external requests or NPC mutation. */
public final class WorldAwareness {
    private WorldAwareness(){}
    public record Snapshot(String race,String observation,String witnessed,String judgment,String factionAttitude,String reputationReaction, boolean available){
        public String compact(){return AwarenessRules.compact(observation,judgment+(factionAttitude.isBlank()?"":" "+factionAttitude),race,witnessed,200);}
        public String spoken(){return AwarenessRules.compact(observation,witnessed,judgment,race,240);}
    }
    private static Snapshot unknown(){return new Snapshot("","I cannot confirm my current surroundings.","","I cannot make a judgment from missing facts.","","",false);}
    public static boolean mayTalk(LivingEntity observer){
        return observer!=null&&observer.isAlive()&&observer.level() instanceof ServerLevel&&McaBridge.isMcaVillager(observer)
            &&HumanoidSocialGate.canUseHumanoidSocial(observer);
    }
    public static String entityLabel(LivingEntity e){
        if(e instanceof Player)return "player";
        if(e instanceof TrueDragonEntity dragon)return dragon.isHumanoidForm()?"traveller":AwarenessRules.safeLabel(dragon.getSpecies()+" true dragon");
        if(McaBridge.isMcaVillager(e)){
            String apparent=VillagerRaceChange.current(e);
            return apparent.isBlank()?"villager":AwarenessRules.safeLabel(apparent);
        }
        return AwarenessRules.safeLabel(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }
    private static boolean allied(LivingEntity observer,LivingEntity e){
        return observer.isAlliedTo(e)||KingdomCompatBridge.areAllied(observer,e)||HiddenFactionService.sameFaction(observer,e)
            ||McaBridge.isRelativeOf(observer,e.getUUID())||e instanceof OwnableEntity own&&observer.getUUID().equals(own.getOwnerUUID());
    }
    private static AwarenessRules.Risk risk(LivingEntity observer,LivingEntity e,Player speaker){
        if(allied(observer,e))return AwarenessRules.Risk.ALLY;
        if(e instanceof Mob m){
            LivingEntity target=m.getTarget();
            if(target==observer||target!=null&&allied(observer,target))return AwarenessRules.Risk.ATTACK;
            if(speaker!=null&&target==speaker&&observer.distanceToSqr(speaker)<24*24&&observer.hasLineOfSight(speaker))return AwarenessRules.Risk.ATTACK;
        }
        if(observer.getLastHurtByMob()==e&&observer.tickCount-observer.getLastHurtByMobTimestamp()<=100)return AwarenessRules.Risk.ATTACK;
        // A normally hostile type that is not attacking is a possible risk, never evidence of evil or an order to kill.
        if(e instanceof Enemy&&!TensuraBridge.protectedGuardTarget(e)&&!(e instanceof OwnableEntity own&&own.getOwnerUUID()!=null))return AwarenessRules.Risk.CAUTION;
        return AwarenessRules.Risk.NEUTRAL;
    }
    public static Snapshot snapshot(Player speaker,LivingEntity observer){
        if(!mayTalk(observer)||!(observer.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return unknown();
        var seen=new ArrayList<AwarenessRules.Seen>();
        // Query the observer's loaded surroundings, never the player's remote location/chunks.
        List<LivingEntity> candidates=level.getEntitiesOfClass(LivingEntity.class,observer.getBoundingBox().inflate(24,12,24),
            e->e!=observer&&e!=speaker&&e.isAlive()&&!e.isInvisible()&&!e.isSpectator()&&observer.distanceToSqr(e)<=24*24);
        candidates.sort(Comparator.comparingDouble(observer::distanceToSqr));
        int considered=0;
        for(LivingEntity e:candidates){
            if(++considered>20||seen.size()>=10)break;
            if(!observer.hasLineOfSight(e))continue;
            String label=entityLabel(e);if(!label.isBlank())seen.add(new AwarenessRules.Seen(label,risk(observer,e,speaker)));
        }
        String race=VillagerRaceChange.current(observer);
        if(race.isBlank())race=TensuraBridge.getRaceId(observer).map(Object::toString).orElse("");
        String self=race.isBlank()?"":"My race is "+AwarenessRules.safeLabel(race)+".";
        boolean known=speaker!=null&&speaker.isAlive();
        boolean hostile=known&&speaker instanceof ServerPlayer p&&HiddenFactionService.isHostileTo(observer,p);
        boolean cold=known&&speaker instanceof ServerPlayer p&&HiddenFactionService.coldTo(observer,p);
        boolean family=known&&McaBridge.isRelativeOf(observer,speaker.getUUID());
        int hearts=known?McaBridge.getHearts(observer,speaker):0;
        int rep=known?McaBridge.getHomeVillageReputation(observer,speaker).orElse(0):0;
        AwarenessRules.Attitude attitude=AwarenessRules.attitude(known,hostile,cold,family,hearts,rep);
        String faction=hostile?"Our sides have an active conflict.":cold?"There is unresolved tension between us.":"";
        // Only an actual previously emitted reputation reaction about this player; never raw hidden skill or faction data.
        String reaction="";
        if(known){
            var n=observer.getPersistentData().getCompound(ReputationReactionHandler.NBT_ROOT);
            if(n.hasUUID(ReputationReactionHandler.NBT_LAST_SUBJECT_UUID)&&n.getUUID(ReputationReactionHandler.NBT_LAST_SUBJECT_UUID).equals(speaker.getUUID())
                &&level.getGameTime()-n.getLong(ReputationReactionHandler.NBT_LAST_REACTION_TICK)>=0
                &&level.getGameTime()-n.getLong(ReputationReactionHandler.NBT_LAST_REACTION_TICK)<24000)
                reaction=AwarenessRules.safeLabel(n.getString(ReputationReactionHandler.NBT_LAST_REACTION_ID));
        }
        String observed=AwarenessRules.observations(seen,McaBridge.isGuard(observer));
        String witnessed=WitnessMemory.last(observer,level.getGameTime());
        return new Snapshot(self,observed,witnessed,AwarenessRules.judgment(attitude),faction,reaction,true);
    }
    private static Map<String,String> facts(Snapshot s){
        var values=new LinkedHashMap<String,String>();
        values.put("hearthwright_world",s.compact());
        if(!s.witnessed().isBlank())values.put("hearthwright_memory",s.witnessed());
        if(!s.reputationReaction().isBlank())values.put("hearthwright_reputation","My actual previous greeting to this person: "+s.reputationReaction());
        if(!s.race().isBlank())values.put("hearthwright_identity",s.race());
        return Collections.unmodifiableMap(values);
    }
    /** Optional separate bounded provider fields; transport retains its ten-key/200-character cap. */
    public static Map<String,String> providerFacts(Player speaker,LivingEntity observer){return facts(snapshot(speaker,observer));}
    public static Map<String,String> providerFacts(ServerPlayer speaker,UUID contact){
        if(speaker==null||contact==null||!speaker.server.isSameThread()||Texts.about(speaker,contact)==null)return Map.of();
        LivingEntity observer=loaded(speaker,contact);
        return observer==null?Map.of("hearthwright_world","Current surroundings unavailable; NPC not loaded. Do not infer unobserved events."):facts(snapshot(speaker,observer));
    }
    /** Native TOI face-to-face turn; observer and participant authorization remains with its caller. */
    public static String providerContext(Player speaker,LivingEntity observer){return snapshot(speaker,observer).compact();}
    /** MCA Social authorized remote contact. No invented current facts when actual contact entity is unloaded. */
    public static String providerContext(ServerPlayer speaker,UUID contact){
        if(speaker==null||contact==null||!speaker.server.isSameThread()||Texts.about(speaker,contact)==null)return "";
        LivingEntity observer=loaded(speaker,contact);
        return observer==null?"Current surroundings unavailable; NPC not loaded. Do not infer unobserved events.":snapshot(speaker,observer).compact();
    }
    public static LivingEntity loaded(ServerPlayer speaker,UUID contact){
        if(speaker==null||contact==null||!speaker.server.isSameThread())return null;
        for(ServerLevel level:speaker.server.getAllLevels()){Entity e=level.getEntity(contact);if(e instanceof LivingEntity living)return living;}
        return null;
    }
    /** Deterministic offline Generic topic: only an actual authorized, friendly enough contact answering a relevant native action. */
    public static String genericReply(ServerPlayer speaker,UUID contact,String action){
        if(!Set.of("chismear","preguntar_dia","contar_anecdota").contains(action))return "";
        var relation=Texts.about(speaker,contact);
        if(relation==null||relation.trust()<20)return "";
        LivingEntity observer=loaded(speaker,contact);Snapshot facts=snapshot(speaker,observer);
        if(!facts.available()||!facts.factionAttitude().isBlank()||facts.judgment().equals("I am wary of you."))return "";
        return facts.spoken();
    }
}
