package dev.yucktheslime.tensurahearthwright.modules.reputation;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent;
import dev.yucktheslime.tensurahearthwright.network.SyncReputationReactionPayload;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;

/**
 * v0.5.0 Reputation Reactions Server Handler (zero entity replacement).
 *
 * Coexistence guarantees:
 * - Never listens to or cancels EntityInteract / EntityInteractSpecific (leaves Sneak+right-click
 *   100% open for MCA Colony Integration and MCA Social Expansion).
 * - Never mutates MCA hearts, gifts, mood, patience, or romance state.
 * - Stores per-NPC cooldowns in standard Entity PersistentData NBT ("tensura_hearthwright_reputation")
 *   so data survives MCA Colony Integration hire -> return conversion.
 * - Yields reaction chat lines to MCA Social Expansion when detected and configured, while still
 *   playing physical reaction animations cleanly.
 * - Never listens to EntityLeaveLevelEvent/discard so citizen <-> villager conversions are never
 *   mistaken for villager death.
 */
public final class ReputationReactionHandler {
    public static final String NBT_ROOT = "tensura_hearthwright_reputation";
    public static final String NBT_LAST_REACTION_TICK = "last_reaction_tick";
    public static final String NBT_LAST_REACTION_ID = "last_reaction_id";
    public static final String NBT_LAST_SUBJECT_UUID = "last_subject_uuid";

    private static int tickCounter = 0;

    private ReputationReactionHandler() {}

    /**
     * Pure snapshot of player/NPC reputation inputs for deterministic unit testing and runtime evaluation.
     */
    public record ReputationSnapshot(
        int hearts,
        boolean isTrueDemonLord,
        boolean isDemonLordSeed,
        boolean isTrueHero,
        boolean isHeroEgg,
        boolean hasDragonPact,
        boolean wieldingAwakenedLegend,
        boolean npcIsGuard
    ) {}

    public static ReputationTier evaluateTier(ReputationSnapshot snap) {
        if (snap == null) return ReputationTier.NEUTRAL;
        if (snap.hearts() <= -40 || ((snap.isTrueDemonLord() || snap.isDemonLordSeed()) && snap.hearts() < 0)) {
            return ReputationTier.DREADED;
        }
        if (snap.wieldingAwakenedLegend() && snap.hearts() >= -10) {
            return ReputationTier.LEGEND_BEARER;
        }
        if (snap.hearts() >= 100 || snap.isTrueDemonLord() || snap.hasDragonPact()) {
            return ReputationTier.SOVEREIGN;
        }
        if (snap.hearts() >= 60 || snap.isTrueHero() || snap.isHeroEgg()) {
            return ReputationTier.HEROIC;
        }
        if (snap.hearts() >= 30) {
            return ReputationTier.RESPECTED;
        }
        return ReputationTier.NEUTRAL;
    }

    public static Optional<ReputationReactionType> evaluateReaction(ReputationSnapshot snap) {
        ReputationTier tier = evaluateTier(snap);
        return switch (tier) {
            case DREADED -> Optional.of(ReputationReactionType.COWER_FEAR);
            case LEGEND_BEARER -> Optional.of(ReputationReactionType.WEAPON_PRESENT_LEGEND);
            case SOVEREIGN -> Optional.of(ReputationReactionType.KNEEL);
            case HEROIC -> Optional.of(snap.npcIsGuard()
                ? ReputationReactionType.SALUTE_GUARD
                : ReputationReactionType.BOW_DEEP);
            case RESPECTED -> snap.npcIsGuard()
                ? Optional.of(ReputationReactionType.SALUTE_GUARD)
                : Optional.empty();
            case NEUTRAL -> Optional.empty();
        };
    }

