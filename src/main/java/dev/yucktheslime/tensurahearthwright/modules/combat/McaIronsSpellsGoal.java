package dev.yucktheslime.tensurahearthwright.modules.combat;

import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningLedger;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.pvp.PvpGuardDefenseHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import java.util.List;

/** Only adult MCA/social-adapter students with concrete acquired spells; no random global spell grants. */
public final class McaIronsSpellsGoal extends Goal {
    private final Mob mob;
    private long nextCast;
    public McaIronsSpellsGoal(Mob mob) {
        this.mob=mob;
        // One-tick ability controller: no MOVE/LOOK claim that starves melee or Brain tasks.
        this.nextCast=mob.level().getGameTime()+30L;
    }
    @Override public boolean canUse(){
        if (!SpellLearningConfig.get(SpellLearningConfig.ENABLED) || !SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get() || !ModCompat.isIronsSpellbooksLoaded()
            || !mob.isAlive() || mob.level().isClientSide || !SpellLearningEvents.isEligibleSocialStudent(mob)
            || mob.level().getGameTime()<nextCast
            || !IronsSpellsBridge.isAvailable() || SpellLearningLedger.getLearnedSpellIds(mob).stream().noneMatch(IronsSpellsBridge::isVillagerSpellAllowed)) return false;
        return inRange(attackTarget());
    }
    @Override public boolean canContinueToUse(){return false;}
    @Override public void start(){
        LivingEntity target=attackTarget();
        // Consume attempt cooldown even if another goal just invalidated its target.
        int min=SuperPatchConfig.IRONS_SPELLS_COOLDOWN_TICKS.get();
        nextCast=mob.level().getGameTime()+Math.max(40,min/2);
        if(!inRange(target))return;
        List<String> learned=SpellLearningLedger.getLearnedSpellIds(mob).stream()
            .filter(IronsSpellsBridge::isVillagerSpellAllowed).toList();
        if(learned.isEmpty())return;
        int start=mob.getRandom().nextInt(learned.size());
        mob.getLookControl().setLookAt(target,30f,30f);
        for(int i=0;i<Math.min(3,learned.size());i++){
            String id=learned.get((start+i)%learned.size());
            if(IronsSpellsBridge.tryCastExactSpell(mob,target,id,SpellLearningLedger.learnedLevel(mob,id))){
                nextCast=mob.level().getGameTime()+Math.max(20,min);return;
            }
        }
    }
    private LivingEntity attackTarget(){
        // Real MCA brain target where present, or the existing native promoted Mob's own target.
        // Never fabricate a target or invoke MCA reflection on a non-MCA entity.
        return McaBridge.isMcaVillager(mob)?McaBridge.getCurrentAttackTarget(mob):mob.getTarget();
    }
    private boolean inRange(LivingEntity target){
        if(!isValidHostileTarget(target))return false;
        double range=SuperPatchConfig.IRONS_SPELLS_CAST_RANGE.get();
        return mob.distanceToSqr(target)<=range*range&&mob.getSensing().hasLineOfSight(target);
    }
    private boolean isValidHostileTarget(LivingEntity target){
        if(target==null||!target.isAlive()||target==mob||target.level()!=mob.level())return false;
        if(SpellLearningEvents.isProtected(mob,target)||KingdomCompatBridge.areAllied(mob,target)
            ||MineColoniesBridge.isColonyCitizen(target)||McaBridge.isRelativeOf(mob,target.getUUID()))return false;
        if(target instanceof Player p)
            return !p.isCreative()&&!p.isSpectator()&&PvpGuardDefenseHandler.isActivePvpAggressorForAnyRelativeOrOwner(mob,p,mob.level().getGameTime());
        return true;
    }
}
