package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.shadow.McaSlimeEntry;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="net.conczin.mca.server.ServerInteractionManager",remap=false)
public abstract class McaDestinyFirstJoinMixin {
    /** Native onPlayerJoin adds this 3600-tick effect even when our launch HEAD
     * postpones its editor. Suppress only that MCA invisibility add for deferred
     * players; leave existing invisibility and the native actual editor alone. */
    @Redirect(method="onPlayerJoin(Lnet/minecraft/server/level/ServerPlayer;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),remap=false)
    private boolean hearthwright$avoidDeferredInvisibility(ServerPlayer p,MobEffectInstance effect){
        if(McaSlimeEntry.deferred(p)&&effect.getEffect().equals(MobEffects.INVISIBILITY))return false;
        return p.addEffect(effect);
    }
    @Inject(method="launchDestiny(Lnet/minecraft/server/level/ServerPlayer;)V",at=@At("HEAD"),cancellable=true,remap=false)
    private static void hearthwright$waitForReincarnation(ServerPlayer p,CallbackInfo ci){
        if(McaSlimeEntry.deferDestiny(p))ci.cancel();
    }
}
