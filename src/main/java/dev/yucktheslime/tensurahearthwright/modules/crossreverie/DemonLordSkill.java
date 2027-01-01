package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Demon Lord from Another World: the ultimate that alone casts Abyssal Throne. */
final class DemonLordSkill extends Skill {
    private static final CrossReverieRules.Page PAGE=CrossReverieRules.Page.ABYSSAL_THRONE;
    DemonLordSkill(){super(SkillType.ULTIMATE);}
    @Override public ResourceLocation getSkillIcon(){return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/skill/demon_lord_from_another_world.png");}
    @Override public boolean checkAcquiringRequirement(Player p,double magicules){return false;}
    @Override public int getModes(ManasSkillInstance skill){return 1;}
    private boolean open(LivingEntity who,int mode){return mode==0&&(!(who instanceof ServerPlayer p)||CrossReverieSpells.available(p,PAGE));}
    @Override public boolean canBeSlotted(ManasSkillInstance skill,LivingEntity who,int mode){return open(who,mode);}
    @Override public boolean onAbilityEquipped(Player player,Changeable<ManasSkillInstance> skill,Changeable<Integer> mode,Changeable<Integer> slot,Changeable<Integer> preset){
        return open(player,mode.get())&&super.onAbilityEquipped(player,skill,mode,slot,preset);
    }
    @Override public boolean canActivateSkill(ManasSkillInstance skill,LivingEntity who,int mode){return open(who,mode)&&super.canActivateSkill(skill,who,mode);}
    @Override public int nextMode(LivingEntity who,ManasSkillInstance skill,int mode,boolean reverse){return 0;}
    @Override public String getModeId(ManasSkillInstance skill,int mode){return "cross_reverie."+PAGE.id();}
    @Override public double getMagiculeCost(LivingEntity e,ManasSkillInstance skill,int mode){return 0;}
    @Override public void onPressed(ManasSkillInstance skill,LivingEntity e,int key,int mode){
        if(e instanceof ServerPlayer p&&open(p,mode)&&p.serverLevel().getServer().isSameThread())CrossReverieSpells.press(p,PAGE);
    }
    @Override public boolean onHeld(ManasSkillInstance skill,LivingEntity e,int held,int mode){
        return mode==0&&(!(e instanceof ServerPlayer p)||CrossReverieSpells.held(p,PAGE));
    }
    @Override public void onRelease(ManasSkillInstance skill,LivingEntity e,int held,int key,int mode){
        if(mode!=0||!(e instanceof ServerPlayer p))return;
        if(CrossReverieSpells.release(p,PAGE)){
            long remaining=CrossReverieSavedData.get(p).remaining(p.getUUID(),PAGE,p.serverLevel().getServer().overworld().getGameTime());
            if(remaining>0&&remaining<Long.MAX_VALUE)skill.setCoolDown((int)Math.min(Integer.MAX_VALUE,(remaining+19)/20),mode);
            addMasteryPoint(skill,e);
        }
    }
}
