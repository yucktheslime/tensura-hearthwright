package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.procreation.ProcreationHookHandler;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Pregnancy;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Pregnancy.class, remap = false)
public abstract class PregnancyMixin {
    /**
     * MCA 7.7.x player<->villager procreation (VillagerCommandHandler "procreate" -> startProcreating -> gestation)
     * never creates a BabyItem: when gestation ends, Pregnancy#tick -> getFather().ifPresent -> createChild(gender, father)
     * spawns the child directly. Hook that return so natural children receive inheritance too.
     */
    @Inject(
        method = "createChild(Lnet/conczin/mca/entity/ai/relationship/Gender;Lnet/conczin/mca/entity/VillagerEntityMCA;)Lnet/conczin/mca/entity/VillagerEntityMCA;",
        at = @At("RETURN"),
        require = 0
    )
    private void tensuraHearthwright$afterNaturalCreateChild(
        net.conczin.mca.entity.ai.relationship.Gender gender,
        VillagerEntityMCA father,
        CallbackInfoReturnable<VillagerEntityMCA> cir
    ) {
        ProcreationHookHandler.onNaturalGestationChildBorn(this.mother, father, cir.getReturnValue());
    }

    @Shadow
    @Final
    private VillagerEntityMCA mother;

    @Inject(
        method = "procreate(Lnet/minecraft/world/entity/Entity;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void tensuraHearthwright$afterVillagerProcreate(Entity spouse, CallbackInfo ci) {
        ProcreationHookHandler.tagNaturalBirthBabies(this.mother, spouse);
    }
}
