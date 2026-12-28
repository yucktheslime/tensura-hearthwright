package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBody;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.skill.unique.PredatorSkill;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.data.TensuraSkillTags;
import io.github.manasmods.tensura.event.TensuraSkillEvents;
import io.github.manasmods.tensura.entity.magic.beam.PredatorMistProjectile;
import io.github.manasmods.tensura.registry.skill.UniqueSkills;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Native plunder filters and event/learning APIs; no second skill inventory. */
public final class NativeBodyPredation {
    private NativeBodyPredation(){}
    public static boolean allowedVictim(LivingEntity victim){return !victim.getType().is(TensuraEntityTags.NO_SKILL_PLUNDER);}
    public static void afterNativeDevour(Entity projectile,LivingEntity victim,LivingEntity owner){
        if(!(projectile instanceof PredatorMistProjectile mist)||mist.getMode()!=0||mist.getSkill()==null||victim.isAlive()||victim.getHealth()>0
                ||victim.getType().is(TensuraEntityTags.NO_SKILL_PLUNDER))return;
        var skill=mist.getSkill().getSkill();
        if(skill!=UniqueSkills.PREDATOR.get()&&skill!=UniqueSkills.GLUTTONY.get())return;
        var source=victim.getLastDamageSource();
        if(source==null||source.getDirectEntity()!=projectile||source.getEntity()!=owner)return;
        ShadowBody.learnBody(owner,victim); // native already handled its own skill/EP transfer
    }
    /** A weapon is not a learned native Predator instance. Use native ordinary non-unique,
     * non-ultimate plunder restrictions and native magic-copy chance. No Rimuru exceptions. */
    public static void copyLegendarySkills(LivingEntity holder,LivingEntity victim){
        if(victim.getType().is(TensuraEntityTags.NO_SKILL_PLUNDER))return;
        var source=SkillAPI.getSkillsFrom(victim);
        if(source==null)return;
        for(var instance:java.util.List.copyOf(source.getLearnedSkills())){
            if(instance.isTemporarySkill()||instance.getMastery()<0||instance.is(TensuraSkillTags.NO_PLUNDERING)||instance.is(TensuraSkillTags.BATTLEWILL)
                    ||instance.is(TensuraSkillTags.UNIQUE_SKILLS)||instance.is(TensuraSkillTags.ULTIMATE_SKILLS))continue;
            if(instance.is(TensuraSkillTags.MAGIC)){
                float chance=PredatorSkill.CONFIG.predationMagicCopy;
                if(!instance.is(TensuraSkillTags.COPIABLE_MAGIC)||chance<=0||holder.getRandom().nextFloat()>chance)continue;
            }else if(!instance.is(TensuraSkillTags.SKILLS))continue;
            var selected=Changeable.of(instance.getSkill());
            if(TensuraSkillEvents.SKILL_PLUNDER.invoker().plunder(victim,holder,false,selected).isFalse())continue;
            if(selected.get()==null)continue;
            var replacement=selected.get().createDefaultInstance();
            if(replacement.is(TensuraSkillTags.NO_PLUNDERING)||replacement.is(TensuraSkillTags.BATTLEWILL)
              ||replacement.is(TensuraSkillTags.UNIQUE_SKILLS)||replacement.is(TensuraSkillTags.ULTIMATE_SKILLS))continue;
            if(replacement.is(TensuraSkillTags.MAGIC)?!replacement.is(TensuraSkillTags.COPIABLE_MAGIC):!replacement.is(TensuraSkillTags.SKILLS))continue;
            SkillHelper.learnSkill(holder,selected.get(),-1);
        }
    }
}
