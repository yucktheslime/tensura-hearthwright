package dev.yucktheslime.tensurahearthwright.client.crossreverie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** CI only: dismiss onboarding in synthetic test world, start in third-person front. */
@EventBusSubscriber(modid="tensura_hearthwright",value=Dist.CLIENT)
public final class DiabloGraphicsClientFixture {
    private static boolean ready;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.level!=null) {
            if(mc.screen!=null) mc.setScreen(null);
            if(!ready){ mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); ready=true; }
        }else ready=false;
    }
}
