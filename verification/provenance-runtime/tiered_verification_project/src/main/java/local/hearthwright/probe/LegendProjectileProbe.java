package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import java.util.function.Consumer;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class LegendProjectileProbe {
 static void log(String s){System.out.println("[PROJECTILE_PROBE] "+s);}
 static LegendaryExpansionProbe.PlayerFixture player(GameTestHelper h){var p=LegendaryExpansionProbe.player(h,"ProjectileProbe");LegendaryExpansionProbe.openSky(h);for(int x=0;x<13;x++)for(int z=0;z<13;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,25,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());LegendaryExpansionProbe.position(h,p,6,21,3);p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);return p;}
 static ItemStack weapon(GameTestHelper h,LegendaryExpansionProbe.PlayerFixture p,Item item,String major){var s=new ItemStack(item);s.set(DataComponents.CUSTOM_NAME,Component.literal("Projectile Probe"));p.setItemInHand(InteractionHand.MAIN_HAND,s);if(major!=null){LegendaryExpansionProbe.command(h,p,4,"hearthwright legend awaken "+major);s=p.getMainHandItem();h.assertTrue(LegendaryExpansionProbe.awake(s),"Actual awakening command rejected "+item+" "+major);}return s;}
 static Mob victim(GameTestHelper h,EntityType<? extends Mob> type,int x,int z,float health){var m=type.create(h.getLevel());m.setNoAi(true);m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);m.setHealth(health);LegendaryExpansionProbe.position(h,m,x,21,z);h.assertTrue(h.getLevel().addFreshEntity(m),"Target join");return m;}
 static List<Projectile> shots(GameTestHelper h,LegendaryExpansionProbe.PlayerFixture p){return h.getLevel().getEntitiesOfClass(Projectile.class,new AABB(p.blockPosition()).inflate(30),x->x.getOwner()==p);}
 static AbstractArrow draw(GameTestHelper h,LegendaryExpansionProbe.PlayerFixture p,ItemStack bow,int duration){p.setItemInHand(InteractionHand.MAIN_HAND,bow);p.getInventory().setItem(1,new ItemStack(Items.ARROW,8));var old=Set.copyOf(shots(h,p));p.gameMode.useItem(p,h.getLevel(),bow,InteractionHand.MAIN_HAND);bow.getItem().releaseUsing(bow,h.getLevel(),p,bow.getUseDuration(p)-duration);p.stopUsingItem();var a=(AbstractArrow)shots(h,p).stream().filter(q->!old.contains(q)).findFirst().orElseThrow(()->new IllegalStateException("Actual bow release did not spawn projectile"));h.assertTrue(a.isCritArrow()==(duration>=20),"Native arrow crit state unexpected");return a;}
 static int kills(ItemStack s){var l=LegendaryExpansionProbe.legend(s);return l==null?0:l.kills();}
 static void aim(AbstractArrow a,Mob t){a.setPos(t.getX(),t.getY()+t.getBbHeight()*.5,t.getZ()-3);a.setDeltaMovement(0,0,2);}
 static void clean(Entity...es){for(Entity e:es)if(e!=null)e.discard();}
 static Consumer<LivingDeathEvent> observeFatal(Mob target,Projectile shot,boolean[] direct){
   Consumer<LivingDeathEvent> observer=e->{if(e.getEntity()==target){direct[0]=e.getSource().getDirectEntity()==shot;log("fatal fixture source="+e.getSource().typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" actualDirect="+direct[0]);}};
   NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingDeathEvent.class,observer);return observer;
 }
  static String shotProof(Projectile arrow,LegendaryExpansionProbe.PlayerFixture p,net.minecraft.world.damagesource.DamageSource source,ItemStack expected){
    try{var m=WeaponTraitHandler.class.getDeclaredMethod("weaponOf",net.minecraft.world.damagesource.DamageSource.class,LivingEntity.class);m.setAccessible(true);
     var actual=(ItemStack)m.invoke(null,source,p);var fired=source.getWeaponItem();var field=WeaponTraitHandler.class.getDeclaredField("LAUNCH_PROOFS");field.setAccessible(true);var map=(Map<?,?>)field.get(null);
     return "launchMap="+map.containsKey(arrow.getUUID())+" crit="+(arrow instanceof AbstractArrow a&&a.isCritArrow())+" source="+source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" direct="+(source.getDirectEntity()==null?"none":source.getDirectEntity().getType())+" ownerMatch="+(arrow.getOwner()==p)+" actualHolder="+(p.getMainHandItem()==expected)+" proofMatches="+(actual==expected)+" proofEmpty="+actual.isEmpty()+" firedLegend="+(fired==null?"null":LegendaryExpansionProbe.legend(fired))+" heldLegend="+LegendaryExpansionProbe.legend(expected)+" firedTraits="+(fired==null?null:fired.get(ModDataComponents.WEAPON_TRAITS.get()))+" heldTraits="+expected.get(ModDataComponents.WEAPON_TRAITS.get());
    }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
 }
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_full_crit")
 public static void fullBowCriticalGenocide(GameTestHelper h){
   var p=player(h);var s=weapon(h,p,Items.BOW,"genocide");var target=victim(h,EntityType.HUSK,6,8,1);var same=victim(h,EntityType.HUSK,9,9,80);var different=victim(h,EntityType.ZOMBIE,10,8,80);int old=kills(s);var a=draw(h,p,s,20);
   log("full bow at launch "+shotProof(a,p,h.getLevel().damageSources().arrow(a,p),s));
   boolean[] hit={false},death={false};
   Consumer<LivingIncomingDamageEvent> hitObserver=e->{if(e.getEntity()==target){if(e.getSource().getDirectEntity()==a)hit[0]=true;log("full bow incoming amount="+e.getAmount()+" "+shotProof(a,p,e.getSource(),s));}};
   Consumer<LivingDeathEvent> deathObserver=e->{if(e.getEntity()==target){if(e.getSource().getDirectEntity()==a)death[0]=true;log("full bow actual death "+shotProof(a,p,e.getSource(),s));}};
   NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingIncomingDamageEvent.class,hitObserver);
   NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingDeathEvent.class,deathObserver);
   aim(a,target);h.runAfterDelay(10,()->{try{log("full bow final hit="+hit[0]+" death="+death[0]+" base kills="+old+"→"+kills(s)+" primary="+target.isAlive()+" same="+same.isAlive()+" different="+different.isAlive()+" fire="+target.isOnFire());h.assertTrue(hit[0]&&death[0],"Actual full-draw arrow was not the incoming and fatal source");h.assertTrue(!target.isAlive()&&!same.isAlive()&&different.isAlive(),"Actual full-draw critical bow did not cascade exact same type");h.assertTrue(kills(s)==old+1,"Projectile critical or cascade kill miscount");h.succeed();}finally{NeoForge.EVENT_BUS.unregister(hitObserver);NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,same,different,a);}});
 }

 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_swap")
 public static void bowSwapCannotMisattribute(GameTestHelper h){var p=player(h);var original=weapon(h,p,Items.BOW,"genocide");var target=victim(h,EntityType.HUSK,6,8,1);var same=victim(h,EntityType.HUSK,9,9,80);var a=draw(h,p,original,20);var replacement=weapon(h,p,Items.NETHERITE_SWORD,"genocide");int old=kills(replacement),shotOld=kills(original);boolean[] direct={false};var deathObserver=observeFatal(target,a,direct);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(direct[0],"Expected the real native arrow to cause target death");h.assertTrue(!target.isAlive(),"Swap fixture arrow itself didn't kill");h.assertTrue(same.isAlive(),"Swapped held sword stole arrow critical cascade");h.assertTrue(kills(replacement)==old,"Swapped held sword stole actual projectile kill");log("swap shot original kills="+shotOld+"→"+kills(original)+", replacement="+old+"→"+kills(replacement));h.succeed();}finally{NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,same,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_plain_swap")
 public static void dormantBowSameItemSwap(GameTestHelper h){var p=player(h);var origin=weapon(h,p,Items.BOW,null);var target=victim(h,EntityType.HUSK,6,8,1);var a=draw(h,p,origin,20);var replacement=weapon(h,p,Items.BOW,null);h.assertTrue(origin!=replacement,"Fixtures distinct");boolean[] direct={false};var deathObserver=observeFatal(target,a,direct);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(direct[0],"Expected the real native arrow to cause target death");h.assertTrue(!target.isAlive(),"Swap fixture arrow itself didn't kill");h.assertTrue(kills(replacement)==0,"Unrelated same-type bow stole shot kill");log("dormant replacement killed="+kills(replacement)+" origin="+kills(origin));h.succeed();}finally{NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_snowball")
 public static void snowballCannotBorrowLegend(GameTestHelper h){var p=player(h);var sword=weapon(h,p,Items.NETHERITE_SWORD,"death_sentence");var target=victim(h,EntityType.ZOMBIE,6,8,80);var snow=new Snowball(h.getLevel(),p);h.assertTrue(h.getLevel().addFreshEntity(snow),"Snowball join");int old=kills(sword);var source=h.getLevel().damageSources().thrown(snow,p);
 // Vanilla snowball itself normally does 0 against zombie. Exercise actual real damage pipeline with
 // its exact native source and positive amount (as another mod could apply), not a synthesized death event.
 target.hurt(source,1);target.invulnerableTime=0;target.hurt(source,1);
 h.runAfterDelay(3,()->{try{h.assertTrue(target.isAlive(),"Unrelated snowball borrowed Death Sentence");target.setHealth(.5f);target.invulnerableTime=0;target.hurt(source,5);h.assertTrue(!target.isAlive(),"Native projectile-source lethal fixture did not kill");h.assertTrue(kills(sword)==old,"Snowball borrowed kill accounting");log("unrelated projectile lethal kill count unchanged "+old);h.succeed();}finally{clean(p,target,snow);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_canceled")
 public static void canceledBowNoLegendProc(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.BOW,"genocide");var target=victim(h,EntityType.ZOMBIE,6,8,80);var same=victim(h,EntityType.ZOMBIE,9,9,80);var a=draw(h,p,s,20);int old=kills(s); boolean[] seen={false}; Consumer<LivingIncomingDamageEvent> c=e->{if(e.getEntity()==target&&e.getSource().getDirectEntity()==a){seen[0]=true;e.setCanceled(true);}}; NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingIncomingDamageEvent.class,c);aim(a,target);h.runAfterDelay(10,()->{try{log("canceled actual observed="+seen[0]+" hp="+target.getHealth()+" sameHP="+same.getHealth()+" kills="+kills(s)+" fire="+target.isOnFire());h.assertTrue(seen[0]&&target.getHealth()==80&&same.getHealth()==80&&kills(s)==old,"Canceled projectile applied damage or kill/cascade");h.succeed();}finally{NeoForge.EVENT_BUS.unregister(c);clean(p,target,same,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_trident")
 public static void thrownTridentRealKill(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.TRIDENT,"death_sentence");var target=victim(h,EntityType.HUSK,6,8,1);var id=LegendaryExpansionProbe.legend(s).legendId();int old=kills(s);p.gameMode.useItem(p,h.getLevel(),s,InteractionHand.MAIN_HAND);s.getItem().releaseUsing(s,h.getLevel(),p,s.getUseDuration(p)-20);p.stopUsingItem();var thrown=shots(h,p).stream().filter(q->q instanceof ThrownTrident).findFirst().orElseThrow();h.assertTrue(thrown instanceof ThrownTrident,"Actual native trident release missing");boolean[] hit={false},death={false};
   Consumer<LivingIncomingDamageEvent> hitObserver=e->{if(e.getEntity()==target){if(e.getSource().getDirectEntity()==thrown)hit[0]=true;log("trident incoming amount="+e.getAmount()+" source="+e.getSource().typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" actualDirect="+(e.getSource().getDirectEntity()==thrown));}};
   Consumer<LivingDeathEvent> deathObserver=e->{if(e.getEntity()==target){if(e.getSource().getDirectEntity()==thrown)death[0]=true;log("trident actual death source="+e.getSource().typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" actualDirect="+(e.getSource().getDirectEntity()==thrown));}};
   NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingIncomingDamageEvent.class,hitObserver);
   NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingDeathEvent.class,deathObserver);
   aim((AbstractArrow)thrown,target);h.runAfterDelay(10,()->{try{h.assertTrue(hit[0]&&death[0],"Actual thrown trident was not the incoming and fatal source");var fired=((ThrownTrident)thrown).getWeaponItem();h.assertTrue(!target.isAlive(),"Actual trident did not kill");h.assertTrue(fired!=null&&LegendaryExpansionProbe.legend(fired)!=null&&LegendaryExpansionProbe.legend(fired).legendId().equals(id),"Real trident projectile lost legend identity");h.assertTrue(kills(fired)==old+1,"Actual thrown trident kill not credited originating stack");log("thrown trident original UUID retained, kills="+old+"→"+kills(fired));h.succeed();}finally{NeoForge.EVENT_BUS.unregister(hitObserver);NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,thrown);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_nondurable_mod_weapon")
 public static void actualRegisteredNoDurabilityWeapon(GameTestHelper h){
   var p=player(h);String[] known={"irons_spellbooks:blood_staff","irons_spellbooks:ice_staff","irons_spellbooks:staff_of_the_nines","irons_spellbooks:hither_thither_wand","tensura:dead_end_rainbow"};
   try{Item actual=null;String id=null;for(String n:known){var k=net.minecraft.resources.ResourceLocation.parse(n);if(!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(k))continue;Item item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(k);var sample=new ItemStack(item);log("registered mod weapon "+n+" durability="+sample.getMaxDamage()+" stack="+sample.getMaxStackSize());if(sample.getMaxDamage()==0&&sample.getMaxStackSize()==1){actual=item;id=n;break;}}
     h.assertTrue(actual!=null,"No confirmed nondurable registered weapon among tested sample; not a positive claim");var s=weapon(h,p,actual,"death_sentence");h.assertTrue(s.getMaxDamage()==0&&LegendaryExpansionProbe.awake(s),"Real nondurable named weapon failed actual explicit awakening");LegendaryExpansionProbe.assertOneRegistry(h,s);log("actual nondurable registered "+id+" gained legendary power, serialized registry proof");h.succeed();
   }finally{clean(p);}
 }

 @GameTest(template="floor",timeoutTicks=100,batch="projectile_shot_critical_policy")
 public static void nativeShotCriticalQuarterBoundary(GameTestHelper h){
   var p=player(h); var b=weapon(h,p,Items.BOW,"genocide");var full=draw(h,p,b,20);var partial=draw(h,p,b,10);
   try{var method=WeaponTraitHandler.class.getDeclaredMethod("criticalShot",net.minecraft.world.damagesource.DamageSource.class,LivingEntity.class);method.setAccessible(true);
     var fullSource=h.getLevel().damageSources().arrow(full,p); var partialSource=h.getLevel().damageSources().arrow(partial,p);
     int hits=0;for(int i=0;i<128;i++)if((Boolean)method.invoke(null,fullSource,p))hits++;h.assertTrue(hits==128,"Full draw native crit arrow not guaranteed");
     int partialHits=0;for(int i=0;i<2048;i++)if((Boolean)method.invoke(null,partialSource,p))partialHits++;
     log("Actual full-draw critical arrow input 128/128; partial draw helper outputs "+partialHits+"/2048. This is policy-boundary sampling on real released native arrows, not 2048 live kills.");
     // For partial draw the native Bow crit flag is false. Policy may deliberately retain no bonus for ordinary arrows.
     // One actual native release per UUID; repeated reads of one projectile must not reroll.
     int n=0, count=256;for(int i=0;i<count;i++){var s=weapon(h,p,Items.TRIDENT,null);var existing=Set.copyOf(shots(h,p));p.gameMode.useItem(p,h.getLevel(),s,InteractionHand.MAIN_HAND);s.getItem().releaseUsing(s,h.getLevel(),p,s.getUseDuration(p)-20);p.stopUsingItem();var tr=shots(h,p).stream().filter(q->q instanceof ThrownTrident&&!existing.contains(q)).findFirst().orElseThrow();
     var source=h.getLevel().damageSources().trident(tr,p);boolean outcome=(Boolean)method.invoke(null,source,p);if(outcome)n++;for(int j=0;j<8;j++)h.assertTrue(outcome==(Boolean)method.invoke(null,source,p),"Same projectile identity rerolled quarter critical chance");tr.discard();}
     h.assertTrue(n>42&&n<86,"Quarter chance policy across 256 independent actual trident UUIDs unexpected "+n);log("Actual native thrown trident stable quarter critical policy "+n+"/"+count);
     h.succeed();
   }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}finally{clean(p,full,partial);}
 }

 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_positive_hit")
 public static void actualBowPositiveSpellEffect(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.BOW,"glacial_prison");var target=victim(h,EntityType.HUSK,6,8,150);var a=draw(h,p,s,20);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(target.isAlive()&&target.getHealth()<150,"Live arrow positive hit absent");log("positive arrow hp="+target.getHealth()+" frozen="+target.getTicksFrozen()+" fire="+target.isOnFire()+" slow="+target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN));h.assertTrue(target.getTicksFrozen()>0&&target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"Positive bow strike didn't apply native glacial power");h.succeed();}finally{clean(p,target,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_bow_zero_hit")
 public static void actualBowLateZeroNoSpellEffect(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.BOW,"glacial_prison");var target=victim(h,EntityType.HUSK,6,8,200);var a=draw(h,p,s,20);boolean[] seen={false};Consumer<LivingDamageEvent.Pre> c=e->{if(e.getEntity()==target&&e.getSource().getDirectEntity()==a){seen[0]=true;e.setNewDamage(0);}};NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,LivingDamageEvent.Pre.class,c);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(seen[0],"Actual bow Pre event wasn't observed");log("zero arrow observed="+seen[0]+" hp="+target.getHealth()+" max="+target.getMaxHealth()+" frozen="+target.getTicksFrozen()+" slow="+target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)+" fire="+target.isOnFire());h.assertTrue(target.getHealth()==200&&target.getTicksFrozen()==0&&!target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"Late zero arrow still triggered strike power");h.succeed();}finally{NeoForge.EVENT_BUS.unregister(c);clean(p,target,a);}});}

 @GameTest(template="floor",timeoutTicks=100,batch="projectile_dormant_positive")
 public static void dormantBowActualOriginKill(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.BOW,null);var target=victim(h,EntityType.HUSK,6,8,1);var a=draw(h,p,s,20);var identity=LegendaryExpansionProbe.legend(s);h.assertTrue(identity!=null&&identity.kills()==0&&!identity.awakened(),"Dormant named bow launch didn't seed real UUID at zero kills");var id=identity.legendId();boolean[] direct={false};var deathObserver=observeFatal(target,a,direct);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(direct[0],"Expected the real native arrow to cause target death");h.assertTrue(!target.isAlive(),"Native dormant bow kill missing");h.assertTrue(kills(s)==1&&LegendaryExpansionProbe.legend(s).legendId().equals(id),"Actual dormant origin didn't receive exactly one kill");h.succeed();}finally{NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_clone_swap")
 public static void exactUuidPhysicalCloneCannotSteal(GameTestHelper h){var p=player(h);var s=weapon(h,p,Items.BOW,"genocide");var target=victim(h,EntityType.HUSK,6,8,1);var same=victim(h,EntityType.HUSK,9,9,80);int old=kills(s);var a=draw(h,p,s,20);var clone=s.copy();h.assertTrue(clone!=s&&LegendaryExpansionProbe.legend(clone).legendId().equals(LegendaryExpansionProbe.legend(s).legendId()),"Physical clone identity fixture invalid");p.setItemInHand(InteractionHand.MAIN_HAND,clone);boolean[] direct={false};var deathObserver=observeFatal(target,a,direct);aim(a,target);h.runAfterDelay(10,()->{try{h.assertTrue(direct[0],"Expected the real native arrow to cause target death");h.assertTrue(!target.isAlive(),"Actual shot did not kill");h.assertTrue(same.isAlive()&&kills(clone)==old,"Copied same UUID physical stack stole launch provenance");h.succeed();}finally{NeoForge.EVENT_BUS.unregister(deathObserver);clean(p,target,same,a);}});}
 @GameTest(template="floor",timeoutTicks=100,batch="projectile_armor_negative")
 public static void armorNotWeapon(GameTestHelper h){var p=player(h);try{var armor=new ItemStack(Items.NETHERITE_CHESTPLATE);armor.set(DataComponents.CUSTOM_NAME,Component.literal("Not a weapon"));p.setItemInHand(InteractionHand.MAIN_HAND,armor);h.assertTrue(!WeaponLegendComponent.isEligibleNamedWeapon(armor),"Durable armor improperly counts as eligible weapon");LegendaryExpansionProbe.command(h,p,4,"hearthwright legend awaken death_sentence");h.assertTrue(!LegendaryExpansionProbe.awake(p.getMainHandItem()),"Actual command awakened chest armor");h.succeed();}finally{clean(p);}}

}
