package dev.yucktheslime.tensurahearthwright.compat.learned;
import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.evolution.DeathKnightArmorPolicy;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NativeNpcEvolution;
import net.minecraft.world.entity.LivingEntity;

/** Unlock modest existing spells into the native learned-spell AI. No free casting or separate mana. */
public final class DeathKnightClassSpells {
    private DeathKnightClassSpells(){}
    public static void update(LivingEntity e){
        if(e==null||e.level().isClientSide||!McaBridge.isMcaVillagerAdult(e)
            ||!DeathKnightArmorPolicy.ID.equals(NativeNpcEvolution.current(e))
            ||!SpellLearningConfig.get(SpellLearningConfig.ENABLED)||!SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()
            ||!ModCompat.isIronsSpellbooksLoaded()||!SpellLearningEvents.isEligibleSocialStudent(e))return;
        double threshold;
        try { threshold=((Number)Class.forName("com.simplygray.tensuraaddon.AddonRaceConfig")
            .getMethod("getEvolutionEp",String.class).invoke(null,"death_knight")).doubleValue(); }
        catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return;}
        if(!Double.isFinite(threshold)||threshold<=0)return;
        double ep=TensuraBridge.getMaxEp(e).orElse(0), max=TensuraBridge.getMaxMagicules(e).orElse(0);
        if(!Double.isFinite(ep)||!Double.isFinite(max)||max<=0)return;
        if(ep>=threshold && max>=100)learn(e,"magic_arrow");
        if(ep>=threshold*2 && max>=250)learn(e,"shadow_slash");
        if(ep>=threshold*4 && max>=500)learn(e,"arcane_shackle");
    }
    private static void learn(LivingEntity e,String path){
        String id="irons_spellbooks:"+path;
        if(IronsSpellsBridge.isExactEnabled(id)&&IronsSpellsBridge.isVillagerSpellAllowed(id))
            SpellLearningLedger.learn(e,id,1,"death_knight_class",null);
    }
}