    /**
     * Pure coexistence check: determines whether Hearthwright should emit its standalone offline
     * chat line or defer chat to MCA Social Expansion while keeping physical reaction poses active.
     */
    public static boolean shouldEmitReactionChat(
        boolean chatEnabledInConfig,
        boolean deferToMcaSocialExpansion,
        boolean mcaSocialExpansionLoaded,
        boolean forceDialogue
    ) {
        if (forceDialogue) return true;
        if (!chatEnabledInConfig) return false;
        if (deferToMcaSocialExpansion && mcaSocialExpansionLoaded) {
            return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.REPUTATION_REACTIONS_ENABLED.get()) return;

        int interval = Math.max(20, SuperPatchConfig.REPUTATION_REACTION_SCAN_INTERVAL_TICKS.get());
        tickCounter++;
        if (tickCounter % interval != 0) return;

        MinecraftServer server = event.getServer();
        double radius = SuperPatchConfig.REPUTATION_REACTION_RADIUS.get();
        long cooldownTicks = SuperPatchConfig.REPUTATION_REACTION_COOLDOWN_TICKS.get();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            long gameTime = level.getGameTime();
            AABB box = player.getBoundingBox().inflate(radius);

            List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && HumanoidSocialGate.canEntityPerformHumanoidReaction(e));
            if (nearby.isEmpty()) continue;

