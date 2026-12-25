package dev.yucktheslime.tensurahearthwright.modules.family;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.PendingInheritanceData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module M: Parent-Child Resentment Roll & Ambient Mixed-Race / High-Lineage Family Flavor.
 * Enforces both per-villager and per-player cooldowns, skips sleeping/combat villagers,
 * and clamps childhood heart nudges so MCA trade/interaction thresholds never soft-lock.
 */
public final class FamilyDramaHandler {
    public static final int CHILDHOOD_HEART_NUDGE = -15;
    public static final int MIN_SAFE_CHILDHOOD_HEARTS = -10;

    private static final Map<UUID, Long> VILLAGER_AMBIENT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PLAYER_AMBIENT_COOLDOWNS = new ConcurrentHashMap<>();
    private static int tickCounter = 0;

    private FamilyDramaHandler() {}

    /**
     * Clamps negative childhood heart nudges so a child's hearts never drop below
     * {@link #MIN_SAFE_CHILDHOOD_HEARTS}, preventing permanent MCA trade/interaction soft-locks.
     */
    public static int computeSafeHeartDelta(int currentHearts, int rawDelta) {
        if (rawDelta >= 0) return rawDelta;
        if (currentHearts <= MIN_SAFE_CHILDHOOD_HEARTS) return 0;
        int target = Math.max(MIN_SAFE_CHILDHOOD_HEARTS, currentHearts + rawDelta);
        return target - currentHearts;
    }

    /** Returns true if cooldown has elapsed (or never fired). */
    public static boolean isCooldownReady(Long lastTick, long nowTick, long cooldownTicks) {
        if (lastTick == null) return true;
        return (nowTick - lastTick) >= Math.max(0L, cooldownTicks);
    }

    /** Pure eligibility check: skips sleeping villagers and villagers engaged in combat or recently hurt. */
    public static boolean isEligibleForAmbientRemark(LivingEntity villager) {
        if (villager == null || !villager.isAlive()) return false;
        if (villager.isSleeping()) return false;
        if (villager.hurtTime > 0 || villager.getLastHurtByMob() != null) return false;
        if (villager instanceof Mob mob && mob.getTarget() != null) return false;
        return true;
    }

    /**
     * Hooked from MagicInheritanceService#applyOnChildBirth.
     * Rolls configurable chance that a newborn carries childhood resentment toward one or both parents.
     */
    public static boolean applyChildBirthResentment(ServerLevel level, LivingEntity child, PendingInheritanceData pending) {
        if (!SuperPatchConfig.FAMILY_DRAMA_ENABLED.get()) return false;
        return applyChildBirthResentment(level, child, pending, SuperPatchConfig.FAMILY_DRAMA_CHILD_RESENTMENT_CHANCE.get());
    }

    public static boolean applyChildBirthResentment(ServerLevel level, LivingEntity child, PendingInheritanceData pending, double chanceOverride) {
        if (level == null || child == null || pending == null) return false;
        if (chanceOverride <= 0.0) return false;
        if (chanceOverride < 1.0 && child.getRandom().nextDouble() >= chanceOverride) return false;

        boolean singleParent = SuperPatchConfig.FAMILY_DRAMA_SINGLE_PARENT_RESENTMENT.get();
        int initialResentment = 25 + child.getRandom().nextInt(21); // 25..45, below warning threshold (reversible)
        String reason = singleParent ? "single_parent_resentment" : "parental_resentment";

        NemesisData existing = child.getData(ModAttachments.NEMESIS_DATA.get());
        NemesisData updated = existing.withResentment(Math.max(existing.resentment(), initialResentment))
            .withGrudgeReason(reason);
        child.setData(ModAttachments.NEMESIS_DATA.get(), updated);

        // Nudge MCA hearts slightly lower toward resented online player parent(s), clamped to safe floor
        if (level.getServer() != null) {
            UUID[] parents = new UUID[]{pending.motherUuid(), pending.fatherUuid()};
            for (UUID pid : parents) {
                if (pid == null || pid.equals(PendingInheritanceData.ZERO_UUID)) continue;
                ServerPlayer parentPlayer = level.getServer().getPlayerList().getPlayer(pid);
                if (parentPlayer != null) {
                    int currentHearts = McaBridge.getHearts(child, parentPlayer);
                    int safeDelta = computeSafeHeartDelta(currentHearts, CHILDHOOD_HEART_NUDGE);
                    if (safeDelta != 0) {
                        if (!(SuperPatchConfig.RESPECT_EXTERNAL_MCA_SOCIAL_MODS.get() && ModCompat.isMcaSocialExpansionLoaded())) {
                            McaBridge.modHearts(child, parentPlayer, safeDelta);
                        }
                    }
                    if (singleParent) break;
                }
            }
        }

        TensuraHearthwrightMod.LOGGER.debug("[FamilyDrama] Seeded childhood resentment ({}) on newborn {} ({})",
            initialResentment, child.getUUID(), reason);
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.FAMILY_DRAMA_ENABLED.get() || !SuperPatchConfig.FAMILY_DRAMA_AMBIENT_FLAVOR_ENABLED.get()) return;
        if (!ModCompat.isMcaLoaded()) return;
        tickCounter++;
        if (tickCounter % 100 != 0) return;

