package dev.yucktheslime.tensurahearthwright.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yucktheslime.tensurahearthwright.client.mcaeditor.TensuraRacePage;
import net.conczin.mca.client.gui.VillagerEditorScreen;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** Adds the Tensura tab to MCA's villager editor. All behaviour is in {@link TensuraRacePage}. */
@Pseudo
@Mixin(targets = "net.conczin.mca.client.gui.VillagerEditorScreen", remap = false)
public abstract class McaVillagerEditorScreenMixin extends Screen {
    @Shadow
    @Final
    protected VillagerEntityMCA villager;
    @Shadow
    @Final
    protected VillagerEntityMCA villagerVisualization;
    @Shadow
    @Final
    UUID villagerUUID;
    @Shadow
    @Final
    UUID playerUUID;
    @Shadow
    protected String page;

    /** Made on first use: MCA's constructor already calls setPage. */
    @Unique
    private TensuraRacePage tensuraHearthwright$racePage;

    private McaVillagerEditorScreenMixin(Component title) {
        super(title);
    }

    @Shadow
    protected abstract void setPage(String page);

    /**
     * Changes the tab list where setPage uses it, not in getPages: A Trade of Immersion cancels getPages with its own
     * list, and a second change there could swallow one of the two tabs.
     */
    @ModifyExpressionValue(method = "setPage", at = @At(value = "INVOKE",
            target = "Lnet/conczin/mca/client/gui/VillagerEditorScreen;getPages()[Ljava/lang/String;"))
    private String[] tensuraHearthwright$addTab(String[] pages) {
        TensuraRacePage racePage = tensuraHearthwright$racePage();
        return racePage == null || pages == null ? pages : racePage.withTab(pages);
    }

    @Inject(method = "setPage", at = @At("TAIL"))
    private void tensuraHearthwright$buildPage(String newPage, CallbackInfo ci) {
        TensuraRacePage racePage = tensuraHearthwright$racePage();
        if (racePage != null) {
            racePage.afterPageBuilt(newPage, widget -> this.addRenderableWidget(widget), () -> this.setPage(TensuraRacePage.PAGE_ID));
        }
    }

    @Inject(method = "syncVillagerData", at = @At("TAIL"))
    private void tensuraHearthwright$saveRace(CallbackInfo ci) {
        TensuraRacePage racePage = tensuraHearthwright$racePage();
        if (racePage != null) {
            racePage.afterMcaSave();
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void tensuraHearthwright$scrollParts(double mouseX, double mouseY, double scrollX, double scrollY,
                                                  CallbackInfoReturnable<Boolean> cir) {
        TensuraRacePage racePage = tensuraHearthwright$racePage();
        if (racePage != null && TensuraRacePage.PAGE_ID.equals(this.page)
                && racePage.wheel(mouseX, mouseY, scrollY, () -> this.setPage(TensuraRacePage.PAGE_ID))) {
            cir.setReturnValue(true);
        }
    }

    @Unique
    private TensuraRacePage tensuraHearthwright$racePage() {
        if (tensuraHearthwright$racePage == null && TensuraRacePage.supports(this) && villager != null && villagerUUID != null) {
            tensuraHearthwright$racePage = new TensuraRacePage((VillagerEditorScreen) (Object) this,
                    villagerUUID, playerUUID, villager, villagerVisualization);
        }
        return tensuraHearthwright$racePage;
    }
}

