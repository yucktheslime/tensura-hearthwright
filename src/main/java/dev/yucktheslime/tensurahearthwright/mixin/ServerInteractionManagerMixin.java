package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.procreation.ProcreationHookHandler;
import it.unimi.dsi.fastutil.objects.Object2LongArrayMap;
import net.conczin.mca.server.ServerInteractionManager;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(value = ServerInteractionManager.class, remap = false)
public abstract class ServerInteractionManagerMixin {
    @Shadow
    @Final
    private Object2LongArrayMap<UUID> procreateMap;

    @Inject(
        method = "procreate(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void tensuraHearthwright$onPlayerProcreateHead(ServerPlayer sender, CallbackInfo ci) {
        if (ProcreationHookHandler.handlePlayerPlayerProcreateHead(sender, this.procreateMap)) {
            ci.cancel();
        }
    }

    @Inject(
        method = "procreate(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void tensuraHearthwright$onPlayerProcreateTail(ServerPlayer sender, CallbackInfo ci) {
        ProcreationHookHandler.handlePlayerPlayerProcreateTail(sender);
    }
}
