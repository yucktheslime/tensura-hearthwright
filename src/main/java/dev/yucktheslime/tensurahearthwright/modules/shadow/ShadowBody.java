package dev.yucktheslime.tensurahearthwright.modules.shadow;

import java.util.Set;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.shadow.tensura.NativeBodyPredation;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;

/** One saved body knowledge across native predation and genuine legendary Predator consumption. */
public final class ShadowBody {
    private ShadowBody(){}
    private static final Set<String> HUMAN_RACES=Set.of("tensura:human","tensura:enlightened_human","tensura:human_saint","tensura:divine_human");
    private static final Set<String> HUMAN_TYPES=Set.of("tensura:falmuth_knight","tensura:folgen","tensura:hinata_sakaguchi","tensura:kirara_mizutani","tensura:kyoya_tachibana","tensura:mai_furuki","tensura:mark_lauren","tensura:shinji_tanimura","tensura:shin_ryusei","tensura:shizu","tensura:shogo_taguchi");
    private static final String CONSUMED="hearthwright_body_legendary_consumed";
    public static boolean eligible(LivingEntity holder,LivingEntity victim){
        if(!(holder instanceof ServerPlayer p) || p.level().isClientSide || !p.isAlive() || p.isSpectator() || p.isCreative()
                || !SuperPatchConfig.SHADOW_SLIME.get() || !TensuraBridge.isSlimeRace(p) || ShadowSlime.quarantined(p)
                || ShadowSlime.of(p).color()<0 || victim==null || victim==p || victim instanceof Player || victim.level()!=p.level()
                || p.isAlliedTo(victim)||victim.isAlliedTo(p)||LuminousTalk.master(victim)!=null
                || TensuraBridge.isNamedBy(victim,p.getUUID()) || McaBridge.isRelativeOf(victim,p.getUUID())) return false;
        if(McaBridge.isMcaVillager(victim)){
            String visual=VillagerRaceChange.current(victim);
            if(!McaBridge.isMcaVillagerAdult(victim)||!visual.isBlank()&&!HUMAN_RACES.contains(visual))return false;
        }
        var actual=TensuraBridge.getRaceId(victim).map(Object::toString);
        if(actual.isPresent())return HUMAN_RACES.contains(actual.get());
        if(McaBridge.isMcaVillager(victim)){
            String visual=VillagerRaceChange.current(victim);
            return McaBridge.isMcaVillagerAdult(victim)&&(visual.isBlank()||HUMAN_RACES.contains(visual));
        }
        if(victim instanceof Villager v)return !v.isBaby();
        return HUMAN_TYPES.contains(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString());
    }
    public static boolean acquired(LivingEntity holder){return ShadowSlime.of(holder).knowsHumanBody();}
    /** Only called from actual native devour confirmation or the exact legendary KillProof branch. */
    public static boolean learnBody(LivingEntity holder,LivingEntity victim){
        if(!eligible(holder,victim)||victim.isAlive()||victim.getHealth()>0)return false;
        ServerPlayer p=(ServerPlayer)holder;
        if(acquired(p))return true;
        ShadowSlime.set(p,ShadowSlime.of(p).withBodyKnowledge(ShadowState.BodyKnowledge.ACQUIRED));
        p.sendSystemMessage(ShadowSlime.text("body.acquired"));
        return true;
    }
    /** Direct confirmed Predator signature kill only, after its ordinary aspect imprint. */
    public static void legendaryConsumed(LivingEntity holder,LivingEntity victim){
        if(!eligible(holder,victim)||victim.isAlive()||victim.getHealth()>0||victim.getPersistentData().contains(CONSUMED)||!NativeBodyPredation.allowedVictim(victim))return;
        victim.getPersistentData().putUUID(CONSUMED,holder.getUUID());
        if(learnBody(holder,victim))NativeBodyPredation.copyLegendarySkills(holder,victim);
    }
}
