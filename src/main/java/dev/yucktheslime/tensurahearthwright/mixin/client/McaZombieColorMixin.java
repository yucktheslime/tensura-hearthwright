package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.UndeadVisuals;
import net.conczin.mca.client.model.CommonVillagerModel;
import net.conczin.mca.client.resources.ColorPalette;
import net.conczin.mca.entity.ai.Genetics;
import net.conczin.mca.entity.ai.Traits;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Draw the exact native MCA infected skin palette at infection progress 1.
 * Actual infection, species, AI and identity stay unchanged; stored dyes are untouched. */
@Pseudo
@Mixin(targets = "net.conczin.mca.client.render.layer.SkinLayer", remap = false)
public abstract class McaZombieColorMixin {
    @Inject(method = "getColor(Lnet/minecraft/world/entity/LivingEntity;F)I", at = @At("HEAD"),
        cancellable = true, require = 0, remap = false)
    private void hearthwright$nativeZombiePalette(LivingEntity entity, float partialTick,
                                                   CallbackInfoReturnable<Integer> cir) {
        if (!UndeadVisuals.zombie(entity)) return;
        var villager = CommonVillagerModel.getVillager(entity);
        if (villager == null) return;
        var genetics = villager.getGenetics();
        float albino = villager.getTraits().hasTrait(Traits.ALBINISM) ? .1f : 1f;
        cir.setReturnValue(ColorPalette.SKIN.getColor(genetics.getGene(Genetics.MELANIN) * albino,
            genetics.getGene(Genetics.HEMOGLOBIN) * albino, 1f));
    }
}
