package local.hearthwright.probe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public class NativeVfxRegistryProbe {
 @GameTest(template="floor",timeoutTicks=40,batch="native_vfx_registry")
 public static void actualNativeParticleTypes(GameTestHelper h){
   String[] expected={"irons_spellbooks:acid","irons_spellbooks:acid_bubble","irons_spellbooks:blastwave","irons_spellbooks:blood","irons_spellbooks:cleanse","irons_spellbooks:electricity","irons_spellbooks:embers","irons_spellbooks:fire","irons_spellbooks:snow_dust","irons_spellbooks:snowflake","irons_spellbooks:unstable_ender","irons_spellbooks:wisp","irons_spellbooks:zap","tensura:black_fire","tensura:black_lightning_spark","tensura:blossom","tensura:dark_purple_lightning_spark","tensura:dark_red_lightning_spark","tensura:falling_acid","tensura:heat_effect","tensura:illusion_fire","tensura:lightning_effect","tensura:lightning_spark","tensura:plasma_fire","tensura:purple_lightning_spark","tensura:red_fire","tensura:snowflake","tensura:snowflake_effect","tensura:solar_flash","tensura:soul","tensura:weather_manipulation","tensura:yellow_lightning_spark"};
   List<String> missing=new ArrayList<>(), parameterized=new ArrayList<>();
   for(String id:expected){var opt=BuiltInRegistries.PARTICLE_TYPE.getOptional(ResourceLocation.parse(id));if(opt.isEmpty())missing.add(id);else if(!(opt.get() instanceof ParticleOptions))parameterized.add(id);}
   System.out.println("[NATIVE_VFX_REGISTRY_PROBE] exact referenced names="+expected.length+" missing="+missing+" parameterized="+parameterized+"; registry check only, no client class loading/render claim");
   h.assertTrue(missing.isEmpty(),"Exact published native particle registry missing "+missing);
   h.succeed();
 }
}