        MinecraftServer server = event.getServer();
        long gameTime = server.overworld().getGameTime();
        long cooldown = SuperPatchConfig.FAMILY_DRAMA_AMBIENT_COOLDOWN_TICKS.get();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            emitAmbientFlavorNear(player, gameTime, cooldown);
        }
    }

    /**
     * Scans nearby MCA villagers for mixed-race or high-lineage descendants and emits a one-line ambient remark.
     * Enforces BOTH per-player and per-villager cooldowns and skips sleeping/combat villagers.
     */
    public static boolean emitAmbientFlavorNear(ServerPlayer player, long gameTime, long cooldownTicks) {
        if (player == null) return false;
        if (!isCooldownReady(PLAYER_AMBIENT_COOLDOWNS.get(player.getUUID()), gameTime, cooldownTicks)) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(14.0);

        for (LivingEntity villager : level.getEntitiesOfClass(LivingEntity.class, box,
            e -> isEligibleForAmbientRemark(e) && McaBridge.isMcaVillager(e))) {
            DescendantTensuraData desc = villager.getData(ModAttachments.DESCENDANT_TENSURA.get());
            if (desc == null || !desc.seeded()) continue;

            boolean mixedRace = !desc.motherRaceId().isBlank() && !desc.fatherRaceId().isBlank()
                && !desc.motherRaceId().equals(desc.fatherRaceId());
            boolean highLineage = DescendantTensuraData.LINEAGE_TRUE_DEMON_LORD.equals(desc.lineageTier())
                || DescendantTensuraData.LINEAGE_TRUE_HERO.equals(desc.lineageTier())
                || DescendantTensuraData.LINEAGE_BOTH.equals(desc.lineageTier())
                || desc.seededEp() >= 50000.0;

            if (!mixedRace && !highLineage) continue;

            if (!isCooldownReady(VILLAGER_AMBIENT_COOLDOWNS.get(villager.getUUID()), gameTime, cooldownTicks)) {
                continue;
            }

            VILLAGER_AMBIENT_COOLDOWNS.put(villager.getUUID(), gameTime);
            PLAYER_AMBIENT_COOLDOWNS.put(player.getUUID(), gameTime);

            String vName = ReawakeningHandler.stripTitlePrefix(villager.getDisplayName().getString());
            String msg;
            if (highLineage) {
                msg = vName + " murmurs softly: \"The weight of our bloodline's aura still makes the village whisper...\"";
            } else {
                msg = vName + " smiles faintly: \"Growing up between two races gave me a different view of this hearth.\"";
            }
            if (!(SuperPatchConfig.RESPECT_EXTERNAL_MCA_SOCIAL_MODS.get() && ModCompat.isMcaSocialExpansionLoaded())) {
                player.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            }
            return true;
        }
        return false;
    }
}
