package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.goblin.TensuraGoblinAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** Tensura's own evolved goblin must end up as one MCA hobgoblin with everything it had; raiders stay goblins to look at. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class HobgoblinPeopleProbe {
 private static List<Mob> near(GameTestHelper h){return h.getLevel().getEntitiesOfClass(Mob.class,new AABB(h.absolutePos(new BlockPos(3,1,3))).inflate(7),e->e.isAlive()&&(TensuraGoblinAccess.isTensuraGoblin(e)||McaBridge.isMcaVillager(e)));}
 private static Mob goblin(GameTestHelper h){var p=h.absolutePos(new BlockPos(3,2,3));return TensuraGoblinAccess.spawnGoblin(h.getLevel(),p.getX()+.5,p.getY(),p.getZ()+.5,TensuraGoblinAccess.GENDER_MALE,false);}
 private static void evolve(Mob m){try{m.getClass().getMethod("setCurrentEvolutionState",int.class).invoke(m,1);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}

 @GameTest(template="floor",timeoutTicks=160,batch="hobgoblin_people")
 public static void evolvedGoblinBecomesOneMcaHobgoblin(GameTestHelper h)throws ReflectiveOperationException{
  Mob old=goblin(h);h.assertTrue(old!=null,"No native goblin");UUID master=UUID.randomUUID();
  NamedStrengthProbe.max(old,5000);
  var api=Class.forName(NamedStrengthProbe.TEN+"storage.ep.IExistence");Object s=NamedStrengthProbe.state(old);
  // Magicules only: aura far above what a goblin can hold kills it before it can become anybody.
  api.getMethod("setMagicule",double.class).invoke(s,5000d);api.getMethod("markDirty").invoke(s);
  api.getMethod("setName",String.class).invoke(s,"Veldora");api.getMethod("setPermanentOwner",UUID.class).invoke(s,master);
  old.setCustomName(Component.literal("Veldora"));
  int slot=(Integer)old.getClass().getMethod("getSlotId",EquipmentSlot.class).invoke(old,EquipmentSlot.MAINHAND);
  ((net.minecraft.world.Container)old.getClass().getField("inventory").get(old)).setItem(slot,new ItemStack(Items.GOLDEN_SWORD));old.getClass().getMethod("updateContainerEquipment").invoke(old);
  h.assertTrue(old.getMainHandItem().is(Items.GOLDEN_SWORD),"Fixture holds no sword");
  evolve(old);h.assertTrue(TensuraGoblinAccess.isNativeHobgoblin(old),"Fixture did not evolve");double had=NamedStrengthProbe.cap(old);
  StringBuilder seen=new StringBuilder();Map<Integer,String> last=new HashMap<>();
  for(int t=1;t<60;t++){int at=t;h.runAfterDelay(t,()->{for(Entity e:h.getLevel().getAllEntities())if(e instanceof Mob x&&(x==old||McaBridge.isMcaVillager(x))){
   String now=(x==old?"old":"mca")+" hp="+x.getHealth()+"/"+x.getMaxHealth()+" gone="+x.getRemovalReason()+" by="+(x.getLastDamageSource()==null?"-":x.getLastDamageSource().getMsgId())+" far="+Math.round(Math.sqrt(x.blockPosition().distSqr(h.absolutePos(new BlockPos(3,2,3)))));
   if(!now.equals(last.put(x.getId(),now)))seen.append(" | ").append(at).append(' ').append(now);}});}
  h.runAfterDelay(60,()->{try{
   var all=near(h);h.assertTrue(all.size()==1&&!old.isAlive(),"Expected one person, found "+all+" old="+old.getRemovalReason()+seen);Mob m=all.get(0);
   h.assertTrue(McaBridge.isMcaVillager(m)&&"tensura:hobgoblin".equals(VillagerRaceChange.current(m)),"Not an MCA hobgoblin: "+m);
   h.assertTrue(m.getName().getString().contains("Veldora")&&"Veldora".equals(NamedStrengthProbe.read(m,"getName"))&&master.equals(NamedStrengthProbe.read(m,"getPermanentOwner")),"Name or master lost: "+m.getName().getString());
   h.assertTrue(NamedStrengthProbe.cap(m)>=had*.97,"Magicules lost: "+had+" -> "+NamedStrengthProbe.cap(m));
   h.assertTrue(((net.minecraft.world.entity.npc.InventoryCarrier)m).getInventory().countItem(Items.GOLDEN_SWORD)==1,"Gear lost: "+((net.minecraft.world.entity.npc.InventoryCarrier)m).getInventory());
   System.out.println("[HOBGOBLIN_PEOPLE] "+m.getName().getString()+" race="+VillagerRaceChange.current(m)+" cap="+NamedStrengthProbe.cap(m)+" hp="+m.getHealth()+"/"+m.getMaxHealth());
   m.discard();h.succeed();
  }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}});
 }

 @GameTest(template="floor",timeoutTicks=160,batch="hobgoblin_raiders")
 public static void raidersStayGoblinsToLookAt(GameTestHelper h){
  Mob old=goblin(h);h.assertTrue(old!=null,"No native goblin");old.getPersistentData().putBoolean(TensuraGoblinAccess.TAG_RAID,true);float hp=old.getMaxHealth();evolve(old);
  h.runAfterDelay(45,()->{
   h.assertTrue(old.isAlive()&&!TensuraGoblinAccess.isNativeHobgoblin(old)&&TensuraGoblinAccess.isHobgoblin(old)&&old.getMaxHealth()>hp,"Raider is not a big goblin");
   old.discard();h.succeed();
  });
 }

 @GameTest(template="floor",timeoutTicks=100,batch="hobgoblin_plain")
 public static void plainGoblinIsLeftAlone(GameTestHelper h){
  Mob old=goblin(h);h.assertTrue(old!=null,"No native goblin");
  h.runAfterDelay(45,()->{h.assertTrue(old.isAlive()&&near(h).size()==1&&!TensuraGoblinAccess.isHobgoblin(old),"A plain goblin was changed");old.discard();h.succeed();});
 }
}
