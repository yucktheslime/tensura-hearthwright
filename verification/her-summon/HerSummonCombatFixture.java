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
        for(String name:List.of("start","ranged","heal","finish")){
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
            actor.setNoAi(false);actor.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            // Deterministic four kinds in the disposable CI world; real production tick performs each native action.
            data.change(new State(s.phase(),s.owner(),s.actor(),s.generation(),List.of(EarthItem.LASER_POINTER,EarthItem.LIGHTER,EarthItem.BANDAGE,EarthItem.PHARMACY_KIT)));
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
            return "STARTED Her Summon four-item real combat";
        }
        var target=(Zombie)level.getEntity(targetId);var neutral=(LivingEntity)level.getEntity(neutralId);
        if(step.equals("ranged")){
            need(s.generation()==generation&&s.supplies().equals(List.of(EarthItem.BANDAGE,EarthItem.PHARMACY_KIT)),"laser and lighter spent exactly once "+s.supplies());
            need(target!=null&&target.getHealth()<hp&&target.isAlive(),"real native damage on durable hostile");
            need(neutral!=null&&neutral.getHealth()==neutralHp,"neutral bystander spared");
            need(TensuraStorages.getExistenceFrom(actor).getMagicule()<mana,"native magicule debit");
            return "PASS Her Summon laser and lighter native damage, finite items, neutral preserved";
        }
        if(step.equals("heal")){
            need(s.supplies().equals(List.of(EarthItem.BANDAGE,EarthItem.PHARMACY_KIT)),"healing items queued");
            if(target!=null)target.discard();
            p.teleportTo(actor.getX()+2.0,actor.getY(),actor.getZ()-2.0);p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.getEyePosition());
            p.setHealth(2);healingStart=p.getHealth();
            return "STARTED healing";
        }
        need(s.generation()==generation&&s.supplies().isEmpty(),"all four Earth items exhausted "+s.supplies());
        need(p.getHealth()>healingStart&&p.isAlive(),"native healing effect");
        need(actor.getMainHandItem().is(Items.IRON_SWORD),"local gear unchanged after virtual props");
        return "PASS Her Summon bandage and pharmacy, all Earth supplies exhausted, local gear intact";
    }
}
