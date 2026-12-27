package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.shadow.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.*;

import java.util.Optional;

/** The hidden path of the black slime: when it wakes and when not, what each choice gives, whom its powers hurt, what they may destroy, and that the blade never leaves its owner. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ShadowSlimeProbe {
 static final String API="io.github.manasmods.manascore.skill.api.";
 static final ResourceLocation MIND=ResourceLocation.parse("tensura_hearthwright:background_character"),BODY=ResourceLocation.parse("tensura_hearthwright:shadow_body"),LIGHT=ResourceLocation.parse("tensura_hearthwright:shadow_eminence");
 static void log(String s){System.out.println("[SHADOW_SLIME] "+s);}
 static String things(GameTestHelper h,BlockPos mid){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(mid).inflate(20)).stream().map(e->e.getItem()+" "+e.blockPosition().subtract(mid).toShortString()).toList().toString();}

 /** A black slime with little power, made by the operator's own command. */
 static NamedStrengthProbe.NamingPlayer slime(GameTestHelper h,double magicules)throws ReflectiveOperationException{
  var p=NamedStrengthProbe.player(h);command(h,p,"hearthwright shadow slime");
  h.assertTrue(TensuraBridge.isSlimeRace(p)&&ShadowSlime.of(p).color()==ShadowRules.BLACK,"No black slime: "+TensuraBridge.getRaceId(p)+" "+ShadowSlime.of(p));
  NamedStrengthProbe.max(p,magicules);NamedStrengthProbe.fund(p,magicules);p.setHealth(p.getMaxHealth());return p;
 }
 static void command(GameTestHelper h,NamedStrengthProbe.NamingPlayer p,String c){h.getLevel().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),c);}
 static Mob foe(GameTestHelper h,EntityType<? extends Mob> type,int x,int z,double magicules)throws ReflectiveOperationException{
  var m=type.create(h.getLevel());LegendaryExpansionProbe.position(h,m,x,2,z);m.setNoAi(true);m.setPersistenceRequired();h.assertTrue(h.getLevel().addFreshEntity(m),"No "+type);
  m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,9999));
  if(magicules>0){NamedStrengthProbe.max(m,magicules);NamedStrengthProbe.fund(m,magicules);}return m;
 }
 /** A blow that would leave this much health, through the real events. What is left of the damage comes back. */
 static float blow(NamedStrengthProbe.NamingPlayer p,LivingEntity by,double left){
  float n=(float)(p.getHealth()-left);if(left>0)return ShadowSlime.nearDeath(p,p.damageSources().mobAttack(by),left)?0:n; // exact, no armor or resistance in between
  var e=new LivingDamageEvent.Pre(p,new DamageContainer(p.damageSources().mobAttack(by),n));NeoForge.EVENT_BUS.post(e);return e.getNewDamage();
 }
 static void ticks(NamedStrengthProbe.NamingPlayer p,int n){for(int i=0;i<n;i++){p.tickCount++;NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));}}
 static Object skill(LivingEntity e,ResourceLocation id)throws ReflectiveOperationException{
  Object all=Class.forName(API+"SkillAPI").getMethod("getSkillsFrom",LivingEntity.class).invoke(null,e);
  return ((Optional<?>)Class.forName(API+"Skills").getMethod("getSkill",ResourceLocation.class).invoke(all,id)).orElse(null);
 }
 static final Class<?> I=int.class;
 static Object on(Object skill,String name,Class<?>[] types,Object... with)throws ReflectiveOperationException{return Class.forName(API+"ManasSkillInstance").getMethod(name,types).invoke(skill,with);}

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_awakening")
 public static void blackSlimeAwakensAndLetsAllOfItOut(GameTestHelper h)throws ReflectiveOperationException{
  double before=SuperPatchConfig.SHADOW_CHANCE.get();var p=slime(h,1000);var foe=foe(h,EntityType.HUSK,8,6,100000);var race=TensuraBridge.getRaceId(p);float health=p.getMaxHealth();double magicules=TensuraBridge.getMaxMagicules(p).orElse(0);
  try{
   SuperPatchConfig.SHADOW_CHANCE.set(1.0);foe.setTarget(p);
   h.assertTrue(blow(p,foe,p.getMaxHealth()*.5)>0&&ShadowSlime.of(p).path()==ShadowState.Path.NONE,"Half health is no brush with death");
   float left=blow(p,foe,-50);h.assertTrue(left==0&&ShadowSlime.of(p).choosing()&&p.isAlive(),"The dark did not answer: damage "+left+" "+ShadowSlime.of(p));
   // nothing gets through while the choice is open
   ticks(p,5);h.assertTrue(foe.getTarget()==null,"The foe still wants the player");foe.setTarget(p);h.assertTrue(foe.getTarget()==null,"The foe could turn back to the player");
   var in=new LivingIncomingDamageEvent(p,new DamageContainer(p.damageSources().mobAttack(foe),10));NeoForge.EVENT_BUS.post(in);h.assertTrue(in.isCanceled(),"A blow reached into the cocoon");
   var out=new LivingIncomingDamageEvent(foe,new DamageContainer(p.damageSources().playerAttack(p),10));NeoForge.EVENT_BUS.post(out);h.assertTrue(out.isCanceled(),"A blow came out of the cocoon");
   double had=TensuraBridge.getMagicules(p).orElse(-1);NamedStrengthProbe.fund(p,0);ticks(p,5);h.assertTrue(had>0&&TensuraBridge.getMagicules(p).orElse(-1)>=had,"Energy was drained in the cocoon: "+had+" -> "+TensuraBridge.getMagicules(p));
   var saved=ShadowState.CODEC.encodeStart(NbtOps.INSTANCE,ShadowSlime.of(p)).getOrThrow();h.assertTrue(ShadowState.CODEC.parse(NbtOps.INSTANCE,saved).getOrThrow().equals(ShadowSlime.of(p)),"The open choice is not saved: "+saved);
   double armor=p.getAttributeValue(Attributes.ARMOR);
   h.assertTrue(ShadowSlime.choose(p,true)&&!ShadowSlime.choose(p,false),"The choice could be made twice, or not at all");
   log("full release: "+ShadowSlime.of(p)+" race "+TensuraBridge.getRaceId(p)+" health "+p.getHealth()+"/"+p.getMaxHealth()+" magicules "+TensuraBridge.getMagicules(p)+"/"+TensuraBridge.getMaxMagicules(p)+" armor "+armor+" -> "+p.getAttributeValue(Attributes.ARMOR)+" blade "+p.getAttributeValue(Attributes.ATTACK_DAMAGE));
   h.assertTrue(TensuraBridge.getRaceId(p).equals(race),"The black slime became something else: "+race+" -> "+TensuraBridge.getRaceId(p));
   h.assertTrue(skill(p,LIGHT)!=null&&skill(p,BODY)!=null&&skill(p,MIND)!=null,"A skill is missing");
   h.assertTrue(p.getMaxHealth()>=health+199&&p.getHealth()==p.getMaxHealth()&&TensuraBridge.getMaxMagicules(p).orElse(0)>magicules+79000,"The effect gives no strength: health "+health+" -> "+p.getMaxHealth()+", magicules "+magicules+" -> "+TensuraBridge.getMaxMagicules(p));
   h.assertTrue(p.hasEffect(ShadowGift.AWAKENING)&&p.getEffect(ShadowGift.AWAKENING).isInfiniteDuration(),"No lasting effect");p.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);h.assertTrue(p.hasEffect(ShadowGift.AWAKENING),"Milk took the effect");
   p.removeAllEffects();ticks(p,20);h.assertTrue(p.hasEffect(ShadowGift.AWAKENING),"The effect did not come back");
   h.assertTrue(ShadowArms.isBlade(p.getMainHandItem())&&p.getAttributeValue(Attributes.ARMOR)>armor+7,"Blade or suit is missing");
   h.assertTrue(Atomic.may(p,ShadowRules.Strike.ATOMIC)&&Atomic.may(p,ShadowRules.Strike.RECOVERY)&&!Atomic.may(p,ShadowRules.Strike.BOX)&&!Atomic.may(p,ShadowRules.Strike.BIOME)&&!Atomic.may(p,ShadowRules.Strike.QUIET),"Full Release has the wrong strikes");
   for(Move m:Move.values())h.assertTrue(m.open(ShadowSlime.of(p))==(m!=Move.ALL_RANGE&&m!=Move.ALL_RANGE_RELEASE),"Full Release and "+m);
   h.assertTrue(p.getBbHeight()>1.7,"The shadow slime is no human size: "+p.getBbHeight());
   h.succeed();
  }finally{SuperPatchConfig.SHADOW_CHANCE.set(before);NamedStrengthProbe.clean(foe,p);}
 }

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_secret")
 public static void theDarkDoesNotAnswerEveryone(GameTestHelper h)throws ReflectiveOperationException{
  double before=SuperPatchConfig.SHADOW_CHANCE.get();var p=slime(h,1000);var strong=foe(h,EntityType.HUSK,8,6,100000);var weak=foe(h,EntityType.ZOMBIE,8,8,10);
  try{
   SuperPatchConfig.SHADOW_CHANCE.set(1.0);
   h.assertTrue(blow(p,weak,.5)>0&&ShadowSlime.of(p).path()==ShadowState.Path.NONE,"A weaker foe woke it");
   ShadowSlime.set(p,ShadowState.NEW.withColor(2));h.assertTrue(blow(p,strong,.5)>0&&ShadowSlime.of(p).path()==ShadowState.Path.NONE,"A blue slime woke up");
   h.assertTrue(!ShadowSlime.pick(p,1),"The color could be changed later");
   SuperPatchConfig.SHADOW_CHANCE.set(0.0);ShadowSlime.set(p,ShadowState.NEW.withColor(1));
   h.assertTrue(blow(p,strong,.5)>0&&ShadowSlime.of(p).silent()==1,"It should have stayed silent once: "+ShadowSlime.of(p));
   SuperPatchConfig.SHADOW_CHANCE.set(1.0);h.assertTrue(blow(p,strong,.5)>0&&ShadowSlime.of(p).path()==ShadowState.Path.NONE,"It was asked twice on one day");
   h.succeed();
  }finally{SuperPatchConfig.SHADOW_CHANCE.set(before);NamedStrengthProbe.clean(strong,weak,p);}
 }

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_slow_path")
 public static void theBackgroundCharacterGrowsWithEveryNewFoe(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);var race=TensuraBridge.getRaceId(p);float bare=p.getMaxHealth();command(h,p,"hearthwright shadow awaken");h.assertTrue(ShadowSlime.of(p).choosing()&&ShadowSlime.choose(p,false),"No choice");
  h.assertTrue(skill(p,MIND)!=null&&skill(p,BODY)!=null&&skill(p,LIGHT)==null&&!ShadowArms.summon(p)&&!Atomic.may(p,ShadowRules.Strike.QUIET)&&p.hasEffect(ShadowGift.AWAKENING),"The slow path begins with too much or too little");float last=p.getMaxHealth();h.assertTrue(last>bare&&last<bare+30,"Health at the start: "+bare+" -> "+last);
  java.util.List<EntityType<? extends Mob>> kinds=java.util.List.of(EntityType.HUSK,EntityType.HUSK,EntityType.ZOMBIE,EntityType.SKELETON,EntityType.SPIDER,EntityType.WITCH);
  for(int i=0;i<kinds.size();i++){
   int was=ShadowSlime.of(p).growth();var foe=foe(h,kinds.get(i),8,6,1.0e7);p.setHealth(p.getMaxHealth());
   if(i==0){blow(p,foe,p.getMaxHealth()*.6);foe.hurt(p.damageSources().playerAttack(p),1.0e6f);h.assertTrue(ShadowSlime.of(p).growth()==0,"An easy fight counted");foe=foe(h,kinds.get(i),8,6,1.0e7);}
   blow(p,foe,p.getMaxHealth()*.1);foe.setHealth(0);foe.die(p.damageSources().playerAttack(p)); // so much power shrugs a fake player's blows off, and how it dies is not what is tested
   h.assertTrue(!foe.isAlive(),"The fixture foe survived: "+foe);int now=ShadowSlime.of(p).growth();
   h.assertTrue(now==was+(i==1?0:1),kinds.get(i)+": growth "+was+" -> "+now+" "+ShadowSlime.of(p));
   if(i!=1){h.assertTrue(p.getMaxHealth()>last,"Step "+now+" gave no strength");last=p.getMaxHealth();}
   if(i==0)h.assertTrue(ShadowArms.summon(p)&&p.getAttributeValue(Attributes.ARMOR)<3,"The first step is the blade alone");
   if(now==3)h.assertTrue(Atomic.may(p,ShadowRules.Strike.QUIET)&&!Atomic.may(p,ShadowRules.Strike.ATOMIC),"The third step is Quiet Atomic");
   if(now==4)h.assertTrue(!Atomic.may(p,ShadowRules.Strike.QUIET)&&Atomic.may(p,ShadowRules.Strike.ATOMIC)&&!Atomic.may(p,ShadowRules.Strike.BOX)&&!Atomic.may(p,ShadowRules.Strike.BIOME),"The fourth step is Atomic");
  }
  log("slow path: "+ShadowSlime.of(p)+" race "+TensuraBridge.getRaceId(p)+" health "+p.getMaxHealth()+" magicules "+TensuraBridge.getMaxMagicules(p));
  h.assertTrue(TensuraBridge.getRaceId(p).equals(race)&&skill(p,LIGHT)!=null&&p.getMaxHealth()>=bare+259,"The end of the slow path is missing something");
  for(Move m:Move.values())h.assertTrue(m.open(ShadowSlime.of(p)),"The slow path never gives "+m);
  NamedStrengthProbe.clean(p);h.succeed();
 }

 @GameTest(template="floor",timeoutTicks=200,batch="shadow_atomic")
 public static void atomicThroughTheSkillHurtsOnlyEnemies(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,true);
  NamedStrengthProbe.max(p,100000);NamedStrengthProbe.fund(p,TensuraBridge.getMaxMagicules(p).orElse(0));LegendaryExpansionProbe.position(h,p,3,2,6);command(h,p,"hearthwright shadow destruction atomic off");
  var foe=foe(h,EntityType.HUSK,9,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);foe.setHealth(100000);
  var cow=foe(h,EntityType.COW,9,8,0);var dog=(Wolf)foe(h,EntityType.WOLF,8,4,0);dog.tame(p);float cowHad=cow.getHealth(),dogHad=dog.getHealth();
  Vec3 to=foe.getBoundingBox().getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));p.setYHeadRot(p.getYRot());
  Object s=skill(p,LIGHT);double had=TensuraBridge.getMagicules(p).orElse(0),most=TensuraBridge.getMaxMagicules(p).orElse(0);
  // let go too early: nothing happens and nothing is paid
  on(s,"onPressed",new Class<?>[]{LivingEntity.class,I,I},p,0,0);on(s,"onRelease",new Class<?>[]{LivingEntity.class,I,I,I},p,5,0,0);
  h.assertTrue(TensuraBridge.getMagicules(p).orElse(0)==had&&!(Boolean)on(s,"onCoolDown",new Class<?>[]{I},0),"An early release was paid");
  for(int i=0;i<=60;i++)h.assertTrue((Boolean)on(s,"onHeld",new Class<?>[]{LivingEntity.class,I,I},p,i,0),"The charge broke off at "+i);
  on(s,"onRelease",new Class<?>[]{LivingEntity.class,I,I,I},p,60,0,0);
  double paid=had-TensuraBridge.getMagicules(p).orElse(0);h.assertTrue(Math.abs(paid-most*.4)<most*.01,"Paid "+paid+" of "+most);
  h.assertTrue((Boolean)on(s,"onCoolDown",new Class<?>[]{I},0),"No rest after Atomic");
  h.runAfterDelay(60,()->{h.assertTrue(foe.getHealth()==100000&&SlowWorld.held(foe),"It opened before the last word, or the foe walks around meanwhile");
   var in=new LivingIncomingDamageEvent(p,new DamageContainer(p.damageSources().mobAttack(foe),10));NeoForge.EVENT_BUS.post(in);h.assertTrue(in.isCanceled(),"He can be hurt while he speaks");});
  h.runAfterDelay(110,()->{
   command(h,p,"hearthwright shadow destruction atomic land");float took=100000-foe.getHealth();log("atomic: foe took "+took+", cow "+cow.getHealth()+"/"+cowHad+", dog "+dog.getHealth()+"/"+dogHad+", expected "+ShadowRules.damage(ShadowRules.Strike.ATOMIC,most,1,false));
   h.assertTrue(took>1000,"Atomic did almost nothing: "+took);h.assertTrue(cow.getHealth()==cowHad&&dog.isAlive()&&dogHad-dog.getHealth()<20,"Atomic hurt somebody else: cow "+cow.getHealth()+"/"+cowHad+" dog "+dog.getHealth()+"/"+dogHad);
   NamedStrengthProbe.clean(foe,cow,dog,p);h.succeed();
  });
 }

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_blade")
 public static void theBladeIsNothingWithoutItsOwner(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,true);ItemStack blade=p.getMainHandItem();
  h.assertTrue(ShadowArms.isBlade(blade),"No blade");p.drop(true);h.assertTrue(ShadowArms.isBlade(p.getMainHandItem()),"The blade could be dropped");
  var loose=new ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),blade.copy());h.assertTrue(!h.getLevel().addFreshEntity(loose),"The blade lies on the ground");
  var thief=NamedStrengthProbe.player(h);thief.getInventory().setItem(0,blade.copy());thief.getInventory().getItem(0).inventoryTick(h.getLevel(),thief,0,true);h.assertTrue(thief.getInventory().getItem(0).isEmpty(),"Somebody else holds the blade");
  double armor=p.getAttributeValue(Attributes.ARMOR);p.getInventory().setItem(20,blade.copy());ticks(p,40);
  int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(ShadowArms.isBlade(p.getInventory().getItem(i)))n++;h.assertTrue(n==1,"Blades: "+n);
  var foe=foe(h,EntityType.HUSK,8,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);foe.setHealth(1000);LegendaryExpansionProbe.position(h,p,3,2,6);
  Vec3 to=foe.getBoundingBox().getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));
  p.getMainHandItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);log("long cut took "+(1000-foe.getHealth()));h.assertTrue(foe.getHealth()<1000,"The long cut missed");
  ShadowArms.dismiss(p,true);h.assertTrue(!ShadowSlime.of(p).armed()&&!ShadowArms.isBlade(p.getMainHandItem())&&p.getAttributeValue(Attributes.ARMOR)<armor,"Blade or suit stayed");
  NamedStrengthProbe.clean(foe,thief,p);h.succeed();
 }

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_forms")
 public static void slimeFormIsSmallAndFastHumanFormIsHuman(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);LegendaryExpansionProbe.position(h,p,6,2,6);ticks(p,10);p.refreshDimensions();float small=p.getBbHeight(),wide=p.getBbWidth();double fast=p.getAttributeValue(Attributes.MOVEMENT_SPEED);
  h.assertTrue(small<.8&&wide>.6,"Slime form "+wide+" x "+small);
  boolean one=SlimeForm.toggle(p),two=SlimeForm.toggle(p);h.assertTrue(one&&!two,"First change "+one+", second at once "+two+" last "+p.messages.get(p.messages.size()-1)+" at "+p.position()+" in "+h.getLevel().getBlockState(p.blockPosition())+" "+h.getLevel().getBlockState(p.blockPosition().above())+" free "+h.getLevel().noBlockCollision(p,net.minecraft.world.entity.player.Player.STANDING_DIMENSIONS.makeBoundingBox(p.position())));ticks(p,40);
  log("forms: slime "+wide+" x "+small+" speed "+fast+", human "+p.getBbWidth()+" x "+p.getBbHeight()+" speed "+p.getAttributeValue(Attributes.MOVEMENT_SPEED));
  h.assertTrue(Math.abs(p.getBbHeight()-1.8)<.05&&Math.abs(p.getBbWidth()-.6)<.05,"Human form "+p.getBbWidth()+" x "+p.getBbHeight());
  h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-.1)<.005&&fast>.12,"Speed: slime "+fast+" human "+p.getAttributeValue(Attributes.MOVEMENT_SPEED));
  command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,true);h.assertTrue(SlimeForm.toggle(p),"No slime form for the shadow slime");ticks(p,40);
  h.assertTrue(p.getBbHeight()<.8&&p.getBbWidth()>.6&&!ShadowSlime.of(p).armed(),"Shadow slime form "+p.getBbWidth()+" x "+p.getBbHeight());
  command(h,p,"hearthwright shadow reset");h.assertTrue(ShadowSlime.of(p).equals(ShadowState.NEW)&&skill(p,LIGHT)==null&&skill(p,BODY)==null&&!p.hasEffect(ShadowGift.AWAKENING)&&p.getMaxHealth()<60,"Reset left something");
  NamedStrengthProbe.clean(p);h.succeed();
 }

 /** At the end of the slow path. */
 static NamedStrengthProbe.NamingPlayer whole(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,false);for(int i=0;i<5;i++)command(h,p,"hearthwright shadow grow");
  h.assertTrue(ShadowSlime.of(p).whole(),"Not whole: "+ShadowSlime.of(p));NamedStrengthProbe.fund(p,TensuraBridge.getMaxMagicules(p).orElse(0));return p;
 }
 static void look(NamedStrengthProbe.NamingPlayer p,Entity at){
  Vec3 to=at.getBoundingBox().getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));p.setYHeadRot(p.getYRot());
 }

 @GameTest(template="floor",timeoutTicks=400,batch="shadow_box")
 public static void nobodyLeavesTheBoxAndNothingInItBreaks(GameTestHelper h)throws ReflectiveOperationException{
  int size=SuperPatchConfig.SHADOW_BOX.get();var p=whole(h);LegendaryExpansionProbe.position(h,p,6,2,6);var level=h.getLevel();
  var foe=foe(h,EntityType.HUSK,9,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0e6);foe.setHealth(1.0e6f);var dog=(Wolf)foe(h,EntityType.WOLF,8,4,0);dog.tame(p);float dogHad=dog.getHealth();
  var before=new java.util.HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();for(BlockPos b:BlockPos.betweenClosed(h.absolutePos(new BlockPos(-2,-1,-2)),h.absolutePos(new BlockPos(14,3,14))))before.put(b.immutable(),level.getBlockState(b));
  command(h,p,"hearthwright shadow box 8");command(h,p,"hearthwright shadow destruction atomic everything");h.assertTrue(SuperPatchConfig.SHADOW_BOX.get()==8&&SuperPatchConfig.SHADOW_DESTRUCTION.get()==SuperPatchConfig.ShadowDestruction.EVERYTHING&&SuperPatchConfig.SHADOW_RELEASE_DESTRUCTION.get()==SuperPatchConfig.ShadowDestruction.EVERYTHING,"The commands changed no setting, or the wrong one");
  for(int i=0;i<=80;i++)h.assertTrue(Atomic.charge(p,ShadowRules.Strike.BOX,i),"The charge broke off at "+i);
  h.runAfterDelay(2,()->foe.setPos(foe.getX()+14,foe.getY(),foe.getZ()));
  h.runAfterDelay(6,()->{
   double far=Math.max(Math.abs(foe.getX()-p.getX()),Math.abs(foe.getZ()-p.getZ()));h.assertTrue(far<=8,"It got out of the box: "+far);
   var jump=new net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity(foe,foe.getX()+30,foe.getY(),foe.getZ());NeoForge.EVENT_BUS.post(jump);h.assertTrue(jump.isCanceled(),"It could teleport out");
   var friend=new net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity(dog,dog.getX()+30,dog.getY(),dog.getZ());NeoForge.EVENT_BUS.post(friend);h.assertTrue(!friend.isCanceled(),"A friend is locked in");
   Atomic.release(p,ShadowRules.Strike.BOX,1);
  });
  h.runAfterDelay(230,()->{
   command(h,p,"hearthwright shadow box "+size);command(h,p,"hearthwright shadow destruction atomic land");float took=1.0e6f-foe.getHealth();int changed=0;for(var b:before.entrySet())if(level.getBlockState(b.getKey())!=b.getValue())changed++;
   log("box: foe took "+took+", expected "+ShadowRules.damage(ShadowRules.Strike.BOX,TensuraBridge.getMaxMagicules(p).orElse(0),1,true)+", dog "+dog.getHealth()+"/"+dogHad+", blocks changed "+changed);
   h.assertTrue(took>4000,"The box hit weakly: "+took);h.assertTrue(changed==0,"The box broke "+changed+" blocks");h.assertTrue(dog.isAlive()&&dog.getHealth()>=dogHad,"The box hurt a friend: "+dog.getHealth()+" of "+dogHad+", most "+dog.getMaxHealth()+", last hurt by "+dog.getLastDamageSource());
   var jump=new net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity(foe,foe.getX()+30,foe.getY(),foe.getZ());NeoForge.EVENT_BUS.post(jump);h.assertTrue(!jump.isCanceled(),"The box never opened again");
   NamedStrengthProbe.clean(foe,dog,p);h.succeed();
  });
 }

 /** Land of its own, high over the other tests: a strip of dirt with a tree, a wall of logs, a small house and, at its far end, a chest. */
 static BlockPos strip(GameTestHelper h,int up){
  var level=h.getLevel();BlockPos mid=h.absolutePos(new BlockPos(6,up,6));loaded(h,mid,true);
  for(int x=-6;x<=21;x++)for(int z=-5;z<=5;z++)level.setBlockAndUpdate(mid.offset(x,-1,z),Blocks.DIRT.defaultBlockState());
  level.setBlockAndUpdate(mid.offset(20,0,0),Blocks.CHEST.defaultBlockState());((net.minecraft.world.Container)level.getBlockEntity(mid.offset(20,0,0))).setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND));
  level.setBlockAndUpdate(mid.offset(-4,0,0),Blocks.OAK_PLANKS.defaultBlockState());level.setBlockAndUpdate(mid.offset(0,0,3),Blocks.STONE.defaultBlockState());
  level.setBlockAndUpdate(mid.offset(4,0,2),Blocks.OAK_LOG.defaultBlockState());level.setBlockAndUpdate(mid.offset(4,1,2),Blocks.OAK_LEAVES.defaultBlockState());level.setBlockAndUpdate(mid.offset(2,0,-5),Blocks.OAK_LOG.defaultBlockState());return mid;
 }
 static void loaded(GameTestHelper h,BlockPos mid,boolean on){for(int cx=mid.getX()-32>>4;cx<=mid.getX()+32>>4;cx++)for(int cz=mid.getZ()-32>>4;cz<=mid.getZ()+32>>4;cz++)h.getLevel().setChunkForced(cx,cz,on);}
 static int dirt(GameTestHelper h,BlockPos mid,int from,int to){int n=0;for(int x=from;x<=to;x++)for(int z=-5;z<=5;z++)if(h.getLevel().getBlockState(mid.offset(x,-1,z)).is(Blocks.DIRT))n++;return n;}
 static void sweep(GameTestHelper h,BlockPos mid){
  for(int x=-7;x<=22;x++)for(int y=-2;y<=2;y++)for(int z=-6;z<=6;z++)h.getLevel().setBlock(mid.offset(x,y,z),Blocks.AIR.defaultBlockState(),18);
  h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(mid).inflate(40)).forEach(Entity::discard);loaded(h,mid,false);
 }
 static boolean is(GameTestHelper h,BlockPos mid,int x,int y,int z,net.minecraft.world.level.block.Block b){return h.getLevel().getBlockState(mid.offset(x,y,z)).is(b);}

 @GameTest(template="floor",timeoutTicks=700,batch="shadow_land")
 public static void fullReleaseCanBeToldToLeaveHousesAlone(GameTestHelper h)throws ReflectiveOperationException{
  int far=SuperPatchConfig.SHADOW_BIOME_SIZE.get();var p=whole(h);BlockPos mid=strip(h,40);command(h,p,"hearthwright shadow release 24");command(h,p,"hearthwright shadow destruction release land");
  p.setPos(Vec3.atBottomCenterOf(mid));var cow=stands(h,EntityType.COW,mid.offset(3,0,0));
  Atomic.release(p,ShadowRules.Strike.BIOME,1);
  h.runAfterDelay(420,()->{
   command(h,p,"hearthwright shadow release "+far);command(h,p,"hearthwright shadow destruction release everything");int open=dirt(h,mid,-3,9),home=dirt(h,mid,13,21);boolean chest=is(h,mid,20,0,0,Blocks.CHEST),house=is(h,mid,-4,0,0,Blocks.OAK_PLANKS),under=is(h,mid,-4,-1,0,Blocks.DIRT),stone=h.getLevel().getBlockState(mid.offset(0,0,3)).isAir(),tree=!is(h,mid,4,0,2,Blocks.OAK_LOG)&&!is(h,mid,4,1,2,Blocks.OAK_LEAVES),wall=is(h,mid,2,0,-5,Blocks.OAK_LOG);
   boolean lives=cow.isAlive(),floats=p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING);log("full release, land: dirt left "+open+" of 143, by the chest "+home+" of 99, chest "+chest+", house "+house+" on its ground "+under+", stone gone "+stone+", tree gone "+tree+", log wall "+wall+", cow "+cow.isAlive()+", floats "+floats);
   sweep(h,mid);NamedStrengthProbe.clean(cow,p);
   h.assertTrue(open<12&&stone&&tree,"The land did not open");h.assertTrue(chest&&home==99&&house&&under&&wall,"Something built was destroyed");h.assertTrue(lives&&floats&&p.getAttributeValue(Attributes.GRAVITY)>.07,"Cow alive "+lives+", player floats "+floats+" with gravity "+p.getAttribute(Attributes.GRAVITY).getModifiers());h.succeed();
  });
 }
 static void lit(GameTestHelper h,BlockPos mid,java.util.concurrent.CompletableFuture<?> waits,Runnable then){
  if(waits!=null&&waits.isDone()){then.run();return;}
  if(waits==null){var all=new java.util.ArrayList<java.util.concurrent.CompletableFuture<?>>();for(int cx=mid.getX()-32>>4;cx<=mid.getX()+32>>4;cx++)for(int cz=mid.getZ()-32>>4;cz<=mid.getZ()+32>>4;cz++)all.add(h.getLevel().getChunkSource().getLightEngine().waitForPendingTasks(cx,cz));waits=java.util.concurrent.CompletableFuture.allOf(all.toArray(new java.util.concurrent.CompletableFuture<?>[0]));}
  var w=waits;h.runAfterDelay(5,()->lit(h,mid,w,then));
 }
 static Mob stands(GameTestHelper h,EntityType<? extends Mob> type,BlockPos at){var m=type.create(h.getLevel());m.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);m.setNoAi(true);m.setPersistenceRequired();h.getLevel().addFreshEntity(m);return m;}

 /** Real ground this time, ten blocks deep and sixty wide, with a house, its chest, people, animals and an enemy on it. */
 @GameTest(template="floor",timeoutTicks=20000,batch="shadow_village")
 public static void fullReleaseTakesTheVillageButNobodyWhoLivesInIt(GameTestHelper h)throws ReflectiveOperationException{
  int far=SuperPatchConfig.SHADOW_BIOME_SIZE.get(),w=31;var level=h.getLevel();var p=whole(h);BlockPos mid=h.absolutePos(new BlockPos(6,60,6));loaded(h,mid,true);
  for(int x=-w;x<=w;x++)for(int z=-w;z<=w;z++)for(int y=-10;y<0;y++)level.setBlock(mid.offset(x,y,z),(y==-1?Blocks.GRASS_BLOCK:y>-4?Blocks.DIRT:Blocks.STONE).defaultBlockState(),18);
  for(int x=8;x<=13;x++)for(int z=2;z<=7;z++)for(int y=0;y<4;y++)if(x==8||x==13||z==2||z==7||y==3)level.setBlock(mid.offset(x,y,z),Blocks.OAK_PLANKS.defaultBlockState(),18);
  level.setBlockAndUpdate(mid.offset(9,0,3),Blocks.CHEST.defaultBlockState());((net.minecraft.world.Container)level.getBlockEntity(mid.offset(9,0,3))).setItem(5,new ItemStack(net.minecraft.world.item.Items.DIAMOND,7));level.setBlockAndUpdate(mid.offset(10,0,3),Blocks.WHITE_BED.defaultBlockState());level.setBlockAndUpdate(mid.offset(-9,0,0),Blocks.CHEST.defaultBlockState());
  @SuppressWarnings("unchecked") var people=(EntityType<? extends Mob>)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager"));
  Mob inside=stands(h,people,mid.offset(11,0,5)),edge=stands(h,people,mid.offset(25,0,0)),cow=stands(h,EntityType.COW,mid.offset(-12,0,3)),golem=stands(h,EntityType.IRON_GOLEM,mid.offset(0,0,-15)),foe=stands(h,EntityType.HUSK,mid.offset(0,0,14)),angry=stands(h,EntityType.WOLF,mid.offset(4,0,14));
  var dog=(Wolf)stands(h,EntityType.WOLF,mid.offset(-3,0,3));dog.tame(p);p.setPos(Vec3.atBottomCenterOf(mid));h.assertTrue(inside.isAddedToLevel()&&edge.isAddedToLevel(),"No villagers: "+people);command(h,p,"hearthwright shadow release 24");
  Atomic.release(p,ShadowRules.Strike.BIOME,1);
  h.runAfterDelay(100,()->h.assertTrue(is(h,mid,3,-1,0,Blocks.GRASS_BLOCK)&&foe.isAlive()&&p.getAttributeValue(Attributes.GRAVITY)>.07,"It opened before the last word"));
  h.runAfterDelay(205,()->{angry.setTarget(p);h.assertTrue(angry.getTarget()==p,"The wolf does not want him");}); // the choice of the slow path hides him for ten seconds
  h.runAfterDelay(235,()->h.assertTrue(p.getAttributeValue(Attributes.GRAVITY)<.001,"He falls out of his own light: "+p.getAttributeValue(Attributes.GRAVITY)));
  h.runAfterDelay(460,()->lit(h,mid,null,()->{ // the test server's ticks are much shorter than real ones, so the light gets the time it needs
   command(h,p,"hearthwright shadow release "+far);int planks=0,wrong=0,dark=0,rim=0,deep=0,columns=0;BlockPos chest=null;var where=new java.util.TreeMap<String,Integer>();var samples=new java.util.ArrayList<String>();
   for(int x=-w;x<=w;x++)for(int z=-w;z<=w;z++){
    double d=Math.hypot(x,z);int top=-11;for(int y=12;y>=-11;y--){var b=level.getBlockState(mid.offset(x,y,z));if(b.is(Blocks.OAK_PLANKS))planks++;if(b.is(Blocks.CHEST))chest=mid.offset(x,y,z);if(!b.isAir()&&top==-11)top=y;}
    if(d>28)continue;columns++;if(d<4)deep=Math.min(deep,top);if(d>24.5&&d<27)rim=Math.max(rim,top);if(top==-11)continue;
    if(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,mid.getX()+x,mid.getZ()+z)!=mid.getY()+top+1||level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,mid.getX()+x,mid.getZ()+z)!=mid.getY()+top+1)wrong++;
    int sky=level.getBrightness(net.minecraft.world.level.LightLayer.SKY,mid.offset(x,top+1,z));if(sky!=15){dark++;BlockPos b=mid.offset(x,top+1,z);where.merge("chunk "+((b.getX()>>4)-(mid.getX()>>4))+" "+((b.getZ()>>4)-(mid.getZ()>>4)),1,Integer::sum);if(dark%40==1)samples.add(x+" "+(top+1)+" "+z+" sky "+sky+" above "+level.getBrightness(net.minecraft.world.level.LightLayer.SKY,b.above())+" source "+(level.getChunkAt(b).getSkyLightSources().getLowestSourceY(b.getX()&15,b.getZ()&15)-mid.getY()));}}
   var box=chest==null?null:level.getBlockEntity(chest) instanceof net.minecraft.world.Container c?c:null;int gems=box==null?-1:box.getItem(5).getCount(),items=(int)level.getEntitiesOfClass(ItemEntity.class,new AABB(mid).inflate(20)).stream().filter(e->e.getItem().getItem() instanceof net.minecraft.world.item.BlockItem||e.getItem().is(net.minecraft.world.item.Items.DIAMOND)).count();String lies=things(h,mid);
   String who="house "+inside.isAlive()+" at "+inside.position()+", edge "+edge.isAlive()+" at "+edge.position()+" in wall "+edge.isInWall()+", cow "+cow.isAlive()+", golem "+golem.isAlive()+", dog "+dog.isAlive()+", husk "+foe.isAlive()+", wolf that hunts him "+angry.isAlive();
   log("dark: "+where+" "+samples);
   log("full release, everything: deepest "+deep+", rim "+rim+", planks left "+planks+", chest "+(chest==null?"gone":chest.subtract(mid).toShortString())+" with "+gems+" diamonds, items on the ground "+items+", wrong heights "+wrong+" and dark columns "+dark+" of "+columns+"; "+who);
   for(int x=-w;x<=w;x++)for(int z=-w;z<=w;z++)for(int y=-11;y<=13;y++)level.setBlock(mid.offset(x,y,z),Blocks.AIR.defaultBlockState(),18);loaded(h,mid,false);
   boolean alive=inside.isAlive()&&edge.isAlive()&&!edge.isInWall()&&cow.isAlive()&&golem.isAlive()&&dog.isAlive(),dead=!foe.isAlive()&&!angry.isAlive();NamedStrengthProbe.clean(inside,edge,cow,golem,foe,angry,dog,p);
   h.assertTrue(planks==0&&deep<=-6&&rim>=1,"No crater, or the house still stands");h.assertTrue(gems==7&&items==0,"The chest was lost, or things lie around: "+gems+" diamonds, "+lies);h.assertTrue(alive,"Somebody who meant no harm was hurt: "+who);h.assertTrue(dead,"An enemy lived: "+who);h.assertTrue(wrong==0&&dark==0,"Heights or light are wrong: "+wrong+", "+dark+" of "+columns);h.succeed();
  }));
 }

 @GameTest(template="floor",timeoutTicks=400,batch="shadow_destruction")
 public static void theServerSaysWhatAtomicMayDestroy(GameTestHelper h)throws ReflectiveOperationException{
  var p=whole(h);BlockPos mid=strip(h,40);p.setNoGravity(true);Vec3 over=Vec3.atBottomCenterOf(mid.offset(14,3,0));p.setPos(over);p.setXRot(90);command(h,p,"hearthwright shadow words false");h.assertTrue(!SuperPatchConfig.SHADOW_WORDS.get(),"The words can't be turned off");
  command(h,p,"hearthwright shadow destruction atomic off");Atomic.release(p,ShadowRules.Strike.ATOMIC,1);
  h.runAfterDelay(60,()->{
   int all=dirt(h,mid,-6,21);boolean chest=is(h,mid,20,0,0,Blocks.CHEST);log("destruction off: dirt "+all+" of 308, chest "+chest);h.assertTrue(all==308&&chest,"Something broke although nothing may");
   command(h,p,"hearthwright shadow destruction atomic everything");p.setPos(over);p.setXRot(90);Atomic.release(p,ShadowRules.Strike.ATOMIC,1);
  });
  h.runAfterDelay(150,()->{
   int left=dirt(h,mid,8,19),gems=-1;for(int y=-8;y<=1;y++)if(is(h,mid,20,y,0,Blocks.CHEST))gems=((net.minecraft.world.Container)h.getLevel().getBlockEntity(mid.offset(20,y,0))).getItem(0).getCount();boolean stays=is(h,mid,20,0,0,Blocks.CHEST);String lies=things(h,mid);int items=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(mid).inflate(20)).size();log("destruction everything: dirt left "+left+" of 132, chest still up "+stays+", diamonds in it "+gems+", items "+items);
   command(h,p,"hearthwright shadow destruction atomic land");command(h,p,"hearthwright shadow words true");for(int y=-9;y<-2;y++)h.getLevel().setBlock(mid.offset(20,y,0),Blocks.AIR.defaultBlockState(),18);sweep(h,mid);NamedStrengthProbe.clean(p);h.assertTrue(left<20&&!stays,"The chest did not fall");h.assertTrue(gems==1&&items==0,"The chest lost what was in it: "+gems+", items "+lies);h.succeed();
  });
 }

 static void use(GameTestHelper h,NamedStrengthProbe.NamingPlayer p,Move m){Runnable now=ShadowMoves.plan(p,m);h.assertTrue(now!=null,m+" is not possible");now.run();}

 @GameTest(template="floor",timeoutTicks=500,batch="shadow_moves")
 public static void theMovesDoWhatTheySay(GameTestHelper h)throws ReflectiveOperationException{
  var p=whole(h);LegendaryExpansionProbe.position(h,p,3,2,6);ShadowArms.summon(p);
  var foe=foe(h,EntityType.HUSK,8,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0e6);foe.setHealth(1.0e6f);var cow=foe(h,EntityType.COW,8,9,0);float cowHad=cow.getHealth();var dog=(Wolf)foe(h,EntityType.WOLF,3,9,0);dog.tame(p);
  int[] lived=new int[2];java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> count=e->{if(e.getEntity()==foe)lived[0]++;if(e.getEntity()==cow)lived[1]++;};NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class,count);
  double run=p.getAttributeValue(Attributes.MOVEMENT_SPEED);use(h,p,Move.SLOW);h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED)>run*1.4,"The slime is no faster");
  h.runAfterDelay(70,()->{
   log("slowed world: enemy lived "+lived[0]+" of 70 ticks, cow "+lived[1]);h.assertTrue(lived[0]>=13&&lived[0]<=22&&lived[1]>=64,"Slowed: enemy "+lived[0]+", cow "+lived[1]);ShadowMoves.stop(p);h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-run)<1.0E-6,"Still fast");
   look(p,foe);lived[0]=lived[1]=0;float had=foe.getHealth();use(h,p,Move.CHAINS);h.assertTrue(foe.getHealth()<had,"The chains did not hurt");
   // images take the blows, five of them, and then no more
   use(h,p,Move.AFTERIMAGE);for(int i=0;i<6;i++){var in=new LivingIncomingDamageEvent(p,new DamageContainer(p.damageSources().mobAttack(foe),10));NeoForge.EVENT_BUS.post(in);h.assertTrue(in.isCanceled()==(i<5),"Blow "+i+" met "+(in.isCanceled()?"an image":"the slime"));}
   LegendaryExpansionProbe.position(h,p,3,2,6);look(p,foe);
   use(h,p,Move.VANISH);foe.setTarget(p);h.assertTrue(foe.getTarget()==null,"The vanished slime is seen");var out=new LivingIncomingDamageEvent(foe,new DamageContainer(p.damageSources().playerAttack(p),10));NeoForge.EVENT_BUS.post(out);h.assertTrue(out.getAmount()>=20,"The first hit was no surprise: "+out.getAmount());
   foe.setTarget(p);h.assertTrue(foe.getTarget()==p,"Still unseen after the first hit");foe.setTarget(null);
   use(h,p,Move.SENSE);h.assertTrue(foe.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)&&!cow.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),"Magic sense shows the wrong ones");
   ShadowMoves.wings(p,true);h.assertTrue(p.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT)>0&&ShadowSlime.of(p).wings(),"Wings that do not carry");ShadowMoves.wings(p,false);h.assertTrue(p.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT)==0,"Flying without wings");
  });
  h.runAfterDelay(110,()->{
   log("chains: enemy lived "+lived[0]+" of 40 ticks, cow "+lived[1]);h.assertTrue(lived[0]==0&&lived[1]>=36,"The chains hold nobody: "+lived[0]);float had=foe.getHealth();ShadowMoves.bullet(p);h.assertTrue(foe.getHealth()<had,"The bullet missed");
   LegendaryExpansionProbe.position(h,p,6,2,6);use(h,p,Move.WHIRL);
  });
  float[] at=new float[1];
  h.runAfterDelay(130,()->{float now=foe.getHealth();log("after chains, bullet and whirl the enemy lost "+(1.0e6f-now));h.assertTrue(now<1.0e6f-60,"The whirl missed");at[0]=now;LegendaryExpansionProbe.position(h,p,3,2,6);look(p,foe);use(h,p,Move.THREADS);});
  h.runAfterDelay(210,()->{float now=foe.getHealth();log("threads took "+(at[0]-now));h.assertTrue(at[0]-now>100,"The threads cut nothing");at[0]=now;look(p,foe);use(h,p,Move.DRAGONS);});
  h.runAfterDelay(250,()->{
   float now=foe.getHealth();log("nine dragons took "+(at[0]-now));h.assertTrue(at[0]-now>300,"The dragons bit nobody");h.assertTrue(cow.getHealth()==cowHad,"The cow was hurt: "+cow.getHealth()+"/"+cowHad);
   dog.setHealth(1);dog.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS,999));at[0]=now;Atomic.release(p,ShadowRules.Strike.RECOVERY,1);
  });
  h.runAfterDelay(300,()->{
   NeoForge.EVENT_BUS.unregister(count);log("healing: dog "+dog.getHealth()+"/"+dog.getMaxHealth());h.assertTrue(dog.getHealth()==dog.getMaxHealth()&&!dog.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)&&foe.getHealth()<=at[0]+5,"The healing light healed the wrong ones: dog "+dog.getHealth()+"/"+dog.getMaxHealth()+" weak "+dog.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)+" alive "+dog.isAlive()+" "+dog.distanceTo(p)+" away, foe "+at[0]+" -> "+foe.getHealth());
   // through the skill: paid, and then it rests
   try{Object s=skill(p,BODY);NamedStrengthProbe.fund(p,TensuraBridge.getMaxMagicules(p).orElse(0));double had=TensuraBridge.getMagicules(p).orElse(0),most=TensuraBridge.getMaxMagicules(p).orElse(0);on(s,"onPressed",new Class<?>[]{LivingEntity.class,I,I},p,0,2);double paid=had-TensuraBridge.getMagicules(p).orElse(0);h.assertTrue(Math.abs(paid-most*.03)<most*.002&&(Boolean)on(s,"onCoolDown",new Class<?>[]{I},2),"The whirl cost "+paid+" of "+most);}catch(ReflectiveOperationException e){throw new RuntimeException(e);}
   NamedStrengthProbe.clean(foe,cow,dog,p);h.succeed();
  });
 }
}
