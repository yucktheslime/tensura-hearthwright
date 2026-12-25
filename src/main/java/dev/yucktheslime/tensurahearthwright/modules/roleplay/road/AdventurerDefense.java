package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Defensive melee only after actual damage by a nearby hostile mob. Native MCA guards remain native. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class AdventurerDefense {
    private static final Map<PathfinderMob,Threat> THREATS=new WeakHashMap<>();
    private record Threat(UUID attacker,long until,boolean weAssigned) {}
    private AdventurerDefense(){}
    @SubscribeEvent
    public static void damaged(LivingDamageEvent.Post event){
        if(!(event.getEntity() instanceof PathfinderMob mob)||!(mob.level() instanceof ServerLevel level)
            ||!mob.isAlive()||!RoadAdventurers.isAdventurer(mob)||McaBridge.isGuard(mob)
            ||McaAdventurerCareer.nativeCareer(mob) // built-in Adventurer already has native self-defense
            ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0
            ||!(event.getSource().getEntity() instanceof LivingEntity attacker)||!(attacker instanceof Enemy)
            ||!attacker.isAlive()||mob.isAlliedTo(attacker)||attacker.isAlliedTo(mob)
            ||mob.distanceToSqr(attacker)>144)return;
        LivingEntity previous=McaBridge.getCurrentAttackTarget(mob);
        if(previous!=null&&previous!=attacker)return; // Do not hijack real native or other combat.
        Threat old=THREATS.get(mob);
        boolean ours=previous==null||(old!=null&&old.attacker.equals(attacker.getUUID())&&old.weAssigned);
        THREATS.put(mob,new Threat(attacker.getUUID(),level.getGameTime()+200,ours));
        if(mob.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof DefendGoal))
            mob.goalSelector.addGoal(4,new DefendGoal(mob));
        if(ours)McaBridge.setAttackTarget(mob,attacker);
    }
    private static final class DefendGoal extends MeleeAttackGoal {
        private final PathfinderMob mob;
        DefendGoal(PathfinderMob mob){super(mob,1.0,false);this.mob=mob;}
        private boolean ownThreat(){
            Threat t=THREATS.get(mob);
            if(t==null)return false;
            LivingEntity target=mob.getTarget();
            boolean same=target!=null&&t.attacker.equals(target.getUUID());
            if(!same){THREATS.remove(mob);return false;}
            if(!(mob.level() instanceof ServerLevel level)||level.getGameTime()>t.until
                ||!RoadAdventurers.isAdventurer(mob)||McaAdventurerCareer.nativeCareer(mob)||!target.isAlive()||!(target instanceof Enemy)
                ||mob.distanceToSqr(target)>144||mob.isAlliedTo(target)||target.isAlliedTo(mob)){
                THREATS.remove(mob);
                if(t.weAssigned)McaBridge.clearAttackTargetIfMatches(mob,t.attacker);return false;
            }
            return true;
        }
        @Override public boolean canUse(){return ownThreat()&&super.canUse();}
        @Override public boolean canContinueToUse(){return ownThreat()&&super.canContinueToUse();}
    }
}
