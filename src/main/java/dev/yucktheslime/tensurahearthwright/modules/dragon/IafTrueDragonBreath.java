package dev.yucktheslime.tensurahearthwright.modules.dragon;

import net.minecraft.world.entity.LivingEntity;

import java.util.UUID;

/**
 * Ice and Fire dragons only use Ice and Fire's own breath, before and after they ascend. We add no beam, sigils or extra damage to them. What is
 * left here keeps our other dragons' attacks away from an Ice and Fire dragon's owner and from the other dragons of that owner.
 */
public final class IafTrueDragonBreath {
    private IafTrueDragonBreath() {}

    public static boolean isProtectedTarget(LivingEntity caster, LivingEntity target) {
        if (!IafWyvernAscension.isIafWyvern(caster)) return false;
        UUID owner = IafWyvernAscension.realOwner(caster);
        return owner != null && (owner.equals(target.getUUID()) || owner.equals(IafWyvernAscension.realOwner(target)));
    }
}
