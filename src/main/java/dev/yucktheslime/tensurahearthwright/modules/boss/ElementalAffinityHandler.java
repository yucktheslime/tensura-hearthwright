package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Applies the 8x8 ElementalAffinityMatrix to incoming damage involving dragons and bosses.
 */
public final class ElementalAffinityHandler {
    private ElementalAffinityHandler() {}

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!SuperPatchConfig.ELEMENTAL_AFFINITY_ENABLED.get()) return;
        LivingEntity defender = event.getEntity();
        if (defender.level().isClientSide) return;

        ElementalAffinity defAffinity = resolveEntityAffinity(defender);
        if (defAffinity == null) return;

        ElementalAffinity atkAffinity = resolveAttackAffinity(event);
        if (atkAffinity == null) return;

        double mult = ElementalAffinityMatrix.multiplier(
            atkAffinity,
            defAffinity,
            SuperPatchConfig.ELEMENTAL_WEAKNESS_MULTIPLIER.get(),
            SuperPatchConfig.ELEMENTAL_RESISTANCE_MULTIPLIER.get()
        );
        if (Math.abs(mult - 1.0) > 0.001) {
            event.setAmount((float) (event.getAmount() * mult));
        }
    }

    public static ElementalAffinity resolveEntityAffinity(Entity entity) {
        if (entity instanceof TrueDragonEntity td) return td.getElementalAffinity();
        if (entity instanceof SecondaryDragonEntity sd) return sd.getElementalAffinity();
        return null;
    }

    private static ElementalAffinity resolveAttackAffinity(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        ElementalAffinity fromAttacker = resolveEntityAffinity(attacker);
        if (fromAttacker != null) return fromAttacker;
        return ElementalAffinityMatrix.inferFromDamageTypeId(event.getSource().getMsgId());
    }
}
