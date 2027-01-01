package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Who a goblin raid fights. Raiders attack the men of the village and its guards. A badly hurt man either breaks and runs away from the village
 * for a while, or fights on and can die. Children are never attacked, and women are not attacked unless they are guards.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class GoblinRaidVictims {
    private static final String TAG_DECIDED = "hw_raid_nerve_until", TAG_FLEE = "hw_raid_flee_until";

    private record Run(Vec3 from, long until) {}

    private static final Map<UUID, Run> RUNNING = new HashMap<>();

    private GoblinRaidVictims() {}

    /** An age that can't be read counts as a child, so nobody is attacked by mistake. */
    static boolean isAdult(LivingEntity villager) {
        if (villager.isBaby()) return false;
        if (!McaBridge.isMcaVillager(villager)) return true;
        try {
            return villager.getClass().getMethod("getAgeState").invoke(villager) instanceof Enum<?> age && "ADULT".equals(age.name());
        } catch (ReflectiveOperationException | LinkageError | SecurityException e) {
            return false;
        }
    }

    static boolean isFleeing(LivingEntity villager) {
        return GoblinSocietyRules063.timerRunning(villager.level().getGameTime(), villager.getPersistentData().getLong(TAG_FLEE), GoblinSocietyRules063.FLEE_TICKS);
    }

    public static boolean mayAttack(LivingEntity villager) {
        return GoblinSocietyRules063.raidMayAttack(isAdult(villager), TensuraGoblinAccess.isFemaleMcaVillager(villager),
            McaBridge.isGuard(villager), GoblinKidnappingService.isRestrainedCaptive(villager), isFleeing(villager));
    }

    @SubscribeEvent
    public static void onRaiderTarget(LivingChangeTargetEvent event) {
        if (event.getEntity().level().isClientSide || !TensuraGoblinAccess.isRaidMember(event.getEntity())) return;
        if (event.getNewAboutToBeSetTarget() instanceof AbstractVillager villager && !mayAttack(villager)) event.setCanceled(true);
    }

    /** Stray and sweeping hits don't harm children either. */
    @SubscribeEvent
    public static void onRaiderHit(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getEntity() instanceof AbstractVillager villager)) return;
        if (TensuraGoblinAccess.isRaidMember(event.getSource().getEntity()) && !isAdult(villager)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractVillager man) || !(man.level() instanceof ServerLevel level) || !man.isAlive()) return;
        if (!TensuraGoblinAccess.isRaidMember(event.getSource().getEntity())) return;
        if (!McaBridge.isMcaVillager(man) || TensuraGoblinAccess.isFemaleMcaVillager(man) || McaBridge.isGuard(man) || !isAdult(man)) return;
        if (!GoblinSocietyRules063.badlyHurt(man.getHealth(), man.getMaxHealth())) return;
        long now = level.getGameTime();
        if (GoblinSocietyRules063.timerRunning(now, man.getPersistentData().getLong(TAG_DECIDED), GoblinSocietyRules063.NERVE_TICKS)) return;
        man.getPersistentData().putLong(TAG_DECIDED, now + GoblinSocietyRules063.NERVE_TICKS); // one decision per raid
        if (!GoblinSocietyRules063.breaksAndRuns(level.random.nextDouble())) return;
        long until = now + GoblinSocietyRules063.FLEE_TICKS;
        man.getPersistentData().putLong(TAG_FLEE, until);
        man.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0, false, false));
        man.setTarget(null);
        RUNNING.put(man.getUUID(), new Run(man.position(), until));
        for (Mob raider : level.getEntitiesOfClass(Mob.class, man.getBoundingBox().inflate(48), g -> g.getTarget() == man && TensuraGoblinAccess.isRaidMember(g))) {
            raider.setTarget(null);
            raider.getNavigation().stop();
        }
    }

    /** Every 10 ticks: keep runners heading away. Afterwards their normal day takes over and brings them home. */
    static void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Iterator<Map.Entry<UUID, Run>> it = RUNNING.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, Run> entry = it.next();
            Run run = entry.getValue();
            if (!GoblinSocietyRules063.timerRunning(now, run.until(), GoblinSocietyRules063.FLEE_TICKS)) { it.remove(); continue; }
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof PathfinderMob man)) continue;
            if (!man.isAlive()) { it.remove(); continue; }
            if (man.distanceToSqr(run.from()) > 64 * 64 || !man.getNavigation().isDone()) continue;
            Vec3 to = DefaultRandomPos.getPosAway(man, 20, 8, run.from());
            if (to == null) continue;
            man.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 0.8f, 1)); // villagers steer by memory
            man.getNavigation().moveTo(to.x, to.y, to.z, 0.8);
        }
    }
}