            for (LivingEntity npc : nearby) {
                if (!canNpcReactNow(npc, player, gameTime, cooldownTicks)) continue;

                ReputationSnapshot snap = buildSnapshot(npc, player);
                Optional<ReputationReactionType> reactionOpt = evaluateReaction(snap);
                if (reactionOpt.isEmpty()) continue;

                triggerReaction(level, npc, player, reactionOpt.get(), false);
            }
        }
    }

    private static boolean canNpcReactNow(LivingEntity npc, ServerPlayer player, long gameTime, long cooldownTicks) {
        if (!npc.onGround() || npc.hurtTime > 0) return false;
        if (npc instanceof Mob mob && mob.getTarget() != null) return false;
        if (npc.getDeltaMovement().horizontalDistanceSqr() > 0.04) return false;
        if (!npc.hasLineOfSight(player)) return false;

        CompoundTag root = npc.getPersistentData().getCompound(NBT_ROOT);
        long lastTick = root.getLong(NBT_LAST_REACTION_TICK);
        return lastTick <= 0L || (gameTime - lastTick) >= cooldownTicks;
    }

    private static ReputationSnapshot buildSnapshot(LivingEntity npc, ServerPlayer player) {
        boolean isMca = McaBridge.isMcaVillager(npc);
        boolean isGuard = (isMca && McaBridge.isGuard(npc)) || MineColoniesBridge.isColonyGuard(npc);

        int hearts = 0;
        if (isMca) {
            hearts = McaBridge.getHearts(npc, player);
            Optional<Integer> villageRep = McaBridge.getHomeVillageReputation(npc, player);
            if (villageRep.isPresent() && Math.abs(villageRep.get()) > Math.abs(hearts)) {
                hearts = villageRep.get();
            }
        }

        if(isMca&&SuperPatchConfig.DEMI_HUMAN_REACTION_ATTITUDES.get()) {
            String observer=dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange.current(npc);
            String subject=dev.yucktheslime.tensurahearthwright.modules.evolution.NativeNpcEvolution.current(player);
            hearts=LineageAttitude.firstImpression(npc.getUUID(),observer,subject,hearts);
        }
        boolean tdl = ModCompat.isTensuraLoaded() && TensuraBridge.isTrueDemonLord(player);
        boolean dlSeed = ModCompat.isTensuraLoaded() && TensuraBridge.isDemonLordSeed(player);
        boolean trueHero = ModCompat.isTensuraLoaded() && TensuraBridge.isTrueHero(player);
        boolean heroEgg = ModCompat.isTensuraLoaded() && TensuraBridge.isHeroEgg(player);
        boolean dragonPact = player.getPersistentData().getBoolean("hearthwright_dragon_pact_sovereign");
        boolean awakenedLegend = findWieldedLegendTitle(player).isPresent();

        return new ReputationSnapshot(hearts, tdl, dlSeed, trueHero, heroEgg, dragonPact, awakenedLegend, isGuard);
    }

    public static Optional<String> findWieldedLegendTitle(ServerPlayer player) {
        if (player == null) return Optional.empty();
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (stack == null || stack.isEmpty()) continue;
            WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
            if (comp != null && comp.awakened()) {
                String title = comp.legendTitle() != null && !comp.legendTitle().isBlank()
                    ? comp.legendTitle()
                    : stack.getHoverName().getString();
                return Optional.of(title);
            }
            if (ModCompat.isApotheosisLoaded() && isApotheosisMythicItem(stack)) {
                return Optional.of(stack.getHoverName().getString());
            }
        }
        return Optional.empty();
    }

    /**
     * Soft zero-static-link check for Apotheosis Mythic/Ancient affix gear on 1.21.1 DataComponents.
     */
    public static boolean isApotheosisMythicItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        try {
            String patchStr = stack.getComponentsPatch().toString().toLowerCase(java.util.Locale.ROOT);
            return patchStr.contains("apotheosis:rarity")
                && (patchStr.contains("mythic") || patchStr.contains("ancient"));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Triggers a reputation reaction on a single NPC, records cooldown in PersistentData NBT,
     * broadcasts SyncReputationReactionPayload to nearby clients, and optionally emits standalone
     * offline generic dialogue.
     */
    public static ReputationReactionData triggerReaction(
        ServerLevel level,
        LivingEntity npc,
        ServerPlayer subject,
        ReputationReactionType type,
        boolean forceDialogue
    ) {
        long gameTime = level.getGameTime();
        int holdTicks = type.isSequencedHold()
            ? SuperPatchConfig.REPUTATION_KNEEL_HOLD_TICKS.get()
            : 0;

        boolean emitChat = shouldEmitReactionChat(
            SuperPatchConfig.REPUTATION_REACTION_CHAT_ENABLED.get(),
            SuperPatchConfig.DEFER_REACTION_CHAT_TO_MCA_SOCIAL_EXPANSION.get(),
            ModCompat.isMcaSocialExpansionLoaded(),
            forceDialogue
        );

        String weaponTitle = findWieldedLegendTitle(subject).orElse("");
        String line = emitChat
            ? ReputationReactionDialogue.pickLine(type, npc.getUUID(), gameTime, weaponTitle)
            : "";

        // Persist cleanly in standard Entity PersistentData NBT (survives MCA Colony Integration conversion)
        CompoundTag root = npc.getPersistentData().getCompound(NBT_ROOT);
        root.putLong(NBT_LAST_REACTION_TICK, gameTime);
        root.putString(NBT_LAST_REACTION_ID, type.id());
        if (subject != null) {
            root.putUUID(NBT_LAST_SUBJECT_UUID, subject.getUUID());
        }
        npc.getPersistentData().put(NBT_ROOT, root);

        ReputationReactionData data = new ReputationReactionData(
            npc.getId(),
            type.id(),
            subject != null ? subject.getId() : -1,
            holdTicks,
            gameTime,
            line
        );

        SyncReputationReactionPayload.broadcastNearby(level, npc, data);

        if (emitChat && subject != null && !line.isBlank()) {
            String formatted = ReputationReactionDialogue.formatNpcSpeech(npc.getDisplayName().getString(), line);
            subject.sendSystemMessage(Component.literal(formatted).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }

        return data;
    }

    /**
     * Convenience helper for /hearthwright reputation inspect.
     */
    public static String describeLastReaction(Entity entity) {
        if (entity == null) return "none";
        CompoundTag root = entity.getPersistentData().getCompound(NBT_ROOT);
        if (!root.contains(NBT_LAST_REACTION_ID)) return "none";
        return root.getString(NBT_LAST_REACTION_ID) + " @ tick " + root.getLong(NBT_LAST_REACTION_TICK);
    }
}
