package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.story.QuestMarkers;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MCA: Quests found no place for its markers on Xaero's map: shows it the right one. */
@Pseudo
@Mixin(targets = "dev.otectus.mcaquests.compat.map.XaeroWaypoints$Reflective", remap = false)
public abstract class QuestMarkersMixin {
    @Inject(method = "store", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void hearthwright$rightPlace(ResourceLocation origin, CallbackInfoReturnable<Object> info) {
        if (info.getReturnValue() == null) info.setReturnValue(QuestMarkers.store(origin));
    }
}
