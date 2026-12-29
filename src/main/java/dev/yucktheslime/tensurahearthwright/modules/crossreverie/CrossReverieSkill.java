package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;

/** Stable distinct native modes. Disabled early modes await verified native detection/projectile integration. */
final class CrossReverieSkill extends Skill {
    private final boolean facade;
    CrossReverieSkill(boolean facade){super(SkillType.UNIQUE);this.facade=facade;}
    boolean facade(){return facade;}
    @Override public ResourceLocation getSkillIcon(){
        return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/skill/"+(facade?"sovereigns_facade":"totally_not_a_fraud")+".png");
    }
    @Override public boolean checkAcquiringRequirement(Player p,double magicules){return false;}
    /** Facade modes stop before ABYSSAL_THRONE, which belongs to Demon Lord from Another World. */
    private static final int FACADE_PAGES=CrossReverieRules.Page.ABYSSAL_THRONE.ordinal();
    @Override public int getModes(ManasSkillInstance skill){return facade?2+FACADE_PAGES:5;}
    private CrossReverieRules.Page page(int mode){return mode>0&&mode<=FACADE_PAGES?CrossReverieRules.Page.values()[mode-1]:mode==FACADE_PAGES+1?CrossReverieRules.Page.BLACK_WELL:null;}
    private boolean executable(int mode){return facade?mode==0||page(mode)==CrossReverieRules.Page.FLIGHT||CrossReverieSpells.implemented(page(mode)):mode==1||mode==2||mode==4;}
    private boolean open(LivingEntity who,int mode){
        if(!executable(mode))return false;
        // Client predicts only valid mode indices. Native skills are synchronized by Manas;
        // server alone is permitted to read entitlement and to act.
        return !(who instanceof ServerPlayer p)||NativeCrossReverie.entitled(p,facade)&&(!facade||mode==0||(page(mode)==CrossReverieRules.Page.FLIGHT?CrossReverieFlight.allowed(p):CrossReverieSpells.available(p,page(mode))));
    }
    private int first(LivingEntity who){for(int i=0;i<(facade?2+FACADE_PAGES:5);i++)if(open(who,i))return i;return -1;}
    @Override public boolean canBeSlotted(ManasSkillInstance skill,LivingEntity who,int mode){
        return mode==0?first(who)>=0:open(who,mode);
    }
    @Override public boolean onAbilityEquipped(Player player,Changeable<ManasSkillInstance> skill,
            Changeable<Integer> mode,Changeable<Integer> slot,Changeable<Integer> preset){
        int selected=mode.get();if(selected==0&&!open(player,0))selected=first(player);
        if(!open(player,selected))return false;mode.set(selected);
        return super.onAbilityEquipped(player,skill,mode,slot,preset);
    }
    @Override public boolean canActivateSkill(ManasSkillInstance skill,LivingEntity who,int mode){
        return open(who,mode)&&super.canActivateSkill(skill,who,mode);
    }
    @Override public int nextMode(LivingEntity who,ManasSkillInstance skill,int mode,boolean reverse){
        int count=getModes(skill);
        for(int i=1;i<=count;i++){int next=Math.floorMod(mode+(reverse?-i:i),count);if(facade){
            var candidate=page(next);
            if(candidate==CrossReverieRules.Page.MATOI_IZUNA)continue;
            if(candidate==CrossReverieRules.Page.ABSOLUTE_ZERO&&open(who,CrossReverieRules.Page.FREEZE_ZONE.ordinal()+1))continue;
        }if(open(who,next))return next;}
        return mode;
    }
    @Override public String getModeId(ManasSkillInstance skill,int mode){
        if(facade)return mode==0?"cross_reverie.archive_choice":page(mode)!=null?"cross_reverie."+page(mode).id():"cross_reverie.locked";
        return "cross_reverie."+switch(mode){case 0->"false_presence_pending";case 1->"panic_bluff";case 2->"nervous_sidestep";case 3->"mumbled_incantation_pending";case 4->"desperate_ward";default->"locked";};
    }
    @Override public double getMagiculeCost(LivingEntity e,ManasSkillInstance skill,int mode){
        if(facade||!executable(mode))return 0;
        double max=EnergyHelper.getMaxMagicule(e);
        if(!Double.isFinite(max)||max<=0)return 0;
        return max*CrossReverieEarly.fraction(mode);
    }
    @Override public void onPressed(ManasSkillInstance skill,LivingEntity e,int key,int mode){
        if(!(e instanceof ServerPlayer p)||!open(e,mode)||p.isCreative()||p.isSpectator()||!p.isAlive()||!p.serverLevel().getServer().isSameThread())return;
        if(facade){if(mode==0)CrossReverieChoice.open(p);else if(page(mode)==CrossReverieRules.Page.FLIGHT)CrossReverieFlight.toggle(p);else CrossReverieSpells.press(p,page(mode));return;}
        if(getMagiculeCost(e,skill,mode)<=0)return;
        Runnable action=CrossReverieEarly.plan(p,mode);
        if(action==null){p.displayClientMessage(Component.literal("No valid target or safe destination."),true);return;}
        if(EnergyHelper.isOutOfEnergy(e,skill,mode))return;
        action.run();
        skill.setCoolDown(CrossReverieEarly.rest(mode),mode);
        addMasteryPoint(skill,e);
        CrossReverieSavedData.get(p).update(p.getUUID(),s->s.creditCast(java.util.UUID.randomUUID(),true,false));
        NativeCrossReverie.reconcile(p);
    }
    @Override public boolean onHeld(ManasSkillInstance skill,LivingEntity e,int held,int mode){
        if(!facade||mode==0||!executable(mode)||page(mode)==CrossReverieRules.Page.FLIGHT)return false;
        return !(e instanceof ServerPlayer p)||CrossReverieSpells.held(p,page(mode));
    }
    @Override public void onRelease(ManasSkillInstance skill,LivingEntity e,int held,int key,int mode){
        if(!facade||mode==0||!(e instanceof ServerPlayer p)||!executable(mode)||page(mode)==CrossReverieRules.Page.FLIGHT)return;
        var selected=page(mode);
        if(CrossReverieSpells.release(p,selected)){
            // Dark Bullet cadence is persisted per shot in server ticks. A native whole-second
            // cooldown here would interrupt held firing and its corresponding release callback.
            if(!selected.rapid()){long remaining=CrossReverieSavedData.get(p).remaining(p.getUUID(),selected,p.serverLevel().getServer().overworld().getGameTime());if(selected==CrossReverieRules.Page.DARK_ARC_SEEK&&CrossReverieSpells.deferGateCooldown(p,()->{long left=CrossReverieSavedData.get(p).remaining(p.getUUID(),selected,p.serverLevel().getServer().overworld().getGameTime());if(left>0&&left<Long.MAX_VALUE)skill.setCoolDown((int)Math.min(Integer.MAX_VALUE,(left+19)/20),mode);})){addMasteryPoint(skill,e);return;}
                if(remaining>0&&remaining<Long.MAX_VALUE&&(selected!=CrossReverieRules.Page.LIGHTNING_BULLET||remaining>5))skill.setCoolDown((int)Math.min(Integer.MAX_VALUE,(remaining+19)/20),mode);}
            addMasteryPoint(skill,e);
        }
    }
}
