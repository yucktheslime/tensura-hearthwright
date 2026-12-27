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

/** The hidden path of the black slime: when it wakes and when not, what each choice gives, whom Atomic hurts, and that the blade never leaves its owner. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ShadowSlimeProbe {
 static final String API="io.github.manasmods.manascore.skill.api.";
 static final ResourceLocation RACE=ResourceLocation.parse("tensura_hearthwright:shadow_slime"),BACKGROUND=ResourceLocation.parse("tensura_hearthwright:background_character"),EMINENCE=ResourceLocation.parse("tensura_hearthwright:shadow_eminence");
 static void log(String s){System.out.println("[SHADOW_SLIME] "+s);}

 /** A black slime with little power, made by the operator's own command. */
 static NamedStrengthProbe.NamingPlayer slime(GameTestHelper h,double magicules)throws ReflectiveOperationException{
  var p=NamedStrengthProbe.player(h);command(h,p,"hearthwright shadow slime");
  h.assertTrue(TensuraBridge.isSlimeRace(p)&&ShadowSlime.of(p).color()==ShadowRules.BLACK,"No black slime: "+TensuraBridge.getRaceId(p)+" "+ShadowSlime.of(p));
  NamedStrengthProbe.max(p,magicules);NamedStrengthProbe.fund(p,magicules);p.setHealth(p.getMaxHealth());return p;
 }
 static void command(GameTestHelper h,NamedStrengthProbe.NamingPlayer p,String c){h.getLevel().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),c);}
 static Mob foe(GameTestHelper h,EntityType<? extends Mob> type,int x,int z,double magicules)throws ReflectiveOperationException{
  var m=type.create(h.getLevel());LegendaryExpansionProbe.position(h,m,x,1,z);m.setNoAi(true);m.setPersistenceRequired();h.assertTrue(h.getLevel().addFreshEntity(m),"No "+type);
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
  double before=SuperPatchConfig.SHADOW_CHANCE.get();var p=slime(h,1000);var foe=foe(h,EntityType.HUSK,8,6,100000);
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
   h.assertTrue(TensuraBridge.getRaceId(p).filter(RACE::equals).isPresent(),"Wrong race "+TensuraBridge.getRaceId(p));
   h.assertTrue(TensuraBridge.isSlimeRace(p)&&skill(p,EMINENCE)!=null&&skill(p,BACKGROUND)==null,"Race tag or skill is missing");
   h.assertTrue(ShadowArms.isBlade(p.getMainHandItem())&&p.getAttributeValue(Attributes.ARMOR)>armor+7,"Blade or suit is missing");
   h.assertTrue(Atomic.may(p,ShadowRules.Strike.ATOMIC)&&!Atomic.may(p,ShadowRules.Strike.ALL_RANGE)&&!Atomic.may(p,ShadowRules.Strike.QUIET),"Full Release has the wrong strikes");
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

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_quiet_path")
 public static void theBackgroundCharacterGrowsWithEveryNewFoe(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");h.assertTrue(ShadowSlime.of(p).choosing()&&ShadowSlime.choose(p,false),"No choice");
  h.assertTrue(skill(p,BACKGROUND)!=null&&!ShadowArms.summon(p)&&!Atomic.may(p,ShadowRules.Strike.QUIET),"The quiet path begins with too much");
  java.util.List<EntityType<? extends Mob>> kinds=java.util.List.of(EntityType.HUSK,EntityType.HUSK,EntityType.ZOMBIE,EntityType.SKELETON,EntityType.SPIDER,EntityType.WITCH);
  for(int i=0;i<kinds.size();i++){
   int was=ShadowSlime.of(p).growth();var foe=foe(h,kinds.get(i),8,6,1.0e7);p.setHealth(p.getMaxHealth());
   if(i==0){blow(p,foe,p.getMaxHealth()*.6);foe.hurt(p.damageSources().playerAttack(p),1.0e6f);h.assertTrue(ShadowSlime.of(p).growth()==0,"An easy fight counted");foe=foe(h,kinds.get(i),8,6,1.0e7);}
   blow(p,foe,p.getMaxHealth()*.1);foe.setHealth(0);foe.die(p.damageSources().playerAttack(p)); // so much power shrugs a fake player's blows off, and how it dies is not what is tested
   h.assertTrue(!foe.isAlive(),"The fixture foe survived: "+foe);int now=ShadowSlime.of(p).growth();
   h.assertTrue(now==was+(i==1?0:1),kinds.get(i)+": growth "+was+" -> "+now+" "+ShadowSlime.of(p));
   if(now==1)h.assertTrue(ShadowArms.summon(p)&&p.getAttributeValue(Attributes.ARMOR)<3,"The first step is the blade alone");
   if(now==3)h.assertTrue(Atomic.may(p,ShadowRules.Strike.QUIET)&&!Atomic.may(p,ShadowRules.Strike.ATOMIC),"The third step is Quiet Atomic");
   if(now==4)h.assertTrue(!Atomic.may(p,ShadowRules.Strike.QUIET)&&Atomic.may(p,ShadowRules.Strike.ATOMIC)&&!Atomic.may(p,ShadowRules.Strike.ALL_RANGE),"The fourth step is Atomic");
  }
  log("quiet path: "+ShadowSlime.of(p)+" race "+TensuraBridge.getRaceId(p));
  h.assertTrue(TensuraBridge.getRaceId(p).filter(RACE::equals).isPresent()&&skill(p,EMINENCE)!=null&&skill(p,BACKGROUND)==null&&Atomic.may(p,ShadowRules.Strike.ALL_RANGE),"The quiet path has no end");
  // breaking the land needs the server and the player, both
  h.assertTrue(!Atomic.may(p,ShadowRules.Strike.UNSEALED),"Unsealed by itself");command(h,p,"hearthwright slime unseal yes");h.assertTrue(!ShadowSlime.of(p).unsealed(),"Unsealed although the server forbids it");
  try{SuperPatchConfig.SHADOW_UNSEALED.set(true);command(h,p,"hearthwright slime unseal");h.assertTrue(!ShadowSlime.of(p).unsealed(),"Unsealed without a yes");command(h,p,"hearthwright slime unseal yes");h.assertTrue(Atomic.may(p,ShadowRules.Strike.UNSEALED),"Still sealed");}
  finally{SuperPatchConfig.SHADOW_UNSEALED.set(false);}
  h.assertTrue(!Atomic.may(p,ShadowRules.Strike.UNSEALED),"The server's no does not count");
  NamedStrengthProbe.clean(p);h.succeed();
 }

 @GameTest(template="floor",timeoutTicks=200,batch="shadow_atomic")
 public static void atomicThroughTheSkillHurtsOnlyEnemies(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,true);
  NamedStrengthProbe.max(p,100000);NamedStrengthProbe.fund(p,100000);LegendaryExpansionProbe.position(h,p,3,1,6);
  var foe=foe(h,EntityType.HUSK,9,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);foe.setHealth(100000);
  var cow=foe(h,EntityType.COW,9,8,0);var dog=(Wolf)foe(h,EntityType.WOLF,8,4,0);dog.tame(p);float cowHad=cow.getHealth(),dogHad=dog.getHealth();
  Vec3 to=foe.getBoundingBox().getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));p.setYHeadRot(p.getYRot());
  Object s=skill(p,EMINENCE);double had=TensuraBridge.getMagicules(p).orElse(0),most=TensuraBridge.getMaxMagicules(p).orElse(0);
  // let go too early: nothing happens and nothing is paid
  on(s,"onPressed",new Class<?>[]{LivingEntity.class,I,I},p,0,1);on(s,"onRelease",new Class<?>[]{LivingEntity.class,I,I,I},p,5,0,1);
  h.assertTrue(TensuraBridge.getMagicules(p).orElse(0)==had&&!(Boolean)on(s,"onCoolDown",new Class<?>[]{I},1),"An early release was paid");
  for(int i=0;i<=60;i++)h.assertTrue((Boolean)on(s,"onHeld",new Class<?>[]{LivingEntity.class,I,I},p,i,1),"The charge broke off at "+i);
  on(s,"onRelease",new Class<?>[]{LivingEntity.class,I,I,I},p,60,0,1);
  double paid=had-TensuraBridge.getMagicules(p).orElse(0);h.assertTrue(Math.abs(paid-most*.4)<most*.01,"Paid "+paid+" of "+most);
  h.assertTrue((Boolean)on(s,"onCoolDown",new Class<?>[]{I},1),"No rest after Atomic");
  h.runAfterDelay(40,()->{
   float took=100000-foe.getHealth();log("atomic: foe took "+took+", cow "+cow.getHealth()+"/"+cowHad+", dog "+dog.getHealth()+"/"+dogHad+", expected "+ShadowRules.damage(ShadowRules.Strike.ATOMIC,most,1,false));
   h.assertTrue(took>100,"Atomic did almost nothing: "+took);h.assertTrue(cow.getHealth()==cowHad&&dog.isAlive()&&dogHad-dog.getHealth()<20,"Atomic hurt somebody else: cow "+cow.getHealth()+"/"+cowHad+" dog "+dog.getHealth()+"/"+dogHad);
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
  var foe=foe(h,EntityType.HUSK,8,6,0);foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);foe.setHealth(1000);LegendaryExpansionProbe.position(h,p,3,1,6);
  Vec3 to=foe.getBoundingBox().getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));
  p.getMainHandItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);log("long cut took "+(1000-foe.getHealth()));h.assertTrue(foe.getHealth()<1000,"The long cut missed");
  ShadowArms.dismiss(p,true);h.assertTrue(!ShadowSlime.of(p).armed()&&!ShadowArms.isBlade(p.getMainHandItem())&&p.getAttributeValue(Attributes.ARMOR)<armor,"Blade or suit stayed");
  NamedStrengthProbe.clean(foe,thief,p);h.succeed();
 }

 @GameTest(template="floor",timeoutTicks=100,batch="shadow_forms")
 public static void slimeFormIsSmallAndFastHumanFormIsHuman(GameTestHelper h)throws ReflectiveOperationException{
  var p=slime(h,1000);ticks(p,10);p.refreshDimensions();float small=p.getBbHeight(),wide=p.getBbWidth();double fast=p.getAttributeValue(Attributes.MOVEMENT_SPEED);
  h.assertTrue(small<.8&&wide>.6,"Slime form "+wide+" x "+small);
  boolean one=SlimeForm.toggle(p),two=SlimeForm.toggle(p);h.assertTrue(one&&!two,"First change "+one+", second at once "+two+" last "+p.messages.get(p.messages.size()-1)+" at "+p.position()+" in "+h.getLevel().getBlockState(p.blockPosition())+" "+h.getLevel().getBlockState(p.blockPosition().above())+" free "+h.getLevel().noBlockCollision(p,net.minecraft.world.entity.player.Player.STANDING_DIMENSIONS.makeBoundingBox(p.position())));ticks(p,40);
  log("forms: slime "+wide+" x "+small+" speed "+fast+", human "+p.getBbWidth()+" x "+p.getBbHeight()+" speed "+p.getAttributeValue(Attributes.MOVEMENT_SPEED));
  h.assertTrue(Math.abs(p.getBbHeight()-1.8)<.05&&Math.abs(p.getBbWidth()-.6)<.05,"Human form "+p.getBbWidth()+" x "+p.getBbHeight());
  h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-.1)<.005&&fast>.12,"Speed: slime "+fast+" human "+p.getAttributeValue(Attributes.MOVEMENT_SPEED));
  command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,true);h.assertTrue(SlimeForm.toggle(p),"No slime form for the shadow slime");ticks(p,40);
  h.assertTrue(p.getBbHeight()<.8&&p.getBbWidth()>.6&&!ShadowSlime.of(p).armed(),"Shadow slime form "+p.getBbWidth()+" x "+p.getBbHeight());
  command(h,p,"hearthwright shadow reset");h.assertTrue(ShadowSlime.of(p).equals(ShadowState.NEW)&&skill(p,EMINENCE)==null,"Reset left something");
  NamedStrengthProbe.clean(p);h.succeed();
 }

 /** Far away from the other tests, on land of its own. */
 @GameTest(template="floor",timeoutTicks=300,batch="shadow_unsealed")
 public static void unsealedTearsOnlyNaturalLand(GameTestHelper h)throws ReflectiveOperationException{
  int range=SuperPatchConfig.SHADOW_RANGE.get();var p=slime(h,1000);command(h,p,"hearthwright shadow awaken");ShadowSlime.choose(p,false);for(int i=0;i<5;i++)command(h,p,"hearthwright shadow grow");
  SuperPatchConfig.SHADOW_RANGE.set(12);SuperPatchConfig.SHADOW_UNSEALED.set(true);command(h,p,"hearthwright slime unseal yes");
  var level=h.getLevel();BlockPos mid=h.absolutePos(new BlockPos(6,30,6));
  for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)level.setBlockAndUpdate(mid.offset(x,-1,z),Blocks.DIRT.defaultBlockState());
  level.setBlockAndUpdate(mid.offset(3,0,0),Blocks.CHEST.defaultBlockState());level.setBlockAndUpdate(mid.offset(-3,0,0),Blocks.OAK_PLANKS.defaultBlockState());level.setBlockAndUpdate(mid.offset(0,0,3),Blocks.STONE.defaultBlockState());
  p.setPos(Vec3.atBottomCenterOf(mid));h.assertTrue(Atomic.may(p,ShadowRules.Strike.UNSEALED),"Sealed");Atomic.release(p,ShadowRules.Strike.UNSEALED,1);
  h.runAfterDelay(120,()->{
   SuperPatchConfig.SHADOW_RANGE.set(range);SuperPatchConfig.SHADOW_UNSEALED.set(false);int dirt=0;for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)if(level.getBlockState(mid.offset(x,-1,z)).is(Blocks.DIRT))dirt++;
   boolean chest=level.getBlockState(mid.offset(3,0,0)).is(Blocks.CHEST),planks=level.getBlockState(mid.offset(-3,0,0)).is(Blocks.OAK_PLANKS),stone=level.getBlockState(mid.offset(0,0,3)).isAir();
   log("unsealed: dirt left "+dirt+" of 121, chest "+chest+", planks "+planks+", stone gone "+stone);
   for(int x=-5;x<=5;x++)for(int y=-1;y<=0;y++)for(int z=-5;z<=5;z++)level.setBlockAndUpdate(mid.offset(x,y,z),Blocks.AIR.defaultBlockState());
   level.getEntitiesOfClass(ItemEntity.class,new AABB(mid).inflate(20)).forEach(Entity::discard);NamedStrengthProbe.clean(p);
   h.assertTrue(dirt<10&&stone,"The land did not open");h.assertTrue(chest&&planks,"Something built was destroyed");h.succeed();
  });
 }
}
