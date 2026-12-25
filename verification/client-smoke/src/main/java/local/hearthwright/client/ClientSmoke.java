package local.hearthwright.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Test-only observer. Does not change UI, assets, game state, user or credentials. */
@Mod(ClientSmoke.ID)
@EventBusSubscriber(modid=ClientSmoke.ID,value=Dist.CLIENT)
public final class ClientSmoke {
    static final String ID="hearthwright_client_smoke";
    private static int frames;
    private static boolean announced;
    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event){
        if(announced)return;
        var mc=Minecraft.getInstance();
        if(!(event.getScreen() instanceof TitleScreen)||mc.screen!=event.getScreen()||mc.getOverlay()!=null){
            frames=0;return;
        }
        if(++frames<30)return;
        var candidate=ModList.get().getModContainerById("tensura_hearthwright").orElseThrow();
        System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] TITLE_SCREEN_RENDERED mod="
            +candidate.getModInfo().getVersion()+" frames="+frames);
        announced=true;
    }
}
