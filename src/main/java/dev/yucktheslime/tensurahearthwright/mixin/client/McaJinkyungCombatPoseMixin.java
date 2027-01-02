package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungCombatAnimator;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
    @Unique private JinkyungCombatAnimator.BasePose hearthwright$basePose;
    @Unique private dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungSlouchPose.Saved hearthwright$slouch;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
        at=@At("HEAD"),require=1,remap=false)
    private void hearthwright$restoreNativePose(LivingEntity entity,float limbAngle,float limbDistance,
            float animationProgress,float headYaw,float headPitch,CallbackInfo ci){
        if(hearthwright$slouch!=null){
            hearthwright$slouch.restore((VillagerEntityBaseModelMCA<?>)(Object)this);
            hearthwright$slouch=null;
        }
        if(hearthwright$basePose!=null){
            hearthwright$basePose.restore((VillagerEntityBaseModelMCA<?>)(Object)this);
            hearthwright$basePose=null;
        }
    }
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
        at=@At("TAIL"),require=1,remap=false)
    private void hearthwright$authoredCombatMotion(LivingEntity entity,float limbAngle,float limbDistance,
            float animationProgress,float headYaw,float headPitch,CallbackInfo ci){
        if(entity instanceof VillagerEntityMCA actor){
            int stage=HerSummonModels.stage(actor.getSkin());
            if(stage>0)hearthwright$basePose=JinkyungCombatAnimator.apply(
                (VillagerEntityBaseModelMCA<?>)(Object)this,actor,stage,limbDistance);
            if(stage==1&&HerSummonModels.isJinkyung(actor.getSkin()))
                hearthwright$slouch=dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungSlouchPose.apply(
                    (VillagerEntityBaseModelMCA<?>)(Object)this,actor,limbDistance);
        }
    }
    @Redirect(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
        at=@At(value="INVOKE",target="Lnet/conczin/mca/entity/ai/brain/VillagerBrain;isPanicking()Z",remap=false),
        require=1,remap=false)
    private boolean hearthwright$noCivilianFlail(VillagerBrain<?> brain,LivingEntity entity,
            float limbAngle,float limbDistance,float animationProgress,float headYaw,float headPitch){
        return brain.isPanicking() && !(entity instanceof VillagerEntityMCA actor
            && HerSummonModels.isJinkyung(actor.getSkin()));
    }
}
