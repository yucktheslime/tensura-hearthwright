package dev.yucktheslime.tensurahearthwright.client.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.Files;
import java.nio.file.Path;

/** Disposable graphical fixture. Never included in production JAR. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
public final class HerSummonClientFixture {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.level!=null){
            if(mc.screen!=null)mc.setScreen(null);
            if(Files.exists(Path.of("her-photo.flag"))){
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.fov().set(45);mc.options.hideGui=true;
            }
        }
    }
}
