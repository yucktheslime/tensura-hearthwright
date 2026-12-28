package dev.yucktheslime.tensurahearthwright.modules.evolution;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Method;

/** Earn ordinary native Tensura job skills from actual completed work.
 * The allowlist is deliberately common/extra, no Unique/Ultimate skill awards. */
final class NpcJobSkills {
    private NpcJobSkills() {}
    private record Api(Method registry,Method get,Method learn){}
    private static final Api API=bind();
    private static Api bind(){
        try {
            Class<?> api=Class.forName("io.github.manasmods.manascore.skill.api.SkillAPI");
            Class<?> registrar=Class.forName("dev.architectury.registry.registries.Registrar");
            Class<?> skill=Class.forName("io.github.manasmods.manascore.skill.api.ManasSkill");
            Class<?> helper=Class.forName("io.github.manasmods.tensura.ability.SkillHelper");
            return new Api(api.getMethod("getSkillRegistry"),registrar.getMethod("get",ResourceLocation.class),
                    helper.getMethod("learnSkill",LivingEntity.class,skill));
        } catch(ReflectiveOperationException|LinkageError ex){return null;}
    }
    static String skillFor(NpcProgression.Job job){
        return switch(job){
            case BUILDER,MINER->"tensura:earth_manipulation";
            case FARMER,FISHER->"tensura:water_current_control";
            case FORESTER->"tensura:strength";
            case GUARD->"tensura:danger_sense";
            case CRAFTER->"tensura:analytical_appraisal";
            case COURIER->"tensura:farsight";
            case OTHER->"";
        };
    }
    static boolean milestone(LivingEntity npc,NpcProgression.Job job,long completed){
        // Meaningful long-run mastery. Retry a native rejected skill on the next milestone,
        // not every tick. Do not waive native costs or create a second magic system.
        if(API==null||completed<64||completed%16!=0||npc==null||npc.level().isClientSide)return false;
        String key=skillFor(job);if(key.isBlank())return false;
        ResourceLocation id=ResourceLocation.parse(key);
        if(TensuraBridge.getPermanentLearnedSkillIds(npc,false).contains(id))return false;
        if(TensuraBridge.isWorldUniqueSkill(npc.level(),id))return false;
        try{
            Object registry=API.registry.invoke(null);
            Object skill=API.get.invoke(registry,id);
            if(skill==null||TensuraBridge.isIntrinsicSkill(skill))return false;
            return Boolean.TRUE.equals(API.learn.invoke(null,npc,skill))
                    &&TensuraBridge.getPermanentLearnedSkillIds(npc,false).contains(id);
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
}
