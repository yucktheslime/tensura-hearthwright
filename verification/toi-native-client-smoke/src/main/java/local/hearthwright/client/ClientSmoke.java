package local.hearthwright.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Test-only observer. Does not change UI, assets, game state, user or credentials. */
@Mod(ClientSmoke.ID)
public final class ClientSmoke {
    static final String ID="hearthwright_client_smoke";
    private int frames;
    private String currentScreen="",lastAnnounced="",lastTickState="";
    private boolean title,firstScreenEvent,firstFrameEvent,nativeHooks;
    public ClientSmoke(){
        // Explicit registration removes ambiguity around annotation subscriber discovery.
        NeoForge.EVENT_BUS.addListener(this::render);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] OBSERVER_REGISTERED");
    }
    public void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(!nativeHooks && mc.getOverlay()==null && mc.screen!=null) {
            try {
                String[][] expected={
                    {"net.conczin.mca.client.gui.InteractScreen","hwtoi$scope","hwtoi$sideDisplayed"},
                    {"net.conczin.mca.client.tts.SpeechManager","hwtoi$capture"},
                    {"dev.otectus.mcaconversations.client.ClientPresentation","hwtoi$delay","hwtoi$delayExternal"},
                    {"dev.otectus.mcaconversations.client.dialogue.ClientUtteranceLedger","hwtoi$displayed"}
                };
                for(String[] row:expected){
                    Class<?> clazz=Class.forName(row[0],false,getClass().getClassLoader());
                    var names=java.util.Arrays.stream(clazz.getDeclaredMethods()).map(java.lang.reflect.Method::getName).toList();
                    for(int i=1;i<row.length;i++){String hook=row[i];if(names.stream().noneMatch(n->n.contains(hook)))throw new AssertionError("Missing transformed client hook "+row[0]+" "+hook);}
                    System.out.println("[HWTOI_CLIENT_SMOKE] TRANSFORMED "+row[0]);
                }
                nativeHooks=true;
                System.out.println("[HWTOI_CLIENT_SMOKE] NATIVE_CLIENT_HOOKS_PRESENT");
            } catch(ReflectiveOperationException|LinkageError|RuntimeException ex){throw new IllegalStateException("Native client hook load failed",ex);}
        }
        String state="screen="+type(mc.screen)+" overlay="+type(mc.getOverlay());
        if(!state.equals(lastTickState)){
            System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] CLIENT_TICK "+state);
            lastTickState=state;
        }
    }
    public void frame(RenderFrameEvent.Post event){
        if(!firstFrameEvent){
            firstFrameEvent=true;
            var mc=Minecraft.getInstance();
            System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] FRAME_POST_FIRST screen="+type(mc.screen)+" overlay="+type(mc.getOverlay()));
        }
    }
    public void render(ScreenEvent.Render.Post event){
        var mc=Minecraft.getInstance();
        String name=type(event.getScreen());
        if(!firstScreenEvent){
            firstScreenEvent=true;
            System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] SCREEN_POST_FIRST class="+name+" overlay="+type(mc.getOverlay()));
        }
        if(mc.screen!=event.getScreen()||mc.getOverlay()!=null){frames=0;currentScreen="";return;}
        if(!currentScreen.equals(name)){currentScreen=name;frames=0;}
        frames++;
        var candidate=ModList.get().getModContainerById("tensura_hearthwright").orElseThrow();
        if(frames>=5&&!name.equals(lastAnnounced)){
            // A real first-run/accessibility/error screen is evidence of rendering, NOT proof of title.
            System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] SCREEN_RENDERED class="+name+" mod="+candidate.getModInfo().getVersion()+" frames="+frames);
            lastAnnounced=name;
        }
        if(!title&&nativeHooks&&frames>=30&&event.getScreen() instanceof TitleScreen){
            System.out.println("[HEARTHWRIGHT_CLIENT_SMOKE] TITLE_SCREEN_RENDERED mod="+candidate.getModInfo().getVersion()+" frames="+frames);
            title=true;
        }
    }
    private static String type(Object o){return o==null?"none":o.getClass().getName();}
}
