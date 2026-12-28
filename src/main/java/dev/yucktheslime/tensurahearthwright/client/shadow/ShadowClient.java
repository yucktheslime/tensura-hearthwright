package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.network.ShadowActionPayload;
import dev.yucktheslime.tensurahearthwright.network.ShadowScreenPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The slime player's own side: the key for the slime form, the two windows, and standing still inside the cocoon. */
public final class ShadowClient {
    private ShadowClient() {}
    private static java.util.UUID pendingColorFor;
    private static net.minecraft.client.CameraType beforeChoice;

    /** Alt with Tensura's race key. */
    private static final KeyMapping FORM = new KeyMapping("key.tensura_hearthwright.slime_form", KeyConflictContext.IN_GAME, KeyModifier.ALT,
        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.tensura_hearthwright");

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> event.register(FORM));
        NeoForge.EVENT_BUS.register(ShadowClient.class);
        ShadowScreenPayload.setClientOpener(ShadowClient::open);
    }

    /** Never over another window; the server asks again. */
    private static void open(int page) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if(page==ShadowScreenPayload.COLOR){
            if(mine().color()>=0){pendingColorFor=null;return;}
            pendingColorFor=mc.player.getUUID();
            if(mc.screen!=null)return;
            pendingColorFor=null;
            mc.setScreen(new SlimeColorScreen());return;
        }
        if(mc.screen==null)mc.setScreen(new ShadowChoiceScreen());
    }

    static void send(int action, int value) { if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new ShadowActionPayload(action, value)); }

    private static ShadowState mine() {
        var p = Minecraft.getInstance().player;
        return p == null ? ShadowState.NEW : ShadowSlime.of(p);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mine().choosing() && beforeChoice==null){
            beforeChoice=mc.options.getCameraType();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if(!mine().choosing() && beforeChoice!=null){
            if(mc.options.getCameraType()==net.minecraft.client.CameraType.THIRD_PERSON_BACK)mc.options.setCameraType(beforeChoice);
            beforeChoice=null;
        }
        if(pendingColorFor!=null){
            if(mc.player==null||!pendingColorFor.equals(mc.player.getUUID())||mine().color()>=0)pendingColorFor=null;
            else if(mc.screen==null)open(ShadowScreenPayload.COLOR);
        }
        boolean pressed = false;
        while (FORM.consumeClick()) pressed = true;
        if (pressed) send(ShadowActionPayload.FORM, 0);
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (!mine().choosing() && !ShadowStage.filming()) return;
        Input in = event.getInput();
        in.leftImpulse = in.forwardImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!mine().choosing() && !ShadowStage.filming()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    /** A slime has no hands to look at. */
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) { if (mine().slime() || mine().choosing()) event.setCanceled(true); }
}
