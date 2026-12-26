package local.hearthwright.probe;
import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.util.UUID;
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class OptionalAbsenceProbe {
 @GameTest(template="floor",timeoutTicks=100,batch="optional_absence")
 public static void actualNoTensuraIronIaf(GameTestHelper h){
  for(String id:new String[]{"tensura","irons_spellbooks","iceandfire","tensura_iron_spells"})h.assertTrue(!ModList.get().isLoaded(id),"Optional mod unexpectedly present "+id);
  h.assertTrue(ModList.get().isLoaded("mca")&&ModList.get().isLoaded("geckolib"),"Required baseline not present");
  var l=h.getLevel();var player=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"OptionalAbsence"));var p=h.absolutePos(new BlockPos(6,1,6));player.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
  h.assertTrue(!dev.yucktheslime.tensurahearthwright.modules.race.WildernessGoblinEncounters.available()&&dev.yucktheslime.tensurahearthwright.modules.race.WildernessGoblinEncounters.tryAt(player,p.offset(56,0,0),"tensura:goblin").isEmpty(),"Absent Tensura allowed new wilderness encounter");
  h.assertTrue(TensuraBridge.getMaxMagicules(player).isEmpty(),"Missing Tensura falsely returned native capacity");
  ItemStack named=new ItemStack(Items.NETHERITE_SWORD);named.set(DataComponents.CUSTOM_NAME,Component.literal("Standalone Probe"));player.setItemSlot(EquipmentSlot.MAINHAND,named);
  l.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4),"hearthwright legend awaken death_sentence");
  var real=player.getMainHandItem();var legend=real.get(ModDataComponents.WEAPON_LEGEND.get());
  h.assertTrue(legend!=null&&legend.awakened(),"Actual standalone legendary command failed");
  h.assertTrue(legend.kills()==0,"Standalone OP fabricated history");
  var mob=h.spawn(EntityType.ZOMBIE,new BlockPos(7,1,6));mob.setNoAi(true);mob.setHealth(.5f);mob.hurt(l.damageSources().playerAttack(player),100);h.assertTrue(!mob.isAlive(),"Standalone actual melee death failed");h.assertTrue(real.get(ModDataComponents.WEAPON_LEGEND.get()).kills()==1,"Standalone real melee kill missing");
  System.out.println("[OPTIONAL_ABSENCE_PROBE] Tensura/Iron/IAF absent; native bridge empty; actual legend awaken and real kill passed.");
  mob.discard();player.discard();h.succeed();
 }
}
