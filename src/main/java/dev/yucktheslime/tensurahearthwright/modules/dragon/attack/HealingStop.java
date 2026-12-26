package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/** Whatever a True Dragon wounds cannot heal for a few seconds, however strong its regeneration is. Players are left out, and so are other True Dragons. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class HealingStop {
    private static final String UNTIL = "tensura_hearthwright_no_healing_until";

    private HealingStop() {}

    @SubscribeEvent
    public static void onWound(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        int seconds = SuperPatchConfig.DRAGON_STOPS_HEALING.get();
        if (seconds <= 0 || event.getNewDamage() <= 0 || victim.level().isClientSide || victim instanceof Player || victim instanceof TrueDragonEntity) return;
        if (event.getSource().getEntity() instanceof TrueDragonEntity) victim.getPersistentData().putLong(UNTIL, victim.level().getGameTime() + seconds * 20L);
    }

    /** Also asked by Tensura's own regeneration, see TensuraHealingMixin. */
    public static boolean stopped(LivingEntity e) {
        if (e.level().isClientSide) return false;
        long until = e.getPersistentData().getLong(UNTIL), left = until - e.level().getGameTime();
        // a clock that was set back must not stop it forever
        return until != 0 && left > 0 && left <= 1200;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHeal(LivingHealEvent event) { if (stopped(event.getEntity())) event.setCanceled(true); }
}
