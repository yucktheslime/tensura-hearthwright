package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.evolution.DeathKnightArmorPolicy;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="io.github.manasmods.manascore.race.impl.RaceStorage",remap=false)
public abstract class DeathKnightRaceStorageMixin {
    @Shadow protected abstract LivingEntity getOwner();
    @Inject(method="setRace(Lio/github/manasmods/manascore/race/api/ManasRaceInstance;ZZLnet/minecraft/network/chat/MutableComponent;)Z",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void hearthwright$armorCommit(ManasRaceInstance next,boolean evolution,boolean teleport,
            MutableComponent message,CallbackInfoReturnable<Boolean> cir) {
        if(evolution && next!=null && !DeathKnightArmorPolicy.allows(getOwner(),next.getRaceId().toString()))cir.setReturnValue(false);
    }
}
