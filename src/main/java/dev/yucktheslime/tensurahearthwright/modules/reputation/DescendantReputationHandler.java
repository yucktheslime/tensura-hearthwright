package dev.yucktheslime.tensurahearthwright.modules.reputation;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Phase 3 Module D: Descendant Reputation Carryover & True Demon Lord / True Hero Lineage Aura.
 *
 * 1. Reputation Carryover: One-time (gated by DescendantTensuraData#reputationApplied) carries over
 *    a configurable fraction of an online parent's MCA home-village reputation into initial hearts.
 *    NEVER marks reputationApplied = true while parents are offline.
 * 2. Lineage Aura: Refreshes DescendantTensuraData#lineageTier whenever an online parent is checked
 *    (IExistence#isTrueDemonLord / IExistence#isTrueHero) and falls back to the persisted snapshot
 *    while parents are offline so descendants retain their 60-tick hostile-mob deterrence aura.
 */
public final class DescendantReputationHandler {
    private static int tickCounter = 0;

    private DescendantReputationHandler() {}

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!SuperPatchConfig.DESCENDANT_REPUTATION_ENABLED.get() || !ModCompat.isMcaLoaded()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof Mob mob) || !McaBridge.isMcaVillager(mob)) return;

        tryApplyReputationCarryover(level, mob);
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.DESCENDANT_REPUTATION_ENABLED.get() || !ModCompat.isMcaLoaded()) return;

        int interval = SuperPatchConfig.LINEAGE_AURA_INTERVAL_TICKS.get();
        tickCounter++;
        if (tickCounter % Math.max(20, interval) != 0) return;

        MinecraftServer server = event.getServer();
        double radius = SuperPatchConfig.LINEAGE_AURA_RADIUS.get();

        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof Mob mob) || !mob.isAlive() || !McaBridge.isMcaVillager(mob)) continue;
                DescendantTensuraData data = mob.getData(ModAttachments.DESCENDANT_TENSURA.get());
                if (!data.seeded()) continue;

                if (!data.reputationApplied()) {
                    tryApplyReputationCarryover(level, mob);
                }

                if (ModCompat.isTensuraLoaded()) {
                    applyLineageAuraIfEligible(level, mob, radius);
                }
            }
        }
    }

    private static void tryApplyReputationCarryover(ServerLevel level, Mob villager) {
        DescendantTensuraData data = villager.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (!data.seeded() || data.reputationApplied()) return;

        double ratio = SuperPatchConfig.REPUTATION_CARRYOVER_RATIO.get();
        if (ratio <= 0.0) {
            return;
        }

        List<UUID> parentUuids = McaBridge.getParentUuids(villager);
        if (parentUuids.isEmpty()) return;

        boolean appliedAny = false;
        for (UUID parentId : parentUuids) {
            ServerPlayer parent = level.getServer().getPlayerList().getPlayer(parentId);
            if (parent == null) continue; // Parent offline: do NOT mark reputationApplied

            Optional<Integer> villageRepOpt = McaBridge.getHomeVillageReputation(villager, parent);
            if (villageRepOpt.isEmpty()) continue; // no home village yet: keep it for later instead of using it up on nothing
            int baseRep = villageRepOpt.get();
            int bonus = (int) Math.round(baseRep * ratio);
            if (bonus != 0) {
                int clamped = Math.max(-50, Math.min(100, bonus));
                McaBridge.modHearts(villager, parent, clamped);
            }
            appliedAny = true;
        }

        if (appliedAny) {
            villager.setData(ModAttachments.DESCENDANT_TENSURA.get(), data.withReputationApplied());
            dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload.broadcast(villager);
        }
    }

    private static void applyLineageAuraIfEligible(ServerLevel level, Mob descendant, double radius) {
        DescendantTensuraData data = descendant.getData(ModAttachments.DESCENDANT_TENSURA.get());
        List<UUID> parentUuids = McaBridge.getParentUuids(descendant);

        boolean anyParentOnline = false;
        boolean demonLordLineage = false;
        boolean trueHeroLineage = false;

        for (UUID parentId : parentUuids) {
            ServerPlayer parent = level.getServer().getPlayerList().getPlayer(parentId);
            if (parent == null) continue;
            anyParentOnline = true;
            if (TensuraBridge.isTrueDemonLord(parent)) demonLordLineage = true;
            if (TensuraBridge.isTrueHero(parent)) trueHeroLineage = true;
        }

        if (anyParentOnline) {
            String freshTier;
            if (demonLordLineage && trueHeroLineage) {
                freshTier = DescendantTensuraData.LINEAGE_BOTH;
            } else if (demonLordLineage) {
                freshTier = DescendantTensuraData.LINEAGE_TRUE_DEMON_LORD;
            } else if (trueHeroLineage) {
                freshTier = DescendantTensuraData.LINEAGE_TRUE_HERO;
            } else {
                freshTier = DescendantTensuraData.LINEAGE_NONE;
            }
            if (!freshTier.equals(data.lineageTier())) {
                descendant.setData(ModAttachments.DESCENDANT_TENSURA.get(), data.withLineageTier(freshTier));
                dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload.broadcast(descendant);
            }
        } else {
            // Parents are offline: fall back to persisted lineageTier snapshot
            String cachedTier = data.lineageTier();
            demonLordLineage = DescendantTensuraData.LINEAGE_TRUE_DEMON_LORD.equals(cachedTier)
                || DescendantTensuraData.LINEAGE_BOTH.equals(cachedTier);
            trueHeroLineage = DescendantTensuraData.LINEAGE_TRUE_HERO.equals(cachedTier)
                || DescendantTensuraData.LINEAGE_BOTH.equals(cachedTier);
        }

        if (!demonLordLineage && !trueHeroLineage) return;

        AABB box = descendant.getBoundingBox().inflate(radius);
        List<Monster> hostiles = level.getEntitiesOfClass(Monster.class, box, Monster::isAlive);
        for (Monster monster : hostiles) {
            if (demonLordLineage) {
                // Dread / Fear lineage aura: short-duration Weakness + Slowness I on nearby monsters
                monster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
                monster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false));
            }
            if (trueHeroLineage) {
                // Heroic Presence lineage aura: short-duration Weakness + Glowing on nearby monsters
                monster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
                monster.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
            }
        }
    }
}
