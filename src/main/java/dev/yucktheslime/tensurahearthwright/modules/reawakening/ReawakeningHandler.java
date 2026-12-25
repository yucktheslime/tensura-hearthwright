package dev.yucktheslime.tensurahearthwright.modules.reawakening;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

/**
 * Module I: Near-Death NPC Reawakening for combat-engaged VillagerEntityMCA instances (descendants and regular MCA villagers).
 * Tier 0 -> 1 (heals to 50% HP, EP boost, buff burst) and Tier 1 -> 2 (heals to 75% HP, mini-boss title, stronger buffs).
 * Strictly capped at tier <= 2 so it never loops.
 * Exempts BYPASSES_INVULNERABILITY (/kill, void, creative kill) and yields to Totem of Undying.
 */
public final class ReawakeningHandler {
    public static final List<String> TIER2_TITLES = List.of(
        "Awakened",
        "Undying",
        "Ascendant",
        "Calamity-Touched"
    );

    private ReawakeningHandler() {}

    /** Exempts /kill, void, and creative kill damage so NPCs can never become unkillable. */
    public static boolean isLethalBypassDamage(DamageSource source) {
        return source != null && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Returns true if the entity holds a Totem of Undying that should take precedence on a lethal blow. */
    public static boolean isHoldingTotem(LivingEntity entity) {
        if (entity == null) return false;
        return entity.getMainHandItem().is(Items.TOTEM_OF_UNDYING)
            || entity.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) return;
        if (isLethalBypassDamage(event.getSource())) return;

        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.REAWAKENING_ENABLED.get()) return;
        if (!ModCompat.isMcaLoaded() || !McaBridge.isMcaVillager(entity)) return;

        // Require combat engagement (damaged by a living entity or currently fighting a target)
        boolean inCombat = event.getSource().getEntity() instanceof LivingEntity
            || entity.getLastHurtByMob() != null
            || (entity instanceof Mob mob && mob.getTarget() != null);
        if (!inCombat) return;

        ReawakeningData data = entity.getData(ModAttachments.REAWAKENING_DATA.get());
        if (data.isMaxTier()) return;

        float maxHp = entity.getMaxHealth();
        if (maxHp <= 0.0f) return;
        float projectedHp = entity.getHealth() - event.getAmount();

        // Let Totem of Undying fire before consuming a reawakening tier on a lethal blow
        if (projectedHp <= 0.0f && isHoldingTotem(entity)) {
            return;
        }

