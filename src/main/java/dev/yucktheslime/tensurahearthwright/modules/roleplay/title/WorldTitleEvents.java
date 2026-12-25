package dev.yucktheslime.tensurahearthwright.modules.roleplay.title;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisRank;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.TitleProgression.Record;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.TitleProgression.Role;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/**
 * Adds an identity-preserving role to real MCA adults. No entity spawning, appearance or family edits;
 * native MCA remains responsible for interaction and combat decisions.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class WorldTitleEvents {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "world_title_power");
    private static final int CAPTAIN_HOSTILITY = -20;
    // At most two bars per world, one for each actual living title role.
    private static final Map<MinecraftServer, Map<UUID, ServerBossEvent>> BARS = new WeakHashMap<>();
    private WorldTitleEvents() {}

    private static boolean eligible(Mob npc) {
        return npc.level() instanceof ServerLevel && npc.isAlive() && !npc.isBaby()
            && McaBridge.isMcaVillagerAdult(npc) && !npc.getPersistentData().hasUUID("hw_story");
    }

    /** Used by the existing nemesis escape path to avoid discarding this exact living title identity. */
    public static boolean hasActiveTitle(LivingEntity npc) {
        return npc.level() instanceof ServerLevel level && McaBridge.isMcaVillager(npc)
            && WorldTitleLedger.get(level).find(npc.getUUID()).filter(Record::activeTitle).isPresent();
    }
    private static long now(ServerLevel level) { return level.getServer().overworld().getGameTime(); }
    private static Record title(Mob npc) {
        if (!(npc.level() instanceof ServerLevel level) || !McaBridge.isMcaVillager(npc)) return null;
        return WorldTitleLedger.get(level).find(npc.getUUID()).filter(Record::activeTitle).orElse(null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        LivingEntity victim = event.getEntity();
        if (McaBridge.isMcaVillager(victim)) WorldTitleLedger.get(level).recordDeath(victim.getUUID(), now(level));
        if (!(victim instanceof Enemy) || !(event.getSource().getEntity() instanceof Mob npc)
            || npc == victim || !eligible(npc) || npc.level() != level) return;
        WorldTitleLedger ledger = WorldTitleLedger.get(level);
        Record before = ledger.find(npc.getUUID()).orElse(null);
        var victory = ledger.recordVictory(npc.getUUID(), npc.getName().getString(), victim.getUUID(), now(level));
        if (victory.isEmpty()) return;
        Record after = victory.get();
        if (!after.activeTitle() && after.victories() >= TitleProgression.CHAMPION_KILLS) {
            // A guard's earned title is never itself a reason to become hostile.
            if (!npc.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed()) appointChampion(npc, false);
        } else if (after.activeTitle() && (before == null || before.tier() != after.tier())) {
            applyStats(npc, after); announce(npc, after, "has grown more powerful");
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob npc) || !eligible(npc)
            || !(event.getSource().getEntity() instanceof ServerPlayer player)
            || !(event.getNewDamage() > 0) || !Float.isFinite(event.getNewDamage())) return;
        // NemesisHandler runs first. Its actual native betrayal and high rank/tier are evidence, not fabricated.
        appointCaptain(npc, player);
    }

    private static boolean validHostilityTarget(Mob npc, ServerPlayer player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator()
            && player.level() == npc.level();
    }
    private static boolean nativeHostility(Mob npc, ServerPlayer player) {
        return SuperPatchConfig.NEMESIS_ENABLED.get() && validHostilityTarget(npc, player)
            && npc.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayedAgainst(player.getUUID())
            && McaBridge.getHearts(npc, player) < CAPTAIN_HOSTILITY;
    }
    private static boolean hostile(Mob npc, Record r, ServerPlayer player) {
        if (r == null || player == null || !r.activeTitle() || r.role() != Role.RAID_CAPTAIN
            || !player.getUUID().equals(r.grudge())) return false;
        boolean confirmed = nativeHostility(npc, player);
        return TitleProgression.hostileTo(r, player.getUUID(), confirmed, confirmed, confirmed);
    }

    /** operatorOverride is call-site restricted to the operator command; it never changes hostility. */
    public static boolean appointChampion(Mob npc, boolean operatorOverride) {
        if (!eligible(npc) || npc.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed()) return false;
        ServerLevel level = (ServerLevel) npc.level();
        WorldTitleLedger ledger = WorldTitleLedger.get(level);
        boolean qualified = operatorOverride || ledger.find(npc.getUUID())
            .map(r -> r.victories() >= TitleProgression.CHAMPION_KILLS).orElse(false);
        var result = ledger.appoint(npc.getUUID(), npc.getName().getString(), Role.CHAMPION, null, qualified, now(level));
        result.ifPresent(r -> { applyStats(npc, r); announce(npc, r, "has earned the title"); });
        return result.isPresent();
    }

    public static boolean appointCaptain(Mob npc, ServerPlayer player) {
        if (!eligible(npc) || !validHostilityTarget(npc, player) || !SuperPatchConfig.NEMESIS_ENABLED.get()) return false;
        NemesisData nemesis = npc.getData(ModAttachments.NEMESIS_DATA.get());
        boolean veteran = nemesis.rank() == NemesisRank.LIEUTENANT || nemesis.rank() == NemesisRank.GENERAL
            || npc.getData(ModAttachments.REAWAKENING_DATA.get()).isMaxTier();
        if (!TitleProgression.qualifiedCaptain(true, nemesis.isBetrayedAgainst(player.getUUID()),
            McaBridge.getHearts(npc, player) < CAPTAIN_HOSTILITY, veteran, true)) return false;
        ServerLevel level = (ServerLevel) npc.level();
        var result = WorldTitleLedger.get(level).appoint(npc.getUUID(), npc.getName().getString(),
            Role.RAID_CAPTAIN, player.getUUID(), true, now(level));
        result.ifPresent(r -> { applyStats(npc, r); announce(npc, r, "has earned the title"); });
        return result.isPresent();
    }

    private static void announce(Mob npc, Record r, String action) {
        ServerLevel level = (ServerLevel) npc.level();
        Component line = Component.literal(npc.getName().getString() + " " + action + ": " + r.role().title() + " (tier " + r.tier() + ").");
        for (ServerPlayer player : level.players()) if (player.distanceToSqr(npc) <= 32 * 32) player.sendSystemMessage(line);
    }

    private static void modifier(AttributeInstance a, int bonus) {
        if (a == null) return;
        if (bonus == 0) a.removeModifier(MODIFIER);
        else a.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE));
    }
    private static void applyStats(Mob npc, Record r) {
        float oldHealth = npc.getHealth(), oldMax = npc.getMaxHealth();
        modifier(npc.getAttribute(Attributes.MAX_HEALTH), r == null ? 0 : TitleProgression.hpBonus(r));
        modifier(npc.getAttribute(Attributes.ATTACK_DAMAGE), r == null ? 0 : TitleProgression.damageBonus(r));
        modifier(npc.getAttribute(Attributes.ARMOR), r == null ? 0 : TitleProgression.armorBonus(r));
        float newMax = npc.getMaxHealth();
        // Preserve health fraction only when effective maximum changes; rejoining does not heal the NPC.
        if (oldHealth > 0 && oldMax > 0 && oldMax != newMax)
            npc.setHealth(Math.min(newMax, Math.max(0.01f, oldHealth / oldMax * newMax)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob npc && McaBridge.isMcaVillager(npc)) {
            applyStats(npc, eligible(npc) ? title(npc) : null);
        }
    }

    private static boolean stopHostileDialogue(Entity target, ServerPlayer player) {
        if (!(target instanceof Mob npc) || !eligible(npc) || player.distanceToSqr(npc) > 36) return false;
        Record r = title(npc);
        if (!hostile(npc, r, player)) return false;
        McaBridge.setAttackTarget(npc, player);
        return true;
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && stopHostileDialogue(event.getTarget(), player)) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void clickSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof ServerPlayer player && stopHostileDialogue(event.getTarget(), player)) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob npc) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) return;
        Record r = title(npc);
        // Stop a stale grudge after reconciliation or when the player is no longer eligible.
        // Other native defenses and MCA targeting are not replaced.
        if (r != null && r.role() == Role.RAID_CAPTAIN && player.getUUID().equals(r.grudge()) && !hostile(npc, r, player))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ModCompat.isMcaLoaded()) return;
        MinecraftServer server = event.getServer();
        ServerLevel world = server.overworld();
        if (world.getGameTime() % 20 != 0) return;
        List<Record> active = WorldTitleLedger.get(world).records().stream().filter(Record::activeTitle).toList();
        Map<UUID, ServerBossEvent> bars = BARS.computeIfAbsent(server, ignored -> new HashMap<>());
        Set<UUID> visible = new HashSet<>();
        for (Record r : active) {
            Mob npc = null;
            for (ServerLevel level : server.getAllLevels()) {
                Entity e = level.getEntity(r.npc()); // loaded UUID lookup only; never forces chunks
                if (e instanceof Mob m && eligible(m)) { npc = m; break; }
            }
            if (npc == null) continue;
            LivingEntity target = McaBridge.getCurrentAttackTarget(npc);
            if (r.role() == Role.RAID_CAPTAIN && target instanceof ServerPlayer p
                && p.getUUID().equals(r.grudge()) && !hostile(npc, r, p)) {
                McaBridge.clearAttackTargetIfMatches(npc, p.getUUID()); target = null;
            }
            // Display the title in a boss bar during actual combat. The MCA name/family are untouched.
            if (target == null || !target.isAlive()) continue;
            visible.add(r.npc());
            ServerBossEvent bar = bars.computeIfAbsent(r.npc(), ignored -> new ServerBossEvent(
                Component.literal(r.role().title()), r.role() == Role.CHAMPION ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS));
            bar.setName(Component.literal(npc.getName().getString() + " — " + r.role().title() + " T" + r.tier()));
            bar.setProgress(Math.max(0, Math.min(1, npc.getHealth() / Math.max(1, npc.getMaxHealth()))));
            Set<ServerPlayer> nearby = new HashSet<>();
            for (ServerPlayer p : ((ServerLevel) npc.level()).players())
                if (!p.isSpectator() && p.distanceToSqr(npc) <= 32 * 32) nearby.add(p);
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!nearby.contains(p)) bar.removePlayer(p);
            for (ServerPlayer p : nearby) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
        }
        bars.entrySet().removeIf(e -> { if (visible.contains(e.getKey())) return false; e.getValue().removeAllPlayers(); return true; });
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        Map<UUID, ServerBossEvent> bars = BARS.remove(event.getServer());
        if (bars != null) bars.values().forEach(ServerBossEvent::removeAllPlayers);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hearthwright_titles").requires(s -> s.hasPermission(2))
            .then(Commands.literal("list").executes(c -> {
                var records = WorldTitleLedger.get(c.getSource().getLevel()).records().stream()
                    .filter(r -> r.role() != Role.CANDIDATE).toList();
                if (records.isEmpty()) c.getSource().sendSuccess(() -> Component.literal("No world title holders yet."), false);
                for (Record r : records) c.getSource().sendSuccess(() -> Component.literal(describe(r)), false);
                return records.size();
            }))
            .then(Commands.literal("inspect").then(Commands.argument("npc_uuid", StringArgumentType.word()).executes(c -> {
                try {
                    UUID id = UUID.fromString(StringArgumentType.getString(c, "npc_uuid"));
                    Optional<Record> record = WorldTitleLedger.get(c.getSource().getLevel()).find(id);
                    if (record.isPresent()) { c.getSource().sendSuccess(() -> Component.literal(describe(record.get())), false); return 1; }
                } catch (IllegalArgumentException ignored) {}
                c.getSource().sendFailure(Component.literal("No title progression record for that UUID.")); return 0;
            })))
            .then(Commands.literal("champion").then(Commands.argument("npc", EntityArgument.entity()).executes(c -> {
                Entity e = EntityArgument.getEntity(c, "npc");
                if (e instanceof Mob npc && appointChampion(npc, true)) return 1;
                c.getSource().sendFailure(Component.literal("Requires a living non-betrayed adult MCA villager, no story actor, and a free champion title.")); return 0;
            })))
            .then(Commands.literal("captain").then(Commands.argument("npc", EntityArgument.entity()).then(Commands.argument("grudge", EntityArgument.player()).executes(c -> {
                Entity e = EntityArgument.getEntity(c, "npc");
                ServerPlayer p = EntityArgument.getPlayer(c, "grudge");
                if (e instanceof Mob npc && appointCaptain(npc, p)) return 1;
                c.getSource().sendFailure(Component.literal("Requires a free captain title, proven native betrayal, hostile hearts, and veteran MCA adult.")); return 0;
            })))));
    }

    private static String describe(Record r) {
        return r.name() + " [" + r.npc() + "] " + r.role().title() + " tier=" + r.tier() + " victories=" + r.victories()
            + (r.dead() ? " (deceased)" : "") + (r.grudge() == null ? "" : " grudge=" + r.grudge());
    }
}
