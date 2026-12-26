package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MCA Kingdoms looks at every village for its wars each two seconds, and the whole game waits while it saves each one to disk. Once a minute is enough. */
@Pseudo
@Mixin(targets = "dev.otectus.mcakingdoms.warfare.service.PolityEnrollmentService", remap = false)
public abstract class KingdomsWarSaveMixin {
    @Unique private long hearthwright$last;

    @Inject(method = "processBatch()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void hearthwright$notSoOften(CallbackInfoReturnable<Integer> cir) {
        int seconds = SuperPatchConfig.KINGDOMS_WAR_SAVE_SECONDS.get();
        if (seconds <= 2) return;
        long now = System.nanoTime();
        if (hearthwright$last != 0 && now - hearthwright$last < seconds * 1_000_000_000L) cir.setReturnValue(0);
        else hearthwright$last = now;
    }
}
