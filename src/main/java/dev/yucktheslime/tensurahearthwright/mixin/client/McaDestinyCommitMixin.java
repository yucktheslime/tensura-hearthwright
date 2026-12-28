package dev.yucktheslime.tensurahearthwright.mixin.client;
import net.conczin.mca.client.gui.VillagerEditorScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** The native Destiny screen sends its own close packet after this stage. Ensure current draft has
 * flowed through MCA's own server save routine first, including paths that skip body editing. */
@Pseudo @Mixin(targets="net.conczin.mca.client.gui.DestinyScreen",remap=false)
public abstract class McaDestinyCommitMixin {
    @Inject(method="setPage(Ljava/lang/String;)V",at=@At("HEAD"),remap=false)
    private void hearthwright$commitBeforeClosing(String page,CallbackInfo ci){
        if("destiny".equals(page))((VillagerEditorScreen)(Object)this).syncVillagerData();
    }
}
