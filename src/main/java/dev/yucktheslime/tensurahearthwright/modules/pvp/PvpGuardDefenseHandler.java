package dev.yucktheslime.tensurahearthwright.modules.pvp;

import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Phase 3 Module E: MCA PvP Guard & Family Retaliation (multi-aggressor hardened).
 * Tracks hostile ServerPlayer aggressors per victim (victimUUID -> Map<aggressorUUID, expiryGameTime>),
 * allowing nearby MCA guards (friends/following) and MCA family/following villagers of the victim to
 * retaliate ONLY against active hostile aggressors while their memory windows are active.
 *
 * Strict safety rules:
 * - Resolves indirect PvP (arrows, spells, summons) via DamageSource#getEntity() and ignores self-damage.
 * - Never targets self, owner, allied team members, kingdom allies, relatives of the aggressor, or MineColonies citizens.
 * - Immediately clears Mob#setTarget(null) AND MCA Brain memories (ATTACK_TARGET + NEAREST_GUARD_ENEMY)
 *   on aggressor death, victim death, logout, dimension change, or expiry so Brain AI never re-acquires stale targets.
 */
public final class PvpGuardDefenseHandler {
    private static final Map<UUID, Map<UUID, Long>> AGGRESSORS_BY_VICTIM = new ConcurrentHashMap<>();
    private static int tickCounter = 0;

    private PvpGuardDefenseHandler() {}

    public static boolean isActivePvpAggressorFor(UUID victimUuid, UUID candidateUuid, long gameTime) {
        if (victimUuid == null || candidateUuid == null) return false;
        Map<UUID, Long> aggressors = AGGRESSORS_BY_VICTIM.get(victimUuid);
        if (aggressors == null || aggressors.isEmpty()) return false;
        Long expiry = aggressors.get(candidateUuid);
        if (expiry == null) return false;
        if (gameTime > expiry) {
            aggressors.remove(candidateUuid, expiry);
            if (aggressors.isEmpty()) {
                AGGRESSORS_BY_VICTIM.remove(victimUuid, aggressors);
            }
            return false;
        }
        return true;
    }

    public static boolean isActivePvpAggressorForAnyRelativeOrOwner(Mob villager, LivingEntity candidate, long gameTime) {
        if (villager == null || !(candidate instanceof ServerPlayer candidatePlayer)) return false;
        UUID candidateId = candidatePlayer.getUUID();
        for (Map.Entry<UUID, Map<UUID, Long>> entry : AGGRESSORS_BY_VICTIM.entrySet()) {
            Map<UUID, Long> aggressors = entry.getValue();
            Long expiry = aggressors.get(candidateId);
            if (expiry == null || gameTime > expiry) continue;

            UUID victimId = entry.getKey();
            if (McaBridge.isFollowingPlayer(villager, victimId) || McaBridge.isSpouseOrChildOf(villager, victimId)) {
                return true;
            }
            if (McaBridge.isGuard(villager) && villager.level() instanceof ServerLevel sl) {
                ServerPlayer victim = sl.getServer().getPlayerList().getPlayer(victimId);
                if (victim != null && McaBridge.getHearts(villager, victim) >= SuperPatchConfig.HEIRLOOM_FRIEND_MIN_HEARTS.get()) {
                    return true;
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!SuperPatchConfig.PVP_GUARD_DEFENSE_ENABLED.get() || !ModCompat.isMcaLoaded()) return;
        if (event.getNewDamage() <= 0.0f) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;

        // DamageSource#getEntity() resolves both direct melee and indirect projectiles/spells/summons to their owner
        Entity attackerEntity = event.getSource().getEntity();
        if (!(attackerEntity instanceof ServerPlayer aggressor)) return;
        // Explicitly ignore self-damage (e.g., self-arrows, splash potions, own AoE)
        if (aggressor.getUUID().equals(victim.getUUID())) return;
        if (KingdomCompatBridge.areAllied(victim, aggressor)) return;

        long now = victim.serverLevel().getGameTime();
        long expiry = now + SuperPatchConfig.PVP_AGGRESSOR_MEMORY_TICKS.get();
        AGGRESSORS_BY_VICTIM
            .computeIfAbsent(victim.getUUID(), k -> new ConcurrentHashMap<>())
            .put(aggressor.getUUID(), expiry);
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.PVP_GUARD_DEFENSE_ENABLED.get() || !ModCompat.isMcaLoaded()) {
            if (!AGGRESSORS_BY_VICTIM.isEmpty()) AGGRESSORS_BY_VICTIM.clear();
            return;
        }
        if (AGGRESSORS_BY_VICTIM.isEmpty()) return;

        tickCounter++;
        if (tickCounter % 10 != 0) return;

        MinecraftServer server = event.getServer();
        double radius = SuperPatchConfig.PVP_DEFENSE_RADIUS.get();
        double maxAggressorDistSq = (radius * 1.5) * (radius * 1.5);
        int minHearts = SuperPatchConfig.HEIRLOOM_FRIEND_MIN_HEARTS.get();
        Set<UUID> expiredAggressorsToVerify = new HashSet<>();

        Iterator<Map.Entry<UUID, Map<UUID, Long>>> victimIt = AGGRESSORS_BY_VICTIM.entrySet().iterator();
        while (victimIt.hasNext()) {
            Map.Entry<UUID, Map<UUID, Long>> victimEntry = victimIt.next();
            UUID victimId = victimEntry.getKey();
            Map<UUID, Long> aggressors = victimEntry.getValue();

            ServerPlayer victim = server.getPlayerList().getPlayer(victimId);
            if (victim == null || !victim.isAlive()) {
                expiredAggressorsToVerify.addAll(aggressors.keySet());
                victimIt.remove();
                continue;
            }

            ServerLevel level = victim.serverLevel();
            long now = level.getGameTime();
            List<ServerPlayer> activeAggressors = new ArrayList<>();

            Iterator<Map.Entry<UUID, Long>> aggIt = aggressors.entrySet().iterator();
            while (aggIt.hasNext()) {
                Map.Entry<UUID, Long> aggEntry = aggIt.next();
                UUID aggressorId = aggEntry.getKey();
                long expiry = aggEntry.getValue();
                ServerPlayer aggressor = server.getPlayerList().getPlayer(aggressorId);

                if (aggressor == null || !aggressor.isAlive()
                    || aggressor.isCreative() || aggressor.isSpectator()
                    || aggressor.serverLevel() != level
                    || now > expiry
                    || KingdomCompatBridge.areAllied(victim, aggressor)) {
                    aggIt.remove();
                    expiredAggressorsToVerify.add(aggressorId);
                    continue;
                }

                if (victim.distanceToSqr(aggressor) <= maxAggressorDistSq) {
                    activeAggressors.add(aggressor);
                }
            }

            if (aggressors.isEmpty()) {
                victimIt.remove();
                continue;
            }

            if (activeAggressors.isEmpty()) continue;

            AABB box = victim.getBoundingBox().inflate(radius);
            List<Mob> nearby = level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && McaBridge.isMcaVillager(m));
            for (Mob villager : nearby) {
                if (MineColoniesBridge.isColonyCitizen(villager)) continue;

                boolean eligibleDefender =
                    McaBridge.isFollowingPlayer(villager, victimId)
                    || McaBridge.isSpouseOrChildOf(villager, victimId)
                    || (McaBridge.isGuard(villager) && McaBridge.getHearts(villager, victim) >= minHearts);

                if (!eligibleDefender) continue;

                // Keep current valid aggressor target to avoid thrashing between multiple attackers
                LivingEntity current = McaBridge.getCurrentAttackTarget(villager);
                if (current instanceof ServerPlayer currentPlayer
                    && currentPlayer.isAlive()
                    && aggressors.containsKey(currentPlayer.getUUID())
                    && !KingdomCompatBridge.areAllied(villager, currentPlayer)
                    && !McaBridge.isRelativeOf(villager, currentPlayer.getUUID())) {
                    continue;
                }

                ServerPlayer bestAggressor = null;
                double bestDistSq = Double.MAX_VALUE;
                for (ServerPlayer aggressor : activeAggressors) {
                    if (villager.getUUID().equals(aggressor.getUUID())) continue;
                    if (KingdomCompatBridge.areAllied(villager, aggressor)) continue;
                    if (McaBridge.isRelativeOf(villager, aggressor.getUUID())) continue;
                    double dSq = villager.distanceToSqr(aggressor);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestAggressor = aggressor;
                    }
                }

                if (bestAggressor != null) {
                    McaBridge.setAttackTarget(villager, bestAggressor);
                }
            }
        }

