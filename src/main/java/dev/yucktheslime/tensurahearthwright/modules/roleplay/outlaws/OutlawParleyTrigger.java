package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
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
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Low-rate server-side trigger mirroring {@code BossAftermathQuests}:
 * observes an already-loaded, living, surrendered, NOT-angry MCA Outlaw near a witness player
 * and an eligible local MCA adult resident, then opens at most one native MCA: Quests circumstance
 * via {@link QuestsLink#open}.
 *
 * <p>Hard invariants:
 * <ul>
 *   <li>Server-side only; zero client-only or {@code RuntimeDistCleaner} references.</li>
 *   <li>Fail-closed on absent {@code mcaoutlaws} / {@code mcaquests}, missing native API, angry,
 *       last-stand, non-surrendered, evoker, active combat, or missing eligible MCA resident.</li>
 *   <li>World-local persisted dedup/expiry via {@link OutlawParleyData}.</li>
 *   <li>Never invokes {@code Redemption.redeem}, never replaces entities, never forces spawns/chunks,
 *       never creates a second reward authority.</li>
 * </ul>
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class OutlawParleyTrigger {

    public static final String QUEST = OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID;
    public static final long SCAN_INTERVAL_TICKS = 100L;
    public static final double OUTLAW_RANGE = 48.0;
    public static final double RESIDENT_RANGE = 40.0;
    public static final double VILLAGE_RADIUS = 192.0;
    public static final int MAX_OUTLAWS_PER_PASS = 4;

    private OutlawParleyTrigger() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % SCAN_INTERVAL_TICKS != 0L
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !enabled()
                || !McaOutlawsNativeBridge.isModLoaded()
                || !QuestsLink.ready()) {
            return;
        }
        OutlawParleyData ledger = OutlawParleyData.get(level);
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
            List<AbstractIllager> candidates = new ArrayList<>(level.getEntitiesOfClass(
                    AbstractIllager.class,
                    player.getBoundingBox().inflate(OUTLAW_RANGE),
                    e -> e.isAlive() && !ledger.claimed(e.getUUID())
            ));
            candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            if(candidates.isEmpty())continue;
            int offset=(int)Math.floorMod(now/SCAN_INTERVAL_TICKS,(long)candidates.size());
            for(int c=0;c<candidates.size();c++) {
                AbstractIllager outlaw=candidates.get((offset+c)%candidates.size());
                if (++scans > MAX_OUTLAWS_PER_PASS) {
                    return;
                }
                if (offerFor(level, ledger, outlaw, player, now) != null) {
                    return;
                }
            }
        }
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
     * Server-only publication entry point. Production callers come from {@link #tick(ServerTickEvent.Post)}.
     * Real server GameTests may exercise this exact bounded operation with an official FakePlayer fixture.
     */
    public static UUID offerFor(
            ServerLevel level,
            OutlawParleyData ledger,
            LivingEntity outlaw,
            ServerPlayer player,
            long now
    ) {
        if (level == null
                || ledger == null
                || outlaw == null
                || player == null
                || level != level.getServer().overworld()
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !enabled()
                || !QuestsLink.ready()
                || !OutlawMcaQuestBridge.isDefinitionLoaded(QUEST)
                || !(outlaw instanceof AbstractIllager illager)
                || !outlaw.isAlive()
                || outlaw.level()!=level
                || !level.isLoaded(outlaw.blockPosition())
                || level.getEntity(outlaw.getUUID())!=outlaw
                || player.serverLevel() != level
                || outlaw.distanceToSqr(player)>OUTLAW_RANGE*OUTLAW_RANGE
                || !safeWitness(level,player)
                || ledger.claimed(outlaw.getUUID())) {
            return null;
        }

        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(outlaw.getType());
        if (key == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key)) {
            return null;
        }

        boolean inCombat = illager.getTarget()!=null || illager.isAggressive() || recentlyHurt(illager);
        OutlawBanditGrimPolicy.NativeOutlawSnapshot nativeState = McaOutlawsNativeBridge.read(outlaw);
        OutlawBanditGrimPolicy.EncounterMatch match = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                outlaw.getUUID(),
                key.toString(),
                true,
                outlaw.isAlive(),
                inCombat,
                0,
                OutlawBanditGrimPolicy.DEFAULT_PARLEY_HOSTILITY_THRESHOLD,
                "",
                McaOutlawsNativeBridge.isModLoaded(),
                nativeState
        );
        if (match.lane() != OutlawBanditGrimPolicy.Lane.MCA_OUTLAWS || !nativeState.canBeDisarmed()
                || !nativeState.unarmed() || !nativeState.looksSurrendered()) {
            return null;
        }

        BlockPos incident = outlaw.blockPosition();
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
            if (!ledger.reserve(outlaw.getUUID(), home.id(), now, OutlawParleyData.DEFAULT_WORLD_CAP)) {
                continue;
            }
            try {
                UUID circumstance = OutlawMcaQuestBridge.openViaQuestsLink(
                        level,
                        QUEST,
                        OutlawMcaQuestBridge.OUTLAW_PARLEY_CATEGORY,
                        home.id(),
                        npc.getUUID(),
                        OutlawParleyData.OFFER_DURATION,
                        "outlaw_parley/" + outlaw.getUUID()
                );
                if (circumstance == null) {
                    ledger.rejected(outlaw.getUUID());
                    return null;
                }
                ledger.published(outlaw.getUUID(), circumstance);
                TensuraHearthwrightMod.LOGGER.info(
                        "[Roleplay] outlaw parley circumstance {} for {} ({}) in village {}",
                        circumstance,
                        key,
                        outlaw.getUUID(),
                        home.id()
                );
                return circumstance;
            } catch (RuntimeException | LinkageError ex) {
                // Ambiguous native outcome: keep reservation fail-closed; never retry same UUID.
                TensuraHearthwrightMod.LOGGER.warn(
                        "[Roleplay] outlaw parley outcome uncertain; no retry for {}: {}",
                        outlaw.getUUID(),
                        ex.toString()
                );
                return null;
            }
        }
        return null;
    }
}
