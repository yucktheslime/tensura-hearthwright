package dev.yucktheslime.tensurahearthwright.modules.heirloom;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Heirloom Blade Dual-Presence Aura (Phase 2 Hardened).
 * - Grants a short refreshing Resistance duration (default 60 ticks refreshed every 20 ticks) to nearby
 *   MCA villagers, vanilla villagers, and MineColonies citizens ONLY while an MCA friend (>= configured hearts)
 *   AND a MineColonies guard are simultaneously in anchor range, so chunk-unloaded entities never keep Resistance indefinitely.
 * - Computes the global union of currently valid protected entities across ALL active player anchors before stripping,
 *   so overlapping players carrying the blade near the same town never strip each other's aura.
 * - Strips Resistance immediately on anchor exit, entity death, player logout, dimension change, or stale reload.
 */
public final class HeirloomBladeAuraHandler {
    private static final String AURA_TAG = "tensura_hearthwright_aura_active";
    private static final ResourceLocation ADV_MCA_FRIEND = ResourceLocation.parse("mca:friend");
    private static final ResourceLocation ADV_GUARD_TOWER = ResourceLocation.parse("minecolonies:minecolonies/build_guard_tower");
    private static final ResourceLocation ADV_LOW_MAGISTEEL = ResourceLocation.parse("tensura:low_magisteel");

    /** Maps buffed entity UUID -> last known dimension key for targeted O(1) lookup on strip. */
    private static final Map<UUID, ResourceKey<Level>> TRACKED_BUFFED = new HashMap<>();

    private HeirloomBladeAuraHandler() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.HEIRLOOM_AURA_ENABLED.get()) return;
        int interval = Math.max(1, SuperPatchConfig.HEIRLOOM_REFRESH_INTERVAL_TICKS.get());
        if (event.getServer().getTickCount() % interval != 0) return;
        reconcileAura(event.getServer(), null);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        if (entity.getTags().contains(AURA_TAG)) {
            stripAura(entity);
            TRACKED_BUFFED.remove(entity.getUUID());
        }
        // If an anchor (MCA friend or MineColonies guard) or blade-holder died, immediately recompute global union
        if (entity.level() instanceof ServerLevel sl
            && (entity instanceof ServerPlayer || McaBridge.isMcaVillager(entity) || MineColoniesBridge.isColonyGuard(entity))) {
            reconcileAura(sl.getServer(), entity instanceof ServerPlayer ? entity.getUUID() : null);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.getServer() != null) {
            reconcileAura(sp.getServer(), sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.getServer() != null) {
            reconcileAura(sp.getServer(), null);
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof LivingEntity living
            && living.getTags().contains(AURA_TAG)
            && !TRACKED_BUFFED.containsKey(living.getUUID())) {
            // Chunk reloaded with a stale aura tag from before unload: strip cleanly; next reconcile re-applies if still covered
            stripAura(living);
        }
    }

    private static void reconcileAura(MinecraftServer server, UUID excludedPlayerUuid) {
        ResourceLocation bladeId = ResourceLocation.tryParse(SuperPatchConfig.HEIRLOOM_BLADE_ITEM_ID.get());
        if (bladeId == null) return;

        double anchorRadius = SuperPatchConfig.HEIRLOOM_ANCHOR_RADIUS.get();
        double buffRadius = SuperPatchConfig.HEIRLOOM_BUFF_RADIUS.get();
        double scanRadius = Math.max(anchorRadius, buffRadius);
        double anchorR2 = anchorRadius * anchorRadius;
        double buffR2 = buffRadius * buffRadius;
        int minHearts = SuperPatchConfig.HEIRLOOM_FRIEND_MIN_HEARTS.get();

        // 1. Compute global union of currently valid protected entities across ALL active player anchors
        Map<UUID, LivingEntity> desiredUnion = new HashMap<>();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (excludedPlayerUuid != null && excludedPlayerUuid.equals(player.getUUID())) continue;
            if (player.isSpectator() || !player.isAlive()) continue;
            if (!isHoldingBlade(player, bladeId)) continue;
            if (SuperPatchConfig.HEIRLOOM_REQUIRE_ADVANCEMENTS.get() && !hasRequiredAdvancements(server, player)) continue;

            AABB box = player.getBoundingBox().inflate(scanRadius);
            List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive);

            boolean hasFriendAnchor = false;
            boolean hasGuardAnchor = false;

            for (LivingEntity e : nearby) {
                if (e.distanceToSqr(player) > anchorR2) continue;
                if (!hasFriendAnchor && McaBridge.isMcaVillager(e) && McaBridge.getHearts(e, player) >= minHearts) {
                    hasFriendAnchor = true;
                }
                if (!hasGuardAnchor && MineColoniesBridge.isColonyGuard(e)) {
                    hasGuardAnchor = true;
                }
                if (hasFriendAnchor && hasGuardAnchor) break;
            }

            if (!hasFriendAnchor || !hasGuardAnchor) continue;

            for (LivingEntity e : nearby) {
                if (e.distanceToSqr(player) > buffR2) continue;
                if (isBuffTarget(e)) {
                    desiredUnion.put(e.getUUID(), e);
                }
            }
        }

        // 2. Refresh short Resistance duration (default 60 ticks) on every entity in the global union
        int duration = SuperPatchConfig.HEIRLOOM_RESISTANCE_TICKS.get();
        int amplifier = SuperPatchConfig.HEIRLOOM_RESISTANCE_AMPLIFIER.get();

        for (Map.Entry<UUID, LivingEntity> entry : desiredUnion.entrySet()) {
            LivingEntity target = entry.getValue();
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, amplifier, true, false, true));
            target.addTag(AURA_TAG);
            TRACKED_BUFFED.put(entry.getKey(), target.level().dimension());
        }

        // 3. Strip ONLY entities not in desiredUnion (so Player B leaving never strips Player A's protected entities)
        TRACKED_BUFFED.entrySet().removeIf(entry -> {
            UUID uuid = entry.getKey();
            if (desiredUnion.containsKey(uuid)) return false;

            ServerLevel preferred = server.getLevel(entry.getValue());
            Entity entity = preferred != null ? preferred.getEntity(uuid) : null;
            if (entity == null) {
                for (ServerLevel level : server.getAllLevels()) {
                    entity = level.getEntity(uuid);
                    if (entity != null) break;
                }
            }
            if (entity instanceof LivingEntity living && living.getTags().contains(AURA_TAG)) {
                stripAura(living);
            }
            return true;
        });
    }

    private static void stripAura(LivingEntity living) {
        living.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        living.removeTag(AURA_TAG);
    }

    private static boolean isHoldingBlade(ServerPlayer player, ResourceLocation bladeId) {
        return matchesItem(player.getMainHandItem(), bladeId) || matchesItem(player.getOffhandItem(), bladeId);
    }

    private static boolean matchesItem(ItemStack stack, ResourceLocation id) {
        return !stack.isEmpty() && id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static boolean hasRequiredAdvancements(MinecraftServer server, ServerPlayer player) {
        return hasAdvancement(server, player, ADV_MCA_FRIEND)
            && hasAdvancement(server, player, ADV_GUARD_TOWER)
            && hasAdvancement(server, player, ADV_LOW_MAGISTEEL);
    }

    private static boolean hasAdvancement(MinecraftServer server, ServerPlayer player, ResourceLocation id) {
        AdvancementHolder holder = server.getAdvancements().get(id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static boolean isBuffTarget(LivingEntity entity) {
        return McaBridge.isMcaVillager(entity)
            || MineColoniesBridge.isColonyCitizen(entity)
            || entity instanceof Villager;
    }
}
