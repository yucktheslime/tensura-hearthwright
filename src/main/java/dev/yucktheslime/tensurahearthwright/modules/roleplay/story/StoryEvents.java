package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/** Where the stories meet the game. Every handler leaves at once when it isn't about somebody from a story. */
public final class StoryEvents {
    private StoryEvents() {}

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) { event.addListener(new StoryCatalog()); event.addListener(new StoryWeb.Loader()); }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) { StoryDirector.tick(event.getServer()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingIncomingDamageEvent event) { if (StoryStage.tagged(event.getEntity())) StoryStage.hurt(event); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (StoryStage.tagged(event.getEntity())) StoryStage.died(event);
        else if (event.getEntity() instanceof ServerPlayer p) StoryDirector.fallen(p);
        else if (event.getEntity().level() instanceof ServerLevel level && McaBridge.isMcaVillager(event.getEntity())) StoryDirector.mourn(level, event.getEntity());
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (!StoryStage.mayAttack(event.getEntity(), event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) { if (!event.getLevel().isClientSide() && StoryStage.leftover(event.getEntity())) event.setCanceled(true); }

    // MCA villagers answer to the first of these two, everybody else to the second.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClickAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (clicked(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (clicked(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** True when the click belongs to a story, so nothing else may answer it (goblins would open their shop, a bow would shoot). */
    private static boolean clicked(Entity who, Entity target) {
        if (who.isSpectator()) return false;
        if (!(who instanceof ServerPlayer p)) return who.level().isClientSide() && StoryStage.talks(target);
        StoryRecord r = StoryStage.of(target);
        if (r != null) {
            StoryTalk.click(p, r, target);
            return true;
        }
        // The first click on somebody who called for help shows what it is about. After that the villager is there for everything else again.
        StoryRecord asking = p.isShiftKeyDown() ? null : StorySavedData.get(p.serverLevel()).offeredBy(target);
        return asking != null && asking.offered && !asking.listened.contains(p.getUUID()) && listen(p, asking);
    }

    /** What goes wrong inside MCA: Quests must not reach the game through a click. */
    private static boolean listen(ServerPlayer p, StoryRecord r) {
        try {
            return StoryDirector.listen(p, r);
        } catch (IllegalStateException ex) {
            TensuraHearthwrightMod.LOGGER.error("[Stories] {} could not be offered", r.story, ex);
            return false;
        }
    }

    /** An answer from the story window. */
    public static void onAnswer(ServerPlayer p, String story, String step, String choice) {
        try {
            StoryTalk.answer(p, story, step, choice);
        } catch (IllegalStateException ex) {
            TensuraHearthwrightMod.LOGGER.error("[Stories] {}: the answer '{}' at '{}' failed", story, choice, step, ex);
        }
    }

    // ---- commands ----

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hearthwright_story")
            .then(Commands.literal("listen").then(Commands.argument("story", UuidArgument.uuid()).executes(c -> {
                StoryRecord r = StorySavedData.get(c.getSource().getLevel()).find(UuidArgument.getUuid(c, "story"));
                return r != null && listen(c.getSource().getPlayerOrException(), r) ? 1 : 0;
            })))
            .then(Commands.literal("start").requires(s -> s.hasPermission(2)).then(Commands.argument("story", StringArgumentType.word())
                .suggests((c, b) -> {
                    StoryCatalog.all().forEach(s -> b.suggest(s.id()));
                    return b.buildFuture();
                }).executes(StoryEvents::start)))
            .then(Commands.literal("web").executes(StoryEvents::web))
            .then(Commands.literal("forget").requires(s -> s.hasPermission(2)).executes(c -> {
                StoryWeb.forget(c.getSource().getPlayerOrException());
                say(c, "Your own quest history and the world's are empty again.");
                return 1;
            }))
            .then(Commands.literal("status").requires(s -> s.hasPermission(2)).executes(StoryEvents::status))
            .then(Commands.literal("stop").requires(s -> s.hasPermission(2)).executes(StoryEvents::stop)));
    }

    /** For testing: begins this story in the village around the operator, whatever the time, the chance or the rest days. */
    private static int start(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        StoryScript s = StoryCatalog.get(StringArgumentType.getString(c, "story"));
        if (s == null) return fail(c, "No such story. Known: " + StoryCatalog.all().stream().map(StoryScript::id).sorted().toList());
        if (level != level.getServer().overworld()) return fail(c, "Stories only happen in the overworld.");
        StorySavedData data = StorySavedData.get(level);
        Mob giver = StoryDirector.giverNear(level, data, p, 48);
        String no = giver == null ? "no adult MCA villager with a home village near you, or something is already going on there" : StoryDirector.start(level, data, s, giver);
        if (no != null) return fail(c, "Not started: " + no + ".");
        say(c, giver.getName().getString() + " will come to you within ten seconds. " + where(data.offeredBy(giver)));
        if (StoryRules.dawn(s.when().time(), level.getDayTime())) say(c, "This one only lives at night: it ends at once by day. Use /time set night first.");
        return 1;
    }

    /** For every player: what is open to them, and what they and the world have behind them. What is still locked stays a secret, only counted. */
    private static int web(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        for (StoryWebRules.State state : StoryWebRules.State.values()) {
            List<StoryScript> in = StoryCatalog.all().stream().filter(s -> StoryWeb.state(p, s.id()) == state).toList();
            if (in.isEmpty()) continue;
            net.minecraft.network.chat.MutableComponent line = StoryText.ours("web." + state.name().toLowerCase(java.util.Locale.ROOT), in.size());
            if (state != StoryWebRules.State.LOCKED) for (int i = 0; i < in.size(); i++) line.append(i == 0 ? " " : ", ").append(Component.translatable(in.get(i).title()));
            p.sendSystemMessage(line);
        }
        java.util.Set<String> dragons = StoryWeb.rules().watched("dragon:");
        if (!dragons.isEmpty() && StarKing.loaded(StarKing.MOD)) p.sendSystemMessage(StoryText.ours("star_king.progress",
            dragons.stream().filter(k -> StoryWeb.worldDid(p.serverLevel().getServer(), "dragon:" + k)).count(), dragons.size(),
            StoryText.ours(StoryWeb.worldDid(p.serverLevel().getServer(), "demon_lord") ? "yes" : "not_yet"), StoryText.ours(StoryWeb.worldDid(p.serverLevel().getServer(), "hero") ? "yes" : "not_yet")));
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        List<StoryRecord> live = StorySavedData.get(c.getSource().getLevel()).live();
        say(c, live.isEmpty() ? "No story is going on." + (QuestsLink.ready() ? "" : " They are off: MCA: Quests 2.0.6 is missing or different, see the server log.") : live.size() + " going on:");
        for (StoryRecord r : live) say(c, r.story + " in " + r.villageName + ", " + r.phase + (r.player == null ? "" : " by " + r.playerName) + ", at '" + r.step + "', camp " + r.party + ". " + where(r));
        return live.size();
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getServer().overworld();
        StorySavedData data = StorySavedData.get(level);
        List<StoryRecord> live = List.copyOf(data.live());
        for (StoryRecord r : live) StoryDirector.end(level, data, r, StoryCatalog.get(r.story), "stopped");
        say(c, "Stopped " + live.size() + ". Whoever had taken one can give the quest back in the quest log.");
        return live.size();
    }

    private static String where(StoryRecord r) {
        BlockPos at = r.camp;
        return r.leaderName + "'s camp: " + at.getX() + " " + at.getY() + " " + at.getZ();
    }

    private static void say(CommandContext<CommandSourceStack> c, String text) { c.getSource().sendSuccess(() -> Component.literal(text), false); }
    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
