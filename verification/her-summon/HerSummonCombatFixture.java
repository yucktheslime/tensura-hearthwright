package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HerSummonCombatFixture {
    private static UUID targetId,neutralId;
    private static float hp,neutralHp,healingStart;
    private static double mana;
    private static long generation;
    private static ItemStack heldLegend=ItemStack.EMPTY;
    private static int heldSlot=-1;
    private static void need(boolean b,String m){if(!b)throw new AssertionError(m);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("hearthwright.her.summon.fixture"))return;
        var root=Commands.literal("hersummoncombatfixture").requires(s->s.hasPermission(2));
        for(String name:List.of("bladetrigger","manatrigger","melee","meleecheck","start","ranged","mouse","mousecheck","lighter","lightercheck","heal","finish","pharmacy","pharmacycheck","coil","coilcheck","tonic","toniccheck","legendary","master","blade","bladecheck","mana","manacheck")){
            root.then(Commands.literal(name).executes(c->{
                try{String value=action(c.getSource().getPlayerOrException(),name);c.getSource().sendSuccess(()->Component.literal(value),false);return 1;}
                catch(Throwable t){t.printStackTrace();c.getSource().sendFailure(Component.literal("FAIL Her Summon combat "+t));return 0;}
            }));
        }
        event.getDispatcher().register(root);
    }
    private static void resetTransientCombat(VillagerEntityMCA actor){
        try{var f=HerSummonCombat.class.getDeclaredField("ACTIVE");f.setAccessible(true);((Map<?,?>)f.get(null)).remove(actor);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static boolean hasThreat(VillagerEntityMCA actor){
        try{
            var f=HerSummonCombat.class.getDeclaredField("ACTIVE");f.setAccessible(true);
            Object c=((Map<?,?>)f.get(null)).get(actor);if(c==null)return false;
            var threat=c.getClass().getDeclaredField("threat");threat.setAccessible(true);return threat.get(c)!=null;
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void alert(ServerPlayer p,VillagerEntityMCA actor,LivingEntity enemy){
        // Prior spell may leave native i-frames. Reset only the disposable target's
        // damage timer, then exercise a real owner attack event or incoming hostile hit.
        enemy.invulnerableTime=0;enemy.hurt(p.damageSources().playerAttack(p),1);
        if(!hasThreat(actor)){
            actor.invulnerableTime=0;
            actor.hurt(enemy.damageSources().mobAttack(enemy),20);
            actor.setHealth(actor.getMaxHealth());actor.invulnerableTime=0;
        }
        need(hasThreat(actor),"real native combat event failed to establish threat actor="+actor.position()+" target="+enemy.position()+" owner="+p.position()+" lineOfSight="+actor.getSensing().hasLineOfSight(enemy));
    }
    private static void centerActor(VillagerEntityMCA actor){
        actor.getNavigation().stop();actor.setDeltaMovement(Vec3.ZERO);actor.teleportTo(.5,100,.5);
    }
    private static void centerPair(VillagerEntityMCA actor,LivingEntity enemy,double gap){
        centerActor(actor);enemy.setDeltaMovement(Vec3.ZERO);enemy.teleportTo(.5,100,.5+gap);
        actor.lookAt(enemy,180,180);
    }
    private static void frame(ServerPlayer p,VillagerEntityMCA actor,LivingEntity target,double distance){
        Vec3 a=actor.position(),b=target.position();Vec3 center=a.add(b).scale(.5);
        Vec3 along=b.subtract(a).multiply(1,0,1).normalize();
        if(along.lengthSqr()<.01)along=new Vec3(0,0,1);
        Vec3 side=new Vec3(along.z,0,-along.x);
        Vec3 cam=center.add(side.scale(distance)).add(along.scale(.45)).add(0,.55,0);
        p.teleportTo(cam.x,cam.y,cam.z);
        p.lookAt(EntityAnchorArgument.Anchor.EYES,center.add(0,1.1,0));
    }
    private static String action(ServerPlayer p,String step){
        ServerLevel level=p.serverLevel();HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        need(s.phase()==Phase.MANIFESTED&&s.owns(p.getUUID()),"bound actor");
        var actor=(VillagerEntityMCA)level.getEntity(s.actor());need(actor!=null,"actual loaded actor");
        if(step.equals("melee")){
            // Exhausted single utility makes the real production AI choose normal melee.
            // Keep the disposable test inside the first 100 ticks, before random return polling.
            actor.tickCount=1;actor.setNoAi(false);centerActor(actor);
            data.change(new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(),1,0,false,false));
            actor.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            Vec3 a=actor.position();Zombie enemy=EntityType.HUSK.create(level);
            need(enemy!=null,"native melee hostile");
            enemy.setPos(a.x,a.y,a.z+1.65);enemy.setNoAi(false);enemy.setPersistenceRequired();
            enemy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3);
            enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000);enemy.setHealth(enemy.getMaxHealth());
            need(level.addFreshEntity(enemy),"native melee hostile spawn");enemy.setTarget(actor);
            targetId=enemy.getUUID();generation=s.generation();
            actor.lookAt(enemy,180,180);
            frame(p,actor,enemy,4.6);
            alert(p,actor,enemy);hp=enemy.getHealth();
            return "STARTED Her Summon native melee";
        }
        if(step.equals("meleecheck")){
            var enemy=(Zombie)level.getEntity(targetId);
            need(enemy!=null&&enemy.isAlive()&&enemy.getHealth()<hp,"real AI melee damage "+(enemy==null?"missing":enemy.getHealth())+" from "+hp);
            need(actor.getMainHandItem().is(Items.IRON_SWORD),"native equipped sword preserved");
            need(s.generation()==generation&&s.uses()==0,"melee has not consumed or advanced utility");
            dev.yucktheslime.tensurahearthwright.compat.McaBridge.clearAttackTargetIfMatches(actor,targetId);
            enemy.discard();targetId=null;
            resetTransientCombat(actor);
            data.change(new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.SPRAY),1,durability(EarthItem.SPRAY),false,false));
            return "PASS Her Summon native melee";
        }
        if(step.equals("start")){
            centerActor(actor);resetTransientCombat(actor);actor.setNoAi(false);actor.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));actor.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            // Deterministic four kinds in the disposable CI world; real production tick performs each native action.
            data.change(new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.SPRAY),1,durability(EarthItem.SPRAY),false,false));
            generation=s.generation();var ex=TensuraStorages.getExistenceFrom(actor);need(ex!=null&&ex.getMagicule()>=3000,"native magicules");
            mana=ex.getMagicule();
            need(io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(actor)>=500000,"native EP floor");
            p.setHealth(p.getMaxHealth());actor.setHealth(actor.getMaxHealth());
            Vec3 a=actor.position();Zombie target=EntityType.HUSK.create(level);need(target!=null,"native zombie");
            target.setPos(a.x,a.y,a.z+7);target.setNoAi(true);target.setPersistenceRequired();
            var max=target.getAttribute(Attributes.MAX_HEALTH);max.setBaseValue(4000);target.setHealth(target.getMaxHealth());
            need(level.addFreshEntity(target),"target add");targetId=target.getUUID();
            // Real hostile hit versus native EP protection; comparable EP must still threaten Jinkyung.
            var targetMagic=target.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
            var targetAura=target.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_AURA);
            need(targetMagic!=null&&targetAura!=null,"target native EP attributes");
            double oldMagic=targetMagic.getBaseValue(),oldAura=targetAura.getBaseValue();
            targetMagic.setBaseValue(1000);targetAura.setBaseValue(100);
            float before=actor.getHealth();actor.hurt(target.damageSources().mobAttack(target),20);float weak=before-actor.getHealth();
            actor.invulnerableTime=0;targetMagic.setBaseValue(400000);targetAura.setBaseValue(100000);
            before=actor.getHealth();actor.hurt(target.damageSources().mobAttack(target),20);float equal=before-actor.getHealth();
            need(weak<=2.0f&&equal>weak,"actual EP durability weak="+weak+" comparable="+equal);
            targetMagic.setBaseValue(oldMagic);targetAura.setBaseValue(oldAura);actor.setHealth(actor.getMaxHealth());actor.invulnerableTime=0;
            System.out.println("HER_SUMMON EP resistance weak="+weak+" comparable="+equal);

            var neutral=EntityType.COW.create(level);need(neutral!=null,"neutral cow");neutral.setPos(a.x+.8,a.y,a.z+4);neutral.setNoAi(true);need(level.addFreshEntity(neutral),"neutral add");neutralId=neutral.getUUID();neutralHp=neutral.getHealth();
            frame(p,actor,target,8.4);
            alert(p,actor,target);hp=target.getHealth();
            return "STARTED Her Summon spray real combat";
        }
        var target=(Zombie)level.getEntity(targetId);var neutral=(LivingEntity)level.getEntity(neutralId);
        if(step.equals("ranged")){
            need(s.generation()==generation&&s.tier()==1&&s.uses()<durability(EarthItem.SPRAY)&&s.uses()>0,"finite spray durability "+s.uses());
            need(target!=null&&target.getHealth()<hp&&target.isAlive(),"real native damage on durable hostile");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"neutral bystander spared");
            need(TensuraStorages.getExistenceFrom(actor).getMagicule()<mana,"native magicule debit");
            return "PASS Her Summon spray native damage, durability, neutral preserved";
        }
        if(step.equals("mouse")){
            need(target!=null&&target.isAlive(),"native target persists");
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.BATTERY_MOUSE),2,durability(EarthItem.BATTERY_MOUSE),false,false);
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            resetTransientCombat(actor);centerPair(actor,target,7);frame(p,actor,target,8.4);alert(p,actor,target);hp=target.getHealth();return "STARTED battery mouse";
        }
        if(step.equals("mousecheck")){
            need(s.tier()==2&&s.uses()<durability(EarthItem.BATTERY_MOUSE)&&s.uses()>0,"battery mouse durability stage="+s.tier()+" uses="+s.uses()+" validThreat="+hasThreat(actor)+" distance="+actor.distanceTo(target)+" los="+actor.getSensing().hasLineOfSight(target)+" mana="+TensuraStorages.getExistenceFrom(actor).getMagicule());
            need(target!=null&&target.getHealth()<hp&&target.isAlive(),"battery mouse real native damage");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"battery mouse neutral bystander spared");
            need(actor.getVillagerBrain().getPersonality()==net.conczin.mca.entity.ai.relationship.Personality.INTROVERTED,"native introverted progression");
            return "PASS Her Summon battery mouse lightning, stage 2 personality";
        }
        if(step.equals("lighter")){
            need(target!=null&&target.isAlive(),"native target persists after lightning");
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.LIGHTER),ORDER.indexOf(EarthItem.LIGHTER)+1,durability(EarthItem.LIGHTER),false,false);
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            resetTransientCombat(actor);centerPair(actor,target,7);frame(p,actor,target,8.4);alert(p,actor,target);hp=target.getHealth();return "STARTED lighter";
        }
        if(step.equals("lightercheck")){
            need(s.tier()==ORDER.indexOf(EarthItem.LIGHTER)+1&&s.uses()<durability(EarthItem.LIGHTER)&&s.uses()>0,"lighter durability");
            need(target!=null&&target.getHealth()<hp&&target.isAlive(),"lighter real native damage");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"lighter neutral bystander spared");
            return "PASS Her Summon lighter native damage";
        }
        if(step.equals("heal")){
            if(target!=null)target.discard();
            resetTransientCombat(actor);centerActor(actor);
            // Exercise the real native effect at its later tier without waiting for numerous random returns in CI.
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.BANDAGE),ORDER.indexOf(EarthItem.BANDAGE)+1,durability(EarthItem.BANDAGE),false,false);data.change(next);HerSummonNative.applyAppearance(actor,next);
            p.teleportTo(actor.getX()+2.0,actor.getY(),actor.getZ()-2.0);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.getEyePosition());
            p.setHealth(2);healingStart=p.getHealth();return "STARTED healing";
        }
        if(step.equals("finish")){
            need(s.generation()==generation&&s.tier()==ORDER.indexOf(EarthItem.BANDAGE)+1&&s.uses()<durability(EarthItem.BANDAGE)&&s.uses()>0,"bandage native durability");
            need(p.getHealth()>healingStart&&p.isAlive(),"native healing effect");
            boolean gear=actor.getMainHandItem().is(Items.IRON_SWORD);
            for(int i=0;i<actor.getInventory().getContainerSize();i++)gear|=actor.getInventory().getItem(i).is(Items.IRON_SWORD);
            need(gear,"local gear retained via native inventory");
            p.teleportTo(actor.getX()+2.6,actor.getY()+.15,actor.getZ()-3.8);actor.lookAt(p,180,180);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.position().add(0,1.15,0));return "PASS Her Summon bandage, native durability, local gear intact";
        }
        if(step.equals("pharmacy")){
            resetTransientCombat(actor);centerActor(actor);
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.PHARMACY_KIT),ORDER.indexOf(EarthItem.PHARMACY_KIT)+1,durability(EarthItem.PHARMACY_KIT),false,false);
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            p.teleportTo(actor.getX()+3.7,actor.getY(),actor.getZ()-3.0);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.position().add(0,1.15,0));
            p.setHealth(2);healingStart=p.getHealth();return "STARTED pharmacy";
        }
        if(step.equals("pharmacycheck")){
            need(s.tier()==ORDER.indexOf(EarthItem.PHARMACY_KIT)+1&&s.uses()<durability(EarthItem.PHARMACY_KIT)&&s.uses()>0,"pharmacy durability");
            need(p.getHealth()>healingStart&&p.isAlive(),"pharmacy native healing");
            return "PASS Her Summon pharmacy native health";
        }
        if(step.equals("coil")||step.equals("tonic")){
            boolean coil=step.equals("coil");if(target!=null)target.discard();
            resetTransientCombat(actor);centerActor(actor);
            EarthItem utility=coil?EarthItem.MOSQUITO_COIL:EarthItem.ENERGY_TONIC;
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(utility),ORDER.indexOf(utility)+1,durability(utility),false,false);
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            Vec3 a=actor.position();Zombie nextTarget=EntityType.HUSK.create(level);need(nextTarget!=null,"canon utility native target");
            nextTarget.setPos(a.x,a.y,a.z+6);nextTarget.setNoAi(true);nextTarget.setPersistenceRequired();
            nextTarget.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000);nextTarget.setHealth(nextTarget.getMaxHealth());
            need(level.addFreshEntity(nextTarget),"canon utility target spawn");targetId=nextTarget.getUUID();
            frame(p,actor,nextTarget,7.5);
            alert(p,actor,nextTarget);hp=nextTarget.getHealth();mana=TensuraStorages.getExistenceFrom(actor).getMagicule();
            return coil?"STARTED mosquito coil":"STARTED energy tonic";
        }
        if(step.equals("coilcheck")||step.equals("toniccheck")){
            boolean coil=step.equals("coilcheck");EarthItem item=coil?EarthItem.MOSQUITO_COIL:EarthItem.ENERGY_TONIC;
            need(s.tier()==ORDER.indexOf(item)+1&&s.uses()<durability(item)&&s.uses()>0,"new utility finite durability stage="+s.tier()+" uses="+s.uses()+" expected="+durability(item));
            need(target!=null&&target.isAlive()&&target.getHealth()<hp,"actual new utility damage");
            need(TensuraStorages.getExistenceFrom(actor).getMagicule()<mana,"new utility magicule cost");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"neutral preserved");
            if(!coil)need(actor.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING),"native tonic aerial safety and boost");
            return coil?"PASS Her Summon Mosquito Terror Field":"PASS Her Summon energy tonic";
        }
        if(step.equals("legendary")){
            var legacy=new net.minecraft.nbt.CompoundTag();
            legacy.putString("Phase","MANIFESTED");legacy.putUUID("Owner",s.owner());legacy.putUUID("Actor",s.actor());legacy.putLong("Generation",s.generation());
            legacy.putInt("ProgressionSchema",2);legacy.putInt("Tier",7);legacy.putInt("Uses",0);legacy.putBoolean("Legendary",true);legacy.putBoolean("Permanent",true);
            var oldItems=new net.minecraft.nbt.ListTag();ORDER.subList(0,6).forEach(i->oldItems.add(net.minecraft.nbt.StringTag.valueOf(i.name())));legacy.put("Supplies",oldItems);
            State upgraded=HerSummonSavedData.load(legacy,level.registryAccess()).state();
            need(upgraded.mastered()&&upgraded.permanent()&&upgraded.actor().equals(s.actor())&&upgraded.owner().equals(s.owner())&&upgraded.generation()==s.generation(),"native schema 2 mastery migration");
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(),ORDER.size(),0,false,false);
            // Set pre-gate fixture then give a real tagged sword through the native inventory.
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tensura","hihiirokane_sword"));
            need(item!=Items.AIR,"native legendary sword registered");actor.getInventory().setItem(1,new ItemStack(item));
            return "STARTED legendary gate";
        }
        if(step.equals("blade")||step.equals("mana")){
            need(s.mastered(),"learned move mastery");
            boolean blade=step.equals("blade");
            if(target!=null)target.discard();
            if(blade){
                boolean found=actor.getMainHandItem().is(HerSummonNative.LEGENDARY_SWORDS)||actor.getOffhandItem().is(HerSummonNative.LEGENDARY_SWORDS);
                for(int i=0;i<actor.getInventory().getContainerSize();i++)found|=actor.getInventory().getItem(i).is(HerSummonNative.LEGENDARY_SWORDS);
                need(found,"actual gifted legendary sword remains available before cast");
            }else{
                // The sword lives in his bag and the hand only shows it, so "without the sword" means out of both.
                heldSlot=-1;for(int i=0;i<actor.getInventory().getContainerSize();i++)if(actor.getInventory().getItem(i).is(HerSummonNative.LEGENDARY_SWORDS))heldSlot=i;
                need(heldSlot>=0,"actual gifted sword still in his inventory after the cast");
                heldLegend=actor.getInventory().getItem(heldSlot);actor.getInventory().setItem(heldSlot,ItemStack.EMPTY);actor.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            }
            // Recreate the transient combat cache as a native actor reload would; no production test seam.
            resetTransientCombat(actor);centerActor(actor);
            p.setHealth(p.getMaxHealth());actor.setHealth(actor.getMaxHealth());
            Vec3 a=actor.position();Zombie next=EntityType.HUSK.create(level);need(next!=null,"learned native target");
            next.setPos(a.x,a.y,a.z+(blade?7:3));next.setNoAi(true);next.setPersistenceRequired();
            next.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);next.setHealth(next.getMaxHealth());
            need(level.addFreshEntity(next),"learned target spawn");targetId=next.getUUID();
            frame(p,actor,next,blade?8.4:5.8);
            return blade?"READY Magical Blade":"READY direct mana strike";
        }
        if(step.equals("bladetrigger")||step.equals("manatrigger")){
            boolean blade=step.equals("bladetrigger");
            need(target!=null&&target.isAlive()&&actor.getSensing().hasLineOfSight(target),"learned target loaded and visible");
            // Wait for the real native entity positions to settle before notifying defender AI.
            alert(p,actor,target);hp=target.getHealth();
            mana=TensuraStorages.getExistenceFrom(actor).getMagicule();
            return blade?"STARTED Magical Blade":"STARTED direct mana strike";
        }
        if(step.equals("bladecheck")||step.equals("manacheck")){
            boolean blade=step.equals("bladecheck");
            need(target!=null&&target.isAlive()&&target.getHealth()<hp,"actual learned native damage target="+(target==null?"missing":target.getHealth())+" before="+hp+" weapon="+actor.getMainHandItem()+" threat="+hasThreat(actor));
            need(TensuraStorages.getExistenceFrom(actor).getMagicule()<mana,"native learned mana cost");
            need(s.mastered()&&s.supplies().equals(ORDER)&&s.uses()==0,"learned moves preserve mastered Earth items");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"neutral untouched by learned ability");
            if(blade)need(actor.getMainHandItem().is(HerSummonNative.LEGENDARY_SWORDS),"gifted sword used in real cast");
            else {
                if(!heldLegend.isEmpty()){var old=actor.getMainHandItem();need(old.isEmpty(),"native mana cast did not manufacture gear");actor.getInventory().setItem(heldSlot,heldLegend);actor.setItemSlot(EquipmentSlot.MAINHAND,heldLegend);heldLegend=ItemStack.EMPTY;}
            }
            return blade?"PASS Her Summon Magical Blade":"PASS Her Summon direct mana strike";
        }
        need(s.mastered()&&s.supplies().equals(ORDER)&&s.appearance()==MAX_TIER,"native legendary gate unlock");
        need(actor.getVillagerBrain().getPersonality()==net.conczin.mca.entity.ai.relationship.Personality.UPBEAT,"native upbeat progression");
        need(io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(actor)>=5000000,"native max 5M EP");
        need(actor.getSkin().equals(HerSummonModels.skin(MAX_TIER)),"native max appearance marker");
        need(data.change(stay(s,p.getUUID()))&&data.state().permanent(),"owner permanent stay");
        need(!HerSummonNative.dismiss(p),"permanent stay protects manual dismissal");
        p.teleportTo(actor.getX()+2.6,actor.getY()+.15,actor.getZ()-3.8);actor.lookAt(p,180,180);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.position().add(0,1.15,0));return "PASS Her Summon legendary gate, final native personality and permanent stay";
    }
}
