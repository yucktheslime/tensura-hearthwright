package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** MCA applies its fleeing-villager overhead arm wave AFTER vanilla melee and
 * held-weapon animation. Skip only that visual override on the unique summon.
 * Do not touch the brain, pathfinding, panic tracker, or ordinary villagers. */
@Mixin(value=VillagerEntityBaseModelMCA.class,remap=false)
public abstract class McaJinkyungCombatPoseMixin {
    @Redirect(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
        at=@At(value="INVOKE",target="Lnet/conczin/mca/entity/ai/brain/VillagerBrain;isPanicking()Z",remap=false),
        require=1,remap=false)
    private boolean hearthwright$noCivilianFlail(VillagerBrain<?> brain,LivingEntity entity,
            float limbAngle,float limbDistance,float animationProgress,float headYaw,float headPitch){
        return brain.isPanicking() && !(entity instanceof VillagerEntityMCA actor
            && HerSummonModels.isJinkyung(actor.getSkin()));
    }
}
