package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NativeFactionOutlawProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="native_faction_outlaws")
    public static void actualNativeOutlawBanditUnion(GameTestHelper h) throws Exception {
        var level=h.getLevel();
        if(!BanditsNotorietyNativeBridge.isModLoaded()||!McaOutlawsNativeBridge.isModLoaded()){
            Mob p=EntityType.PILLAGER.create(level);h.assertTrue(!HiddenFactionService.nativeOutlaw(p),"Absent optional faction adapter was not fail closed");p.discard();h.succeed();return;
        }
        Mob bandit=(Mob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("banditsnotoriety:bandit")).create(level);
        Mob pillager=EntityType.PILLAGER.create(level);
        try{
            bandit.setNoAi(true);pillager.setNoAi(true);bandit.setPersistenceRequired();pillager.setPersistenceRequired();
            pillager.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.CROSSBOW));
            var a=h.absolutePos(new BlockPos(4,1,5));var b=h.absolutePos(new BlockPos(6,1,5));
            bandit.moveTo(a.getX()+.5,a.getY(),a.getZ()+.5,0,0);pillager.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(bandit)&&level.addFreshEntity(pillager),"Genuine native actors not added");
            var bs=BanditsNotorietyNativeBridge.read(bandit);var ps=McaOutlawsNativeBridge.read(pillager);
            h.assertTrue(bs.apiAvailable()&&!bs.defector()&&ps.apiAvailable()&&!ps.surrendered()&&!ps.looksSurrendered(),"Actual armed native factions not available: "+bs+" / "+ps);
            h.assertTrue(HiddenFactionService.nativeOutlaw(bandit)&&HiddenFactionService.nativeOutlaw(pillager)&&HiddenFactionService.sameFaction(bandit,pillager),"Native bandit/outlaw shared membership missing");
            float hp=pillager.getHealth();pillager.hurt(level.damageSources().mobAttack(bandit),2f);h.assertTrue(pillager.getHealth()==hp,"Actual ally damage guard failed");
            Class.forName("com.bandit.BanditEntity").getMethod("becomeDefector").invoke(bandit);
            h.assertTrue(BanditsNotorietyNativeBridge.read(bandit).defector()&&!HiddenFactionService.nativeOutlaw(bandit)&&!HiddenFactionService.sameFaction(bandit,pillager),"Real native defector remained bound to shared faction");
            pillager.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            h.assertTrue(McaOutlawsNativeBridge.read(pillager).looksSurrendered()&&!HiddenFactionService.nativeOutlaw(pillager),"Actual unarmed surrender retained combat faction");
            System.out.println("[NATIVE_FACTION_OUTLAW] actual armed native Bandits/Outlaw alliance, ally damage blocked, native defection/surrender remove active membership, no replacement");
            h.succeed();
        }finally{bandit.discard();pillager.discard();}
    }
}
