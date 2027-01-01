package dev.yucktheslime.tensurahearthwright.modules.evolution;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

public final class DeathKnightArmorRequirement extends EvolutionRequirement {
    @Override public float getProgress(ManasRaceInstance from,LivingEntity entity){
        return DeathKnightArmorPolicy.equippedCount(entity)/4f;
    }
    @Override public Component getRequirementComponent(ManasRaceInstance from,LivingEntity entity){
        return Component.literal("Equip any genuine armor: "+DeathKnightArmorPolicy.equippedCount(entity)+"/4");
    }
}
