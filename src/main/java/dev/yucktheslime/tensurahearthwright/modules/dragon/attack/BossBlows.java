package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A wild True Dragon is a boss and hits like one, with claws, breath and spells alike. The numbers of its attacks were made for 20 hearts of health,
 * and Tensura's strong ones have thousands, so every blow also takes at least a share of the victim's full health. Armor still softens it.
 * A bonded dragon keeps its old strength.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class BossBlows {
    private BossBlows() {}

    /** The boost alone never goes above this. Iron's Spells of this strength already do more and stay as they are. */
    static final float MOST = 60;

    /** The blow before armor. Claws and teeth hit half again as hard as spells; other dragons lose a small share, so their fights last. */
    static float blow(float base, float times, float share, boolean claws, float fullHealth, boolean victimIsDragon) {
        double part = victimIsDragon ? share * 0.15 : claws ? share * 1.5 : share;
        return (float) Math.max(Math.max(base, Math.min(base * times, MOST)), fullHealth * part);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof TrueDragonEntity dragon) || event.getAmount() <= 0 || event.getSource().is(TrueDamage.CHAOS)) return;
        if ("true_dragon".equals(event.getSource().typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse(""))) return; // has its own share
        LivingEntity victim = event.getEntity();
        if (!dragon.isPactBound()) boost(event, dragon, victim);
        if (TrueDamage.chaos(dragon) && TrueDamage.chaosBlow(dragon, event.getSource().getDirectEntity(), victim, event.getAmount())) event.setCanceled(true);
    }

    private static void boost(LivingIncomingDamageEvent event, TrueDragonEntity dragon, LivingEntity victim) {
        boolean rival = victim instanceof TrueDragonEntity || DragonDuel.isIafDragon(victim);
        event.setAmount(blow(event.getAmount(), SuperPatchConfig.DRAGON_BLOW_TIMES.get().floatValue(), SuperPatchConfig.DRAGON_BLOW_SHARE.get().floatValue(),
            event.getSource().getDirectEntity() == dragon, victim.getMaxHealth(), rival));
    }
}
