package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.evolution.DeathKnightArmorRequirement;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;
import java.util.LinkedHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native EP and display a real armor requirement in Tensura's evolution menu. */
@Pseudo
@Mixin(targets="com.simplygray.tensuraaddon.race.undead.DeathKnightRace",remap=false)
public abstract class DeathKnightRaceMixin {
    @Inject(method="getEvolutionRequirements",at=@At("RETURN"),cancellable=true,require=1,remap=false)
    private void hearthwright$requireArmor(ManasRaceInstance from, LivingEntity entity,
            CallbackInfoReturnable<Map<EvolutionRequirement,Float>> cir) {
        Map<EvolutionRequirement,Float> adjusted=new LinkedHashMap<>();
        cir.getReturnValue().forEach((req,weight)->adjusted.put(req,weight*.75f));
        adjusted.put(new DeathKnightArmorRequirement(),25f);
        cir.setReturnValue(adjusted);
    }
}
