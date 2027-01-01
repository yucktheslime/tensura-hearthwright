package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.entity.dragon.*;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonGrowth;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public class ChaosGaleProbe {
 static final String GROWTH="tensura_hearthwright_growth";
 static void log(String s){System.out.println("[CHAOS_GALE_PROBE] "+s);}
 static void floor(GameTestHelper h){for(int x=0;x<60;x++)for(int z=0;z<30;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,20,z)),Blocks.STONE.defaultBlockState());}
 static void pos(GameTestHelper h,Entity e,int x,int y,int z){var p=h.absolutePos(new BlockPos(x,y,z));e.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);}
 static FakePlayer player(GameTestHelper h,String name,int x){var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),name));p.setGameMode(GameType.SURVIVAL);pos(h,p,x,21,16);return p;}
 static void kill(GameTestHelper h,FakePlayer p,EntityType<?> type){var e=(LivingEntity)type.create(h.getLevel());if(e instanceof Mob m)m.setNoAi(true);pos(h,e,40,21,20);h.assertTrue(h.getLevel().addFreshEntity(e),"Boss fixture failed join");e.setHealth(.1f);e.hurt(h.getLevel().damageSources().playerAttack(p),Float.MAX_VALUE);h.assertTrue(!e.isAlive(),"actual death failed");e.discard();}
 static int progress(ServerLevel l){try{var c=Class.forName("dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosWorld");var get=c.getDeclaredMethod("get",net.minecraft.server.MinecraftServer.class);get.setAccessible(true);var w=get.invoke(null,l.getServer());var count=c.getDeclaredMethod("bosses");count.setAccessible(true);return (Integer)count.invoke(w);}catch(Exception ex){throw new RuntimeException(ex);}}
 static void place(GameTestHelper h,FakePlayer p,int x){var base=h.absolutePos(new BlockPos(x,20,12));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DRAGON_EGG));var r=p.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(base).add(0,.5,0),Direction.UP,base,false)));h.assertTrue(r.consumesAction(),"Actual Dragon Egg item placement failed "+r);}
 static AABB area(GameTestHelper h,int x){var a=h.absolutePos(new BlockPos(x,21,12));return new AABB(a).inflate(4);}
 @GameTest(template="flight_floor",timeoutTicks=500,batch="chaos_ritual_fresh")
 public static void chaosPlayerEggGrowth(GameTestHelper h){
   floor(h);var l=h.getLevel();var p=player(h,"RitualOwnerA",10);var q=player(h,"RitualOwnerB",25);
   h.assertTrue(progress(l)==0,"Not fresh ritual state");kill(h,p,EntityType.ZOMBIE);h.assertTrue(progress(l)==0,"Ordinary mob advanced ritual");
   kill(h,p,EntityType.WITHER);kill(h,p,EntityType.WITHER);h.assertTrue(progress(l)==2,"Two actual boss deaths incorrect");place(h,p,10);
   h.runAfterDelay(5,()->{
    h.assertTrue(l.getBlockState(h.absolutePos(new BlockPos(10,21,12))).is(Blocks.DRAGON_EGG),"Egg awakened before three bosses");
    kill(h,p,EntityType.WITHER);h.assertTrue(progress(l)==3,"Third actual boss death failed");
    place(h,p,20);place(h,q,30);
   });
   h.runAfterDelay(15,()->{
    var eggs=l.getEntitiesOfClass(HollowDragonEggEntity.class,area(h,20).inflate(15,2,1));
    var e=eggs.stream().filter(x->x.distanceToSqr(Vec3.atCenterOf(h.absolutePos(new BlockPos(20,21,12))))<4).findFirst().orElseThrow();
    var f=eggs.stream().filter(x->x.distanceToSqr(Vec3.atCenterOf(h.absolutePos(new BlockPos(30,21,12))))<4).findFirst().orElseThrow();
    h.assertTrue(e.isRitualChaosEgg()&&f.isRitualChaosEgg(),"Ritual flag missing");
    h.assertTrue(e.saveWithoutId(new CompoundTag()).getUUID("HwKeeper").equals(p.getUUID())&&f.saveWithoutId(new CompoundTag()).getUUID("HwKeeper").equals(q.getUUID()),"Second player's egg not independently imprinted");
    log("Three actual boss deaths global unlock; ordinary death didn't count; two distinct placing players got ritual eggs, no second personal kill grind.");
    e.setIncubationTicks(HollowDragonEggEntity.INCUBATION_COMPLETE_TICKS-2);f.setIncubationTicks(HollowDragonEggEntity.INCUBATION_COMPLETE_TICKS-2);
   });
   h.runAfterDelay(25,()->{
    var a=l.getEntitiesOfClass(DragonHatchlingEntity.class,area(h,20)).stream().findFirst().orElseThrow();
    var b=l.getEntitiesOfClass(DragonHatchlingEntity.class,area(h,30)).stream().findFirst().orElseThrow();
    h.assertTrue(a.isRitualChaosBaby()&&b.isRitualChaosBaby()&&a.getImprintedOwner().equals(p.getUUID())&&b.getImprintedOwner().equals(q.getUUID()),"Actual hatching lost keeper/ritual");
    a.setCustomName(net.minecraft.network.chat.Component.literal("Chaos-Ritual-A"));
    // Accelerate only elapsed-age fixture precisely one step from threshold; production tick performs maturation.
    var t=new CompoundTag();t.putInt("age",DragonGrowth.YOUNG-DragonGrowth.STEP);a.getPersistentData().put(GROWTH,t);
    log("Actual ticking hatched both eggs; seed A elapsed age at young boundary (not a full 3-day endurance test), UUID "+a.getUUID());
    UUID expected=a.getUUID();
    h.runAfterDelay(110,()->{
     var grown=l.getEntity(expected);
     h.assertTrue(grown instanceof TrueDragonEntity,"Actual baby-to-young did not preserve UUID/type promotion");
     var d=(TrueDragonEntity)grown; h.assertTrue(d.getSpecies().equals("chaos")&&d.getCustomName().getString().equals("Chaos-Ritual-A"),"Young lost lineage/name");
     h.assertTrue(d.getPersistentData().getCompound(GROWTH).getUUID("owner").equals(p.getUUID()),"Owner lost at growth");
     var state=d.getPersistentData().getCompound(GROWTH); state.putInt("age",DragonGrowth.GROWN-DragonGrowth.STEP);d.getPersistentData().put(GROWTH,state);
     var bstate=new CompoundTag();bstate.putInt("age",DragonGrowth.YOUNG-DragonGrowth.STEP);b.getPersistentData().put(GROWTH,bstate);
     h.runAfterDelay(120,()->{
      h.assertTrue(l.getEntity(expected)==d&&!d.getPersistentData().contains(GROWTH),"Actual young-to-adult completion/identity failed");
      h.assertTrue(d.getMaxHealth()>=20000,"Adult HP not full");h.assertTrue(b.isAlive()&&!b.isRemoved()&&!(l.getEntity(b.getUUID()) instanceof TrueDragonEntity),"Second Chaos grew despite occupied throne");
      log("Adult Chaos UUID/name/owner preserved; HP="+d.getMaxHealth()+" scale="+d.getVisualScale()+"; B stays baby while adult seat occupied");
      d.discard();b.discard();p.discard();q.discard();h.succeed();
     });
    });
   });
 }
 @GameTest(template="flight_floor",timeoutTicks=600,batch="gale_air_probe")
 public static void galeSustainedFlight(GameTestHelper h){
   floor(h);var l=h.getLevel();var d=ModEntities.SECONDARY_DRAGON.get().create(l);d.configureSpecies("gale_wyvern");pos(h,d,8,21,12);h.assertTrue(l.addFreshEntity(d),"wyvern join");
   var z=EntityType.ZOMBIE.create(l);z.setNoAi(true);z.setNoGravity(true);z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);z.setHealth(10000);pos(h,z,30,31,12);h.assertTrue(l.addFreshEntity(z),"aerial target join");
   double y=d.getY(),init=d.distanceTo(z);double[] rise={0},min={init};int[] stretch={0},longest={0},ticksAbove={0};boolean[] target={false},noGravity={false};
   h.runAfterDelay(5,()->d.hurt(l.damageSources().mobAttack(z),20f));
   h.onEachTick(()->{target[0]|=d.getTarget()==z;rise[0]=Math.max(rise[0],d.getY()-y);min[0]=Math.min(min[0],d.distanceTo(z)); noGravity[0]|=d.isNoGravity(); if(!d.onGround()&&d.getY()>y+2){stretch[0]++;ticksAbove[0]++;longest[0]=Math.max(longest[0],stretch[0]);}else stretch[0]=0;});
   h.runAfterDelay(500,()->{log("Gale aerial target acquired="+target[0]+" initialDistance="+init+" minDistance="+min[0]+" rise="+rise[0]+" sustainedAirTicksAbove2="+longest[0]+" anyNoGravity="+noGravity[0]+" targetHP="+z.getHealth());d.discard();z.discard();h.assertTrue(target[0],"Retaliation never selected aerial target");h.assertTrue(rise[0]>=5&&longest[0]>=20,"Gale lacks sustained powered climb toward airborne target");h.succeed();});
 }
}
