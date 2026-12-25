package dev.yucktheslime.tensurahearthwright.modules.combat;

import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.modules.pvp.PvpGuardDefenseHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Phase 3 Module B: Active Tensura Combat Spellcasting AI Goal for MCA descendants.
 * Attached to VillagerEntityMCA instances that hold DescendantTensuraData with inherited skills.
 *
 * Safety & AI coexistence guarantees:
 * - Resolves combat targets from Mob#getTarget() OR MCA Brain (ATTACK_TARGET / NEAREST_GUARD_ENEMY).
 * - Respects COEXIST / YIELD / SUPPRESS casting modes and keeps Goal.Flag.LOOK + lookControl aligned.
 * - Aims toward target eye position before invoking ManasSkill#onPressed so directional skills fire accurately.
 * - Tracks active non-instant/channeled casts and always releases them cleanly via ManasSkill#onRelease in stop().
 * - Strict friendly-fire exclusion: never casts at self, parents/family, allied team/kingdom members,
 *   peaceful MineColonies citizens, or non-aggressor players.
 */
public final class DescendantTensuraCastGoal extends Goal {
    private static final double YIELD_MELEE_DISTANCE_SQ = 4.5 * 4.5;
    private static final int MAX_CHANNEL_TICKS = 10;

    private final Mob mob;
    private int cooldownTicks = 20;
    private TensuraBridge.ActiveSkillCast activeCast = null;
    private int channelTicks = 0;

    public DescendantTensuraCastGoal(Mob mob) {
        this.mob = mob;
        updateFlagsForMode();
    }

    private void updateFlagsForMode() {
        SuperPatchConfig.CastingMode mode = SuperPatchConfig.DESCENDANT_CASTING_MODE.get();
        if (mode == SuperPatchConfig.CastingMode.SUPPRESS) {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        } else {
            this.setFlags(EnumSet.of(Flag.LOOK));
        }
    }

    @Override
    public boolean canUse() {
        if (!SuperPatchConfig.DESCENDANT_ACTIVE_CASTING_AI.get() || !ModCompat.isTensuraLoaded()) return false;
        if (!mob.isAlive() || mob.level().isClientSide) return false;
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return false;
        }

        DescendantTensuraData data = mob.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (data.inheritedSkillIds().isEmpty()) return false;

        LivingEntity target = McaBridge.getCurrentAttackTarget(mob);
        if (!isValidHostileTarget(target)) return false;

        double maxRange = SuperPatchConfig.DESCENDANT_CAST_RANGE.get();
        double distSq = mob.distanceToSqr(target);
        if (distSq > maxRange * maxRange) return false;

        if (SuperPatchConfig.DESCENDANT_CASTING_MODE.get() == SuperPatchConfig.CastingMode.YIELD
            && distSq < YIELD_MELEE_DISTANCE_SQ) {
            return false;
        }

        OptionalDouble mp = TensuraBridge.getMagicules(mob);
        if (mp.isPresent() && mp.getAsDouble() < SuperPatchConfig.DESCENDANT_CAST_MIN_MAGICULES.get()) {
            return false;
        }

        return mob.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        if (activeCast == null || !activeCast.channeled()) {
            return false;
        }
        if (!mob.isAlive() || mob.level().isClientSide) return false;
        if (channelTicks >= MAX_CHANNEL_TICKS) return false;

        LivingEntity target = McaBridge.getCurrentAttackTarget(mob);
        if (!isValidHostileTarget(target)) return false;

        double maxRange = SuperPatchConfig.DESCENDANT_CAST_RANGE.get();
        return mob.distanceToSqr(target) <= maxRange * maxRange;
    }

    @Override
    public void start() {
        updateFlagsForMode();
        activeCast = null;
        channelTicks = 0;

        LivingEntity target = McaBridge.getCurrentAttackTarget(mob);
        if (!isValidHostileTarget(target)) return;

        if (SuperPatchConfig.DESCENDANT_CASTING_MODE.get() == SuperPatchConfig.CastingMode.SUPPRESS) {
            mob.getNavigation().stop();
        }
        aimAtTarget(target);

        List<String> skills = mob.getData(ModAttachments.DESCENDANT_TENSURA.get()).inheritedSkillIds();
        Optional<TensuraBridge.ActiveSkillCast> started = TensuraBridge.tryStartInheritedSkillCast(mob, target, skills, 0);
        if (started.isPresent()) {
            TensuraBridge.ActiveSkillCast cast = started.get();
            if (cast.channeled()) {
                activeCast = cast;
            }
            cooldownTicks = SuperPatchConfig.DESCENDANT_CAST_COOLDOWN_TICKS.get();
        } else {
            cooldownTicks = Math.max(20, SuperPatchConfig.DESCENDANT_CAST_COOLDOWN_TICKS.get() / 2);
        }
    }

    @Override
    public void tick() {
        if (activeCast == null || !activeCast.channeled()) return;
        channelTicks++;
        LivingEntity target = McaBridge.getCurrentAttackTarget(mob);
        if (isValidHostileTarget(target)) {
            aimAtTarget(target);
        }
    }

    @Override
    public void stop() {
        TensuraBridge.ActiveSkillCast pending = activeCast;
        int held = channelTicks;
        activeCast = null;
        channelTicks = 0;
        if (pending != null && pending.channeled()) {
            try {
                LivingEntity target = McaBridge.getCurrentAttackTarget(mob);
                if (target != null && target.isAlive()) {
                    aimAtTarget(target);
                }
                TensuraBridge.releaseSkillCast(mob, pending, held);
            } catch (Throwable ignored) {
                // Never allow interrupted channel release to crash entity tick
            }
        }
    }

    private void aimAtTarget(LivingEntity target) {
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        TensuraBridge.aimCasterAtTarget(mob, target);
    }

    private boolean isValidHostileTarget(LivingEntity target) {
        if (target == null || !target.isAlive() || target == mob) return false;
        if (KingdomCompatBridge.areAllied(mob, target)) return false;
        if (MineColoniesBridge.isColonyCitizen(target)) return false;
        if (McaBridge.isRelativeOf(mob, target.getUUID())) return false;

        if (target instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) return false;
            return PvpGuardDefenseHandler.isActivePvpAggressorForAnyRelativeOrOwner(mob, player, mob.level().getGameTime());
        }
        return true;
    }
}
