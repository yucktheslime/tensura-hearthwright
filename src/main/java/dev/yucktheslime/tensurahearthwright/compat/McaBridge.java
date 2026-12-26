package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Verified reflection-safe bridge into mca-neoforge-7.7.36-beta.3+1.21.1.jar:
 * - net.conczin.mca.entity.VillagerEntityMCA (#isGuard, #getProfessionId, #getVillagerBrain, #getMCABrain, #getRelationships, #getResidency)
 * - net.conczin.mca.entity.ai.brain.VillagerBrain (#getMemoriesForPlayer, #getMoveState)
 * - net.conczin.mca.entity.ai.Memories (#getHearts, #modHearts)
 * - net.conczin.mca.entity.ai.MemoryModuleTypeMCA (PLAYER_FOLLOWING, NEAREST_GUARD_ENEMY)
 * - net.conczin.mca.entity.ai.relationship.EntityRelationship (#isMarriedTo, #getFamilyEntry)
 * - net.conczin.mca.server.world.data.FamilyTreeNode (#father, #mother, #isParent, #isRelative, #isValid)
 * - net.conczin.mca.entity.ai.Residency (#getHomeVillage) -> Village (#getReputation, #pushHearts)
 */
public final class McaBridge {
    private static boolean initialized = false;
    private static boolean available = false;

    private static Class<?> villagerMcaCls;
    private static Method getVillagerBrain;
    private static Method getMemoriesForPlayer;
    private static Method getHearts;
    private static Method modHeartsMethod;
    private static Method getMoveState;
    private static Method isGuardMethod;
    private static Method getProfessionIdMethod;
    private static Method getMcaBrainMethod;
    private static Method getRelationshipsMethod;
    private static Method getResidencyMethod;

    // Relationship & FamilyTreeNode
    private static Method isMarriedToMethod;
    private static Method getFamilyEntryMethod;
    private static Method nodeFatherMethod;
    private static Method nodeMotherMethod;
    private static Method nodeIsParentMethod;
    private static Method nodeIsRelativeMethod;
    private static Method nodeIsValidMethod;

    // Residency & Village
    private static Method getHomeVillageMethod;
    private static Method villageGetReputationMethod;
    private static Method villagePushHeartsMethod;

    // MemoryModuleTypeMCA
    private static MemoryModuleType<Player> memPlayerFollowing;
    private static MemoryModuleType<LivingEntity> memNearestGuardEnemy;

    private McaBridge() {}

    @SuppressWarnings("unchecked")
    private static void ensureInit() {
        if (initialized) return;
        initialized = true;
        if (!ModCompat.isMcaLoaded()) return;

        try {
            villagerMcaCls = Class.forName("net.conczin.mca.entity.VillagerEntityMCA");
            getVillagerBrain = villagerMcaCls.getMethod("getVillagerBrain");
            Class<?> brainCls = getVillagerBrain.getReturnType();
            getMemoriesForPlayer = brainCls.getMethod("getMemoriesForPlayer", Player.class);
            Class<?> memoriesCls = getMemoriesForPlayer.getReturnType();
            getHearts = memoriesCls.getMethod("getHearts");
            modHeartsMethod = memoriesCls.getMethod("modHearts", int.class);
            getMoveState = brainCls.getMethod("getMoveState");

            isGuardMethod = villagerMcaCls.getMethod("isGuard");
            getProfessionIdMethod = villagerMcaCls.getMethod("getProfessionId");
            getMcaBrainMethod = villagerMcaCls.getMethod("getMCABrain");
            getRelationshipsMethod = villagerMcaCls.getMethod("getRelationships");
            getResidencyMethod = villagerMcaCls.getMethod("getResidency");

            Class<?> relCls = Class.forName("net.conczin.mca.entity.ai.relationship.EntityRelationship");
            isMarriedToMethod = relCls.getMethod("isMarriedTo", UUID.class);
            getFamilyEntryMethod = relCls.getMethod("getFamilyEntry");

            Class<?> nodeCls = Class.forName("net.conczin.mca.server.world.data.FamilyTreeNode");
            nodeFatherMethod = nodeCls.getMethod("father");
            nodeMotherMethod = nodeCls.getMethod("mother");
            nodeIsParentMethod = nodeCls.getMethod("isParent", UUID.class);
            nodeIsRelativeMethod = nodeCls.getMethod("isRelative", UUID.class);
            nodeIsValidMethod = nodeCls.getMethod("isValid", UUID.class);

            Class<?> residencyCls = Class.forName("net.conczin.mca.entity.ai.Residency");
            getHomeVillageMethod = residencyCls.getMethod("getHomeVillage");
            Class<?> villageCls = Class.forName("net.conczin.mca.server.world.data.Village");
            villageGetReputationMethod = villageCls.getMethod("getReputation", Player.class);
            villagePushHeartsMethod = villageCls.getMethod("pushHearts", Player.class, int.class);

            Class<?> memTypeMcaCls = Class.forName("net.conczin.mca.entity.ai.MemoryModuleTypeMCA");
            Field fFollowing = memTypeMcaCls.getField("PLAYER_FOLLOWING");
            Field fGuardEnemy = memTypeMcaCls.getField("NEAREST_GUARD_ENEMY");
            memPlayerFollowing = (MemoryModuleType<Player>) fFollowing.get(null);
            memNearestGuardEnemy = (MemoryModuleType<LivingEntity>) fGuardEnemy.get(null);

            available = true;
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[McaBridge] Failed to bind MCA Reborn 7.7.36 hooks: {}", t.getMessage());
        }
    }

    public static boolean isMcaVillager(Entity entity) {
        ensureInit();
        return available && entity != null && villagerMcaCls.isInstance(entity);
    }

    public static int getHearts(Entity villager, Player player) {
        ensureInit();
        if (!isMcaVillager(villager) || player == null) return 0;
        try {
            Object brain = getVillagerBrain.invoke(villager);
            if (brain == null) return 0;
            Object memories = getMemoriesForPlayer.invoke(brain, player);
            if (memories == null) return 0;
            return (int) getHearts.invoke(memories);
        } catch (Throwable t) {
            return 0;
        }
    }

    public static boolean modHearts(Entity villager, Player player, int delta) {
        ensureInit();
        if (!isMcaVillager(villager) || player == null || delta == 0) return false;
        try {
            Object brain = getVillagerBrain.invoke(villager);
            if (brain == null) return false;
            Object memories = getMemoriesForPlayer.invoke(brain, player);
            if (memories == null) return false;
            modHeartsMethod.invoke(memories, delta);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isGuard(Entity villager) {
        ensureInit();
        if (!isMcaVillager(villager)) return false;
        try {
            return (boolean) isGuardMethod.invoke(villager);
        } catch (Throwable t) {
            return false;
        }
    }

    public static Optional<ResourceLocation> getProfessionId(Entity villager) {
        ensureInit();
        if (!isMcaVillager(villager)) return Optional.empty();
        try {
            Object id = getProfessionIdMethod.invoke(villager);
            return id instanceof ResourceLocation rl ? Optional.of(rl) : Optional.empty();
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    public static Optional<UUID> getFollowingPlayerUuid(Entity villager) {
        ensureInit();
        if (!isMcaVillager(villager) || memPlayerFollowing == null) return Optional.empty();
        try {
            Brain<?> brain = (Brain<?>) getMcaBrainMethod.invoke(villager);
            if (brain == null) return Optional.empty();
            Optional<Player> following = brain.getMemory(memPlayerFollowing);
            if (following.isPresent()) {
                return Optional.of(following.get().getUUID());
            }
        } catch (Throwable ignored) {
        }
        return Optional.empty();
    }

    public static boolean isFollowingPlayer(Entity villager, UUID playerUuid) {
        if (playerUuid == null) return false;
        Optional<UUID> following = getFollowingPlayerUuid(villager);
        if (following.isPresent() && following.get().equals(playerUuid)) {
            return true;
        }
        ensureInit();
        if (!isMcaVillager(villager)) return false;
        try {
            Object vBrain = getVillagerBrain.invoke(villager);
            if (vBrain == null) return false;
            Object moveState = getMoveState.invoke(vBrain);
            return moveState != null && "FOLLOW".equals(moveState.toString()) && following.filter(playerUuid::equals).isPresent();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isSpouseOrChildOf(Entity villager, UUID playerUuid) {
        ensureInit();
        if (!isMcaVillager(villager) || playerUuid == null) return false;
        try {
            Object rel = getRelationshipsMethod.invoke(villager);
            if (rel == null) return false;
            if ((boolean) isMarriedToMethod.invoke(rel, playerUuid)) {
                return true;
            }
            Object node = getFamilyEntryMethod.invoke(rel);
            if (node != null && (boolean) nodeIsParentMethod.invoke(node, playerUuid)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** The player this villager is married to, or null. */
    public static UUID playerSpouseOf(LivingEntity villager) {
        ensureInit();
        if (!isMcaVillager(villager) || villager.getServer() == null) return null;
        try {
            Object rel = getRelationshipsMethod.invoke(villager);
            for (Player p : villager.getServer().getPlayerList().getPlayers()) {
                if ((boolean) isMarriedToMethod.invoke(rel, p.getUUID())) return p.getUUID();
            }
            // the husband of somebody who is offline
            Object partner = isMarriedToMethod.getDeclaringClass().getMethod("getPartnerUUID").invoke(rel);
            if (partner instanceof Optional<?> o && o.orElse(null) instanceof UUID id && (boolean) isMarriedToMethod.invoke(rel, id)
                && villager.getServer().getProfileCache() != null && villager.getServer().getProfileCache().get(id).isPresent()) return id;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** False when MCA counts this villager as dead, or can't tell. */
    public static boolean isAliveInFamilyTree(LivingEntity villager) {
        ensureInit();
        try {
            Object node = getFamilyEntryMethod.invoke(getRelationshipsMethod.invoke(villager));
            return !(boolean) node.getClass().getMethod("isDeceased").invoke(node);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Tells MCA that a villager it buried is alive. Newer versions have a step for this, which also restores the marriage if the other one hasn't
     * married again. Older ones get the same by hand. True if the two are married afterwards.
     */
    public static boolean returnFromDeath(LivingEntity villager, Player spouse) {
        ensureInit();
        try {
            Object rel = getRelationshipsMethod.invoke(villager);
            Class<?> relCls = isMarriedToMethod.getDeclaringClass();
            try {
                rel.getClass().getMethod("onResurrection").invoke(rel);
            } catch (NoSuchMethodException older) {
                Object node = getFamilyEntryMethod.invoke(rel);
                node.getClass().getMethod("setDeceased", boolean.class).invoke(node, false);
                Object other = ((Optional<?>) relCls.getMethod("of", Entity.class).invoke(null, spouse)).orElse(null);
                if (other != null && "WIDOW".equals(String.valueOf(relCls.getMethod("getRelationshipState").invoke(other)))) { // not engaged or married again
                    relCls.getMethod("marry", Entity.class).invoke(rel, spouse);
                    relCls.getMethod("marry", Entity.class).invoke(other, villager);
                }
            }
            return (boolean) isMarriedToMethod.invoke(rel, spouse.getUUID());
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[McaBridge] Could not restore a returning villager's family entry: {}", t.toString());
            return false;
        }
    }

    public static boolean isRelativeOf(Entity villager, UUID otherUuid) {
        ensureInit();
        if (!isMcaVillager(villager) || otherUuid == null) return false;
        try {
            Object rel = getRelationshipsMethod.invoke(villager);
            if (rel == null) return false;
            if ((boolean) isMarriedToMethod.invoke(rel, otherUuid)) return true;
            Object node = getFamilyEntryMethod.invoke(rel);
            return node != null && (boolean) nodeIsRelativeMethod.invoke(node, otherUuid);
        } catch (Throwable t) {
            return false;
        }
    }

    public static List<UUID> getParentUuids(Entity villager) {
        ensureInit();
        List<UUID> parents = new ArrayList<>(2);
        if (!isMcaVillager(villager)) return parents;
        try {
            Object rel = getRelationshipsMethod.invoke(villager);
            if (rel == null) return parents;
            Object node = getFamilyEntryMethod.invoke(rel);
            if (node == null) return parents;
            UUID father = (UUID) nodeFatherMethod.invoke(node);
            UUID mother = (UUID) nodeMotherMethod.invoke(node);
            if (father != null && (boolean) nodeIsValidMethod.invoke(null, father)) {
                parents.add(father);
            }
            if (mother != null && (boolean) nodeIsValidMethod.invoke(null, mother) && !parents.contains(mother)) {
                parents.add(mother);
            }
        } catch (Throwable ignored) {
        }
        return parents;
    }

    public static void setAttackTarget(Entity villager, LivingEntity target) {
        ensureInit();
        if (!isMcaVillager(villager) || !(villager instanceof Mob mob)) return;
        if (target != null && dev.yucktheslime.tensurahearthwright.modules.nemesis.HiddenFactionService.sameFaction(villager,target)) return;
        try {
            mob.setTarget(target);
            Brain<?> brain = (Brain<?>) getMcaBrainMethod.invoke(villager);
            if (brain != null) {
                if (target != null) {
                    brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
                    if (memNearestGuardEnemy != null) {
                        brain.setMemory(memNearestGuardEnemy, target);
                    }
                } else {
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                    if (memNearestGuardEnemy != null) {
                        brain.eraseMemory(memNearestGuardEnemy);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void clearAttackTargetIfMatches(Entity villager, UUID targetUuid) {
        ensureInit();
        if (!isMcaVillager(villager) || !(villager instanceof Mob mob) || targetUuid == null) return;
        try {
            LivingEntity cur = mob.getTarget();
            if (cur != null && targetUuid.equals(cur.getUUID())) {
                mob.setTarget(null);
            }
            Brain<?> mcaBrain = (Brain<?>) getMcaBrainMethod.invoke(villager);
            eraseTargetMemoriesIfMatches(mcaBrain, targetUuid);
            Brain<?> mobBrain = mob.getBrain();
            if (mobBrain != null && mobBrain != mcaBrain) {
                eraseTargetMemoriesIfMatches(mobBrain, targetUuid);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void eraseTargetMemoriesIfMatches(Brain<?> brain, UUID targetUuid) {
        if (brain == null) return;
        Optional<LivingEntity> atk = brain.getMemory(MemoryModuleType.ATTACK_TARGET);
        if (atk.isPresent() && targetUuid.equals(atk.get().getUUID())) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
        if (memNearestGuardEnemy != null) {
            Optional<LivingEntity> guardEnemy = brain.getMemory(memNearestGuardEnemy);
            if (guardEnemy.isPresent() && targetUuid.equals(guardEnemy.get().getUUID())) {
                brain.eraseMemory(memNearestGuardEnemy);
            }
        }
    }

    public static LivingEntity getCurrentAttackTarget(Entity villager) {
        ensureInit();
        if (!isMcaVillager(villager) || !(villager instanceof Mob mob)) return null;
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive()) return target;
        try {
            Brain<?> mcaBrain = (Brain<?>) getMcaBrainMethod.invoke(villager);
            LivingEntity fromMcaBrain = resolveBrainAttackTarget(mcaBrain);
            if (fromMcaBrain != null) return fromMcaBrain;
            Brain<?> mobBrain = mob.getBrain();
            if (mobBrain != null && mobBrain != mcaBrain) {
                return resolveBrainAttackTarget(mobBrain);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static LivingEntity resolveBrainAttackTarget(Brain<?> brain) {
        if (brain == null) return null;
        Optional<LivingEntity> atk = brain.getMemory(MemoryModuleType.ATTACK_TARGET);
        if (atk.isPresent() && atk.get().isAlive()) {
            return atk.get();
        }
        if (memNearestGuardEnemy != null) {
            Optional<LivingEntity> guardEnemy = brain.getMemory(memNearestGuardEnemy);
            if (guardEnemy.isPresent() && guardEnemy.get().isAlive()) {
                return guardEnemy.get();
            }
        }
        return null;
    }

    public static Optional<Integer> getHomeVillageReputation(Entity villager, Player player) {
        ensureInit();
        if (!isMcaVillager(villager) || player == null) return Optional.empty();
        try {
            Object residency = getResidencyMethod.invoke(villager);
            if (residency == null) return Optional.empty();
            Optional<?> villageOpt = (Optional<?>) getHomeVillageMethod.invoke(residency);
            if (villageOpt == null || villageOpt.isEmpty()) return Optional.empty();
            int rep = (int) villageGetReputationMethod.invoke(villageOpt.get(), player);
            return Optional.of(rep);
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    public static boolean pushVillageHearts(Entity villager, Player player, int delta) {
        ensureInit();
        if (!isMcaVillager(villager) || player == null || delta == 0) return false;
        try {
            Object residency = getResidencyMethod.invoke(villager);
            if (residency == null) return false;
            Optional<?> villageOpt = (Optional<?>) getHomeVillageMethod.invoke(residency);
            if (villageOpt == null || villageOpt.isEmpty()) return false;
            villagePushHeartsMethod.invoke(villageOpt.get(), player, delta);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Looking a method up by name is slow, and this one is asked for every villager, every step. */
    private static final ClassValue<Method> AGE_STATE = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try { return type.getMethod("getAgeState"); }
            catch (NoSuchMethodException e) { throw new IllegalStateException(e); }
        }
    };

    /**
     * Reflection-safe adult check for MCA villagers: returns true ONLY when MCA AgeState is ADULT.
     * Babies, toddlers, children, and teens return false.
     */
    public static boolean isMcaVillagerAdult(Entity entity) {
        ensureInit();
        if (!isMcaVillager(entity)) return false;
        if (entity instanceof LivingEntity living && living.isBaby()) return false;
        try {
            Object ageState = AGE_STATE.get(entity.getClass()).invoke(entity);
            if (ageState != null) {
                return "ADULT".equalsIgnoreCase(ageState.toString());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Native combat age only: do not reuse this for romance, marriage, body or other adult-only features. */
    public static boolean isMcaCombatAge(Entity entity) {
        if (!isMcaVillager(entity)) return false;
        try {
            Object age = AGE_STATE.get(entity.getClass()).invoke(entity);
            return age instanceof Enum<?> stage && ("TEEN".equals(stage.name()) || "ADULT".equals(stage.name()));
        } catch(Throwable ignored) { return false; }
    }

    /**
     * Reflection-safe female check for MCA villagers (via getGenetics().getGender()).
     */
    public static boolean isMcaVillagerFemale(Entity entity) {
        ensureInit();
        if (!isMcaVillager(entity)) return false;
        try {
            Method getGenetics = entity.getClass().getMethod("getGenetics");
            Object genetics = getGenetics.invoke(entity);
            if (genetics != null) {
                Method getGender = genetics.getClass().getMethod("getGender");
                Object gender = getGender.invoke(genetics);
                if (gender != null) {
                    return "FEMALE".equalsIgnoreCase(gender.toString());
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
