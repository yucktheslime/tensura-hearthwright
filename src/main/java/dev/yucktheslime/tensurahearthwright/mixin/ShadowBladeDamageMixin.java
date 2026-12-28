package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBladeDamage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Change only the damage source issued by the vanilla player melee attack path. */
@Mixin(Player.class)
public abstract class ShadowBladeDamageMixin {
    @Redirect(method="attack(Lnet/minecraft/world/entity/Entity;)V",
        at=@At(value="INVOKE", target="Lnet/minecraft/world/damagesource/DamageSources;playerAttack(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/damagesource/DamageSource;"),
        require=0)
    private DamageSource hearthwright$manifestedBladeSource(DamageSources sources, Player player) {
        DamageSource ordinary = sources.playerAttack(player);
        return player instanceof ServerPlayer p ? ShadowBladeDamage.source(p,ordinary) : ordinary;
    }
}
