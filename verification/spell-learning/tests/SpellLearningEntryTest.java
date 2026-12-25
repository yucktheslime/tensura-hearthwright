package dev.yucktheslime.tensurahearthwright.compat.learned;
import net.minecraft.server.level.*;import net.minecraft.world.InteractionHand;import net.minecraft.world.entity.*;import net.minecraft.world.entity.item.ItemEntity;import net.minecraft.world.item.ItemStack;import net.neoforged.neoforge.common.NeoForge;import net.neoforged.neoforge.event.tick.EntityTickEvent;import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;import net.minecraft.world.damagesource.DamageSource;
import io.redspace.ironsspellbooks.api.item.IScroll;import io.redspace.ironsspellbooks.api.spells.*;import io.redspace.ironsspellbooks.api.events.*;
import dev.yucktheslime.tensurahearthwright.compat.*;import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.combat.McaIronsSpellsGoal;
import java.util.*;

public final class SpellLearningEntryTest{
 static int checks;
 static void check(boolean b,String what){checks++;if(!b)throw new AssertionError(what);}
 static final String FIRE="irons_spellbooks:firebolt", ICE="irons_spellbooks:icicle", LIGHT="irons_spellbooks:lightning_bolt", BAD="irons_spellbooks:forbidden_spell";
 static class Scroll implements IScroll{}
 static ItemStack scroll(String id,int level,int count){
  ItemStack stack=new ItemStack(new Scroll(),count); stack.container=()->List.of(new SpellSlot(new AbstractSpell(id),level));return stack;
 }
 static SpellLearningEvents.TeachingResult teach(ServerPlayer p,Mob m){return SpellLearningEvents.teachFromScroll(p,m,InteractionHand.MAIN_HAND).result();}
 static void nativeCommit(Mob m,String name,ServerPlayer p){m.nativeState.name=name;m.nativeState.owner=p.getUUID();}
 static void cast(ServerPlayer p,String id,long now){
  p.level().time=now;
  NeoForge.EVENT_BUS.post(new SpellPreCastEvent(p,id,2,"SPELLBOOK"));
  NeoForge.EVENT_BUS.post(new SpellOnCastEvent(p,id,2,"SPELLBOOK"));
 }
 public static void main(String[] args){
  ServerLevel world=new ServerLevel(); ServerPlayer master=new ServerPlayer(world),other=new ServerPlayer(world);
  Mob mca=new Mob(world);mca.mca=true;Mob nativeNpc=new Mob(world);nativeNpc.baby=true;
  SpellLearningEvents.registerOptionalHooks();
  check(!SpellLearningEvents.recordMagicalNamer(nativeNpc,"Gobta",master.getUUID()),"before native commit denied");
  nativeCommit(nativeNpc,"Gobta",master);
  check(!SpellLearningEvents.recordMagicalNamer(nativeNpc,"Wrong",master.getUUID()),"wrong name denied");
  check(!SpellLearningEvents.recordMagicalNamer(nativeNpc,"Gobta",other.getUUID()),"wrong owner denied");
  check(SpellLearningEvents.recordMagicalNamer(nativeNpc,"Gobta",master.getUUID()),"real commit can record baby");
  check(master.getUUID().equals(SpellLearningEvents.rememberedNamerOf(nativeNpc)),"named infant remembered");
  check(!SpellLearningEvents.recordNativeSocialReady(nativeNpc,true),"baby cannot activate native adapter");
  nativeNpc.baby=false;nativeNpc.gate=false;
  check(!SpellLearningEvents.recordNativeSocialReady(nativeNpc,true),"social gate required");
  nativeNpc.gate=true;
  check(SpellLearningEvents.recordNativeSocialReady(nativeNpc,true),"actual adapter callback");
  check(SpellLearningEvents.isEligibleSocialStudent(nativeNpc),"native preserved and eligible");
  check(!McaBridge.isMcaVillager(nativeNpc),"native not fake MCA class");
  check(master.getUUID().equals(SpellLearningEvents.namerOf(nativeNpc)),"master attached");
  nativeCommit(mca,"Mia",master);
  master.main=scroll(FIRE,2,2);
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.UNNAMED&&master.main.count==2,"actual native state alone no inferred namer");
  check(SpellLearningEvents.recordMagicalNamer(mca,"Mia",master.getUUID()),"actual MCA named callback");
  other.main=scroll(FIRE,2,2);
  check(teach(other,mca)==SpellLearningEvents.TeachingResult.OTHER_MASTER&&other.main.count==2,"wrong teacher no consume");
  master.sneaking=true;
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.NOT_APPLICABLE&&master.main.count==2,"sneak bypass");
  master.sneaking=false;
  check(SpellLearningEvents.teachFromScroll(master,mca,InteractionHand.OFF_HAND).result()==SpellLearningEvents.TeachingResult.NOT_APPLICABLE,"offhand bypass");
  mca.x=10;check(teach(master,mca)==SpellLearningEvents.TeachingResult.NOT_APPLICABLE,"distance");
  mca.x=0;mca.baby=true;check(teach(master,mca)==SpellLearningEvents.TeachingResult.INELIGIBLE,"child no consume");
  mca.baby=false;
  SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.value=false;check(teach(master,mca)==SpellLearningEvents.TeachingResult.NOT_APPLICABLE,"bridge toggle");
  SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.value=true;
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.LEARNED&&master.main.count==1&&SpellLearningLedger.learnedLevel(mca,FIRE)==2,"real scroll consumes once/persists");
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.ALREADY_KNOWN&&master.main.count==1,"repeat no consumption");
  master.main=scroll(FIRE,4,1);
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.LEARNED&&master.main.count==0&&SpellLearningLedger.learnedLevel(mca,FIRE)==4,"higher level taught");
  master.main=scroll(BAD,1,1);
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.FORBIDDEN&&master.main.count==1,"policy deny");
  master.main=scroll("irons_spellbooks:disabled",1,1);
  check(teach(master,mca)==SpellLearningEvents.TeachingResult.FORBIDDEN&&master.main.count==1,"native disabled deny");
  master.main=scroll(ICE,2,2);master.creative=true;
  check(teach(master,nativeNpc)==SpellLearningEvents.TeachingResult.LEARNED&&master.main.count==2,"creative native adapter scroll");
  master.creative=false;
  // Stale/changed owner must not rewrite historical namer or allow lessons.
  nativeNpc.nativeState.owner=other.getUUID();
  check(!SpellLearningEvents.isEligibleSocialStudent(nativeNpc),"revoked native binding denies active lesson");
  check(master.getUUID().equals(SpellLearningEvents.rememberedNamerOf(nativeNpc)),"retains historical master");
  check(SpellLearningEvents.namerOf(nativeNpc)==null,"no false reassignment");
  nativeNpc.nativeState.owner=master.getUUID();
  // Real accepted start + dispatch; repeated OnCast pulses do not form three lessons.
  world.time=100;NeoForge.EVENT_BUS.post(new SpellOnCastEvent(master,LIGHT,2,"SPELLBOOK"));
  check(SpellLearningLedger.studied(mca,master.getUUID(),LIGHT)==0,"dispatch without accepted start");
  var cancelled=new SpellPreCastEvent(master,LIGHT,2,"SPELLBOOK");cancelled.setCanceled(true);
  NeoForge.EVENT_BUS.post(cancelled);NeoForge.EVENT_BUS.post(new SpellOnCastEvent(master,LIGHT,2,"SPELLBOOK"));
  check(SpellLearningLedger.studied(mca,master.getUUID(),LIGHT)==0,"cancelled start");
  cast(master,LIGHT,101);
  check(SpellLearningLedger.studied(mca,master.getUUID(),LIGHT)==1&&SpellLearningLedger.studied(nativeNpc,master.getUUID(),LIGHT)==1,"one actual lesson");
  world.time=180;NeoForge.EVENT_BUS.post(new SpellOnCastEvent(master,LIGHT,2,"SPELLBOOK"));
  check(SpellLearningLedger.studied(mca,master.getUUID(),LIGHT)==1,"continuous pulse does not consume another lesson");
  cast(other,LIGHT,181);
  check(SpellLearningLedger.studied(mca,master.getUUID(),LIGHT)==1,"other teacher not credited");
  cast(master,LIGHT,182);cast(master,LIGHT,183);
  check(SpellLearningLedger.learnedLevel(mca,LIGHT)==2&&SpellLearningLedger.learnedLevel(nativeNpc,LIGHT)==2,"three distinct casts; no 40-tick ignored valid lesson");
  check(SpellLearningEvents.isProtected(nativeNpc,master),"active named master protected");
  var spellDamage=new SpellDamageEvent(master,new DamageSource(nativeNpc));
  NeoForge.EVENT_BUS.post(spellDamage);check(spellDamage.isCanceled(),"native spell friendly fire protection");
  // Discovery on real physical unclaimed scroll, only successful learning consumes.
  Mob learner=new Mob(new ServerLevel());learner.mca=true;learner.tickCount=0;learner.id=0;
  ItemEntity dropped=new ItemEntity(learner.level(),scroll(FIRE,2,2));
  dropped.delay=true;SpellLearningEvents.onTick(new EntityTickEvent.Post(learner));
  check(dropped.stack.count==2,"pickup delay honoured");
  dropped.delay=false;SpellLearningEvents.onTick(new EntityTickEvent.Post(learner));
  check(dropped.stack.count==1&&SpellLearningLedger.learnedLevel(learner,FIRE)==2,"discovered physical scroll");
  SpellLearningEvents.onTick(new EntityTickEvent.Post(learner));check(dropped.stack.count==1,"known found scroll not consumed");
  // Goal attached exactly once; existing native target used and no MCA target reflection on native.
  SpellLearningEvents.onJoin(new EntityJoinLevelEvent(nativeNpc));
  SpellLearningEvents.onJoin(new EntityJoinLevelEvent(nativeNpc));
  check(nativeNpc.goalSelector.getAvailableGoals().size()==1,"no duplicate goals");
  Mob hostile=new Mob(world);nativeNpc.target=hostile;world.time+=100;
  McaIronsSpellsGoal goal=(McaIronsSpellsGoal)nativeNpc.goalSelector.getAvailableGoals().iterator().next().getGoal();
  check(goal.canUse(),"native social ready has learned spell/hostile target");
  goal.start();check(IronsSpellsBridge.casts==1,"native goal executes exact spell bridge once");
  check(!goal.canUse(),"cooldown prevents double execution");
  check(SpellLearningEvents.recordNativeSocialReady(nativeNpc,false)&&!SpellLearningEvents.isEligibleSocialStudent(nativeNpc),"adapter revoke");
  world.time+=100;check(!goal.canUse(),"revoked native adapter cannot cast");
  System.out.println("Learning entry-point checks with controlled API doubles: "+checks);
 }
}
