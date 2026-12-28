package dev.yucktheslime.tensurahearthwright.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonFormAdapter;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonIdentityData;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonPactService;
import dev.yucktheslime.tensurahearthwright.modules.boss.PactPath;
import dev.yucktheslime.tensurahearthwright.modules.boss.WorldBossAlertManager;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.reputation.HumanoidSocialGate;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionData;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionHandler;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionType;
import dev.yucktheslime.tensurahearthwright.modules.appearance.VisualRefreshHandler;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisRecord;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisRegistry;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningData;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendRegistry;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Optional;

/**
 * Op-level (2) server commands under {@code /hearthwright}:
 * - refresh-visuals
 * - nemesis status | return
 * - legend list | resurface
 * - reawaken <target>
 */
public final class HearthwrightCommands {
    private HearthwrightCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hearthwright")
            .then(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowCommands.slime())
            .then(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowCommands.shadow())
            .then(Commands.literal("refresh-visuals")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> refreshVisuals(ctx.getSource())))
            .then(Commands.literal("worthy")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> worthy(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException()), true))
                .then(Commands.argument("players", net.minecraft.commands.arguments.EntityArgument.players())
                    .executes(ctx -> worthy(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(ctx, "players"), true))
                    .then(Commands.argument("yes", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                        .executes(ctx -> worthy(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(ctx, "players"),
                            com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "yes"))))))
            .then(Commands.literal("nemesis")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("status")
                    .executes(ctx -> nemesisStatus(ctx.getSource())))
                .then(Commands.literal("return")
                    .executes(ctx -> nemesisReturn(ctx.getSource()))))
            .then(Commands.literal("legend")
                .then(Commands.literal("list").requires(src -> src.hasPermission(2))
                    .executes(ctx -> legendList(ctx.getSource())))
                .then(Commands.literal("resurface").requires(src -> src.hasPermission(2))
                    .executes(ctx -> legendResurface(ctx.getSource()))))
            .then(Commands.literal("reawaken")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("target", EntityArgument.entity())
                    .executes(ctx -> reawakenTarget(ctx.getSource(), EntityArgument.getEntity(ctx, "target")))))
            .then(Commands.literal("boss")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn")
                    .then(Commands.argument("species", StringArgumentType.word())
                        .executes(ctx -> bossSpawn(ctx.getSource(), StringArgumentType.getString(ctx, "species"), false))
                        .then(Commands.literal("titled")
                            .executes(ctx -> bossSpawn(ctx.getSource(), StringArgumentType.getString(ctx, "species"), true)))))
                .then(Commands.literal("inspect")
                    .executes(ctx -> bossInspect(ctx.getSource())))
                .then(Commands.literal("alert")
                    .then(Commands.argument("kind", StringArgumentType.word())
                        .executes(ctx -> bossAlert(ctx.getSource(), StringArgumentType.getString(ctx, "kind"))))))
            .then(Commands.literal("dragon")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn_egg")
                    .then(Commands.argument("element", StringArgumentType.word())
                        .executes(ctx -> dragonSpawnEgg(ctx.getSource(), StringArgumentType.getString(ctx, "element")))))
                .then(Commands.literal("spawn_hatchling")
                    .then(Commands.argument("element", StringArgumentType.word())
                        .executes(ctx -> dragonSpawnHatchling(ctx.getSource(), StringArgumentType.getString(ctx, "element")))))
                .then(Commands.literal("transform")
                    .executes(ctx -> dragonTransform(ctx.getSource())))
                .then(Commands.literal("pact")
                    .then(Commands.argument("path", StringArgumentType.word())
                        .executes(ctx -> dragonPact(ctx.getSource(), StringArgumentType.getString(ctx, "path"))))))
            .then(Commands.literal("reputation")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("trigger")
                    .then(Commands.argument("reaction", StringArgumentType.word())
                        .executes(ctx -> reputationTrigger(ctx.getSource(), StringArgumentType.getString(ctx, "reaction"), false))))
                .then(Commands.literal("triggerall")
                    .then(Commands.argument("reaction", StringArgumentType.word())
                        .executes(ctx -> reputationTrigger(ctx.getSource(), StringArgumentType.getString(ctx, "reaction"), true))))
                .then(Commands.literal("inspect")
                    .executes(ctx -> reputationInspect(ctx.getSource())))
                .then(Commands.literal("compat")
                    .executes(ctx -> reputationCompat(ctx.getSource()))))
            .then(Commands.literal("goblin")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("camp")
                    .executes(ctx -> goblinCamp(ctx.getSource())))
                .then(Commands.literal("raid")
                    .executes(ctx -> goblinRaid(ctx.getSource())))));
    }

    private static int refreshVisuals(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        VisualRefreshHandler.RefreshReport report = VisualRefreshHandler.refreshLevel(level);
        String msg = String.format(java.util.Locale.ROOT,
            "[Hearthwright] refresh-visuals in %s: %d MCA villager(s) refreshed, %d legacy schema migrated, %d resynced to tracking clients.",
            level.dimension().location(), report.villagers(), report.migrated(), report.resynced());
        source.sendSuccess(() -> Component.literal(msg), true);
        TensuraHearthwrightMod.LOGGER.info(msg);
        return report.villagers();
    }

    private static int nemesisStatus(CommandSourceStack source) {
        NemesisRegistry reg = NemesisRegistry.get(source.getLevel());
        List<NemesisRecord> records = reg.getEscapedRecords();
        if (records.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[Hearthwright] NemesisRegistry: 0 escaped nemeses."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] NemesisRegistry: " + records.size() + " escaped nemesis(es):"), false);
        for (NemesisRecord r : records) {
            String title = NemesisHandler.computeEscalationTitle(r.returnCount(), !r.stolenItemTags().isEmpty());
            String titlePart = title.isBlank() ? "" : ", " + title;
            source.sendSuccess(() -> Component.literal(
                " - " + r.displayName() + titlePart + " [" + r.rank().name() + "] id=" + r.nemesisId().toString().substring(0, 8)
                    + " resentment=" + r.resentment() + " returns=" + r.returnCount() + " stolenItems=" + r.stolenItemTags().size()), false);
        }
        return records.size();
    }

    private static int nemesisReturn(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("[Hearthwright] /hearthwright nemesis return must be run by a player."));
            return 0;
        }
        NemesisRegistry reg = NemesisRegistry.get(source.getLevel());
        Optional<NemesisRecord> next = reg.popNextForPlayer(player.getUUID());
        if (next.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No escaped nemeses in NemesisRegistry."));
            return 0;
        }
        Optional<Entity> spawned = NemesisHandler.spawnReturningNemesis(player.serverLevel(), player, next.get());
        if (spawned.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] Failed to spawn returning nemesis."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] Force-spawned returning nemesis: " + next.get().displayName()), true);
        return 1;
    }

    private static int legendList(CommandSourceStack source) {
        WeaponLegendRegistry reg = WeaponLegendRegistry.get(source.getLevel());
        List<WeaponLegendRegistry.LegendRecord> all = reg.getAll();
        if (all.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[Hearthwright] WeaponLegendRegistry: 0 awakened legends."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] WeaponLegendRegistry: " + all.size() + " awakened legend(s):"), false);
        for (WeaponLegendRegistry.LegendRecord r : all) {
            source.sendSuccess(() -> Component.literal(
                " - [" + r.state().name() + "] " + r.title() + " (" + r.alignment().name() + ", kills=" + r.kills()
                    + ", owner=" + r.ownerName() + ", id=" + r.legendId().toString().substring(0, 8) + ")"), false);
        }
        return all.size();
    }

    private static int legendResurface(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(32.0);
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && McaBridge.isMcaVillager(e));
        if (nearby.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No nearby MCA villager within 32 blocks to receive a resurfaced legend."));
            return 0;
        }
        Optional<WeaponLegendRegistry.LegendRecord> claimed = WeaponLegendHandler.tryResurfaceOnNpc(level, nearby.get(0), true);
        if (claimed.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No lost Legendary Weapons available to resurface."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] Resurfaced legend '" + claimed.get().title()
            + "' onto " + nearby.get(0).getDisplayName().getString()), true);
        return 1;
    }

    private static int reawakenTarget(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            source.sendFailure(Component.literal("[Hearthwright] Target must be a living entity."));
            return 0;
        }
        boolean triggered = ReawakeningHandler.forceReawaken(source.getLevel(), living);
        ReawakeningData after = living.getData(ModAttachments.REAWAKENING_DATA.get());
        if (!triggered) {
            source.sendFailure(Component.literal("[Hearthwright] " + living.getDisplayName().getString()
                + " is already at max reawakening tier (" + after.tier() + ")."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] Reawakened " + living.getDisplayName().getString()
            + " to Tier " + after.tier() + (after.reawakenedTitle().isBlank() ? "" : " (" + after.reawakenedTitle() + ")")), true);
        return after.tier();
    }

    private static int bossSpawn(CommandSourceStack source, String species, boolean titled) {
        ServerLevel level = source.getLevel();
        String sp = species.trim().toLowerCase(java.util.Locale.ROOT);
        if (sp.equals("cave_drake") || sp.equals("marsh_drake") || sp.equals("gale_wyvern")) {
            SecondaryDragonEntity sd = ModEntities.SECONDARY_DRAGON.get().create(level);
            if (sd == null) {
                source.sendFailure(Component.literal("[Hearthwright] Failed to create SecondaryDragonEntity."));
                return 0;
            }
            sd.configureSpecies(sp);
            sd.moveTo(source.getPosition().x, source.getPosition().y, source.getPosition().z, 0f, 0f);
            level.addFreshEntity(sd);
            source.sendSuccess(() -> Component.literal("[Hearthwright] Spawned secondary dragon: " + sd.getDisplayName().getString()), true);
            return 1;
        }
        TrueDragonEntity td = ModEntities.TRUE_DRAGON.get().create(level);
        if (td == null) {
            source.sendFailure(Component.literal("[Hearthwright] Failed to create TrueDragonEntity."));
            return 0;
        }
        td.configureSpecies(sp, titled);
        td.moveTo(source.getPosition().x, source.getPosition().y, source.getPosition().z, 0f, 0f);
        level.addFreshEntity(td);
        source.sendSuccess(() -> Component.literal("[Hearthwright] Spawned True Dragon: " + td.getDisplayName().getString()
            + " (species=" + td.getSpecies() + ", scale=" + td.getVisualScale() + ", titled=" + titled + ")"), true);
        return 1;
    }

    private static int bossInspect(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(64.0);
        List<TrueDragonEntity> bosses = level.getEntitiesOfClass(TrueDragonEntity.class, box, Entity::isAlive);
        if (bosses.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No True Dragon boss found within 64 blocks."));
            return 0;
        }
        TrueDragonEntity boss = bosses.get(0);
        java.util.UUID targetId = boss.getTarget() != null ? boss.getTarget().getUUID() : null;
        DragonIdentityData id = boss.ensureIdentityAttachment();
        String msg = String.format(java.util.Locale.ROOT,
            "[Hearthwright Boss Inspect] %s | hp=%.1f/%.1f mana=%.1f/%.1f pact=%s humanoid=%s | %s",
            boss.getDisplayName().getString(), boss.getHealth(), boss.getMaxHealth(),
            boss.getMana(), boss.getMaxMana(), id.pactPath(), id.humanoidFormActive(),
            boss.getTacticalBrain().inspectSummary(targetId));
        source.sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static int bossAlert(CommandSourceStack source, String kind) {
        WorldBossAlertManager.AlertType type = "swarm".equalsIgnoreCase(kind)
            ? WorldBossAlertManager.AlertType.MONSTER_SWARM
            : WorldBossAlertManager.AlertType.RESTLESS_DRAGON;
        int notified = WorldBossAlertManager.broadcastAlert(source.getLevel(), type);
        source.sendSuccess(() -> Component.literal("[Hearthwright] Broadcast " + type.name() + " alert to " + notified + " player(s)."), true);
        return Math.max(1, notified);
    }

    private static int dragonSpawnEgg(CommandSourceStack source, String element) {
        ServerLevel level = source.getLevel();
        HollowDragonEggEntity egg = ModEntities.HOLLOW_DRAGON_EGG.get().create(level);
        if (egg == null) return 0;
        java.util.UUID keeper = source.getEntity() != null ? source.getEntity().getUUID() : null;
        egg.configureElement(element, keeper);
        egg.moveTo(source.getPosition().x, source.getPosition().y, source.getPosition().z, 0f, 0f);
        level.addFreshEntity(egg);
        source.sendSuccess(() -> Component.literal("[Hearthwright] Spawned " + egg.getDisplayName().getString()), true);
        return 1;
    }

    private static int dragonSpawnHatchling(CommandSourceStack source, String element) {
        ServerLevel level = source.getLevel();
        DragonHatchlingEntity h = ModEntities.DRAGON_HATCHLING.get().create(level);
        if (h == null) return 0;
        java.util.UUID owner = source.getEntity() != null ? source.getEntity().getUUID() : null;
        h.configureElement(element, owner);
        h.moveTo(source.getPosition().x, source.getPosition().y, source.getPosition().z, 0f, 0f);
        level.addFreshEntity(h);
        source.sendSuccess(() -> Component.literal("[Hearthwright] Spawned " + h.getDisplayName().getString()), true);
        return 1;
    }

    private static int dragonTransform(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(48.0);
        List<TrueDragonEntity> dragons = level.getEntitiesOfClass(TrueDragonEntity.class, box, Entity::isAlive);
        if (dragons.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No True Dragon within 48 blocks to transform."));
            return 0;
        }
        TrueDragonEntity dragon = dragons.get(0);
        DragonIdentityData id = dragon.ensureIdentityAttachment();
        boolean nextHumanoid = !id.humanoidFormActive();
        DragonFormAdapter.TransitionResult res = dragon.triggerFormShift(nextHumanoid);
        if (!res.success()) {
            source.sendFailure(Component.literal("[Hearthwright] Transform failed: " + res.reason()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] " + dragon.getDisplayName().getString()
            + " -> " + (res.nowHumanoid() ? "Humanoid Form" : "True Dragon Form")
            + " (clip=" + res.animationClip() + ", id=" + res.preservedIdentity().dragonIdentityUuid().substring(0, 8) + ")"), true);
        return 1;
    }

    private static int dragonPact(CommandSourceStack source, String pathArg) {
        ServerLevel level = source.getLevel();
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(48.0);
        List<TrueDragonEntity> dragons = level.getEntitiesOfClass(TrueDragonEntity.class, box, Entity::isAlive);
        if (dragons.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No True Dragon within 48 blocks."));
            return 0;
        }
        TrueDragonEntity dragon = dragons.get(0);
        java.util.UUID playerId = source.getEntity() != null ? source.getEntity().getUUID() : java.util.UUID.randomUUID();
        PactPath path = switch (pathArg.toLowerCase(java.util.Locale.ROOT)) {
            case "battle", "battle_defeat" -> PactPath.BATTLE_DEFEAT;
            case "hatchling", "raised_from_hatchling" -> PactPath.RAISED_FROM_HATCHLING;
            case "favor", "major_favor" -> PactPath.MAJOR_FAVOR;
            default -> PactPath.NONE;
        };
        if (path == PactPath.NONE) {
            source.sendFailure(Component.literal("[Hearthwright] Unknown pact path. Use: battle | hatchling | favor"));
            return 0;
        }
        DragonPactService.PactResult res = switch (path) {
            case BATTLE_DEFEAT -> DragonPactService.completeBattlePact(playerId, true, 100);
            case RAISED_FROM_HATCHLING -> DragonPactService.completeHatchlingPact(playerId, playerId, DragonPactService.HATCHLING_BOND_REQUIRED);
            case MAJOR_FAVOR -> DragonPactService.completeMajorFavorPact(playerId, DragonPactService.MAJOR_FAVOR_REPUTATION_REQUIRED, true);
            default -> new DragonPactService.PactResult(false, PactPath.NONE, "Invalid");
        };
        if (res.accepted()) {
            dragon.bindPact(playerId, res.path());
            source.sendSuccess(() -> Component.literal("[Hearthwright] " + res.message() + " Bound to " + dragon.getDisplayName().getString()), true);
            return 1;
        }
        source.sendFailure(Component.literal("[Hearthwright] " + res.message()));
        return 0;
    }

    private static int reputationTrigger(CommandSourceStack source, String reactionRaw, boolean allNearby) {
        Optional<ReputationReactionType> typeOpt = ReputationReactionType.byId(reactionRaw);
        if (typeOpt.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] Unknown reaction '" + reactionRaw
                + "'. Use: kneel | bow_deep | salute_guard | cower_fear | weapon_present_legend"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(24.0);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != player && e.isAlive() && HumanoidSocialGate.canEntityPerformHumanoidReaction(e));
        if (candidates.isEmpty()) {
            source.sendFailure(Component.literal("[Hearthwright] No eligible humanoid NPCs within 24 blocks."));
            return 0;
        }
        candidates.sort((a, b) -> Double.compare(a.distanceToSqr(source.getPosition()), b.distanceToSqr(source.getPosition())));
        int count = 0;
        for (LivingEntity npc : candidates) {
            ReputationReactionData data = ReputationReactionHandler.triggerReaction(level, npc, player, typeOpt.get(), true);
            count++;
            if (!allNearby) {
                source.sendSuccess(() -> Component.literal("[Hearthwright] Triggered reaction '" + data.reactionId()
                    + "' on " + npc.getDisplayName().getString()
                    + (data.dialogueLine().isBlank() ? "" : " -> \"" + data.dialogueLine() + "\"")), true);
                return 1;
            }
        }
        final int total = count;
        source.sendSuccess(() -> Component.literal("[Hearthwright] Triggered reaction '" + typeOpt.get().id()
            + "' on " + total + " nearby humanoid NPC(s)."), true);
        return total;
    }

    private static int reputationInspect(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        AABB box = new AABB(source.getPosition(), source.getPosition()).inflate(24.0);
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != source.getEntity() && e.isAlive() && (McaBridge.isMcaVillager(e) || MineColoniesBridge.isColonyCitizen(e)));
        source.sendSuccess(() -> Component.literal("[Hearthwright] v0.5.0 Reputation Reactions: enabled="
            + SuperPatchConfig.REPUTATION_REACTIONS_ENABLED.get()
            + " chat=" + SuperPatchConfig.REPUTATION_REACTION_CHAT_ENABLED.get()
            + " nearbyEligible=" + nearby.size()), false);
        for (LivingEntity npc : nearby) {
            source.sendSuccess(() -> Component.literal(" - " + npc.getDisplayName().getString()
                + " (guard=" + (McaBridge.isGuard(npc) || MineColoniesBridge.isColonyGuard(npc))
                + ", last=" + ReputationReactionHandler.describeLastReaction(npc) + ")"), false);
        }
        return nearby.size();
    }

    private static int reputationCompat(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
            "[Hearthwright] v0.5.0 Add-on Coexistence -> "
            + "mca_social_expansion=" + ModCompat.isMcaSocialExpansionLoaded()
            + " (deferChat=" + SuperPatchConfig.DEFER_REACTION_CHAT_TO_MCA_SOCIAL_EXPANSION.get() + "), "
            + "irons_pockets=" + ModCompat.isIronsPocketsLoaded() + ", "
            + "smallcolonies=" + ModCompat.isSmallColoniesLoaded() + ", "
            + "mca_colony_integration=" + ModCompat.isMcaColonyIntegrationLoaded()
        ), false);
        return 1;
    }

    /** Whether the Dragon Sword of Reinhard lets them draw it. */
    private static int worthy(CommandSourceStack source, java.util.Collection<ServerPlayer> players, boolean yes) {
        for (ServerPlayer p : players) {
            dev.yucktheslime.tensurahearthwright.modules.boss.mercy.Worthy.set(p, yes);
            source.sendSuccess(() -> Component.literal("[Hearthwright] " + p.getGameProfile().getName() + (yes ? " is worthy of the Dragon Sword now." : " needs a Hero Egg and enough EP for the Dragon Sword again.")), true);
        }
        return players.size();
    }

    private static int goblinCamp(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        net.minecraft.core.BlockPos center = net.minecraft.core.BlockPos.containing(source.getPosition()).offset(6, 0, 0);
        // v0.6.5: /hearthwright goblin camp ONLY seeds a native Tensura goblin village; custom Hearthwright
        // forest camps and custom Hearthwright goblins are removed and can never be spawned.
        net.minecraft.core.BlockPos village = dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety
            .findNearbyTensuraGoblinVillage(level, center, 128);
        if (village == null) {
            source.sendFailure(Component.literal("[Hearthwright] No loaded native Tensura goblin village nearby. Visit a naturally generated Tensura goblin village and retry; nothing was placed."));
            return 0;
        }
        int placed = dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety.seedTensuraVillage(level, village);
        if (placed == 0) {
            source.sendFailure(Component.literal("[Hearthwright] Found native village at " + village.toShortString()
                + ", but no features were placed (already seeded, disabled, incomplete chunks, no safe slots, or unavailable native residents/captives)."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[Hearthwright] Seeded native Tensura goblin village at "
            + village.toShortString() + " (placed=" + placed + ")"), true);
        return placed;
    }

    private static int goblinRaid(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        net.minecraft.core.BlockPos center = net.minecraft.core.BlockPos.containing(source.getPosition()).offset(8, 0, 0);
        // v0.6.5: raids are native male Tensura goblins only.
        var spawnedRaid = dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety.spawnNativeRaid(level, center);
        final var native_ = spawnedRaid != null ? spawnedRaid
            : new dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety.NativeRaidResult(
                java.util.List.of(), java.util.List.of(), java.util.List.of(), null);
        source.sendSuccess(() -> Component.literal(
            "[Hearthwright] Spawned 9-Goblin Raid Warband of native male Tensura goblins at " + center.toShortString()
                + " (total=" + native_.total() + ", leaders=" + native_.leaders().size()
                + ", common=" + native_.commons().size() + ", hobgoblins=" + native_.hobgoblins().size()
                + ", king=" + (native_.king() != null ? native_.king().getUUID().toString() : "none") + ")"), true);
        return native_.total();
    }
}
