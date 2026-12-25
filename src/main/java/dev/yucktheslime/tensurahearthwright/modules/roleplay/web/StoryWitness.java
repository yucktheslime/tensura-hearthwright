package dev.yucktheslime.tensurahearthwright.modules.roleplay.web;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Sees what players do and writes it into their history. It only looks at what some story really asks for. */
public final class StoryWitness {
    private StoryWitness() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide()) return;
        if (dead instanceof ServerPlayer p) StoryWeb.deed(p, "died");
        else if (dead.getKillCredit() instanceof ServerPlayer p) {
            String who = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
            if (StoryWeb.rules().watched("killed:").contains(who)) StoryWeb.deed(p, "killed:" + who);
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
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
        StoryWeb.watch(p);
    }
}
