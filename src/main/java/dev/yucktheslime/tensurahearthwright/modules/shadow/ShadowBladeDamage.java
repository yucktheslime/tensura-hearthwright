package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/** A real direct hit from the currently manifested owner blade, with its own mitigation tags. */
public final class ShadowBladeDamage {
    public static final ResourceKey<DamageType> KIND = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_blade"));
    private ShadowBladeDamage() {}

    /** Preserve the ordinary direct attack and its native call order unless the source is authenticated. */
    public static DamageSource source(ServerPlayer p, DamageSource ordinary) {
        if (!SuperPatchConfig.SHADOW_SLIME.get() || !ordinary.is(DamageTypes.PLAYER_ATTACK)
            || ordinary.getDirectEntity()!=p || ordinary.getEntity()!=p
            || !ShadowArms.activeOwnerBlade(p.getMainHandItem(),p)) return ordinary;
        var type = p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(KIND).orElse(null);
        return type==null ? ordinary : new DamageSource(type,p,p);
    }

    public static boolean isDirect(DamageSource source, LivingEntity actor) {
        return actor instanceof ServerPlayer p && source.is(KIND)
            && source.getDirectEntity()==p && source.getEntity()==p
            && SuperPatchConfig.SHADOW_SLIME.get() && ShadowArms.activeOwnerBlade(p.getMainHandItem(),p);
    }
}
