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
    private static void need(boolean b,String m){if(!b)throw new AssertionError(m);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("hearthwright.her.summon.fixture"))return;
        var root=Commands.literal("hersummoncombatfixture").requires(s->s.hasPermission(2));
        for(String name:List.of("start","ranged","heal","finish","legendary","master")){
            root.then(Commands.literal(name).executes(c->{
                try{String value=action(c.getSource().getPlayerOrException(),name);c.getSource().sendSuccess(()->Component.literal(value),false);return 1;}
                catch(Throwable t){t.printStackTrace();c.getSource().sendFailure(Component.literal("FAIL Her Summon combat "+t));return 0;}
            }));
        }
        event.getDispatcher().register(root);
    }
    private static String action(ServerPlayer p,String step){
        ServerLevel level=p.serverLevel();HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        need(s.phase()==Phase.MANIFESTED&&s.owns(p.getUUID()),"bound actor");
        var actor=(VillagerEntityMCA)level.getEntity(s.actor());need(actor!=null,"actual loaded actor");
        if(step.equals("start")){
            actor.setNoAi(false);actor.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));actor.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            // Deterministic four kinds in the disposable CI world; real production tick performs each native action.
            data.change(new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.SPRAY),1,durability(EarthItem.SPRAY),false,false));
            generation=s.generation();var ex=TensuraStorages.getExistenceFrom(actor);need(ex!=null&&ex.getMagicule()>=3000,"native magicules");
            mana=ex.getMagicule();
            p.setHealth(p.getMaxHealth());actor.setHealth(actor.getMaxHealth());
            Vec3 a=actor.position();Zombie target=EntityType.ZOMBIE.create(level);need(target!=null,"native zombie");
            target.setPos(a.x,a.y,a.z+7);target.setNoAi(true);target.setPersistenceRequired();
            var max=target.getAttribute(Attributes.MAX_HEALTH);max.setBaseValue(4000);target.setHealth(target.getMaxHealth());
            need(level.addFreshEntity(target),"target add");targetId=target.getUUID();
            var neutral=EntityType.COW.create(level);need(neutral!=null,"neutral cow");neutral.setPos(a.x+.8,a.y,a.z+4);neutral.setNoAi(true);need(level.addFreshEntity(neutral),"neutral add");neutralId=neutral.getUUID();neutralHp=neutral.getHealth();
            p.teleportTo(a.x+7,a.y+1.0,a.z+2.5);p.lookAt(EntityAnchorArgument.Anchor.EYES,a.add(0,1.1,3.5));
            target.hurt(p.damageSources().playerAttack(p),1);hp=target.getHealth();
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
        if(step.equals("heal")){
            if(target!=null)target.discard();
            // Exercise the real native effect at its later tier without waiting for numerous random returns in CI.
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.BANDAGE),3,durability(EarthItem.BANDAGE),false,false);data.change(next);HerSummonNative.applyAppearance(actor,next);
            p.teleportTo(actor.getX()+2.0,actor.getY(),actor.getZ()-2.0);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.getEyePosition());
            p.setHealth(2);healingStart=p.getHealth();return "STARTED healing";
        }
        if(step.equals("finish")){
            need(s.generation()==generation&&s.tier()==3&&s.uses()<durability(EarthItem.BANDAGE)&&s.uses()>0,"bandage native durability");
            need(p.getHealth()>healingStart&&p.isAlive(),"native healing effect");
            boolean gear=actor.getMainHandItem().is(Items.IRON_SWORD);
            for(int i=0;i<actor.getInventory().getContainerSize();i++)gear|=actor.getInventory().getItem(i).is(Items.IRON_SWORD);
            need(gear,"local gear retained via native inventory");
            return "PASS Her Summon bandage, native durability, local gear intact";
        }
        if(step.equals("legendary")){
            State next=new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(),5,0,false,false);
            // Set pre-gate fixture then give a real tagged sword through the native inventory.
            data.change(next);HerSummonNative.applyAppearance(actor,next);
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tensura","hihiirokane_sword"));
            need(item!=Items.AIR,"native legendary sword registered");actor.getInventory().setItem(1,new ItemStack(item));
            return "STARTED legendary gate";
        }
        need(s.mastered()&&s.supplies().equals(ORDER)&&s.appearance()==6,"native legendary gate unlock");
        need(actor.getVillagerBrain().getPersonality()==net.conczin.mca.entity.ai.relationship.Personality.UPBEAT,"native upbeat progression");
        need(actor.getSkin().equals(HerSummonModels.skin(6)),"native max appearance marker");
        need(data.change(stay(s,p.getUUID()))&&data.state().permanent(),"owner permanent stay");
        need(!HerSummonNative.dismiss(p),"permanent stay protects manual dismissal");
        return "PASS Her Summon legendary gate, final native personality and permanent stay";
    }
}
