package dev.yucktheslime.tensurahearthwright.body;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Adult-only gating for Hearthwright body morphs.
 * Babies, MCA children, and MCA teens ALWAYS return false and retain unmodified vanilla MCA geometry.
 */
public final class HearthwrightAgeGate {
    private HearthwrightAgeGate() {}

    public static boolean isShapeableAdult(LivingEntity entity) {
        if (entity == null || entity.isBaby()) {
            return false;
        }
        if (entity instanceof Player) {
            return true;
        }
        // For MCA villagers (detected safely via reflection), strictly require AgeState.ADULT
        if (McaBridge.isMcaVillager(entity)) {
            return McaBridge.isMcaVillagerAdult(entity);
        }
        return false;
    }

    /**
     * Returns true if this entity is an eligible adult female (or player opting into Hearthwright mode).
     */
    public static boolean isAdultFemaleOrPlayer(LivingEntity entity) {
        if (!isShapeableAdult(entity)) {
            return false;
        }
        if (entity instanceof Player) {
            return true;
        }
        return McaBridge.isMcaVillagerFemale(entity);
    }
}
