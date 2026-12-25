package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Server event handler for v0.6.2 Tensura Goblin Society:
 * - v0.6.5: legacy custom Hearthwright forest camp spawning removed entirely; native Tensura goblin
 *   village society is driven by NativeTensuraGoblinSociety.
 * - Right-clicking restrained camp captives to untie & rescue them in-place
 */
public final class GoblinSocietyEventHandler {

    private GoblinSocietyEventHandler() {}

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof LivingEntity target)) return;
        if (!GoblinKidnappingService.isRestrainedCaptive(target)) return;

        // Only camp captives can be directly untied by right-click (abducted captives are freed by defeating their Leader)
        if (!target.getPersistentData().getBoolean(GoblinKidnappingService.TAG_CAMP_CAPTIVE)) return;

        ServerLevel sl = player.serverLevel();
        GoblinKidnappingService.releaseCaptiveInPlace(target);
        GoblinKidnappingService.awardRescueReputationAndGratitude(sl, player, target, true);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
