package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class LesserProbe {
    static void log(String x){System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] "+x);}
    static void platform(GameTestHelper h){for(int x=0;x<60;x++)for(int z=0;z<30;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,20,z)),Blocks.STONE.defaultBlockState());}
    static void pos(GameTestHelper h,Entity e,int x,int z){var p=h.absolutePos(new BlockPos(x,21,z)); e.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);}
    @SuppressWarnings("unchecked") static String clip(SecondaryDragonEntity d){try{var field=SecondaryDragonEntity.class.getDeclaredField("DATA_CLIP");field.setAccessible(true);return d.getEntityData().get((EntityDataAccessor<String>)field.get(null));}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    @GameTest(template="flight_floor",timeoutTicks=600,batch="lesser_cave_probe")
    public static void caveReactiveAttack(GameTestHelper h){combat(h,"cave_drake",Set.of("burrow","breath_charge","breath_loop","breath_release","slam","claw_swipe_right"));}
    @GameTest(template="flight_floor",timeoutTicks=600,batch="lesser_marsh_probe")
    public static void marshReactiveAttack(GameTestHelper h){combat(h,"marsh_drake",Set.of("lunge","breath_charge","breath_loop","breath_release","spit","tail_whip"));}
    @GameTest(template="flight_floor",timeoutTicks=600,batch="lesser_gale_probe")
    public static void galeReactiveAttack(GameTestHelper h){combat(h,"gale_wyvern",Set.of("dive_swoop","breath_charge","breath_release","wing_buffet","claw_swipe_left"));}
    static void combat(GameTestHelper h,String species,Set<String> expectedClips){
        var l=h.getLevel();platform(h);
        var d=ModEntities.SECONDARY_DRAGON.get().create(l);d.configureSpecies(species);pos(h,d,20,12);h.assertTrue(l.addFreshEntity(d),"Lesser dragon join failed");
        var duplicate=ModEntities.SECONDARY_DRAGON.get().create(l);duplicate.configureSpecies(species);pos(h,duplicate,5,5);duplicate.setNoAi(true);h.assertTrue(l.addFreshEntity(duplicate),"Same lesser lineage should be allowed");
        h.assertTrue(!DragonHumanizationService.supported(d)&&!IafWyvernAscension.isIafWyvern(d)&&!IafWyvernAscension.permanentlyAscended(d),"Native lesser improperly eligible for True Dragon ascension");
        h.assertTrue(!DragonThrones.get(l).seats().containsKey(species),"Lesser incorrectly takes True Dragon throne");
        var victim=EntityType.ZOMBIE.create(l);pos(h,victim,34,12);victim.setNoAi(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);victim.setHealth(10000);h.assertTrue(l.addFreshEntity(victim),"Reactive target join failed");
        double initial=d.distanceTo(victim);double[] min={initial},rise={0};double y=d.getY(); boolean[] acquired={false};Set<String> seen=new TreeSet<>();float[] lowHp={victim.getHealth()};boolean[] airborne={false};
        h.runAfterDelay(5,()->{d.hurt(l.damageSources().mobAttack(victim),20f);}); // normal retaliation, no setTarget or forced attack
        h.onEachTick(()->{acquired[0]|=d.getTarget()==victim;min[0]=Math.min(min[0],d.distanceTo(victim));rise[0]=Math.max(rise[0],d.getY()-y);lowHp[0]=Math.min(lowHp[0],victim.getHealth());seen.add(clip(d));airborne[0]|=!d.onGround()&&d.getDeltaMovement().y>0.05;});
        h.runAfterDelay(500,()->{try{log("lesser "+species+" reactiveTarget="+acquired[0]+" distance="+initial+"→"+min[0]+" targetHP="+10000+"→"+lowHp[0]+" attackClips="+seen+" rise="+rise[0]+" upwardMotion="+airborne[0]);
            h.assertTrue(acquired[0],species+" did not react to actual incoming hit");h.assertTrue(min[0]<initial-2,species+" never approached reactive target");h.assertTrue(seen.stream().anyMatch(expectedClips::contains),species+" did not use appropriate autonomous attack clip");h.assertTrue(lowHp[0]<10000,species+" attacks never damaged real target");h.assertTrue(!IafWyvernAscension.permanentlyAscended(d),species+" ascended unexpectedly");h.succeed();
        }finally{d.discard();duplicate.discard();victim.discard();}});
    }
    @GameTest(template="flight_floor",timeoutTicks=250,batch="hatchling_probe")
    public static void nativeHatchlingBaseline(GameTestHelper h){
        var l=h.getLevel();platform(h);var player=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"HatchlingProbe"));pos(h,player,20,12);
        String[] ids={"storm","frost","scorch","elemental","elemental_wind","elemental_earth","elemental_sky","elemental_water","chaos"};
        List<DragonHatchlingEntity> babies=new ArrayList<>();
        for(int i=0;i<ids.length;i++){var d=ModEntities.DRAGON_HATCHLING.get().create(l);d.configureElement(ids[i],player.getUUID());pos(h,d,5+5*i,12);h.assertTrue(l.addFreshEntity(d),"Hatchling creation/join failed for "+ids[i]);h.assertTrue(!DragonHumanizationService.supported(d)&&!IafWyvernAscension.permanentlyAscended(d),"Hatchling wrongly eligible for adult humanization/ascension");h.assertTrue(d.getElementId().equals(ids[i])&&player.getUUID().equals(d.getImprintedOwner()),"Hatchling element/owner wrong");
            int old=d.getBondScore();d.interact(player,InteractionHand.MAIN_HAND);h.assertTrue(d.getBondScore()==old+20,"Actual hatchling interaction didn't increase bond for "+ids[i]);
            CompoundTag nbt=d.saveWithoutId(new CompoundTag());var restored=ModEntities.DRAGON_HATCHLING.get().create(l);restored.load(nbt);h.assertTrue(restored.getElementId().equals(ids[i])&&restored.getUUID().equals(d.getUUID())&&restored.getBondScore()==d.getBondScore()&&player.getUUID().equals(restored.getImprintedOwner()),"Actual hatchling NBT lost identity/bond "+ids[i]);babies.add(d);}
        var origin=babies.stream().map(Entity::position).toList();double[] max=new double[ids.length];h.onEachTick(()->{for(int i=0;i<ids.length;i++)max[i]=Math.max(max[i],babies.get(i).position().distanceTo(origin.get(i)));});
        h.runAfterDelay(220,()->{try{int moved=0;for(int i=0;i<ids.length;i++){log("hatchling "+ids[i]+" actual bond/NBT verified; idle walk distance="+max[i]+" ticks="+babies.get(i).tickCount);if(max[i]>.5)moved++;h.assertTrue(babies.get(i).isAlive()&&babies.get(i).tickCount>100,"Hatchling did not live/tick "+ids[i]);}h.assertTrue(moved>=1,"None of nine hatchlings exhibited idle walk");h.succeed();}finally{babies.forEach(Entity::discard);player.remove(Entity.RemovalReason.DISCARDED);}});
    }
}
