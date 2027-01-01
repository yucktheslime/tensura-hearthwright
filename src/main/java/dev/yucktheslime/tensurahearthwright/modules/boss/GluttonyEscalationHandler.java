package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks Gluttony-tier boss absorption and escalation (Orc Disaster -> Wither Storm progression hook),
 * with zero-static-link optional-mod detection for Cataclysm, BOMD, Mowzie's Mobs, and Tensura bosses.
 */
public final class GluttonyEscalationHandler {
    public enum EscalationTier {
        DORMANT(0, "Dormant"),
        ORC_DISASTER(1, "Orc Disaster Awakening"),
        GLUTTONY_ASCENDANT(2, "Gluttony Ascendant"),
        WITHER_STORM_THRESHOLD(3, "Wither Storm Calamity");

        private final int level;
        private final String label;

        EscalationTier(int level, String label) {
            this.level = level;
            this.label = label;
        }

        public int level() { return level; }
        public String label() { return label; }
    }

    public static final int PLAYER_KILL_ABSORPTION_WEIGHT = 3;
    /** Players nearby hear about it once per this many kills (a player counts as three). */
    public static final int ANNOUNCE_EVERY = 50;
    private static final Map<UUID, Integer> ABSORPTION_COUNT = new ConcurrentHashMap<>();

    private GluttonyEscalationHandler() {}

    public static EscalationTier computeTier(int absorptions, int orcDisasterThreshold, int witherStormThreshold) {
        if (absorptions >= witherStormThreshold) return EscalationTier.WITHER_STORM_THRESHOLD;
        if (absorptions >= (orcDisasterThreshold + witherStormThreshold) / 2) return EscalationTier.GLUTTONY_ASCENDANT;
        if (absorptions >= orcDisasterThreshold) return EscalationTier.ORC_DISASTER;
        return EscalationTier.DORMANT;
    }

    public static int recordAbsorption(UUID bossOrDimensionKey, int weight) {
        if (bossOrDimensionKey == null) return 0;
        return ABSORPTION_COUNT.merge(bossOrDimensionKey, Math.max(1, weight), Integer::sum);
    }

    public static int getAbsorptionCount(UUID key) {
        return key == null ? 0 : ABSORPTION_COUNT.getOrDefault(key, 0);
    }

    public static void setAbsorptionCount(UUID key, int count) {
        if (key == null) return;
        if (count <= 0) {
            ABSORPTION_COUNT.remove(key);
        } else {
            ABSORPTION_COUNT.put(key, count);
        }
    }

    public static int computeKillAbsorptionWeight(boolean victimIsPlayer) {
        return victimIsPlayer ? PLAYER_KILL_ABSORPTION_WEIGHT : 1;
    }

    public static int recordPlayerKillEscalation(UUID bossId) {
        return recordAbsorption(bossId, PLAYER_KILL_ABSORPTION_WEIGHT);
    }

    public static void clearForTesting() {
        ABSORPTION_COUNT.clear();
    }

    /** Soft check by entity registry ID for gluttony-eligible bosses across Tensura & optional boss mods. */
    public static boolean isGluttonyBossId(String entityTypeId) {
        if (entityTypeId == null) return false;
        String id = entityTypeId.toLowerCase(java.util.Locale.ROOT);
        return id.contains("orc_disaster")
            || id.contains("orc_lord")
            || id.contains("wither")
            || id.contains("true_dragon")
            || id.startsWith("cataclysm:")
            || id.startsWith("bosses_of_mass_destruction:")
            || id.startsWith("mowziesmobs:");
    }

    public static String detectedOptionalBossModsSummary() {
        return String.format("cataclysm=%s, bomd=%s, mowzies=%s, tensura=%s",
            ModCompat.isCataclysmLoaded(), ModCompat.isBomdLoaded(),
            ModCompat.isMowziesLoaded(), ModCompat.isTensuraLoaded());
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!SuperPatchConfig.GLUTTONY_ESCALATION_ENABLED.get()) return;
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity killer)) return;

        ResourceLocation killerId = BuiltInRegistries.ENTITY_TYPE.getKey(killer.getType());
        if (killerId == null || !isGluttonyBossId(killerId.toString())) return;

        int orcThresh = SuperPatchConfig.GLUTTONY_ABSORPTION_THRESHOLD.get();
        int stormThresh = SuperPatchConfig.GLUTTONY_WITHER_STORM_THRESHOLD.get();

        boolean victimIsPlayer = event.getEntity() instanceof ServerPlayer;
        int weight = computeKillAbsorptionWeight(victimIsPlayer);

        int prevCount = getAbsorptionCount(killer.getUUID());
        EscalationTier prevTier = computeTier(prevCount, orcThresh, stormThresh);
        int nextCount = recordAbsorption(killer.getUUID(), weight);
        EscalationTier nextTier = computeTier(nextCount, orcThresh, stormThresh);

        // Heal and empower absorbing boss slightly
        killer.heal(Math.min(20.0f, killer.getMaxHealth() * (victimIsPlayer ? 0.14f : 0.08f)));

        // Dynamic Gluttony escalation on player kill: bump persisted stage + emit lingering GROUND_TRANSFORM scar circle!
        if (victimIsPlayer) {
            ElementalAffinity scarElem = ElementalAffinity.CHAOS;
            if (killer instanceof TrueDragonEntity dragon) {
                dragon.incrementGluttonyStage();
                scarElem = dragon.getElementalAffinity();
            }
            LivingEntity victim = event.getEntity();
            BossSpellController.broadcastCircle(
                level, killer, scarElem, "GROUND_TRANSFORM",
                victim.getX(), victim.getY() + 0.08, victim.getZ(),
                6.0f, BossSpellController.SPELL_CIRCLE_LEAD_TICKS, 120
            );
        }

        if (nextCount / ANNOUNCE_EVERY > prevCount / ANNOUNCE_EVERY) { // not more often: chat is for people
            Component alert = Component.literal(
                killer.getDisplayName().getString() + " has made " + (nextCount / ANNOUNCE_EVERY * ANNOUNCE_EVERY)
                    + " kills. Each kill heals it a little.")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(killer) <= 160.0 * 160.0) {
                    sp.sendSystemMessage(alert);
                }
            }
        }
    }
}
