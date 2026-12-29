package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.architectury.event.EventResult;
import dev.architectury.registry.registries.RegistrySupplier;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import net.minecraft.resources.ResourceLocation;

public final class HerSummonRegistration {
    private static RegistrySupplier<ManasSkill> SKILL;
    public static void register(){
        HerSummonNative.registerTrait();
        SKILL=SkillAPI.getSkillRegistry().register(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","her_summon"),HerSummonMagic::new);
        SkillEvents.UNLOCK_SKILL.register((instance,who,message)->{
            if(!(instance.getSkill() instanceof HerSummonMagic))return EventResult.pass();
            return HerSummonNative.mayAcquire(who)?EventResult.pass():EventResult.interruptFalse();
        });
        SkillEvents.ACTIVATE_SKILL.register((skill,who,key,mode)->{
            if(skill.get()==null||!(skill.get().getSkill() instanceof HerSummonMagic))return EventResult.pass();
            return HerSummonNative.authorized(skill.get(),who)?EventResult.pass():EventResult.interruptFalse();
        });
    }
    public static ManasSkill skill(){return SKILL.get();}
    private HerSummonRegistration(){}
}
