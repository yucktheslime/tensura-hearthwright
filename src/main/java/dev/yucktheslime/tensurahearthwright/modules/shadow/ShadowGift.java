package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

/**
 * What the awakening does to a black slime. It stays the slime it was, of the same race; it carries an effect from then on that nothing takes away,
 * with a sign on the screen, dark violet light around the body (drawn by the clients) and real strength: health, spirit, magicules, aura and blows.
 */
public final class ShadowGift {
    private ShadowGift() {}

    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TensuraHearthwrightMod.MOD_ID);
    public static final DeferredHolder<MobEffect, MobEffect> AWAKENING = EFFECTS.register("shadow_awakening", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A2CFF) {
        /** Not even milk. */
        @Override
        public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effect) {}
    });

    private static final ResourceLocation FLAT = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_gift"), MORE = FLAT.withSuffix("_more");

    public static void register(IEventBus modBus) { EFFECTS.register(modBus); }

    /** Brings the effect and the strength to where the state says they should be. Without an awakening it takes both away. */
    static void refresh(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        double k = s.share();
        int level = s.path() == ShadowState.Path.FULL ? 0 : s.growth();
        MobEffectInstance now = p.getEffect(AWAKENING);
        if (k <= 0) {
            if (now != null) p.removeEffect(AWAKENING);
        } else if (now == null || now.getAmplifier() != level || !now.isInfiniteDuration()) {
            if (now != null) p.removeEffect(AWAKENING);
            p.addEffect(new MobEffectInstance(AWAKENING, MobEffectInstance.INFINITE_DURATION, level, true, false, true));
        }
        give(p.getAttribute(Attributes.MAX_HEALTH), 200 * k, 0);
        give(p.getAttribute(Attributes.ATTACK_DAMAGE), 8 * k, 0.15 * k);
        give(p.getAttribute(Attributes.ATTACK_SPEED), 0.4 * k, 0);
        give(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE), 0.3 * k, 0);
        give(SlimeForm.tensura(p, "max_spiritual_health"), 1200 * k, 0.2 * k);
        give(SlimeForm.tensura(p, "max_magicule"), 80000 * k, 0.4 * k);
        give(SlimeForm.tensura(p, "max_aura"), 40000 * k, 0.3 * k);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** The magicules somebody could hold without the gift: what decides who is stronger than they are. */
    static double bare(ServerPlayer p) {
        double k = ShadowSlime.of(p).share();
        return Math.max(0, ShadowSlime.power(p) / (1 + 0.4 * k) - 80000 * k);
    }

    /** Saved with the player, so that nobody comes back into the game with less room for magicules than they carry. */
    private static void give(AttributeInstance a, double flat, double part) {
        put(a, FLAT, flat, AttributeModifier.Operation.ADD_VALUE);
        put(a, MORE, part, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void put(AttributeInstance a, ResourceLocation id, double amount, AttributeModifier.Operation how) {
        if (a == null) return;
        AttributeModifier old = a.getModifier(id);
        if (old != null && old.operation() == how && Math.abs(old.amount() - amount) < 1.0E-6 || old == null && amount == 0) return;
        a.removeModifier(id);
        if (amount != 0) a.addPermanentModifier(new AttributeModifier(id, amount, how));
    }
}
