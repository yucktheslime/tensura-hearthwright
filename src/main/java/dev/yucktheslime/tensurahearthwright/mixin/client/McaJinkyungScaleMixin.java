package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonScale;
import net.conczin.mca.client.render.VillagerLikeEntityMCARenderer;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uniform scale on top of MCA's own villager scale, so the head stays in proportion across stages 1-9. */
@Mixin(value=VillagerLikeEntityMCARenderer.class, remap=false)
public abstract class McaJinkyungScaleMixin {
    @Inject(method="scale(Lnet/minecraft/world/entity/Mob;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at=@At("TAIL"), require=1, remap=false)
    private void hearthwright$uniformHeight(Mob entity, PoseStack pose, float partial, CallbackInfo ci) {
        if (entity instanceof VillagerEntityMCA actor) {
            float f = HerSummonScale.factor(actor);
            if (Math.abs(f - 1f) > 0.001f) {
                float slim = HerSummonModels.isJinkyung(actor.getSkin()) ? HerSummonScale.SLIM : 1f;
                pose.scale(f * slim, f, f * slim);
            }
        }
    }
}
