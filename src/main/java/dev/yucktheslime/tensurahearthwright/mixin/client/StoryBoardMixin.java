package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.story.StoryBoardRows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** The Quests tab of MCA Conversations has just been filled: puts world quests, side quests and everyday work into folders. */
@Pseudo
@Mixin(targets = "dev.otectus.mcaconversations.client.dialogue.cinematic.CinematicMenuModel", remap = false)
public abstract class StoryBoardMixin {
    @Inject(method = "populateQuests", at = @At("RETURN"), remap = false, require = 0)
    private static void hearthwright$folders(@Coerce Object in, List<Object> rows, CallbackInfoReturnable<Boolean> info) { StoryBoardRows.arrange(in, rows); }
}
