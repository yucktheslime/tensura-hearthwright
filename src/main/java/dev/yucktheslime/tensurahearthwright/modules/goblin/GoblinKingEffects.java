package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * v0.6.3 Goblin King Sovereignty status effect ({@code tensura_hearthwright:goblin_king_sovereignty}).
 * Applied to whichever native Tensura goblin/hobgoblin is dynamically designated Goblin King
 * (strongest by EP, else max HP / hobgoblin tier) or crowned by the Goblin King's Scepter.
 * Visible gold aura particles + subtle stat boost, so the King is recognizable at a glance.
 */
public final class GoblinKingEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, TensuraHearthwrightMod.MOD_ID);

    /** The slight protection of Luminous; what it does is in LuminousTalk. A little health comes back every 20, 15 or 10 seconds. */
    public static final DeferredHolder<MobEffect, MobEffect> LUMINOUS_BLESSING = MOB_EFFECTS.register("luminous_blessing",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xD8D4F2) {
                @Override
                public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % Math.max(200, 400 - 100 * amplifier) == 0; }

                @Override
                public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity entity, int amplifier) {
                    if (entity.getHealth() < entity.getMaxHealth()) entity.heal(1f);
                    return true;
                }
            });

    public static final DeferredHolder<MobEffect, MobEffect> GOBLIN_KING_SOVEREIGNTY = MOB_EFFECTS.register(
            "goblin_king_sovereignty",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE6B830, ParticleTypes.WAX_ON) {
                // TH-57: vanilla only emits the effect particle now and then, so the "gold aura" was barely visible.
                // Add a steady gold aura ring of wax/glow particles around the bearer every 4 ticks (server side, sent to clients).
                @Override
                public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
                    return duration % 4 == 0;
                }

                @Override
                public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity entity, int amplifier) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                        double r = Math.max(0.45, entity.getBbWidth() * 0.9 + 0.15);
                        double base = entity.getY() + 0.1;
                        double h = entity.getBbHeight();
                        for (int i = 0; i < 6; i++) {
                            double a = (entity.tickCount * 0.25) + i * (Math.PI / 3.0);
                            double y = base + ((entity.tickCount / 4 + i) % 8) / 8.0 * h;
                            sl.sendParticles(ParticleTypes.WAX_ON, entity.getX() + Math.cos(a) * r, y, entity.getZ() + Math.sin(a) * r, 1, 0.02, 0.02, 0.02, 0.0);
                        }
                        sl.sendParticles(ParticleTypes.WAX_OFF, entity.getX(), base + h + 0.25, entity.getZ(), 2, 0.25, 0.1, 0.25, 0.0);
                    }
                    return true;
                }
            }
                    .addAttributeModifier(Attributes.MAX_HEALTH,
                            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "goblin_king_sovereignty_health"),
                            20.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE,
                            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "goblin_king_sovereignty_attack"),
                            3.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ARMOR,
                            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "goblin_king_sovereignty_armor"),
                            3.0, AttributeModifier.Operation.ADD_VALUE)
    );

    private GoblinKingEffects() {}

    public static void register(IEventBus modEventBus) {
        MOB_EFFECTS.register(modEventBus);
    }

    public static Holder<MobEffect> sovereignty() {
        return GOBLIN_KING_SOVEREIGNTY;
    }
}
