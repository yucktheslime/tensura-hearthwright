package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Each distinct Stage2 signature is proven against actual world entities, events and status/health/energy state. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class LegendCanonPowerProbe {
    static boolean enabled(){return LegendTierProbe.enabled();}
    static void log(String s){System.out.println("[HEARTHWRIGHT_CANON_POWER_TEST] "+s);}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_winters") public static void wintersGrasp(GameTestHelper h){strike(h,"winters_grasp");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_stormcaller") public static void stormcaller(GameTestHelper h){strike(h,"stormcaller");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_gravity") public static void gravityWell(GameTestHelper h){strike(h,"gravity_well");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_starfall") public static void starfall(GameTestHelper h){strike(h,"starfall");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_law") public static void lawCollapse(GameTestHelper h){strike(h,"law_of_collapse");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_crimson") public static void crimsonPact(GameTestHelper h){strike(h,"crimson_pact");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_plague") public static void plagueBearer(GameTestHelper h){strike(h,"plague_bearer");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_ruler") public static void rulersCommand(GameTestHelper h){strike(h,"rulers_command");}
    static void sky(GameTestHelper h,Entity... es){LegendaryExpansionProbe.openSky(h);for(Entity e:es)e.setPos(e.getX(),h.absolutePos(new BlockPos(0,21,0)).getY(),e.getZ());}
    static void cleanup(Entity... es){for(var e:es)e.discard();}
    static void strike(GameTestHelper h,String power){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"CanonStrike");LegendaryExpansionProbe.grant(h,p,power);var sunSafe=power.equals("starfall");var a=LegendaryExpansionProbe.targetKind(h,7,6,power.equals("winters_grasp")||sunSafe?EntityType.HUSK:EntityType.ZOMBIE);var b=LegendaryExpansionProbe.targetKind(h,3,6,sunSafe?EntityType.HUSK:EntityType.ZOMBIE);var c=LegendaryExpansionProbe.targetKind(h,2,7,sunSafe?EntityType.HUSK:EntityType.ZOMBIE);sky(h,p,a,b,c);float h0=b.getHealth(),h1=c.getHealth();
        if(power.equals("crimson_pact"))p.setHealth(p.getMaxHealth()*.5f);float playerBefore=p.getHealth();if(power.equals("rulers_command"))b.setTarget(p);
        int repeats=power.equals("gravity_well")?5:power.equals("starfall")?8:1;
        if(power.equals("law_of_collapse")){p.setOnGround(false);p.fallDistance=1.0f;p.setSprinting(false);h.assertTrue(p.getAttackStrengthScale(.5f)>.9f,"Critical fixture not charged");p.attack(a);}else if(repeats>1){for(int i=1;i<repeats;i++)LegendaryExpansionProbe.hit(h,p,a);}else{LegendaryExpansionProbe.hit(h,p,a);}
        if(repeats>1){h.runAfterDelay(2,()->{log("periodic pre-quota "+power+" HP="+h0+"→"+b.getHealth()+"/"+h1+"→"+c.getHealth()+" fire="+b.isOnFire()+"/"+c.isOnFire());h.assertTrue(b.getHealth()==h0&&c.getHealth()==h1&&!b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!c.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Periodic power triggered before quota: "+h0+">"+b.getHealth()+" "+h1+">"+c.getHealth()+" fire="+b.isOnFire()+"/"+c.isOnFire()+" slow="+b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)+"/"+c.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));LegendaryExpansionProbe.hit(h,p,a);h.runAfterDelay(2,()->finishStrike(h,p,a,b,c,power,h0,h1,playerBefore));});}
        else h.runAfterDelay(2,()->finishStrike(h,p,a,b,c,power,h0,h1,playerBefore));
    }
    static void finishStrike(GameTestHelper h,LegendaryExpansionProbe.PlayerFixture p,Mob a,Mob b,Mob c,String power,float h0,float h1,float playerBefore){
        try{switch(power){
            case "winters_grasp" -> {log("winter hit actual eligible target="+a.getType()+" frozen="+a.getTicksFrozen()+" fire="+a.isOnFire());h.assertTrue(a.getTicksFrozen()>0&&a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Native Winters Grasp freeze absent");}
            case "stormcaller" -> h.assertTrue(b.getHealth()<h0&&c.getHealth()<h1,"Native stormcaller chain failed secondary enemies");
            case "gravity_well" -> h.assertTrue(b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&b.getDeltaMovement().x>0,"5th real strike gravity pull absent");
            case "starfall" -> h.assertTrue(b.getHealth()<h0&&c.getHealth()<h1,"8th real strike starfall area damage absent");
            case "law_of_collapse" -> h.assertTrue(b.getHealth()<h0&&b.getDeltaMovement().x<0,"Actual critical collapse shockwave absent");
            case "crimson_pact" -> h.assertTrue(p.getHealth()>playerBefore&&p.getHealth()-playerBefore<=p.getMaxHealth()*.1001,"Actual crimson heal absent/outside cap");
            case "plague_bearer" -> h.assertTrue(a.hasEffect(MobEffects.WITHER),"Actual wither effect absent");
            case "rulers_command" -> h.assertTrue(b.hasEffect(MobEffects.WEAKNESS)&&b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&b.getTarget()==null,"Actual ruler debuff/target-release absent");
        }
        log("actual "+power+" primary="+a.getHealth()+" secondary="+b.getHealth()+"/"+c.getHealth()+" velocity="+b.getDeltaMovement()+" effects="+a.getActiveEffects()+"/"+b.getActiveEffects()+" holder HP="+p.getHealth());h.succeed();
        }finally{cleanup(a,b,c);p.remove(Entity.RemovalReason.DISCARDED);}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="canon_ashen_kill") public static void ashenWake(GameTestHelper h){killEffect(h,"ashen_wake");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_winters_kill") public static void wintersShatter(GameTestHelper h){killEffect(h,"winters_grasp");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_plague_kill") public static void plagueSpread(GameTestHelper h){killEffect(h,"plague_bearer");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_star_echo") public static void worldEatersEcho(GameTestHelper h){killEffect(h,"world_eaters_echo");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_mirage") public static void mirage(GameTestHelper h){killEffect(h,"mirage");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_bulwark") public static void bulwark(GameTestHelper h){killEffect(h,"bulwark");}
    static void killEffect(GameTestHelper h,String power){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"CanonKill");if(power.equals("winters_grasp"))for(int x=0;x<13;x++)for(int z=0;z<13;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,5,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());var s=LegendaryExpansionProbe.grant(h,p,power);var b=LegendaryExpansionProbe.targetKind(h,4,6,power.equals("winters_grasp")?EntityType.HUSK:EntityType.ZOMBIE);float hp=b.getHealth();if(power.equals("mirage"))b.setTarget(p);
        LegendaryExpansionProbe.kill(h,p,power.equals("world_eaters_echo")?EntityType.WITHER:EntityType.ZOMBIE);
        h.runAfterDelay(2,()->{try{
            switch(power){case "ashen_wake" -> h.assertTrue(b.getHealth()<hp&&b.isOnFire(),"Actual kill fire blast absent");case "winters_grasp" -> {log("winter shatter fixture hp="+hp+"→"+b.getHealth()+" frozen="+b.getTicksFrozen()+" fire="+b.isOnFire());h.assertTrue(b.getHealth()<hp&&b.getTicksFrozen()>0,"Actual kill ice shatter absent");}case "plague_bearer" -> h.assertTrue(b.hasEffect(MobEffects.WITHER)&&b.hasEffect(MobEffects.WEAKNESS),"Actual kill plague spread absent");case "world_eaters_echo" -> h.assertTrue(b.getHealth()<hp-20,"Actual boss kill echo absent");case "mirage" -> h.assertTrue(p.hasEffect(MobEffects.INVISIBILITY)&&p.hasEffect(MobEffects.MOVEMENT_SPEED)&&b.getTarget()==null,"Actual kill mirage absent");case "bulwark" -> h.assertTrue(p.hasEffect(MobEffects.ABSORPTION)&&p.getAbsorptionAmount()>0,"Actual kill golden hearts absent");}
            h.assertTrue(LegendaryExpansionProbe.legend(s).kills()==1,"Secondary derived kill inflated history");log("actual kill power "+power+" enemy HP="+hp+"→"+b.getHealth()+" enemy effects="+b.getActiveEffects()+" holder effects="+p.getActiveEffects());h.succeed();
        }finally{cleanup(b);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_judgment")
    public static void finalJudgmentNonBossOnly(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"JudgmentProbe");LegendaryExpansionProbe.grant(h,p,"final_judgment");var regular=LegendaryExpansionProbe.target(h,7,6);regular.setHealth(200);var boss=EntityType.WITHER.create(h.getLevel());LegendaryExpansionProbe.position(h,boss,9,1,6);boss.setNoAi(true);h.getLevel().addFreshEntity(boss);boss.setHealth(boss.getMaxHealth()*.19f);
        LegendaryExpansionProbe.hit(h,p,regular);LegendaryExpansionProbe.hit(h,p,boss);h.runAfterDelay(2,()->{try{h.assertTrue(!regular.isAlive()&&boss.isAlive(),"Final Judgment did not execute low-health ordinary or improperly executed strong boss");log("actual final judgment executed ordinary under 20%, strong Wither survives "+boss.getHealth());h.succeed();}finally{cleanup(regular,boss);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_dawn")
    public static void secondDawnNativeFatalRescue(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"DawnGrant");var weapon=LegendaryExpansionProbe.grant(h,p,"second_dawn");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=EntityType.SHEEP.create(h.getLevel());LegendaryExpansionProbe.position(h,holder,7,1,6);holder.setNoAi(true);h.getLevel().addFreshEntity(holder);holder.setItemSlot(EquipmentSlot.MAINHAND,weapon);var attacker=LegendaryExpansionProbe.target(h,3,6);
        try{holder.hurt(h.getLevel().damageSources().mobAttack(attacker),1000);h.assertTrue(holder.isAlive()&&holder.hasEffect(MobEffects.REGENERATION)&&holder.hasEffect(MobEffects.DAMAGE_RESISTANCE),"Actual dawn rescue/status absent");LegendaryExpansionProbe.near(h,holder.getHealth(),holder.getMaxHealth()*.5,"Dawn half-health rescue");holder.invulnerableTime=0;holder.hurt(h.getLevel().damageSources().mobAttack(attacker),1000);h.assertTrue(!holder.isAlive(),"Dawn cooldown ignored");log("actual second dawn half health, regen/resistance, immediate second fatal not prevented");h.succeed();}finally{cleanup(holder,attacker);p.remove(Entity.RemovalReason.DISCARDED);}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_absolute") public static void absoluteSeverance(GameTestHelper h){absorption(h,"absolute_severance");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_aegis_shatter") public static void aegisShatter(GameTestHelper h){absorption(h,"aegis_shatter");}
    static void absorption(GameTestHelper h,String power){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"DefenseBreaker");LegendaryExpansionProbe.grant(h,p,power);var target=LegendaryExpansionProbe.target(h,7,6);target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(40);target.setAbsorptionAmount(40);LegendaryExpansionProbe.near(h,target.getAbsorptionAmount(),40,"Real absorption pool");if(power.equals("absolute_severance")){target.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100,3));target.getAttribute(Attributes.ARMOR).setBaseValue(80);}
        float hp=target.getHealth();target.hurt(h.getLevel().damageSources().playerAttack(p),5f);h.runAfterDelay(2,()->{try{LegendaryExpansionProbe.near(h,hp-target.getHealth(),5,"Actual bypass absorption/defense health damage");if(power.equals("aegis_shatter"))LegendaryExpansionProbe.near(h,target.getAbsorptionAmount(),0,"Actual shatter clears remaining pool");log("actual "+power+" health spent="+(hp-target.getHealth())+" remaining absorption="+target.getAbsorptionAmount());h.succeed();}finally{cleanup(target);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_spirit")
    public static void spiritBaneTripleOnUndead(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"SpiritProbe");var c=LegendaryExpansionProbe.target(h,7,6);var a=LegendaryExpansionProbe.target(h,8,6);c.getAttribute(Attributes.ARMOR).setBaseValue(0);a.getAttribute(Attributes.ARMOR).setBaseValue(0);float before=LegendaryExpansionProbe.hit(h,p,c);LegendaryExpansionProbe.grant(h,p,"spirit_bane");float after=LegendaryExpansionProbe.hit(h,p,a);try{LegendaryExpansionProbe.near(h,after,before*3,"Actual spirit bane undead damage tripled");log("actual spirit bane control="+before+" empowered="+after);h.succeed();}finally{cleanup(c,a);p.remove(Entity.RemovalReason.DISCARDED);}
    }
    static void fund(LivingEntity e,double current){try{
        var attr=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes");for(String key:new String[]{"MAX_MAGICULE","MAX_AURA"}){@SuppressWarnings("unchecked") var v=(net.minecraft.core.Holder<Attribute>)attr.getField(key).get(null);e.getAttribute(v).setBaseValue(1000000d);}var st=Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class).invoke(null,e);var api=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");for(String key:new String[]{"setEP","setMagicule","setAura"})api.getMethod(key,double.class).invoke(st,current);api.getMethod("markDirty").invoke(st);
    }catch(ReflectiveOperationException ex){throw new IllegalStateException("Actual native energy fixture",ex);}}
    static double magic(LivingEntity e){return TensuraBridge.getMagicules(e).orElseThrow();}
    static void zeroRegen(GameTestHelper h,LivingEntity e){try{var attrs=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes");@SuppressWarnings("unchecked") var a=(net.minecraft.core.Holder<Attribute>)attrs.getField("MAGICULE_REGENERATION_MULTIPLIER").get(null);e.getAttribute(a).setBaseValue(0);LegendaryExpansionProbe.near(h,e.getAttributeValue(a),0,"Actual native regen multiplier controlled");}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_feedback")
    public static void nativeMagiculeFeedbackConserves(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"FeedbackProbe");LegendaryExpansionProbe.grant(h,p,"magicule_feedback");var victim=LegendaryExpansionProbe.target(h,7,6);var normalControl=LegendaryExpansionProbe.target(h,2,2);var zeroControl=LegendaryExpansionProbe.target(h,2,8);fund(p,100);fund(victim,10000);fund(normalControl,10000);fund(zeroControl,10000);zeroRegen(h,p);zeroRegen(h,victim);zeroRegen(h,zeroControl);double p0=magic(p),v0=magic(victim),normalBefore=magic(normalControl),zeroBefore=magic(zeroControl),cap=TensuraBridge.getMaxMagicules(p).orElseThrow();float[] post={Float.NaN};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> watch=e->{if(e.getEntity()==victim&&e.getSource().getEntity()==p)post[0]=e.getNewDamage();};var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class,watch);float hit;
        try{hit=LegendaryExpansionProbe.hit(h,p,victim);}finally{bus.unregister(watch);}
        h.runAfterDelay(2,()->{try{double actualP=magic(p),actualV=magic(victim),gained=actualP-p0,lost=v0-actualV,normalDelta=magic(normalControl)-normalBefore,zeroDelta=magic(zeroControl)-zeroBefore;log("feedback raw native pools holder="+p0+"→"+actualP+" cap="+cap+" victim="+v0+"→"+actualV+" actual health hit="+hit+" actual Post="+post[0]+" independent normal regen control delta="+normalDelta+" zero-regen control delta="+zeroDelta);LegendaryExpansionProbe.near(h,zeroDelta,0,"Controlled native target had no separate regen");h.assertTrue(gained>0&&lost>0,"No actual native energy siphon");LegendaryExpansionProbe.near(h,gained,lost,"Actual energy transfer conservation with native regen zero");h.assertTrue(Float.isFinite(post[0])&&post[0]>0,"Native attack Post was not observed");LegendaryExpansionProbe.near(h,gained,Math.min(Math.min(v0,Math.max(0,cap-p0)),Math.max(250d,post[0]*100d)),"Actual cap-aware feedback transfer amount");log("actual magicule feedback moved "+gained+" native energy victim→holder, no secondary pool");h.succeed();}finally{cleanup(victim,normalControl,zeroControl);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_mirror")
    public static void mirrorActualProjectileReflection(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var l=h.getLevel();var p=LegendaryExpansionProbe.player(h,"MirrorGrant");var weapon=LegendaryExpansionProbe.grant(h,p,"mirror_reflection");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=EntityType.SHEEP.create(l);LegendaryExpansionProbe.position(h,holder,7,1,6);holder.setNoAi(true);l.addFreshEntity(holder);holder.setItemSlot(EquipmentSlot.MAINHAND,weapon);var shooter=LegendaryExpansionProbe.target(h,3,6);var arrow=EntityType.ARROW.create(l);arrow.setOwner(shooter);LegendaryExpansionProbe.position(h,arrow,6,1,6);l.addFreshEntity(arrow);float hp=holder.getHealth(),targetHp=shooter.getHealth();holder.hurt(l.damageSources().arrow(arrow,shooter),3f);
        h.runAfterDelay(2,()->{try{LegendaryExpansionProbe.near(h,holder.getHealth(),hp,"Actual reflected projectile should do zero holder health damage");h.assertTrue(shooter.getHealth()<targetHp,"Actual doubled reflected magic damage absent");log("actual projectile reflection holder unchanged, shooter delta="+(targetHp-shooter.getHealth()));h.succeed();}finally{cleanup(holder,shooter,arrow);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_shadow")
    public static void shadowStepActualMovement(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"ShadowGrant");var weapon=LegendaryExpansionProbe.grant(h,p,"shadow_step");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=EntityType.SHEEP.create(h.getLevel());LegendaryExpansionProbe.position(h,holder,4,1,6);holder.setNoAi(true);h.getLevel().addFreshEntity(holder);holder.setItemSlot(EquipmentSlot.MAINHAND,weapon);var target=LegendaryExpansionProbe.target(h,7,6);sky(h,holder,target);holder.setShiftKeyDown(true);var before=holder.position();holder.hurtMarked=false;target.hurt(h.getLevel().damageSources().mobAttack(holder),4f);
        h.runAfterDelay(2,()->{try{h.assertTrue(holder.position().distanceTo(before)>1.0&&holder.distanceTo(target)<4,"Actual safe shadow-step move absent");log("actual shadow step moved holder "+before+"→"+holder.position());h.succeed();}finally{cleanup(holder,target);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_ambition") public static void demonLordsAmbition(GameTestHelper h){held(h,"demon_lords_ambition");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_seeing") public static void allSeeing(GameTestHelper h){held(h,"all_seeing");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_banner") public static void warlordsBanner(GameTestHelper h){held(h,"warlords_banner");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_tempo") public static void bloodTempo(GameTestHelper h){held(h,"blood_tempo");}
    @GameTest(template="floor",timeoutTicks=120,batch="canon_predator") public static void predatorsGluttony(GameTestHelper h){held(h,"predators_gluttony");}
    static void held(GameTestHelper h,String power){
        if(!enabled()){h.succeed();return;}var l=h.getLevel();var p=LegendaryExpansionProbe.player(h,"CanonHeldGrant");var weapon=LegendaryExpansionProbe.grant(h,p,power);p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=EntityType.SHEEP.create(l);LegendaryExpansionProbe.position(h,holder,6,1,6);holder.setNoAi(true);holder.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);holder.setHealth(1000);l.addFreshEntity(holder);holder.setItemSlot(EquipmentSlot.MAINHAND,weapon);var enemy=LegendaryExpansionProbe.target(h,3,6);var ally=EntityType.WOLF.create(l);LegendaryExpansionProbe.position(h,ally,7,1,6);ally.setTame(true,false);ally.setOwnerUUID(holder.getUUID());ally.setNoAi(true);l.addFreshEntity(ally);var prey=LegendaryExpansionProbe.target(h,8,6);
        if(power.equals("blood_tempo")||power.equals("predators_gluttony")){prey.setHealth(.1f);prey.hurt(l.damageSources().mobAttack(holder),20f);h.assertTrue(!prey.isAlive(),"Actual held kill fixture failed");}
        h.runAfterDelay(22,()->{try{switch(power){
            case "demon_lords_ambition" -> h.assertTrue(enemy.hasEffect(MobEffects.WEAKNESS)&&enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Native ambition nearby weaker enemy debuff absent");
            case "all_seeing" -> h.assertTrue(holder.hasEffect(MobEffects.NIGHT_VISION)&&enemy.hasEffect(MobEffects.GLOWING),"Native all-seeing vision/glow absent");
            case "warlords_banner" -> h.assertTrue(ally.hasEffect(MobEffects.DAMAGE_BOOST)&&ally.hasEffect(MobEffects.DAMAGE_RESISTANCE)&&ally.hasEffect(MobEffects.REGENERATION)&&!enemy.hasEffect(MobEffects.DAMAGE_BOOST),"Native banner ally buffs/hostile exclusion absent");
            case "blood_tempo" -> h.assertTrue(holder.hasEffect(MobEffects.DAMAGE_BOOST)&&holder.hasEffect(MobEffects.DIG_SPEED)&&holder.hasEffect(MobEffects.MOVEMENT_SPEED),"Native blood-tempo kill stack buffs absent");
            case "predators_gluttony" -> {String aspect=holder.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString("hearthwright_predator_aspect");h.assertTrue(aspect.equals("spirit")&&holder.hasEffect(MobEffects.DAMAGE_RESISTANCE)&&holder.hasEffect(MobEffects.NIGHT_VISION),"Native undead aspect/buffs absent");var record=WeaponLegendRegistry.get(l).get(LegendaryExpansionProbe.legend(holder.getMainHandItem()).legendId()).orElseThrow();var restored=ItemStack.parseOptional(l.registryAccess(),record.itemSnapshot());h.assertTrue(restored.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString("hearthwright_predator_aspect").equals("spirit"),"Predator aspect missing from recovery snapshot");}
        }log("actual held "+power+" holder effects="+holder.getActiveEffects()+" enemy="+enemy.getActiveEffects()+" ally="+ally.getActiveEffects());h.succeed();}finally{cleanup(holder,enemy,ally,prey);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
    @GameTest(template="floor",timeoutTicks=120,batch="canon_oath")
    public static void eternalOathActualCompanionHealEnergy(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var l=h.getLevel();var p=LegendaryExpansionProbe.player(h,"OathProbe");LegendaryExpansionProbe.grant(h,p,"eternal_oath");var ally=EntityType.WOLF.create(l);LegendaryExpansionProbe.position(h,ally,7,1,6);ally.setTame(true,false);ally.setOwnerUUID(p.getUUID());ally.setNoAi(true);l.addFreshEntity(ally);ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);ally.setHealth(5);fund(ally,100);var prey=LegendaryExpansionProbe.target(h,8,6);fund(prey,10000);double energy=magic(ally);prey.setHealth(.1f);prey.hurt(l.damageSources().playerAttack(p),20f);
        h.runAfterDelay(2,()->{try{h.assertTrue(ally.getHealth()>=25&&magic(ally)>energy,"Actual oath companion heal/native magicule sharing absent");log("actual eternal oath ally HP 5→"+ally.getHealth()+" native energy "+energy+"→"+magic(ally));h.succeed();}finally{cleanup(ally,prey);p.remove(Entity.RemovalReason.DISCARDED);}});
    }
}
