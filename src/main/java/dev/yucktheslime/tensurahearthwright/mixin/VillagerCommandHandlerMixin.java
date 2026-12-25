package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.procreation.ProcreationHookHandler;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.interaction.VillagerCommandHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VillagerCommandHandler.class, remap = false)
public abstract class VillagerCommandHandlerMixin {
    /**
     * MCA 7.7.x declares {@code entity} on the superclass EntityCommandHandler, not on
     * VillagerCommandHandler itself, so a @Shadow field fails to locate it (live-client finding).
     * Resolve it reflectively from the class hierarchy instead.
     */
    private VillagerEntityMCA tensuraHearthwright$villager() {
        for (Class<?> c = this.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField("entity");
                f.setAccessible(true);
                Object v = f.get(this);
                return v instanceof VillagerEntityMCA mca ? mca : null;
            } catch (NoSuchFieldException ignored) {
                // keep walking up
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    @Inject(
        method = "handle(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void tensuraHearthwright$onVillagerCommand(ServerPlayer player, String command, CallbackInfoReturnable<Boolean> cir) {
        if ("procreate".equals(command) && ProcreationHookHandler.handlePlayerVillagerProcreate(player, this.tensuraHearthwright$villager())) {
            cir.setReturnValue(true);
        }
    }
}
