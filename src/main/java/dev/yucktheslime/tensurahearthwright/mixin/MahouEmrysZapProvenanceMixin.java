package dev.yucktheslime.tensurahearthwright.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieMahouAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The only native 1.36.32 true-Zap spawn site. It receives actual paying player
 * separately from the intermediary being used as the visual lightning origin. */
@Pseudo
@Mixin(targets="stepsword.mahoutsukai.item.emrys.StaffEmrys",remap=false)
public abstract class MahouEmrysZapProvenanceMixin {
    @WrapOperation(method="zap(Lnet/minecraft/world/entity/LivingEntity;ZLnet/minecraft/world/entity/player/Player;)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1,remap=false)
    private static boolean hearthwright$rememberZapPayer(Level world,Entity zap,Operation<Boolean> original,
              LivingEntity intermediary,boolean ignoreZapped,Player payer){
        CrossReverieMahouAccess.noteZapPayer(zap,payer);
        return original.call(world,zap);
    }
}