        long gameTime = level.getGameTime();
        if (data.canTriggerTier1()) {
            double threshold = SuperPatchConfig.REAWAKENING_TIER1_HP_THRESHOLD.get();
            if (projectedHp <= maxHp * threshold) {
                double chance = SuperPatchConfig.REAWAKENING_TIER1_CHANCE.get();
                if (chance > 0.0 && entity.getRandom().nextDouble() < chance) {
                    event.setCanceled(true);
                    triggerTier1(level, entity, data, gameTime);
                }
            }
        } else if (data.canTriggerTier2(gameTime, SuperPatchConfig.REAWAKENING_COOLDOWN_TICKS.get())) {
            double threshold = SuperPatchConfig.REAWAKENING_TIER2_HP_THRESHOLD.get();
            if (projectedHp <= maxHp * threshold) {
                double chance = SuperPatchConfig.REAWAKENING_TIER2_CHANCE.get();
                if (chance > 0.0 && entity.getRandom().nextDouble() < chance) {
                    event.setCanceled(true);
                    triggerTier2(level, entity, data, gameTime);
                }
            }
        }
    }

    /**
     * Admin/testing helper: advances an entity to the next reawakening tier if below MAX_TIER.
     * Returns true if a tier transition occurred, false if already at MAX_TIER.
     */
    public static boolean forceReawaken(ServerLevel level, LivingEntity entity) {
        if (level == null || entity == null) return false;
        ReawakeningData data = entity.getData(ModAttachments.REAWAKENING_DATA.get());
        if (data.isMaxTier()) return false;
        long gameTime = level.getGameTime();
        if (data.canTriggerTier1()) {
            triggerTier1(level, entity, data, gameTime);
            return true;
        }
        if (data.tier() == 1) {
            triggerTier2(level, entity, data, gameTime);
            return true;
        }
        return false;
    }

    public static void triggerTier1(ServerLevel level, LivingEntity entity, ReawakeningData current, long gameTime) {
        float targetHp = Math.max(1.0f, Math.max(entity.getHealth(), entity.getMaxHealth() * 0.50f));
        entity.setHealth(Math.min(entity.getMaxHealth(), targetHp));

        ReawakeningData updated = current.withTier1(gameTime);
        entity.setData(ModAttachments.REAWAKENING_DATA.get(), updated);

        double epBoost = SuperPatchConfig.REAWAKENING_TIER1_EP_BOOST.get();
        if (epBoost > 0.0 && TensuraBridge.isAvailable()) {
            TensuraBridge.addEp(entity, epBoost);
        }

        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1));
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 1));

        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, entity.getX(), entity.getY() + 1.0, entity.getZ(), 28, 0.5, 0.8, 0.5, 0.06);
        level.sendParticles(ParticleTypes.ENCHANT, entity.getX(), entity.getY() + 1.1, entity.getZ(), 36, 0.6, 0.9, 0.6, 0.25);
        level.playSound(null, entity.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.85f, 1.15f);

        String name = stripTitlePrefix(entity.getDisplayName().getString());
        notifyNearby(level, entity, Component.literal(name + " defies death in a surge of awakened resolve!")
            .withStyle(ChatFormatting.GOLD));
        TensuraHearthwrightMod.LOGGER.debug("[Reawakening] Tier 1 triggered for {} ({})", name, entity.getUUID());
    }

    public static void triggerTier2(ServerLevel level, LivingEntity entity, ReawakeningData current, long gameTime) {
        float targetHp = Math.max(1.0f, Math.max(entity.getHealth(), entity.getMaxHealth() * 0.75f));
        entity.setHealth(Math.min(entity.getMaxHealth(), targetHp));

        String title = pickTitle(entity);
        ReawakeningData updated = current.withTier2(title, gameTime);
        entity.setData(ModAttachments.REAWAKENING_DATA.get(), updated);

        applyTitleToName(entity, title);

        double epBoost = SuperPatchConfig.REAWAKENING_TIER2_EP_BOOST.get();
        if (epBoost > 0.0 && TensuraBridge.isAvailable()) {
            TensuraBridge.addEp(entity, epBoost);
        }

        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 2));
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1));
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 1));
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 2));
        entity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));

        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, entity.getX(), entity.getY() + 1.0, entity.getZ(), 48, 0.7, 1.0, 0.7, 0.08);
        level.sendParticles(ParticleTypes.END_ROD, entity.getX(), entity.getY() + 1.2, entity.getZ(), 40, 0.7, 1.0, 0.7, 0.09);
        level.playSound(null, entity.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.NEUTRAL, 0.65f, 1.35f);

        String baseName = stripTitlePrefix(entity.getDisplayName().getString());
        notifyNearby(level, entity, Component.literal("[" + title + "] " + baseName + " has transcended mortal limits!")
            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));

        // Module L synergy: a Tier-2 Reawakened NPC may resurface a lost Legendary Weapon
        WeaponLegendHandler.tryResurfaceOnNpc(level, entity, false);

        TensuraHearthwrightMod.LOGGER.debug("[Reawakening] Tier 2 ({}) triggered for {} ({})", title, baseName, entity.getUUID());
    }

    public static String pickTitle(LivingEntity entity) {
        int idx = Math.floorMod(entity.getUUID().hashCode(), TIER2_TITLES.size());
        return TIER2_TITLES.get(idx);
    }

    public static String stripTitlePrefix(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            int close = trimmed.indexOf("] ");
            if (close > 1 && close + 2 < trimmed.length()) {
                return trimmed.substring(close + 2).trim();
            }
        }
        return trimmed;
    }

    public static void applyTitleToName(LivingEntity entity, String title) {
        if (title == null || title.isBlank()) return;
        String currentName = entity.hasCustomName() && entity.getCustomName() != null
            ? entity.getCustomName().getString()
            : entity.getName().getString();
        String baseName = stripTitlePrefix(currentName);
        if (baseName.isBlank()) baseName = "Villager";
        entity.setCustomName(Component.literal("[" + title + "] " + baseName));
        entity.setCustomNameVisible(true);
    }

    private static void notifyNearby(ServerLevel level, LivingEntity origin, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(origin) <= 32.0 * 32.0) {
                player.sendSystemMessage(message);
            }
        }
    }
}
