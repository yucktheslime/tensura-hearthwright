package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitsComponent;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Optional test-harness source, never shipped in production. Requires actual candidate and existing floor template. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ElementalEdgeProbe {
    static ItemStack sword(FakePlayer player,double balance){
        var stack=new ItemStack(Items.NETHERITE_SWORD);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("EdgeRuntimeProbe"));
        stack.set(ModDataComponents.WEAPON_LEGEND.get(),WeaponLegendComponent.fresh("Probe").awaken("Probe"));
        stack.set(ModDataComponents.WEAPON_TRAITS.get(),new WeaponTraitsComponent(Map.of("elemental_edge",2),balance,300));
        player.setItemSlot(EquipmentSlot.MAINHAND,stack);
        // Do not accidentally let the disposable fixture's native reserve pay a deliberately insufficient storage test.
        TensuraBridge.getMagicules(player).ifPresent(value->{if(Double.isFinite(value)&&value>0)TensuraBridge.spendMagicules(player,value);});
        return stack;
    }
    static double balance(ItemStack stack){return stack.get(ModDataComponents.WEAPON_TRAITS.get()).magicules();}
    static Sheep target(GameTestHelper helper){
        var sheep=helper.spawn(EntityType.SHEEP,new BlockPos(4,1,4));sheep.setNoAi(true);return sheep;
    }
    static void near(GameTestHelper helper,double value,double expected,String why){
        helper.assertTrue(Math.abs(value-expected)<.05,why+" actual="+value+" expected="+expected);
    }
    static float hit(GameTestHelper helper,FakePlayer player,Sheep sheep,Consumer<LivingDamageEvent.Pre> later){
        Consumer<LivingDamageEvent.Pre> guarded=e->{if(e.getEntity()==sheep)later.accept(e);};
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,LivingDamageEvent.Pre.class,guarded);
        var before=sheep.getHealth();
        try{sheep.hurt(helper.getLevel().damageSources().playerAttack(player),4f);return before-sheep.getHealth();}
        finally{NeoForge.EVENT_BUS.unregister(guarded);sheep.discard();}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="elemental_edge_probe")
    public static void settledElementalEdge(GameTestHelper helper){
        if(!Boolean.getBoolean("hearthwright.probe.expectEdgeSettlement")){helper.succeed();return;}
        FakePlayer player=new FakePlayer(helper.getLevel(),new GameProfile(UUID.randomUUID(),"EdgeProbe"));
        try{
            var pos=helper.absolutePos(new BlockPos(6,1,6));player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.NETHERITE_SWORD));
            float free=hit(helper,player,target(helper),e->{});
            helper.assertTrue(free>0,"unrelated mod suppressed all baseline fixture damage");
            var charged=sword(player,100);
            float damage=hit(helper,player,target(helper),e->{});
            helper.assertTrue(damage>free,"ordinary Elemental Edge did not improve hit");
            near(helper,balance(charged),50,"positive actual damage commits once");

            var absorbed=sword(player,100);var sheep=target(helper);
            // Minecraft 1.21.1 clamps absorption to the actual MAX_ABSORPTION attribute (default 0).
            sheep.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(40);
            sheep.setAbsorptionAmount(40);near(helper,sheep.getAbsorptionAmount(),40,"actual vanilla absorption fixture established");
            near(helper,hit(helper,player,sheep,e->{}),0,"fully absorbed");
            near(helper,balance(absorbed),100,"fully absorbed costs nothing");

            var capped=sword(player,100);
            near(helper,hit(helper,player,target(helper),e->e.setNewDamage(free)),free,"late cap preserves free hit");
            near(helper,balance(capped),100,"late cap removes paid increment");
            var zero=sword(player,100);
            near(helper,hit(helper,player,target(helper),e->e.setNewDamage(0)),0,"late zero");
            near(helper,balance(zero),100,"late zero costs nothing");

            var changed=sword(player,100);
            near(helper,hit(helper,player,target(helper),e->changed.set(ModDataComponents.WEAPON_TRAITS.get(),
                changed.get(ModDataComponents.WEAPON_TRAITS.get()).store(0))),free,"last-moment balance change reverts to known free damage");
            near(helper,balance(changed),0,"no double debit");

            var swapped=sword(player,100);
            near(helper,hit(helper,player,target(helper),e->player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK))),free,"held-stack swap reverts to free");
            near(helper,balance(swapped),100,"no debit from original or replacement");

            var lateAbs=sword(player,100);
            near(helper,hit(helper,player,target(helper),e->e.getContainer().addModifier(DamageContainer.Reduction.ABSORPTION,
                (container,reduction)->container.getNewDamage())),0,"later absorption modifier makes final Post zero");
            near(helper,balance(lateAbs),100,"Post rolls back escrow once");

            var cancel=sword(player,100);var canceledSheep=target(helper);
            Consumer<LivingIncomingDamageEvent> deny=e->{if(e.getEntity()==canceledSheep)e.setCanceled(true);};
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,LivingIncomingDamageEvent.class,deny);
            float h=canceledSheep.getHealth();
            try{canceledSheep.hurt(helper.getLevel().damageSources().playerAttack(player),4f);}
            finally{NeoForge.EVENT_BUS.unregister(deny);}
            near(helper,h-canceledSheep.getHealth(),0,"incoming cancellation");
            near(helper,balance(cancel),100,"cancellation before Pre costs nothing");
            canceledSheep.discard();

            var nested=sword(player,50);var outer=target(helper);var inner=target(helper);
            float inBefore=inner.getHealth();
            var shared=helper.getLevel().damageSources().playerAttack(player);
            Consumer<LivingDamageEvent.Pre> nesting=e->{if(e.getEntity()==outer)inner.hurt(shared,4f);};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,LivingDamageEvent.Pre.class,nesting);
            float outBefore=outer.getHealth();
            try{outer.hurt(shared,4f);}
            finally{NeoForge.EVENT_BUS.unregister(nesting);}
            helper.assertTrue(inBefore-inner.getHealth()>free,"nested actual charge gets available balance");
            near(helper,outBefore-outer.getHealth(),free,"outer transaction sees depleted balance without free extra");
            near(helper,balance(nested),0,"nested same-source attacks spend exactly available amount");
            inner.discard();outer.discard();
            System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] Elemental Edge: real positive/cap/zero/absorption/cancel/swap/nested damage settlement verified");
            helper.succeed();
        }finally{player.remove(Entity.RemovalReason.DISCARDED);}
    }
}
