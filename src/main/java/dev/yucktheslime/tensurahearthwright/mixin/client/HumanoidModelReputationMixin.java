package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.reputation.ReputationReactionClientAdapter;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only, non-destructive @Inject (defaultRequire = 0) on vanilla HumanoidModel#setupAnim
 * so v0.5.0 Reputation Reaction poses render cleanly on MCA villagers, MineColonies citizens,
 * and standard humanoids without replacing any entity or model.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelReputationMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void tensuraHearthwright$applyReputationReaction(
        T entity,
        float limbSwing,
        float limbSwingAmount,
        float ageInTicks,
        float netHeadYaw,
        float headPitch,
        CallbackInfo ci
    ) {
        if (entity != null && ReputationReactionClientAdapter.hasActiveReaction(entity.getId())) {
            ReputationReactionClientAdapter.applyToHumanoidModel(entity, (HumanoidModel<?>) (Object) this, ageInTicks);
        }
        // NeoForge 21.1 has no ArmPose.create. MCA has its own setupAnim hook.
        if ((Object) this instanceof net.minecraft.client.model.PlayerModel<?> playerModel) {
            dev.yucktheslime.tensurahearthwright.client.shadow.ShadowChargePose.applyModel(playerModel, entity);
        }
    }
}
