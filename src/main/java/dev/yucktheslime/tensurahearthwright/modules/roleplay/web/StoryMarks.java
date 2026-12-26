package dev.yucktheslime.tensurahearthwright.modules.roleplay.web;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * A silent advancement for every story that is over, tensura_hearthwright:story/<id>. The quest book of FTB Quests ticks its quests off by them. Looked at
 * every few seconds (StoryWitness), so it also catches up on what the world ended while a player was away.
 */
final class StoryMarks {
    private StoryMarks() {}

    static void look(ServerPlayer p) {
        for (String story : StoryWeb.over(p)) {
            AdvancementHolder mark = p.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story/" + story));
            if (mark != null && !p.getAdvancements().getOrStartProgress(mark).isDone()) p.getAdvancements().award(mark, "over");
        }
    }
}
