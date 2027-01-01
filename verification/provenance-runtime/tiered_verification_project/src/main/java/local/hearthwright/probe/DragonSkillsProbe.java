package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.*;

/** A True Dragon learns Tensura's skills by itself, switched on, and can dodge. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class DragonSkillsProbe {
 private static double dodge(TrueDragonEntity d){return d.getAttributeValue(BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse("tensura:melee_dodge_chance")).orElseThrow());}
 @GameTest(template="floor",timeoutTicks=160,batch="dragon_tensura_skills")
 public static void dragonsLearnTensuraSkills(GameTestHelper h){
  var d=ModEntities.TRUE_DRAGON.get().create(h.getLevel());d.configureSpecies("scorch",false);d.setNoAi(true);
  var p=h.absolutePos(new BlockPos(3,2,3));d.moveTo(p.getX(),p.getY(),p.getZ(),0,0);h.assertTrue(h.getLevel().addFreshEntity(d),"Dragon was refused");
  double magicules=TensuraBridge.getMaxMagicules(d).orElse(-1);
  h.runAfterDelay(60,()->{
   var ids=TensuraBridge.getPermanentLearnedSkillIds(d,false);System.out.println("[DRAGON_SKILLS] "+ids+" dodge="+dodge(d)+" magicules "+magicules+" -> "+TensuraBridge.getMaxMagicules(d).orElse(-1));
   for(String s:new String[]{"ultra_instinct","physical_attack_resistance","flame_attack_nullification"})h.assertTrue(ids.contains(ResourceLocation.fromNamespaceAndPath("tensura",s)),"Missing "+s+" in "+ids);
   h.assertTrue(dodge(d)>=20,"Ultra Instinct is not switched on: "+dodge(d));
   h.assertTrue(TensuraBridge.getMaxMagicules(d).orElse(-1)==magicules,"Energy changed");
   d.discard();h.succeed();
  });
 }
}