        for (UUID aggressorId : expiredAggressorsToVerify) {
            if (!isAggressorForAnyVictim(aggressorId)) {
                clearAggroAcrossServer(server, aggressorId);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        purgePlayerInvolvement(player.server, player.getUUID());
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            purgePlayerInvolvement(player.server, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            purgePlayerInvolvement(player.server, player.getUUID());
        }
    }

    private static boolean isAggressorForAnyVictim(UUID aggressorUuid) {
        for (Map<UUID, Long> aggressors : AGGRESSORS_BY_VICTIM.values()) {
            if (aggressors.containsKey(aggressorUuid)) {
                return true;
            }
        }
        return false;
    }

    private static void purgePlayerInvolvement(MinecraftServer server, UUID playerUuid) {
        if (playerUuid == null) return;

        // If player was a victim, remove their aggressor table and clear any aggressors no longer active elsewhere
        Map<UUID, Long> removedAsVictim = AGGRESSORS_BY_VICTIM.remove(playerUuid);
        if (removedAsVictim != null && server != null) {
            for (UUID aggId : removedAsVictim.keySet()) {
                if (!isAggressorForAnyVictim(aggId)) {
                    clearAggroAcrossServer(server, aggId);
                }
            }
        }

        // If player was an aggressor for any victim, remove them from all victim tables and clear aggro
        boolean wasAggressor = false;
        Iterator<Map.Entry<UUID, Map<UUID, Long>>> it = AGGRESSORS_BY_VICTIM.entrySet().iterator();
        while (it.hasNext()) {
            Map<UUID, Long> aggressors = it.next().getValue();
            if (aggressors.remove(playerUuid) != null) {
                wasAggressor = true;
            }
            if (aggressors.isEmpty()) {
                it.remove();
            }
        }
        if (wasAggressor && server != null) {
            clearAggroAcrossServer(server, playerUuid);
        }
    }

    private static void clearAggroAcrossServer(MinecraftServer server, UUID aggressorUuid) {
        if (server == null || aggressorUuid == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && mob.isAlive() && McaBridge.isMcaVillager(mob)) {
                    McaBridge.clearAttackTargetIfMatches(mob, aggressorUuid);
                }
            }
        }
    }
}
