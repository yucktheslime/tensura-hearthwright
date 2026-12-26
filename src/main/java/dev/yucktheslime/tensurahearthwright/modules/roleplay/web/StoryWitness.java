package dev.yucktheslime.tensurahearthwright.modules.roleplay.web;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonState;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Set;

/** Sees what players do and writes it into their history. It only looks at what some story really asks for. */
public final class StoryWitness {
    private StoryWitness() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide()) return;
        dragonFell(event);
        if (dead instanceof ServerPlayer p) StoryWeb.deed(p, "died");
        else if (dead.getKillCredit() instanceof ServerPlayer p) {
            String who = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
            if (StoryWeb.rules().watched("killed:").contains(who)) StoryWeb.deed(p, "killed:" + who);
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 == 0) tamed(event.getServer());
        if (event.getServer().getTickCount() % 100 == 0) for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) look(p);
    }

    public static void look(ServerPlayer p) {
        for (ItemStack stack : p.getInventory().items) {
            String story = stack.isEmpty() ? null : StoryRelics.of(stack);
            if (story != null && !StoryWeb.did(p, "relic:" + story)) StoryWeb.deed(p, "relic:" + story);
        }
        for (String id : StoryWeb.rules().watched("advancement:")) {
            if (StoryWeb.did(p, "advancement:" + id)) continue;
            AdvancementHolder a = p.server.getAdvancements().get(ResourceLocation.parse(id));
            if (a != null && p.getAdvancements().getOrStartProgress(a).isDone()) StoryWeb.deed(p, "advancement:" + id);
        }
        StoryMarks.look(p);
        rank(p, "demon_lord", TensuraBridge.isTrueDemonLord(p));
        rank(p, "hero", TensuraBridge.isTrueHero(p));
        StoryWeb.watch(p);
    }

    /** Kept for good, for the player and for the world. */
    private static void rank(ServerPlayer p, String what, boolean now) {
        if (!now) return;
        if (!StoryWeb.did(p, what)) StoryWeb.deed(p, what);
        StoryWeb.worldDeed(p.server, what);
    }

    // ---- the True Dragons: each kind counts once, killed by a player (or by a player's own dragon) or tamed ----

    private static String kind(LivingEntity e) {
        if (e instanceof TrueDragonEntity d) return d.getSpecies();
        return IafWyvernAscension.permanentlyAscended(e) ? DragonState.species(e).affinity : null;
    }

    private static void dragonFell(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        String kind = kind(dead);
        if (kind == null) return;
        boolean ours = dead.getKillCredit() instanceof ServerPlayer
            || event.getSource().getEntity() instanceof LivingEntity killer && kind(killer) != null && DragonHumanizationService.owner(killer) != null;
        if (ours) settled(dead.getServer(), kind);
    }

    private static void tamed(MinecraftServer server) {
        for (var seat : DragonThrones.get(server.overworld()).seats().entrySet()) {
            if (StoryWeb.worldDid(server, "dragon:" + seat.getKey())) continue;
            for (ServerLevel level : server.getAllLevels())
                if (level.getEntity(seat.getValue().id()) instanceof LivingEntity e && e.isAlive() && DragonHumanizationService.owner(e) != null) settled(server, seat.getKey());
        }
    }

    /** Everybody reads how far the world is. Only kinds that a story waits for. */
    private static void settled(MinecraftServer server, String kind) {
        Set<String> all = StoryWeb.rules().watched("dragon:");
        if (!all.contains(kind) || !StoryWeb.worldDeed(server, "dragon:" + kind)) return;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.tensura_hearthwright.story.dragons", count(server), all.size()).withStyle(ChatFormatting.GOLD), false);
    }

    public static int count(MinecraftServer server) {
        return (int) StoryWeb.rules().watched("dragon:").stream().filter(k -> StoryWeb.worldDid(server, "dragon:" + k)).count();
    }
}
