package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.shadow.McaSlimeEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="net.conczin.mca.network.c2s.DestinyMessage",remap=false)
public abstract class McaDestinyClosedMixin {
    @Shadow public abstract boolean isClosing();
    @Inject(method="handle(Lnet/minecraft/world/entity/player/Player;)V",at=@At("TAIL"),remap=false)
    private void hearthwright$firstJoinCommitted(Player actor,CallbackInfo ci){
        if(isClosing()&&actor instanceof ServerPlayer p)McaSlimeEntry.destinyClosed(p);
    }
}
