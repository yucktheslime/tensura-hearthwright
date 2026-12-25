package dev.yucktheslime.tensurahearthwright.modules.reputation;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;
import java.util.Set;

/**
 * Lightweight lore-accuracy extension point gating humanoid reputation reactions:
 * - Naturally humanoid NPCs (MCA villagers, MineColonies citizens/guards, or entities carrying
 *   tensura:races/human_like) are immediately eligible.
 * - Wild non-humanoid monsters/dragons in beast form are excluded unless explicitly marked as
 *   named/tamed/evolved into humanoid form (extension hook for future evolution tables).
 */
public final class HumanoidSocialGate {
    public static final String NBT_HUMANOID_EVOLVED_KEY = "hearthwright_humanoid_social_unlocked";

    private static final Set<String> WILD_BEAST_RACE_HINTS = Set.of(
        "slime", "dragon", "direwolf", "insectar", "spider", "beetle", "lizardman", "beast"
    );

    private HumanoidSocialGate() {}

    /**
     * Pure-logic eligibility check for unit tests and runtime evaluation.
     */
    public static boolean isEligibleForHumanoidReaction(
        boolean isMcaOrColonyHumanoid,
        boolean hasHumanLikeTag,
        boolean isDragonOrBeastForm,
        boolean isNamedAndEvolvedHumanoid,
        boolean requireNamedOrEvolved
    ) {
        if (isMcaOrColonyHumanoid) {
            return true;
        }
        if (isDragonOrBeastForm) {
            return !requireNamedOrEvolved || isNamedAndEvolvedHumanoid;
        }
        if (hasHumanLikeTag) {
            return true;
        }
        return !requireNamedOrEvolved || isNamedAndEvolvedHumanoid;
    }

    /**
     * Runtime entity check (zero entity replacement, zero hard mod links).
     */
    public static boolean canEntityPerformHumanoidReaction(Entity entity) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            return false;
        }
        if (!SuperPatchConfig.REQUIRE_NAMED_OR_EVOLVED_FOR_MONSTER_HUMANOID_SOCIAL.get()) {
            return true;
        }
        return dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate.canUseHumanoidSocial(living);
    }
}
