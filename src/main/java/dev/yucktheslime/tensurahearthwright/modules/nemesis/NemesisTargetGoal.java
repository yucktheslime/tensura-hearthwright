package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

import java.util.Optional;
import java.util.UUID;

/**
 * Clean TargetGoal for betrayed MCA villagers: ONLY targets the specific betrayed player,
 * never aggroing peaceful bystanders.
 */
public final class NemesisTargetGoal extends TargetGoal {
    private static final double RANGE = 32.0;
    private ServerPlayer targetPlayer;

    public NemesisTargetGoal(Mob mob) {
        super(mob, false, false);
    }

    @Override
    public boolean canUse() {
        if(!dev.yucktheslime.tensurahearthwright.compat.McaBridge.isMcaCombatAge(mob))return false;
        NemesisData data = mob.getData(ModAttachments.NEMESIS_DATA.get());
        Optional<UUID> betrayedId = data.betrayedPlayerId();
        if (betrayedId.isEmpty() || mob.getServer() == null) return false;
        ServerPlayer player = mob.getServer().getPlayerList().getPlayer(betrayedId.get());
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) return false;
        if (player.level() != mob.level()) return false;
        if (mob.distanceToSqr(player) > RANGE * RANGE) return false;
        this.targetPlayer = player;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if(!dev.yucktheslime.tensurahearthwright.compat.McaBridge.isMcaCombatAge(mob))return false;
        if (targetPlayer == null || !targetPlayer.isAlive() || targetPlayer.isCreative() || targetPlayer.isSpectator()) {
            return false;
        }
        if (targetPlayer.level() != mob.level()) return false;
        return mob.distanceToSqr(targetPlayer) <= (RANGE * 1.5) * (RANGE * 1.5);
    }

    @Override
    public void start() {
        mob.setTarget(targetPlayer);
        super.start();
    }

    @Override
    public void stop() {
        LivingEntity current = mob.getTarget();
        if (current != null && targetPlayer != null && current.getUUID().equals(targetPlayer.getUUID())) {
            mob.setTarget(null);
        }
        targetPlayer = null;
        super.stop();
    }
}
