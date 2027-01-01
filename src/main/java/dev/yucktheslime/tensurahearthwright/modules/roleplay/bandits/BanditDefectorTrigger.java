package dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.BanditsNotorietyNativeBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws.OutlawBanditGrimPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Low-rate server-side trigger for the isolated Bandits: Notoriety defector quest lane.
 * Reuses PR #38's read-only {@link BanditsNotorietyNativeBridge} ({@code isDefector()}/{@code isLeader()})
 * and opens at most one native MCA: Quests 2.0.6 circumstance via {@link QuestsLink#open}.
 *
 * <p>Hard invariants:
 * <ul>
 *   <li>Server-side only; zero client-only or {@code RuntimeDistCleaner} references.</li>
 *   <li>Fail-closed on absent {@code banditsnotoriety} / {@code mcaquests}, missing native API,
 *       active combat, non-defector state, unregistered entity, or missing eligible MCA resident.</li>
 *   <li>World-local persisted dedup/expiry via {@link BanditDefectorData}.</li>
 *   <li>Zero automatic faction changes, zero entity replacements, zero forced spawns/chunks,
 *       zero duplicate reward authority.</li>
 * </ul>
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class BanditDefectorTrigger {

    public static final String QUEST = BanditDefectorPolicy.CIRCUMSTANCE_ID;
    public static final long SCAN_INTERVAL_TICKS = 100L;
    public static final double BANDIT_RANGE = 48.0;
    public static final double RESIDENT_RANGE = 40.0;
    public static final double VILLAGE_RADIUS = 192.0;
    public static final int MAX_BANDITS_PER_PASS = 4;

    private BanditDefectorTrigger() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % SCAN_INTERVAL_TICKS != 0L
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !enabled()
                || !BanditsNotorietyNativeBridge.isModLoaded()
                || !QuestsLink.ready()) {
            return;
        }
        BanditDefectorData ledger = BanditDefectorData.get(level);
        int scans = 0;
        var players=server.getPlayerList().getPlayers();
        if(players.isEmpty())return;
        int playerOffset=(int)Math.floorMod(now/SCAN_INTERVAL_TICKS,(long)players.size());
        for (int p=0;p<players.size();p++) {
            ServerPlayer player=players.get((playerOffset+p)%players.size());
            if (player == null || player instanceof FakePlayer || player.serverLevel() != level) {
                continue;
            }
            if (!safeWitness(level,player)) {
                continue;
            }
            List<Mob> candidates = new ArrayList<>(level.getEntitiesOfClass(
                    Mob.class,
                    player.getBoundingBox().inflate(BANDIT_RANGE),
                    e -> e.isAlive() && !ledger.claimed(e.getUUID()) && isRegisteredVerifiedBandit(e)
            ));
            candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            if(candidates.isEmpty())continue;
            int offset=(int)Math.floorMod(now/SCAN_INTERVAL_TICKS,(long)candidates.size());
            for(int c=0;c<candidates.size();c++) {
                Mob bandit=candidates.get((offset+c)%candidates.size());
                if (++scans > MAX_BANDITS_PER_PASS) {
                    return;
                }
                if (offerFor(level, ledger, bandit, player, now) != null) {
                    return;
                }
            }
        }
    }

    private static boolean isRegisteredVerifiedBandit(LivingEntity entity) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return key != null
                && BuiltInRegistries.ENTITY_TYPE.containsKey(key)
                && BanditDefectorPolicy.isVerifiedEntityId(key.toString());
    }

    private static boolean enabled() {
        try {
            return SuperPatchConfig.STORIES_ENABLED.get();
        } catch (IllegalStateException unloaded) {
            return false;
        }
    }

    private static boolean recentlyHurt(LivingEntity entity) {
        return entity.getLastHurtByMob() != null && entity.tickCount - entity.getLastHurtByMobTimestamp() < 200;
    }

    private static boolean safeWitness(ServerLevel level,ServerPlayer player){
        return player.isAlive()&&!player.isSpectator()&&!recentlyHurt(player)
            &&level.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(32),
                mob->mob.isAlive()&&player.equals(mob.getTarget())).isEmpty();
    }

    private record Home(int id, BlockPos center) {
    }

    private static Home home(Mob npc) {
        try {
            Object residence = npc.getClass().getMethod("getResidency").invoke(npc);
            Object found = residence.getClass().getMethod("getHomeVillage").invoke(residence);
            if (!(found instanceof Optional<?> opt) || opt.isEmpty()) {
                return null;
            }
            Object village = opt.get();
            int id = (int) village.getClass().getMethod("getId").invoke(village);
            BlockPos center = new BlockPos((Vec3i) village.getClass().getMethod("getCenter").invoke(village));
            return id < 0 ? null : new Home(id, center);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return null;
        }
    }

    private static boolean welcomes(Mob npc, ServerPlayer player) {
        try {
            Object brain = npc.getClass().getMethod("getVillagerBrain").invoke(npc);
            Object memories = brain.getClass().getMethod("getMemoriesForPlayer", Player.class).invoke(brain, player);
            return memories != null && (int) memories.getClass().getMethod("getHearts").invoke(memories) >= -20;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Server-only publication entry point exercised by {@link #tick(ServerTickEvent.Post)} and GameTests.
     */
    public static UUID offerFor(
            ServerLevel level,
            BanditDefectorData ledger,
            LivingEntity bandit,
            ServerPlayer player,
            long now
    ) {
        if (level == null
                || ledger == null
                || bandit == null
                || player == null
                || level != level.getServer().overworld()
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !enabled()
                || !BanditsNotorietyNativeBridge.isModLoaded()
                || !QuestsLink.ready()
                || !BanditDefectorQuestBridge.isDefinitionLoaded(QUEST)
                || !(bandit instanceof Mob nativeMob)
                || !bandit.isAlive()
                || bandit.level()!=level
                || !level.isLoaded(bandit.blockPosition())
                || level.getEntity(bandit.getUUID())!=bandit
                || player.serverLevel() != level
                || bandit.distanceToSqr(player)>BANDIT_RANGE*BANDIT_RANGE
                || !safeWitness(level,player)
                || ledger.claimed(bandit.getUUID())) {
            return null;
        }

        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(bandit.getType());
        if (key == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key)) {
            return null;
        }

        boolean inCombat = nativeMob.getTarget()!=null || nativeMob.isAggressive() || recentlyHurt(nativeMob);
        OutlawBanditGrimPolicy.NativeBanditSnapshot nativeState = BanditsNotorietyNativeBridge.read(bandit);
        BanditDefectorPolicy.Classification match = BanditDefectorPolicy.classify(
                bandit.getUUID(),
                key.toString(),
                true,
                bandit.isAlive(),
                inCombat,
                0,
                BanditDefectorPolicy.DEFAULT_HOSTILITY_THRESHOLD,
                BanditsNotorietyNativeBridge.isModLoaded(),
                nativeState.apiAvailable(),
                nativeState.defector(),
                nativeState.leader()
        );
        if (!match.eligible()) {
            return null;
        }

        BlockPos incident = bandit.blockPosition();
        List<Mob> people = new ArrayList<>(level.getEntitiesOfClass(
                Mob.class,
                player.getBoundingBox().inflate(RESIDENT_RANGE),
                m -> m.isAlive()
                        && !m.isBaby()
                        && McaBridge.isMcaVillagerAdult(m)
                        && !GoblinKidnappingService.isRestrainedCaptive(m)
                        && m.getTarget() == null
                        && !recentlyHurt(m)
                        && welcomes(m, player)
        ));
        people.sort(Comparator.comparingDouble(m -> m.distanceToSqr(player)));

        for (Mob npc : people) {
            Home home = home(npc);
            if (home == null
                    || !home.center().closerThan(incident, VILLAGE_RADIUS)
                    || !npc.blockPosition().closerThan(home.center(), 64)) {
                continue;
            }
            if (!ledger.reserve(bandit.getUUID(), home.id(), now, match.leader(), BanditDefectorData.DEFAULT_WORLD_CAP)) {
                continue;
            }
            String dedupKey = "bandit_defector/" + bandit.getUUID(); // stable identity, even if native leader status later changes
            try {
                UUID circumstance = BanditDefectorQuestBridge.openViaQuestsLink(
                        level,
                        QUEST,
                        BanditDefectorQuestBridge.CATEGORY,
                        home.id(),
                        npc.getUUID(),
                        BanditDefectorData.OFFER_DURATION,
                        dedupKey
                );
                if (circumstance == null) {
                    ledger.rejected(bandit.getUUID());
                    return null;
                }
                ledger.published(bandit.getUUID(), circumstance);
                TensuraHearthwrightMod.LOGGER.info(
                        "[Roleplay] bandit defector circumstance {} (leader={}) for {} ({}) in village {}",
                        circumstance,
                        match.leader(),
                        key,
                        bandit.getUUID(),
                        home.id()
                );
                return circumstance;
            } catch (RuntimeException | LinkageError ex) {
                // Ambiguous native outcome: keep reservation fail-closed; never retry same UUID.
                TensuraHearthwrightMod.LOGGER.warn(
                        "[Roleplay] bandit defector outcome uncertain; no retry for {}: {}",
                        bandit.getUUID(),
                        ex.toString()
                );
                return null;
            }
        }
        return null;
    }
}
